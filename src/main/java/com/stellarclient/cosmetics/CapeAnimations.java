package com.stellarclient.cosmetics;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;

/**
 * Animated cape art. An animated cape has, next to its still picture, a file
 * {@code textures/cosmetics/capes/anim/<art>.json} listing layers that are laid over each other to make each
 * frame of the cape's 160 x 256 face:
 *
 * <pre>
 * {"fps": 20, "layers": [
 *   {"image": "molten_base"},
 *   {"image": "molten_glow", "blend": "add", "opacity": 0.8, "scroll": [0, 14], "wave": [3, 64, 0.2],
 *    "frames": 8, "frameTime": 0.3, "crossfade": true, "keys": [0, 1, 0.5, 0.2], "period": 4, "mask": "molten_mask"}
 * ]}
 * </pre>
 *
 * Each layer is a picture in the same folder (any size; it repeats) that can slide ({@code scroll}, pixels a
 * second), sway ({@code wave}: each row shifts sideways by up to amp pixels, with this wavelength down the cape,
 * this many cycles a second), fade in and out ({@code opacity} times the looping {@code keys}: time 0..1 and
 * value pairs over {@code period} seconds), and flip through {@code frames} stacked top to bottom in its
 * picture. {@code mask} keeps a moving layer inside a fixed shape. {@code blend} is normal, add or screen.
 * The image {@code "@art"} is the cape's own still picture (for capes that only add moving things on top).
 * {@code "polar": [cx, cy, radius, squash, tiltDegrees]} wraps the picture round a centre instead: across the
 * picture is once round the circle, down it is from the centre out to radius, so scrolling sideways turns it
 * (a galaxy, a sweeping beam). squash flattens the circle into a tilted disc.
 * <p>
 * Layers that drift at unrelated speeds never visibly repeat, cost a few small pictures instead of a film
 * strip, and are smooth at any frame rate. Making a frame is a few passes over 41,000 pixels, done only for
 * capes being drawn, at most {@code fps} times a second.
 * <p>
 * tools/capes/CapeAnimated.java paints the layers, writes the json and makes the still with the same maths.
 */
public final class CapeAnimations {
	/** The cape face: every animated cape's art is this size. */
	public static final int W = 160, H = 256;
	private static final int NORMAL = 0, ADD = 1, SCREEN = 2;
	private static final Gson GSON = new Gson();
	/** Art name -> its animation, or empty when the cape is a still picture. */
	private static final Map<String, Optional<CapeAnimations>> CACHE = new HashMap<>();
	private static final long START = System.nanoTime();

	private final Layer[] layers;
	/** Seconds between frames. */
	public final double frameTime;

	private CapeAnimations(Layer[] layers, double frameTime) {
		this.layers = layers;
		this.frameTime = frameTime;
	}

	/** Seconds since the game started: the clock every animation runs on. */
	public static double now() {
		return (System.nanoTime() - START) / 1e9;
	}

	/** Whether this cape moves. */
	public static boolean animated(Cosmetic c) {
		return c.art != null && of(c.art) != null;
	}

	/** The animation for this cape art, or null when it's a still picture (or its layers couldn't be read). */
	public static CapeAnimations of(String art) {
		Optional<CapeAnimations> cached = CACHE.get(art);
		if (cached == null) {
			CapeAnimations loaded = null;
			try {
				loaded = load(art);
			} catch (Exception e) {
				StellarClient.LOGGER.warn("Could not load the animation for the {} cape", art, e);
			}
			cached = Optional.ofNullable(loaded);
			CACHE.put(art, cached);
		}
		return cached.orElse(null);
	}

	/** Forgets what was loaded (after a resource reload). */
	public static void clear() {
		CACHE.clear();
	}

	private static Identifier file(String name) {
		return Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/cosmetics/capes/anim/" + name);
	}

