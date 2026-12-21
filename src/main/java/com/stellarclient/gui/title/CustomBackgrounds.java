package com.stellarclient.gui.title;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/**
 * The player's own title-screen pictures: PNG or JPG files in {@code config/stellar/backgrounds}. Each one is
 * read on a background thread (ImageIO, so JPG works too), scaled down to at most {@link #MAX_SIDE} px, given a
 * small blurred copy (for the frosted-glass panels and the Blur option) and a thumbnail for the picker, then
 * uploaded as textures on the render thread. A missing, unreadable or broken file never shows: {@link Picture#ready()}
 * stays false and the Backdrop keeps the default scenes.
 */
public final class CustomBackgrounds {
	public static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("backgrounds");
	public static final List<String> EXTENSIONS = List.of(".png", ".jpg", ".jpeg");
	/** Longest side of the uploaded picture; bigger files are scaled down (memory and upload time). */
	public static final int MAX_SIDE = 2560;
	/** Width of the blurred copy and of the picker's thumbnails. */
	static final int BLUR_W = 192;
	static final int THUMB_W = 256;
	/** Files bigger than this are not opened (a mistake, not a picture). */
	static final long MAX_BYTES = 64L * 1024 * 1024;
	/** Full pictures kept as textures at once (the one showing, the next in a slideshow, the one fading out). */
	private static final int KEEP_FULL = 3;
	private static final int KEEP_THUMBS = 48;

