package com.stellarclient.studio;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

/** Loads screenshots as small textures in the background, for the Studio gallery. */
public final class Thumbnails {
	/** A loaded image: its texture and size. */
	public record Thumb(Identifier id, int width, int height) {
	}

	private final int maxWidth;
	private final String prefix;
	private final Map<File, Thumb> loaded = new HashMap<>();
	private final Set<File> loading = new HashSet<>();
	private int counter;
	private boolean closed;

	public Thumbnails(String prefix, int maxWidth) {
		this.prefix = prefix;
		this.maxWidth = maxWidth;
	}

	/** The thumbnail if it's ready; starts loading it if not. */
	public Thumb get(File file) {
		Thumb t = loaded.get(file);
		if (t != null || loading.contains(file) || closed) return t;
		loading.add(file);
		Util.ioPool().execute(() -> {
			NativeImage small = null;
			try (InputStream in = Files.newInputStream(file.toPath()); NativeImage full = NativeImage.read(in)) {
				small = scale(full, maxWidth);
			} catch (Exception e) {
				StellarClient.LOGGER.warn("Couldn't load screenshot {}", file.getName(), e);
			}
			NativeImage image = small;
			Minecraft.getInstance().execute(() -> {
				loading.remove(file);
				if (image == null) return;
				if (closed) {
					image.close();
					return;
				}
				Identifier id = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "studio/" + prefix + "_" + counter++);
				Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(() -> "Stellar Studio " + file.getName(), image));
				loaded.put(file, new Thumb(id, image.getWidth(), image.getHeight()));
			});
		});
		return null;
	}

	/** Box-filters the image down to at most {@code maxW} pixels wide. */
	private static NativeImage scale(NativeImage src, int maxW) {
		int sw = src.getWidth(), sh = src.getHeight();
		int step = Math.max(1, (int) Math.ceil(sw / (double) maxW));
		int w = Math.max(1, sw / step), h = Math.max(1, sh / step);
		NativeImage out = new NativeImage(w, h, false);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				long r = 0, g = 0, b = 0;
				int n = 0;
				for (int dy = 0; dy < step; dy += Math.max(1, step / 3)) {
					for (int dx = 0; dx < step; dx += Math.max(1, step / 3)) {
						int c = src.getPixel(x * step + dx, y * step + dy);
						r += c >> 16 & 0xFF;
						g += c >> 8 & 0xFF;
						b += c & 0xFF;
						n++;
					}
				}
				out.setPixel(x, y, 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n));
			}
		}
		return out;
	}

	public void forget(File file) {
		Thumb t = loaded.remove(file);
		if (t != null) Minecraft.getInstance().getTextureManager().release(t.id());
	}

	/** Frees every texture. */
	/** Starts loading again after {@link #close()}, when the screen comes back. */
	public void reopen() {
		closed = false;
	}

	public void close() {
		closed = true;
		for (Thumb t : loaded.values()) Minecraft.getInstance().getTextureManager().release(t.id());
		loaded.clear();
	}
}