	private static CapeAnimations load(String art) throws Exception {
		Minecraft mc = Minecraft.getInstance();
		Optional<Resource> def = mc.getResourceManager().getResource(file(art + ".json"));
		if (def.isEmpty()) return null;
		JsonObject json;
		try (InputStream in = def.get().open()) {
			json = GSON.fromJson(new InputStreamReader(in, StandardCharsets.UTF_8), JsonObject.class);
		}
		List<Layer> layers = new ArrayList<>();
		Map<String, int[][]> pictures = new HashMap<>();
		for (JsonElement e : json.getAsJsonArray("layers")) {
			JsonObject o = e.getAsJsonObject();
			Layer l = new Layer();
			int[][] picture = picture(mc, pictures, art, o.get("image").getAsString());
			l.frames = Math.max(1, o.has("frames") ? o.get("frames").getAsInt() : 1);
			l.px = picture[0];
			l.w = picture[1][0];
			l.h = picture[1][1] / l.frames;
			if (l.h < 1 || l.w < 1) throw new IllegalArgumentException("Layer " + o.get("image") + " is too small for its frames");
			l.blend = switch (o.has("blend") ? o.get("blend").getAsString() : "normal") {
				case "add" -> ADD;
				case "screen" -> SCREEN;
				default -> NORMAL;
			};
			l.opacity = o.has("opacity") ? o.get("opacity").getAsFloat() : 1;
			if (o.has("scroll")) {
				l.vx = o.getAsJsonArray("scroll").get(0).getAsFloat();
				l.vy = o.getAsJsonArray("scroll").get(1).getAsFloat();
			}
			if (o.has("wave")) {
				JsonArray w = o.getAsJsonArray("wave");
				l.waveAmp = w.get(0).getAsFloat();
				l.waveLen = Math.max(1, w.get(1).getAsFloat());
				l.waveSpeed = w.get(2).getAsFloat();
			}
			l.frameTime = o.has("frameTime") ? Math.max(0.01f, o.get("frameTime").getAsFloat()) : 0.1f;
			l.crossfade = o.has("crossfade") && o.get("crossfade").getAsBoolean();
			if (o.has("keys")) {
				JsonArray k = o.getAsJsonArray("keys");
				l.keys = new float[k.size() / 2 * 2];
				for (int i = 0; i < l.keys.length; i++) l.keys[i] = k.get(i).getAsFloat();
				l.period = o.has("period") ? Math.max(0.05f, o.get("period").getAsFloat()) : 1;
			}
			if (o.has("mask")) {
				int[][] mask = picture(mc, pictures, art, o.get("mask").getAsString());
				if (mask[1][0] != W || mask[1][1] != H) throw new IllegalArgumentException("Mask " + o.get("mask") + " must be " + W + " x " + H);
				l.mask = new byte[W * H];
				for (int i = 0; i < l.mask.length; i++) l.mask[i] = (byte) (mask[0][i] >>> 24);
			}
			if (o.has("polar")) {
				JsonArray p = o.getAsJsonArray("polar");
				l.polar(p.get(0).getAsFloat(), p.get(1).getAsFloat(), p.get(2).getAsFloat(), p.get(3).getAsFloat(), p.get(4).getAsFloat());
			}
			layers.add(l);
		}
		if (layers.isEmpty()) return null;
		float fps = json.has("fps") ? json.get("fps").getAsFloat() : 20;
		return new CapeAnimations(layers.toArray(Layer[]::new), 1.0 / Math.max(1, Math.min(30, fps)));
	}

	/** A layer picture's pixels (alpha in the top byte; the colour bytes in the texture's order) and {width, height}. */
	private static int[][] picture(Minecraft mc, Map<String, int[][]> loaded, String art, String name) throws Exception {
		int[][] got = loaded.get(name);
		if (got != null) return got;
		Identifier id = name.equals("@art") ? Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/cosmetics/capes/" + art + ".png") : file(name + ".png");
		try (InputStream in = mc.getResourceManager().getResource(id).orElseThrow().open(); NativeImage img = NativeImage.read(in)) {
			got = new int[][] {img.getPixelsABGR(), {img.getWidth(), img.getHeight()}};
		}
		loaded.put(name, got);
		return got;
	}

	/**
	 * Paints the cape's face at time {@code t} (seconds) into {@code out} (W x H, opaque, in the same byte
	 * order as the layers: every operation here treats the three colour bytes alike).
	 */
	public void frame(double t, int[] out) {
		java.util.Arrays.fill(out, 0xFF000000);
		for (Layer l : layers) l.draw(t, out);
	}

	private static final class Layer {
		int[] px;
		byte[] mask;
		int w, h, frames = 1, blend;
		float opacity = 1, vx, vy, waveAmp, waveLen = 1, waveSpeed, frameTime = 0.1f, period = 1;
		boolean crossfade;
		float[] keys;
		/** For a polar layer: where in the picture each face pixel reads (y * w + x), or -1 outside the circle. */
		int[] polar;

		void polar(float cx, float cy, float radius, float squash, float tiltDegrees) {
			polar = new int[W * H];
			double cos = Math.cos(Math.toRadians(-tiltDegrees)), sin = Math.sin(Math.toRadians(-tiltDegrees));
			for (int y = 0; y < H; y++) {
				for (int x = 0; x < W; x++) {
					double dx = x + 0.5 - cx, dy = y + 0.5 - cy;
					double rx = dx * cos - dy * sin, ry = (dx * sin + dy * cos) / Math.max(0.01, squash);
					int v = (int) (Math.sqrt(rx * rx + ry * ry) / radius * h);
					int u = (int) Math.floor((Math.atan2(ry, rx) / (Math.PI * 2) + 0.5) * w);
					polar[y * W + x] = v >= h ? -1 : v * w + Math.min(w - 1, Math.max(0, u));
				}
			}
		}