	private static final ExecutorService LOADER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Stellar background loader");
		t.setDaemon(true);
		t.setPriority(Thread.MIN_PRIORITY);
		return t;
	});
	private static final Map<String, Picture> FULL = new LinkedHashMap<>(8, 0.75f, true);
	private static final Map<String, Picture> THUMBS = new LinkedHashMap<>(16, 0.75f, true);
	private static List<String> files = List.of();
	private static long scannedAt = Long.MIN_VALUE;
	private static int nextId;

	private CustomBackgrounds() {
	}

	/** One picture: its textures once {@link #ready()}; {@link #broken()} if the file couldn't be read. */
	public static final class Picture {
		public final String name;
		final long stamp;
		final boolean thumbOnly;
		volatile boolean ready;
		volatile boolean broken;
		Identifier sharp;
		Identifier blurred;
		Identifier thumb;
		public int w = 1;
		public int h = 1;

		Picture(String name, long stamp, boolean thumbOnly) {
			this.name = name;
			this.stamp = stamp;
			this.thumbOnly = thumbOnly;
		}

		public boolean ready() {
			return ready;
		}

		public boolean broken() {
			return broken;
		}

		public Identifier sharp() {
			return sharp;
		}

		public Identifier blurred() {
			return blurred;
		}

		public Identifier thumb() {
			return thumb;
		}

		void release(Minecraft mc) {
			for (Identifier id : new Identifier[] {sharp, blurred, thumb}) if (id != null) mc.getTextureManager().release(id);
			sharp = blurred = thumb = null;
			ready = false;
		}
	}

	/** The pictures folder (made if it isn't there yet). */
	public static Path folder() {
		try {
			Files.createDirectories(DIR);
		} catch (IOException e) {
			StellarClient.LOGGER.warn("Could not create {}", DIR, e);
		}
		return DIR;
	}

	public static void openFolder() {
		com.stellarclient.compat.Desktop.openPath(folder());
	}

	/** True for a file name the loader reads (png, jpg, jpeg; any case). */
	public static boolean isPicture(String name) {
		String n = name.toLowerCase(Locale.ROOT);
		for (String ext : EXTENSIONS) if (n.endsWith(ext) && n.length() > ext.length()) return true;
		return false;
	}

	/** The picture files in the folder, A to Z. Looked at again every few seconds, or now with {@link #rescan()}. */
	public static synchronized List<String> list() {
		if (System.currentTimeMillis() - scannedAt > 4000) rescan();
		return files;
	}

	public static synchronized void rescan() {
		scannedAt = System.currentTimeMillis();
		List<String> out = new ArrayList<>();
		if (Files.isDirectory(DIR)) {
			try (var stream = Files.list(DIR)) {
				stream.filter(Files::isRegularFile).map(p -> p.getFileName().toString()).filter(CustomBackgrounds::isPicture).forEach(out::add);
			} catch (IOException e) {
				StellarClient.LOGGER.warn("Could not list {}", DIR, e);
			}
		}
		out.sort(Comparator.comparing((String s) -> s.toLowerCase(Locale.ROOT)));
		files = List.copyOf(out);
	}

	/** The full picture for a file name, starting to load it if needed; null when there is no such file. */
	public static Picture get(String name) {
		return lookup(FULL, name, false, KEEP_FULL);
	}

	/** Like {@link #get} but never starts a load (for a picture that is fading out). */
	public static synchronized Picture peek(String name) {
		return name == null ? null : FULL.get(name);
	}

	/** The picker's thumbnail of a file (loaded on its own, smaller than the full picture). */
	public static Picture thumb(String name) {
		return lookup(THUMBS, name, true, KEEP_THUMBS);
	}

	private static synchronized Picture lookup(Map<String, Picture> cache, String name, boolean thumbOnly, int keep) {
		if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\") || !isPicture(name)) return null;
		Path file = DIR.resolve(name);
		long stamp;
		try {
			if (!Files.isRegularFile(file)) return null;
			stamp = Files.getLastModifiedTime(file).toMillis() ^ Files.size(file);
		} catch (IOException e) {
			return null;
		}
		Picture have = cache.get(name);
		if (have != null && have.stamp == stamp) return have;
		Minecraft mc = Minecraft.getInstance();
		if (have != null) {
			Picture old = have;
			mc.execute(() -> old.release(mc));
		}
		Picture pic = new Picture(name, stamp, thumbOnly);
		cache.put(name, pic);
		while (cache.size() > keep) {
			var it = cache.entrySet().iterator();
			Picture evicted = it.next().getValue();
			it.remove();
			mc.execute(() -> evicted.release(mc));
		}
		int id = nextId++;
		LOADER.execute(() -> load(pic, file, id));
		return pic;
	}

	private static void load(Picture pic, Path file, int id) {
		try {
			if (Files.size(file) > MAX_BYTES) throw new IOException("file is too big");
			BufferedImage src = javax.imageio.ImageIO.read(file.toFile());
			if (src == null || src.getWidth() < 2 || src.getHeight() < 2) throw new IOException("not a picture ImageIO can read");
			int w = src.getWidth(), h = src.getHeight();
			byte[] sharp = null, blurred = null;
			if (!pic.thumbOnly) {
				float s = Math.min(1f, MAX_SIDE / (float) Math.max(w, h));
				BufferedImage big = scale(src, Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)));
				sharp = png(big);
				int bh = Math.max(1, Math.round(h * (BLUR_W / (float) w)));
				blurred = png(blur(scale(src, BLUR_W, bh), 4, 3));
			}
			int th = Math.max(1, Math.round(h * (THUMB_W / (float) w)));
			byte[] thumb = png(scale(src, THUMB_W, th));
			byte[] fs = sharp, fb = blurred;
			Minecraft mc = Minecraft.getInstance();
			mc.execute(() -> {
				try {
					String base = "custom_bg/" + id + "/";
					if (fs != null) pic.sharp = register(mc, base + "sharp", fs, pic.name);
					if (fb != null) pic.blurred = register(mc, base + "blur", fb, pic.name);
					pic.thumb = register(mc, base + "thumb", thumb, pic.name);
					pic.w = w;
					pic.h = h;
					pic.ready = true;
				} catch (Exception | LinkageError e) {
					fail(pic, e);
				}
			});
		} catch (Exception | LinkageError e) {
			fail(pic, e);
		}
	}

	private static void fail(Picture pic, Throwable e) {
		pic.broken = true;
		StellarClient.LOGGER.warn("Could not use {} as a background ({}); showing the default one", pic.name, e.toString());
	}

	private static Identifier register(Minecraft mc, String path, byte[] png, String name) throws IOException {
		Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, path);
		NativeImage img = NativeImage.read(new ByteArrayInputStream(png));
		mc.getTextureManager().register(id, new DynamicTexture(() -> "stellar background " + name, img));
		return id;
	}

	private static byte[] png(BufferedImage img) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		if (!javax.imageio.ImageIO.write(img, "png", out)) throw new IOException("no PNG writer");
		return out.toByteArray();
	}

	/** Scales to (w, h) in halving steps (smooth even for big shrinks), as opaque-or-alpha ARGB. */
	static BufferedImage scale(BufferedImage src, int w, int h) {
		BufferedImage cur = argb(src);
		int cw = cur.getWidth(), ch = cur.getHeight();
		while (cw / 2 >= w && ch / 2 >= h) {
			cw /= 2;
			ch /= 2;
			cur = draw(cur, cw, ch);
		}
		return cw == w && ch == h ? cur : draw(cur, w, h);
	}

	private static BufferedImage argb(BufferedImage src) {
		if (src.getType() == BufferedImage.TYPE_INT_ARGB) return src;
		return draw(src, src.getWidth(), src.getHeight());
	}

	private static BufferedImage draw(BufferedImage src, int w, int h) {
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.drawImage(src, 0, 0, w, h, null);
		g.dispose();
		return out;
	}

	/** A box blur (radius r, repeated: close to a gaussian), edges clamped. */
	static BufferedImage blur(BufferedImage img, int r, int passes) {
		int w = img.getWidth(), h = img.getHeight();
		int[] a = img.getRGB(0, 0, w, h, null, 0, w);
		int[] b = new int[a.length];
		for (int p = 0; p < passes; p++) {
			pass(a, b, w, h, r, true);
			pass(b, a, w, h, r, false);
		}
		BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
		out.setRGB(0, 0, w, h, a, 0, w);
		return out;
	}

	private static void pass(int[] in, int[] out, int w, int h, int r, boolean horizontal) {
		int len = horizontal ? w : h, lines = horizontal ? h : w, n = r * 2 + 1;
		for (int line = 0; line < lines; line++) {
			for (int i = 0; i < len; i++) {
				int sa = 0, sr = 0, sg = 0, sb = 0;
				for (int k = -r; k <= r; k++) {
					int j = Math.max(0, Math.min(len - 1, i + k));
					int c = horizontal ? in[line * w + j] : in[j * w + line];
					sa += c >>> 24;
					sr += (c >> 16) & 0xFF;
					sg += (c >> 8) & 0xFF;
					sb += c & 0xFF;
				}
				int v = (sa / n) << 24 | (sr / n) << 16 | (sg / n) << 8 | (sb / n);
				if (horizontal) out[line * w + i] = v;
				else out[i * w + line] = v;
			}
		}
	}
}