		/** The looping opacity keys at time t: straight lines between (time 0..1, value) pairs, the last wrapping to the first. */
		private float key(double t) {
			if (keys == null || keys.length < 2) return 1;
			float f = (float) (t / period - Math.floor(t / period));
			int n = keys.length / 2;
			for (int i = 0; i < n; i++) {
				float t0 = keys[i * 2], v0 = keys[i * 2 + 1];
				boolean last = i == n - 1;
				float t1 = last ? keys[0] + 1 : keys[i * 2 + 2], v1 = last ? keys[1] : keys[i * 2 + 3];
				float at = f < keys[0] ? f + 1 : f; // before the first key: on the stretch that wraps round
				if (at >= t0 && at <= t1) return t1 - t0 < 1e-6f ? v1 : v0 + (v1 - v0) * (at - t0) / (t1 - t0);
			}
			return keys[1];
		}

		void draw(double t, int[] out) {
			int op = Math.round(Math.max(0, Math.min(1, opacity * key(t))) * 256);
			if (op <= 0) return;
			// the layer moves by (vx, vy) pixels a second, so the picture is read that far back
			int ox = Math.floorMod((long) Math.floor(-vx * t), w), oy = Math.floorMod((long) Math.floor(-vy * t), h);
			int f0 = 0, f1 = 0, mixF = 0;
			if (frames > 1) {
				double f = t / frameTime;
				long whole = (long) Math.floor(f);
				f0 = (int) Math.floorMod(whole, (long) frames);
				f1 = (f0 + 1) % frames;
				mixF = crossfade ? (int) ((f - whole) * 256) : 0;
			}
			final int[] px = this.px;
			final byte[] mask = this.mask;
			for (int y = 0; y < H; y++) {
				int sy = (y + oy) % h;
				int row0 = (f0 * h + sy) * w, row1 = (f1 * h + sy) * w;
				int sx = ox;
				if (waveAmp != 0) sx = Math.floorMod(ox + Math.round(waveAmp * (float) Math.sin((y / waveLen + t * waveSpeed) * (Math.PI * 2))), w);
				int o = y * W;
				for (int x = 0; x < W; x++, o++) {
					int s;
					if (polar != null) {
						int p = polar[o];
						if (p < 0) continue;
						int pu = p % w + ox, pv = p / w + oy;
						if (pu >= w) pu -= w;
						if (pv >= h) pv -= h;
						s = px[(f0 * h + pv) * w + pu];
						if (mixF != 0) s = lerp(s, px[(f1 * h + pv) * w + pu], mixF);
					} else {
						s = px[row0 + sx];
						if (mixF != 0) s = lerp(s, px[row1 + sx], mixF);
						if (++sx == w) sx = 0;
					}
					int a = s >>> 24;
					if (a == 0) continue;
					a = (a + (a >> 7)) * op >> 8; // 0..256
					if (mask != null) a = a * (mask[o] & 255) / 255;
					if (a <= 0) continue;
					int d = out[o];
					switch (blend) {
						case ADD -> {
							int c0 = (d & 255) + ((s & 255) * a >> 8), c1 = (d >> 8 & 255) + ((s >> 8 & 255) * a >> 8), c2 = (d >> 16 & 255) + ((s >> 16 & 255) * a >> 8);
							out[o] = 0xFF000000 | Math.min(255, c2) << 16 | Math.min(255, c1) << 8 | Math.min(255, c0);
						}
						case SCREEN -> {
							int d0 = d & 255, d1 = d >> 8 & 255, d2 = d >> 16 & 255;
							d0 += ((s & 255) * a >> 8) * (255 - d0) / 255;
							d1 += ((s >> 8 & 255) * a >> 8) * (255 - d1) / 255;
							d2 += ((s >> 16 & 255) * a >> 8) * (255 - d2) / 255;
							out[o] = 0xFF000000 | d2 << 16 | d1 << 8 | d0;
						}
						default -> {
							int rb = ((d & 0xFF00FF) * (256 - a) + (s & 0xFF00FF) * a) >>> 8 & 0xFF00FF;
							int g = ((d & 0x00FF00) * (256 - a) + (s & 0x00FF00) * a) >>> 8 & 0x00FF00;
							out[o] = 0xFF000000 | rb | g;
						}
					}
				}
			}
		}

		/** Between two pixels, all four bytes: f is 0..256. */
		private static int lerp(int a, int b, int f) {
			int rb = ((a & 0xFF00FF) * (256 - f) + (b & 0xFF00FF) * f) >>> 8 & 0xFF00FF;
			int ag = ((a >>> 8 & 0xFF00FF) * (256 - f) + (b >>> 8 & 0xFF00FF) * f) & 0xFF00FF00;
			return rb | ag;
		}
	}
}
