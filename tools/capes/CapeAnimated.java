import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

/**
 * Paints the animated capes: for each, the layers and the json the mod's CapeAnimations plays (in
 * src/main/resources/assets/stellar/textures/cosmetics/capes/anim) and the still picture shown in menus, made
 * from the same layers at one moment with the same maths as the mod.
 *
 * Run from the repo root (JDK 25, no build needed; it uses the helpers in CapeScenes.java next to it):
 *   java tools/capes/CapeAnimated.java [name ...]              all capes, or only the named ones
 *   java tools/capes/CapeAnimated.java --sheet dir [name ...]  also writes dir/name.png: six moments side by side
 * Then run node tools/catalog/sync.js so the launcher knows which capes are animated.
 */
public class CapeAnimated {
	static final int W = 160, H = 256;
	static final String DIR = "src/main/resources/assets/stellar/textures/cosmetics/capes/";

	// ---------------------------------------------------------------- the layer model (the mod's CapeAnimations)

	static class L {
		String image, blend = "normal", mask;
		BufferedImage img, maskImg;
		double opacity = 1, vx, vy, waveAmp, waveLen = 1, waveSpeed, frameTime = 0.1, period = 1;
		int frames = 1;
		boolean crossfade;
		double[] keys, polar;
		int[] pmap;

		L blend(String b) {
			blend = b;
			return this;
		}

		L opacity(double o) {
			opacity = o;
			return this;
		}

		L scroll(double x, double y) {
			vx = x;
			vy = y;
			return this;
		}

		L wave(double amp, double len, double speed) {
			waveAmp = amp;
			waveLen = len;
			waveSpeed = speed;
			return this;
		}

		L frames(int n, double time, boolean fade) {
			frames = n;
			frameTime = time;
			crossfade = fade;
			return this;
		}

		L keys(double period, double... k) {
			this.period = period;
			keys = k;
			return this;
		}

		L mask(String name, BufferedImage m) {
			mask = name;
			maskImg = m;
			return this;
		}

		L polar(double cx, double cy, double radius, double squash, double tilt) {
			polar = new double[] {cx, cy, radius, squash, tilt};
			return this;
		}

		double key(double t) {
			if (keys == null || keys.length < 2) return 1;
			double f = t / period - Math.floor(t / period);
			int n = keys.length / 2;
			for (int i = 0; i < n; i++) {
				double t0 = keys[i * 2], v0 = keys[i * 2 + 1];
				boolean last = i == n - 1;
				double t1 = last ? keys[0] + 1 : keys[i * 2 + 2], v1 = last ? keys[1] : keys[i * 2 + 3];
				double at = f < keys[0] ? f + 1 : f;
				if (at >= t0 && at <= t1) return t1 - t0 < 1e-6 ? v1 : v0 + (v1 - v0) * (at - t0) / (t1 - t0);
			}
			return keys[1];
		}

		void draw(double t, int[] out) {
			int w = img.getWidth(), h = img.getHeight() / frames;
			int op = (int) Math.round(Math.max(0, Math.min(1, opacity * key(t))) * 256);
			if (op <= 0) return;
			int ox = (int) Math.floorMod((long) Math.floor(-vx * t), (long) w), oy = (int) Math.floorMod((long) Math.floor(-vy * t), (long) h);
			int f0 = 0, f1 = 0, mixF = 0;
			if (frames > 1) {
				double f = t / frameTime;
				long whole = (long) Math.floor(f);
				f0 = (int) Math.floorMod(whole, (long) frames);
				f1 = (f0 + 1) % frames;
				mixF = crossfade ? (int) ((f - whole) * 256) : 0;
			}
			if (polar != null && pmap == null) {
				pmap = new int[W * H];
				double cos = Math.cos(Math.toRadians(-polar[4])), sin = Math.sin(Math.toRadians(-polar[4]));
				for (int y = 0; y < H; y++)
					for (int x = 0; x < W; x++) {
						double dx = x + 0.5 - polar[0], dy = y + 0.5 - polar[1];
						double rx = dx * cos - dy * sin, ry = (dx * sin + dy * cos) / Math.max(0.01, polar[3]);
						int v = (int) (Math.sqrt(rx * rx + ry * ry) / polar[2] * h);
						int u = (int) Math.floor((Math.atan2(ry, rx) / (Math.PI * 2) + 0.5) * w);
						pmap[y * W + x] = v >= h ? -1 : v * w + Math.min(w - 1, Math.max(0, u));
					}
			}
			for (int y = 0; y < H; y++) {
				int sy = (y + oy) % h;
				int sx = ox;
				if (waveAmp != 0) sx = Math.floorMod(ox + Math.round((float) waveAmp * (float) Math.sin((y / (float) waveLen + t * (float) waveSpeed) * (Math.PI * 2))), w);
				int o = y * W;
				for (int x = 0; x < W; x++, o++) {
					int s;
					if (pmap != null) {
						int p = pmap[o];
						if (p < 0) continue;
						int pu = p % w + ox, pv = p / w + oy;
						if (pu >= w) pu -= w;
						if (pv >= h) pv -= h;
						s = img.getRGB(pu, f0 * h + pv);
						if (mixF != 0) s = lerp(s, img.getRGB(pu, f1 * h + pv), mixF);
					} else {
						s = img.getRGB(sx, f0 * h + sy);
						if (mixF != 0) s = lerp(s, img.getRGB(sx, f1 * h + sy), mixF);
						if (++sx == w) sx = 0;
					}
					int a = s >>> 24;
					if (a == 0) continue;
					a = (a + (a >> 7)) * op >> 8;
					if (maskImg != null) a = a * (maskImg.getRGB(x, y) >>> 24) / 255;
					if (a <= 0) continue;
					int d = out[o];
					switch (blend) {
						case "add" -> {
							int c0 = (d & 255) + ((s & 255) * a >> 8), c1 = (d >> 8 & 255) + ((s >> 8 & 255) * a >> 8), c2 = (d >> 16 & 255) + ((s >> 16 & 255) * a >> 8);
							out[o] = 0xFF000000 | Math.min(255, c2) << 16 | Math.min(255, c1) << 8 | Math.min(255, c0);
						}
						case "screen" -> {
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

		static int lerp(int a, int b, int f) {
			int rb = ((a & 0xFF00FF) * (256 - f) + (b & 0xFF00FF) * f) >>> 8 & 0xFF00FF;
			int ag = ((a >>> 8 & 0xFF00FF) * (256 - f) + (b >>> 8 & 0xFF00FF) * f) & 0xFF00FF00;
			return rb | ag;
		}
	}

	/** One animated cape being put together. */
	static class A {
		final String art;
		final List<L> layers = new ArrayList<>();
		int fps = 20;
		/** The moment the still picture shows. */
		double still = 3;
		/** True for capes that keep their own still picture and only add moving layers ("@art" underneath). */
		boolean overlay;

		A(String art) {
			this.art = art;
		}

		/** A layer from a new picture, saved as anim/(art)_(name).png. */
		L add(String name, BufferedImage img) {
			L l = new L();
			l.image = art + "_" + name;
			l.img = img;
			layers.add(l);
			return l;
		}

		/** The cape's existing still as the bottom layer. */
		L art() throws Exception {
			overlay = true;
			L l = new L();
			l.image = "@art";
			l.img = argb(ImageIO.read(new File(DIR + art + ".png")));
			layers.add(l);
			return l;
		}

		BufferedImage frame(double t) {
			int[] out = new int[W * H];
			java.util.Arrays.fill(out, 0xFF000000);
			for (L l : layers) l.draw(t, out);
			BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
			img.setRGB(0, 0, W, H, out, 0, W);
			return img;
		}

		void write(String sheetDir) throws Exception {
			new File(DIR + "anim").mkdirs();
			StringBuilder json = new StringBuilder("{\n  \"fps\": " + fps + ",\n  \"layers\": [\n");
			long bytes = 0;
			for (int i = 0; i < layers.size(); i++) {
				L l = layers.get(i);
				if (!l.image.equals("@art")) {
					File f = new File(DIR + "anim/" + l.image + ".png");
					ImageIO.write(l.img, "png", f);
					bytes += f.length();
				}
				if (l.mask != null) {
					File f = new File(DIR + "anim/" + l.mask + ".png");
					ImageIO.write(l.maskImg, "png", f);
					bytes += f.length();
				}
				json.append("    {\"image\": \"").append(l.image).append('"');
				if (!l.blend.equals("normal")) json.append(", \"blend\": \"").append(l.blend).append('"');
				if (l.opacity != 1) json.append(", \"opacity\": ").append(n(l.opacity));
				if (l.vx != 0 || l.vy != 0) json.append(", \"scroll\": [").append(n(l.vx)).append(", ").append(n(l.vy)).append(']');
				if (l.waveAmp != 0) json.append(", \"wave\": [").append(n(l.waveAmp)).append(", ").append(n(l.waveLen)).append(", ").append(n(l.waveSpeed)).append(']');
				if (l.frames > 1) json.append(", \"frames\": ").append(l.frames).append(", \"frameTime\": ").append(n(l.frameTime)).append(", \"crossfade\": ").append(l.crossfade);
				if (l.keys != null) {
					json.append(", \"period\": ").append(n(l.period)).append(", \"keys\": [");
					for (int k = 0; k < l.keys.length; k++) json.append(k > 0 ? ", " : "").append(n(l.keys[k]));
					json.append(']');
				}
				if (l.mask != null) json.append(", \"mask\": \"").append(l.mask).append('"');
				if (l.polar != null) {
					json.append(", \"polar\": [");
					for (int k = 0; k < 5; k++) json.append(k > 0 ? ", " : "").append(n(l.polar[k]));
					json.append(']');
				}
				json.append(i < layers.size() - 1 ? "},\n" : "}\n");
			}
			json.append("  ]\n}\n");
			Files.writeString(new File(DIR + "anim/" + art + ".json").toPath(), json);
			if (!overlay) ImageIO.write(frame(still), "png", new File(DIR + art + ".png"));
			long t0 = System.nanoTime();
			for (int i = 0; i < 40; i++) frame(i * 0.05);
			System.out.printf(Locale.ROOT, "%s: %d layers, %d KB, %.2f ms a frame here%n", art, layers.size(), bytes / 1024, (System.nanoTime() - t0) / 40e6);
			if (sheetDir != null) {
				double[] times = {still, still + 0.25, still + 1, still + 2.5, still + 6, still + 13};
				BufferedImage sheet = new BufferedImage((W * 2 + 6) * times.length, H * 2, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = sheet.createGraphics();
				for (int i = 0; i < times.length; i++) g.drawImage(frame(times[i]), i * (W * 2 + 6), 0, W * 2, H * 2, null);
				g.dispose();
				new File(sheetDir).mkdirs();
				ImageIO.write(sheet, "png", new File(sheetDir, art + ".png"));
			}
		}

		static String n(double v) {
			String s = String.format(Locale.ROOT, "%.4f", v);
			return s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
		}
	}

	// ---------------------------------------------------------------- painting helpers

	static BufferedImage img(int w, int h) {
		return new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
	}

	static BufferedImage img() {
		return img(W, H);
	}

	static BufferedImage argb(BufferedImage src) {
		BufferedImage out = img(src.getWidth(), src.getHeight());
		Graphics2D g = out.createGraphics();
		g.drawImage(src, 0, 0, null);
		g.dispose();
		return out;
	}

	static Graphics2D g2(BufferedImage img) {
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		return g;
	}

	/** Paints an opaque picture the way CapeScenes does (its helpers need the Graphics2D and the image). */
	static BufferedImage paint(java.util.function.BiConsumer<Graphics2D, BufferedImage> painter) {
		BufferedImage img = img();
		Graphics2D g = g2(img);
		g.setColor(Color.BLACK);
		g.fillRect(0, 0, W, H);
		painter.accept(g, img);
		g.dispose();
		return img;
	}

	/** A see-through layer drawn with Graphics2D. */
	static BufferedImage draw(int w, int h, Consumer<Graphics2D> painter) {
		BufferedImage img = img(w, h);
		Graphics2D g = g2(img);
		painter.accept(g);
		g.dispose();
		return img;
	}

	interface Px {
		/** ARGB for this pixel. */
		int at(int x, int y);
	}

	static BufferedImage each(int w, int h, Px f) {
		BufferedImage img = img(w, h);
		for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) img.setRGB(x, y, f.at(x, y));
		return img;
	}

	static int rgb(int rgb, double alpha) {
		return (int) Math.round(Math.max(0, Math.min(1, alpha)) * 255) << 24 | (rgb & 0xFFFFFF);
	}

	static int mix(int a, int b, double t) {
		return CapeScenes.mix(a, b, t);
	}

	/** A colour along a ramp of evenly spaced stops, t in 0..1. */
	static int ramp(double t, int... stops) {
		t = Math.max(0, Math.min(1, t)) * (stops.length - 1);
		int i = Math.min(stops.length - 2, (int) t);
		return mix(stops[i], stops[i + 1], t - i);
	}

	static double clamp(double v) {
		return Math.max(0, Math.min(1, v));
	}

	static double smoothstep(double a, double b, double v) {
		double t = clamp((v - a) / (b - a));
		return t * t * (3 - 2 * t);
	}

	/** Value noise that repeats every px by py cells. */
	static double tnoise(double x, double y, int px, int py, int seed) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		double fx = CapeScenes.smooth(x - xi), fy = CapeScenes.smooth(y - yi);
		int x0 = Math.floorMod(xi, px), x1 = Math.floorMod(xi + 1, px), y0 = Math.floorMod(yi, py), y1 = Math.floorMod(yi + 1, py);
		double a = CapeScenes.hash(x0, y0, seed), b = CapeScenes.hash(x1, y0, seed), c = CapeScenes.hash(x0, y1, seed), d = CapeScenes.hash(x1, y1, seed);
		return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
	}

	/** Cloudy noise over a picture of w by h that tiles: cells across at the coarsest level. */
	static double tfbm(double x, double y, int w, int h, int cellsX, int cellsY, int seed, int oct) {
		double v = 0, amp = 0.5, norm = 0;
		int cx = cellsX, cy = cellsY;
		for (int i = 0; i < oct; i++) {
			v += tnoise(x * cx / w, y * cy / h, cx, cy, seed + i * 17) * amp;
			norm += amp;
			amp *= 0.5;
			cx *= 2;
			cy *= 2;
		}
		return v / norm;
	}

	/** A soft round light added to a see-through layer, wrapping round its edges so the layer tiles. */
	static void dot(BufferedImage img, double cx, double cy, double r, int rgb, double strength) {
		int w = img.getWidth(), h = img.getHeight();
		int R = (int) Math.ceil(r);
		for (int y = (int) cy - R; y <= cy + R; y++)
			for (int x = (int) cx - R; x <= cx + R; x++) {
				double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy) / r;
				if (d >= 1) continue;
				double a = Math.pow(1 - d, 2) * strength;
				over(img, Math.floorMod(x, w), Math.floorMod(y, h), rgb, a);
			}
	}

	/** Lays colour over a see-through pixel (source-over on straight alpha). */
	static void over(BufferedImage img, int x, int y, int rgb, double a) {
		if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight() || a <= 0) return;
		a = Math.min(1, a);
		int p = img.getRGB(x, y);
		double pa = (p >>> 24) / 255.0, oa = a + pa * (1 - a);
		int c = oa <= 0 ? 0 : mix(p & 0xFFFFFF, rgb, a / oa);
		img.setRGB(x, y, rgb(c, oa));
	}

	/** Turns a picture of light on black into a see-through layer for "add": alpha is the brightness. */
	static BufferedImage light(BufferedImage src) {
		BufferedImage out = img(src.getWidth(), src.getHeight());
		for (int y = 0; y < src.getHeight(); y++)
			for (int x = 0; x < src.getWidth(); x++) {
				int p = src.getRGB(x, y);
				int r = p >> 16 & 255, g = p >> 8 & 255, b = p & 255, m = Math.max(r, Math.max(g, b));
				m = m * (p >>> 24) / 255;
				if (m < 3) continue;
				int k = Math.max(r, Math.max(g, b));
				out.setRGB(x, y, m << 24 | r * 255 / k << 16 | g * 255 / k << 8 | b * 255 / k);
			}
		return out;
	}

	/** A blur (three box passes); wrap keeps a tiling layer tiling. */
	static BufferedImage blur(BufferedImage src, int radius, boolean wrap) {
		int w = src.getWidth(), h = src.getHeight();
		float[][] ch = new float[4][w * h];
		for (int y = 0; y < h; y++)
			for (int x = 0; x < w; x++) {
				int p = src.getRGB(x, y);
				float a = (p >>> 24) / 255f;
				ch[0][y * w + x] = a;
				ch[1][y * w + x] = (p >> 16 & 255) * a;
				ch[2][y * w + x] = (p >> 8 & 255) * a;
				ch[3][y * w + x] = (p & 255) * a;
			}
		float[] tmp = new float[w * h];
		for (float[] c : ch)
			for (int pass = 0; pass < 3; pass++) {
				for (int y = 0; y < h; y++)
					for (int x = 0; x < w; x++) {
						float s = 0;
						for (int k = -radius; k <= radius; k++) {
							int xx = wrap ? Math.floorMod(x + k, w) : Math.max(0, Math.min(w - 1, x + k));
							s += c[y * w + xx];
						}
						tmp[y * w + x] = s / (radius * 2 + 1);
					}
				for (int y = 0; y < h; y++)
					for (int x = 0; x < w; x++) {
						float s = 0;
						for (int k = -radius; k <= radius; k++) {
							int yy = wrap ? Math.floorMod(y + k, h) : Math.max(0, Math.min(h - 1, y + k));
							s += tmp[yy * w + x];
						}
						c[y * w + x] = s / (radius * 2 + 1);
					}
			}
		BufferedImage out = img(w, h);
		for (int i = 0; i < w * h; i++) {
			float a = ch[0][i];
			if (a < 0.004f) continue;
			out.setRGB(i % w, i / w, Math.round(a * 255) << 24 | Math.min(255, Math.round(ch[1][i] / a)) << 16 | Math.min(255, Math.round(ch[2][i] / a)) << 8
				| Math.min(255, Math.round(ch[3][i] / a)));
		}
		return out;
	}

	/** One picture drawn over another. */
	static BufferedImage stack(BufferedImage... imgs) {
		BufferedImage out = img(imgs[0].getWidth(), imgs[0].getHeight());
		Graphics2D g = out.createGraphics();
		for (BufferedImage i : imgs) g.drawImage(i, 0, 0, null);
		g.dispose();
		return out;
	}

	/**
	 * Twinkling points as stacked frames: each point fades in and out on its own beat (a whole number of
	 * beats per loop, so the loop has no seam). points: {x, y, size, rgb}.
	 */
	static BufferedImage twinkle(List<double[]> points, int frames, long seed) {
		BufferedImage out = img(W, H * frames);
		Random rnd = new Random(seed);
		for (double[] p : points) {
			double phase = rnd.nextDouble();
			int beats = 1 + rnd.nextInt(2);
			for (int f = 0; f < frames; f++) {
				double b = Math.pow(0.5 + 0.5 * Math.sin((f / (double) frames * beats + phase) * Math.PI * 2), 3);
				if (b < 0.03) continue;
				int cx = (int) p[0], cy = (int) p[1] + f * H, len = (int) Math.round(p[2] * (0.5 + 0.5 * b));
				for (int d = -len; d <= len; d++) {
					double a = Math.pow(1 - Math.abs(d) / (double) (len + 1), 2) * b;
					if (cx + d >= 0 && cx + d < W) over(out, cx + d, cy, (int) p[3], a);
					if (cy + d >= f * H && cy + d < (f + 1) * H) over(out, cx, cy + d, (int) p[3], a);
				}
			}
		}
		return out;
	}

	/** Falling specks (snow, dust) on a layer that tiles. */
	static BufferedImage specks(int w, int h, long seed, int count, double rMin, double rMax, int rgb, double strength) {
		BufferedImage out = img(w, h);
		Random rnd = new Random(seed);
		for (int i = 0; i < count; i++) {
			double r = rMin + rnd.nextDouble() * (rMax - rMin);
			dot(out, rnd.nextDouble() * w, rnd.nextDouble() * h, r, rgb, strength * (0.55 + 0.45 * rnd.nextDouble()));
		}
		return out;
	}

	// ---------------------------------------------------------------- the capes

	interface Maker {
		A make() throws Exception;
	}

	public static void main(String[] args) throws Exception {
		java.util.LinkedHashMap<String, Maker> capes = new java.util.LinkedHashMap<>();
		capes.put("galaxy_drift", CapeAnimated::galaxyDrift);
		capes.put("aurora_veil", CapeAnimated::auroraVeil);
		capes.put("molten", CapeAnimated::molten);
		capes.put("first_snow", CapeAnimated::firstSnow);
		capes.put("thunderhead", CapeAnimated::thunderhead);
		capes.put("rainy_window", CapeAnimated::rainyWindow);
		capes.put("neon_nights", CapeAnimated::neonNights);
		capes.put("fireflies", CapeAnimated::fireflies);
		capes.put("first_100", CapeAnimated::first100);
		capes.put("stellar_tester", CapeAnimated::stellarTester);
		capes.put("silent_night", CapeAnimated::silentNight);
		capes.put("sakura", CapeAnimated::sakura);
		capes.put("lantern_lane", CapeAnimated::lanternLane);
		capes.put("abyss", CapeAnimated::abyss);
		capes.put("golden_hour", CapeAnimated::goldenHour);
		String sheet = null;
		List<String> only = new ArrayList<>();
		for (int i = 0; i < args.length; i++) {
			if (args[i].equals("--sheet")) sheet = args[++i];
			else only.add(args[i]);
		}
		for (var e : capes.entrySet()) {
			if (!only.isEmpty() && !only.contains(e.getKey())) continue;
			e.getValue().make().write(sheet);
		}
	}

	static A galaxyDrift() {
		A a = new A("galaxy_drift");
		Random rnd = new Random(77);
		// Deep space: faint clouds and far stars.
		BufferedImage base = paint((g, img) -> {
			for (int y = 0; y < H; y++)
				for (int x = 0; x < W; x++) {
					double n = CapeScenes.fbm(x * 0.012, y * 0.012, 5, 5), m = CapeScenes.fbm(x * 0.02 + 40, y * 0.02, 9, 4);
					int c = mix(0x04040E, 0x0C0A26, y / (double) H);
					c = mix(c, 0x3A1C6E, smoothstep(0.48, 0.8, n) * 0.55);
					c = mix(c, 0x0E4A66, smoothstep(0.55, 0.85, m) * 0.35);
					img.setRGB(x, y, 0xFF000000 | c);
				}
			CapeScenes.stars(img, new Random(5), 260, H, 0.5f);
		});
		a.add("base", base);
		// Slow far stars drifting one way, nearer ones the other: the sky has depth.
		BufferedImage far = img(), near = img();
		for (int i = 0; i < 70; i++) dot(far, rnd.nextInt(W), rnd.nextInt(H), 1.1, rnd.nextInt(3) == 0 ? 0xBFD4FF : 0xFFFFFF, 0.9);
		for (int i = 0; i < 26; i++) dot(near, rnd.nextInt(W), rnd.nextInt(H), 1.4 + rnd.nextDouble(), rnd.nextInt(3) == 0 ? 0xFFE2B8 : 0xDDE8FF, 1);
		a.add("far", far).blend("add").scroll(1.5, 0.7).opacity(0.8);
		// The disc: two spiral arms wound round the core, turning once every 80 seconds.
		int dw = 640, dh = 96;
		BufferedImage disc = each(dw, dh, (u, v) -> {
			double th = u / (double) dw * Math.PI * 2, r = (v + 0.5) / dh;
			double arm = Math.pow(0.5 + 0.5 * Math.cos(2 * th - 9.5 * Math.log(r + 0.06)), 2.2);
			double lumpy = tfbm(u, v, dw, dh, 20, 3, 3, 4), fine = tfbm(u, v, dw, dh, 80, 12, 8, 2);
			double fall = Math.exp(-r * 2.6) * smoothstep(1, 0.72, r);
			double i = fall * (0.18 + arm * (0.55 + 0.9 * lumpy)) * (0.75 + 0.5 * fine);
			double dust = smoothstep(0.55, 0.75, tfbm(u + 31, v, dw, dh, 40, 6, 21, 3)) * arm;
			i *= 1 - 0.55 * dust;
			int c = ramp(r, 0xFFF0C8, 0xFFD9A8, 0xA9C4FF, 0x7F9BFF, 0x8E6BFF);
			double pink = smoothstep(0.66, 0.8, tfbm(u, v, dw, dh, 64, 8, 44, 2)) * arm * smoothstep(0.2, 0.4, r);
			c = mix(c, 0xFF7FB5, pink * 0.8);
			return rgb(c, clamp(i * 1.9 + pink * fall * 0.6));
		});
		a.add("disc", disc).blend("screen").scroll(8, 0).polar(80, 122, 86, 0.5, -24);
		// The bright core and its halo, breathing slowly.
		BufferedImage core = img();
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double dx = x - 80, dy = y - 122, c = Math.cos(Math.toRadians(24)), s = Math.sin(Math.toRadians(24));
				double rx = dx * c - dy * s, ry = (dx * s + dy * c) / 0.62;
				double d = Math.hypot(rx, ry);
				double i = Math.exp(-d / 7.5) * 1.25 + Math.exp(-d / 26) * 0.28;
				if (i > 0.01) core.setRGB(x, y, rgb(mix(0xFFC98A, 0xFFF6E0, clamp(i)), clamp(i)));
			}
		a.add("core", core).blend("add").keys(9, 0, 0.82, 0.5, 1);
		a.add("near", near).blend("add").scroll(-3.2, -1.4);
		List<double[]> pts = new ArrayList<>();
		for (int i = 0; i < 26; i++) pts.add(new double[] {rnd.nextInt(W), rnd.nextInt(H), 3 + rnd.nextInt(5), rnd.nextInt(3) == 0 ? 0xBFD8FF : 0xFFFFFF});
		a.add("twinkle", twinkle(pts, 10, 3)).blend("add").frames(10, 0.45, true);
		a.still = 4;
		return a;
	}

	static A auroraVeil() {
		A a = new A("aurora_veil");
		a.add("sky", paint((g, img) -> {
			CapeScenes.vgrad(g, 0, H, new float[] {0f, 0.5f, 0.78f, 1f}, new Color[] {new Color(0x03051A), new Color(0x071436), new Color(0x0C2A4A), new Color(0x123A52)});
			CapeScenes.stars(img, new Random(12), 240, 190, 0.8f);
		}));
		// Three curtains: bright along a wavy lower edge, streaked upward into violet, each sliding and swaying
		// at its own pace.
		int[][] cols = {{0x3DFFA2, 0x23D9C0, 0x8A5CFF}, {0x7CFF6B, 0x2FE0A0, 0xC062E0}, {0x34F0D0, 0x3D9BFF, 0x9A5CF0}};
		double[][] set = {{72, 26, 90, 7, 0}, {104, 20, 70, -5, 60}, {50, 16, 60, 11, 130}};
		for (int k = 0; k < 3; k++) {
			int tw = 320, seed = 40 + k * 9;
			int[] col = cols[k];
			double baseY = set[k][0], sway = set[k][1], tall = set[k][2];
			BufferedImage curtain = each(tw, H, (x, y) -> {
				double edge = baseY + sway * Math.sin(x / (double) tw * Math.PI * 2 * 2 + seed) + sway * 0.5 * Math.sin(x / (double) tw * Math.PI * 2 * 5 + seed * 2);
				double up = (edge - y) / tall; // 0 at the lower edge, 1 at the top of the rays
				if (up < -0.14 || up > 1) return 0;
				double rays = 0.12 + 0.9 * Math.pow(tnoise(x * 80.0 / tw, 0.5, 80, 1, seed), 1.8) + 0.45 * Math.pow(tnoise(x * 24.0 / tw, 0.5, 24, 1, seed + 1), 1.5);
				double body = up < 0 ? Math.pow(smoothstep(-0.14, 0, up), 2) : Math.pow(1 - up, 2.3);
				double i = body * rays * (0.55 + 0.45 * tnoise(x * 6.0 / tw, 0.5, 6, 1, seed + 2));
				return rgb(ramp(clamp(up * 1.25), col[0], col[1], col[2]), clamp(i * 0.95));
			});
			a.add("curtain" + k, curtain).blend("screen").scroll(set[k][3], 0).wave(5 + k * 2, 110 + k * 30, 0.07 + k * 0.03)
				.keys(11 + k * 4.3, 0, 0.6, 0.35, 1, 0.7, 0.75).opacity(k == 0 ? 1 : 0.85);
		}
		// The fjord: snowy mountains, and still water that carries the lights.
		BufferedImage land = draw(W, H, g -> {
			peaks(g, 200, new double[][] {{-6, 52, 1.1}, {34, 84, 1.25}, {70, 46, 1.0}, {112, 96, 1.3}, {150, 60, 1.1}, {172, 40, 1}}, 3, new Color(0x263C68), new Color(0x0C1832));
			peaks(g, 202, new double[][] {{12, 30, 0.8}, {58, 22, 0.7}, {90, 34, 0.9}, {136, 26, 0.8}, {164, 36, 0.9}}, 8, new Color(0x0E1A36), new Color(0x050A18));
			g.setPaint(new GradientPaint(0, 198, new Color(0x0A1C34), 0, H, new Color(0x030812)));
			g.fill(new Rectangle2D.Float(0, 198, W, H - 198));
		});
		// snow on the ridges' upper slopes
		for (int x = 0; x < W; x++) {
			int top = -1;
			for (int y = 100; y < 198; y++) if ((land.getRGB(x, y) >>> 24) > 200) {
				top = y;
				break;
			}
			if (top < 0) continue;
			int depth = top > 150 ? 0 : 1 + (int) (CapeScenes.fbm(x * 0.15, 2, 6, 3) * (152 - top) * 0.55);
			for (int y = top; y < Math.min(198, top + depth); y++) over(land, x, y, 0xB4C8EA, 0.75 * (1 - (y - top) / (double) depth));
		}
		a.add("land", land);
		// Reflection: green light lying on the water in broken streaks that shimmer.
		BufferedImage water = each(W, H, (x, y) -> y < 200 ? 0 : 0xFF000000);
		BufferedImage glints = each(320, 64, (x, y) -> {
			double n = tnoise(x * 64.0 / 320, y * 32.0 / 64, 64, 32, 5) * (0.4 + 0.6 * tnoise(x * 10.0 / 320, y * 4.0 / 64, 10, 4, 6));
			return rgb(mix(0x39F0A8, 0x7FD8E8, tnoise(x * 5.0 / 320, 0.5, 5, 1, 9)), smoothstep(0.38, 0.6, n) * 0.55);
		});
		a.add("glints", glints).blend("add").scroll(9, 0).wave(2, 9, 0.3).mask("aurora_veil_water", fadeMask(water, 200, 256, 1, 0.2));
		a.still = 5;
		return a;
	}

	/** A mountain range: pointed peaks {x, height, steepness} above baseY, with rough flanks. */
	static void peaks(Graphics2D g, double baseY, double[][] peaks, int seed, Color top, Color bottom) {
		Path2D p = new Path2D.Double();
		p.moveTo(0, H);
		double min = H;
		for (int x = 0; x <= W; x++) {
			double h = 0;
			for (double[] k : peaks) h = Math.max(h, k[1] - Math.abs(x - k[0]) * k[2]);
			h += (CapeScenes.fbm(x * 0.12, 1, seed, 3) - 0.5) * 9;
			min = Math.min(min, baseY - h);
			p.lineTo(x, baseY - Math.max(0, h));
		}
		p.lineTo(W, H);
		p.closePath();
		g.setPaint(new GradientPaint(0, (float) min, top, 0, (float) baseY, bottom));
		g.fill(p);
	}

	/** A mask that is shape's alpha, fading from a0 at y0 to a1 at y1. */
	static BufferedImage fadeMask(BufferedImage shape, int y0, int y1, double a0, double a1) {
		return each(W, H, (x, y) -> rgb(0xFFFFFF, (shape.getRGB(x, y) >>> 24) / 255.0 * (a0 + (a1 - a0) * clamp((y - y0) / (double) (y1 - y0)))));
	}

	static A molten() {
		A a = new A("molten");
		// Lava: bright veins through deep red, on a tile that flows downhill.
		BufferedImage lava = each(W, H, (x, y) -> {
			double n = tfbm(x, y, W, H, 4, 6, 3, 5), m = tfbm(x + 50, y + 20, W, H, 6, 8, 19, 4);
			double v = 1 - Math.abs(n * 2 - 1) * 1.5;
			v = clamp(v * 0.7 + m * 0.4 - 0.16);
			return 0xFF000000 | ramp(v, 0x2A0300, 0x6E0C00, 0xB82400, 0xEE5A00, 0xFFA21E, 0xFFE28A);
		});
		a.add("lava", lava).scroll(2, 9).wave(4, 80, 0.11);
		// A second, faster skin of heat sliding over it: where the two line up the lava flares.
		BufferedImage heat = each(W, H, (x, y) -> {
			double n = tfbm(x, y, W, H, 5, 5, 71, 4);
			return rgb(mix(0xFF6A00, 0xFFE08A, n), smoothstep(0.55, 0.8, n) * 0.5);
		});
		a.add("heat", heat).blend("add").scroll(-3, 17).wave(3, 60, -0.16);
		// The crust: plates of black rock with the lava showing in the cracks between them.
		Random rnd = new Random(8);
		int n = 64;
		double[][] sites = new double[n][2];
		for (int i = 0; i < n; i++) sites[i] = new double[] {rnd.nextDouble() * W, rnd.nextDouble() * H};
		BufferedImage crust = each(W, H, (x, y) -> {
			double wx = x + (CapeScenes.fbm(x * 0.05, y * 0.05, 2, 3) - 0.5) * 16, wy = y + (CapeScenes.fbm(x * 0.05 + 9, y * 0.05, 4, 3) - 0.5) * 16;
			double d1 = 1e9, d2 = 1e9;
			int who = 0;
			for (int i = 0; i < n; i++) {
				double d = Math.hypot(wx - sites[i][0], wy - sites[i][1]);
				if (d < d1) {
					d2 = d1;
					d1 = d;
					who = i;
				} else if (d < d2) d2 = d;
			}
			// cracks widen along a river that winds down the cape
			double river = Math.abs(x - (80 + 34 * Math.sin(y * 0.026 + 0.6) + 12 * Math.sin(y * 0.07)));
			double gap = 1.3 + 5.5 * Math.exp(-river * river / 240.0) + 1.6 * CapeScenes.fbm(x * 0.03, y * 0.03, 31, 2);
			double edge = d2 - d1;
			if (edge < gap) return 0;
			double rim = Math.exp(-(edge - gap) / 3.2);
			double grain = CapeScenes.fbm(x * 0.16, y * 0.16, who, 4), tone = CapeScenes.hash(who, 3, 1);
			int rock = mix(0x0E0B0C, 0x2A2526, grain * 0.8 + tone * 0.25);
			rock = mix(rock, 0x05040A, smoothstep(0.55, 0.75, CapeScenes.fbm(x * 0.4, y * 0.4, 12, 2)) * 0.5);
			rock = mix(rock, 0xE84A08, rim * 0.7); // the plate's edge glows from the heat beside it
			return rgb(rock, smoothstep(gap, gap + 1.4, edge));
		});
		a.add("crust", crust);
		// Sparks drifting up.
		a.add("sparks", specks(W, H, 4, 34, 0.9, 1.9, 0xFFC860, 1)).blend("add").scroll(3, -26).wave(5, 70, 0.3).opacity(0.9);
		a.add("sparks2", specks(W, 192, 9, 16, 1.2, 2.4, 0xFF8A30, 1)).blend("add").scroll(-2, -15).wave(7, 90, 0.2).keys(5.3, 0, 0.5, 0.5, 1);
		a.still = 2;
		return a;
	}

	static A firstSnow() {
		A a = new A("first_snow");
		Random rnd = new Random(21);
		a.add("scene", paint((g, img) -> {
			CapeScenes.vgrad(g, 0, H, new float[] {0f, 0.5f, 0.8f, 1f}, new Color[] {new Color(0x0A1030), new Color(0x1A2A5E), new Color(0x3A4F8C), new Color(0x4C63A0)});
			CapeScenes.stars(img, rnd, 120, 120, 0.6f);
			CapeScenes.glow(g, 40, 44, 60, new Color(0xDD, 0xE8, 0xFF, 50));
			java.awt.geom.Area moon = new java.awt.geom.Area(new Ellipse2D.Float(29, 33, 22, 22));
			moon.subtract(new java.awt.geom.Area(new Ellipse2D.Float(35, 29, 22, 22))); // a crescent
			g.setPaint(new Color(0xF2F5FF));
			g.fill(moon);
			CapeScenes.ridge(g, 168, 74, 0.035, 6, new Color(0x8298CC), new Color(0x4A62A0), 1);
			CapeScenes.ridge(g, 178, 30, 0.04, 2, new Color(0xA9BCE4), new Color(0x7890C6), 0.3);
			for (int i = 0; i < 14; i++) CapeScenes.pine(g, rnd.nextInt(W), 176 + rnd.nextInt(8), 18 + rnd.nextInt(10), new Color(0x1A2F55), new Color(0xC9D8F4));
			// the snowy slope the cabin sits on
			Path2D hill = new Path2D.Float();
			hill.moveTo(0, H);
			hill.lineTo(0, 196);
			hill.curveTo(40, 184, 90, 204, 160, 190);
			hill.lineTo(160, H);
			hill.closePath();
			g.setPaint(new GradientPaint(0, 186, new Color(0xEEF3FF), 0, H, new Color(0x9FB4E2)));
			g.fill(hill);
			// the cabin
			int cx = 62, cy = 176;
			g.setPaint(new Color(0x3A2618));
			g.fill(new Rectangle2D.Float(cx, cy, 44, 24));
			g.setPaint(new Color(0x2A1A10));
			for (int i = 1; i < 6; i++) g.fill(new Rectangle2D.Float(cx, cy + i * 4 - 0.5f, 44, 1));
			g.setPaint(new Color(0x4A2C1A));
			g.fill(new Rectangle2D.Float(cx + 32, cy - 20, 6, 14)); // chimney
			Path2D roof = new Path2D.Float();
			roof.moveTo(cx - 5, cy + 1);
			roof.lineTo(cx + 22, cy - 18);
			roof.lineTo(cx + 49, cy + 1);
			roof.closePath();
			g.setPaint(new GradientPaint(0, cy - 18, new Color(0xFFFFFF), 0, cy, new Color(0xC4D4F2)));
			g.fill(roof);
			g.setPaint(new Color(0xF4F7FF));
			g.fill(new RoundRectangle2D.Float(cx + 31, cy - 22, 8, 3, 2, 2));
			g.setPaint(new Color(0x24160D));
			g.fill(new Rectangle2D.Float(cx + 28, cy + 9, 9, 15)); // door
			g.setPaint(new Color(0xFFC25A));
			g.fill(new Rectangle2D.Float(cx + 7, cy + 7, 12, 10)); // window
			g.setPaint(new Color(0x3A2618));
			g.fill(new Rectangle2D.Float(cx + 12.5f, cy + 7, 1, 10));
			g.fill(new Rectangle2D.Float(cx + 7, cy + 11.5f, 12, 1));
			for (int i = 0; i < 5; i++) CapeScenes.pine(g, new int[] {14, 36, 122, 144, 132}[i], new int[] {214, 206, 208, 220, 236}[i], new int[] {44, 30, 38, 52, 30}[i], new Color(0x10223F), new Color(0xE6EEFF));
		}));
		// The window's light on the snow, flickering like a fire inside.
		BufferedImage warm = img();
		dot(warm, 75, 190, 26, 0xFF9030, 0.4);
		dot(warm, 75, 206, 18, 0xFFA040, 0.3);
		a.add("firelight", warm).blend("add").keys(3.7, 0, 0.7, 0.13, 1, 0.31, 0.78, 0.5, 0.95, 0.62, 0.66, 0.8, 0.92);
		// Chimney smoke rising and thinning.
		BufferedImage smoke = img(W, 128);
		Random sr = new Random(3);
		for (int i = 0; i < 9; i++) dot(smoke, 97 + sr.nextGaussian() * 3, sr.nextInt(128), 5 + sr.nextDouble() * 4, 0xDDE4F6, 0.6);
		BufferedImage smokeMask = each(W, H, (x, y) -> rgb(0xFFFFFF, smoothstep(96, 150, y) * smoothstep(158, 150, y) * smoothstep(22, 8, Math.abs(x - 97 - (154 - y) * 0.12))));
		a.add("smoke", smoke).scroll(0, -9).wave(3, 50, 0.1).mask("first_snow_smoke", smokeMask).opacity(0.8);
		// Snow: far and fine, then nearer and bigger, each drifting on its own.
		a.add("snow_far", specks(W, H, 1, 150, 0.7, 1.1, 0xFFFFFF, 0.8)).scroll(-2, 16).wave(2, 130, 0.08).opacity(0.75);
		a.add("snow_mid", specks(W, H, 2, 80, 1.1, 1.7, 0xFFFFFF, 1)).scroll(-5, 27).wave(4, 100, 0.12);
		a.add("snow_near", specks(W, H, 3, 26, 1.8, 3, 0xFFFFFF, 0.95)).scroll(-9, 44).wave(7, 140, 0.15);
		a.still = 1;
		return a;
	}

	/** Slanted streaks (rain) on a layer that tiles. */
	static BufferedImage streaks(int w, int h, long seed, int count, double dx, double len, int rgb, double alpha) {
		Random rnd = new Random(seed);
		return draw(w, h, g -> {
			for (int i = 0; i < count; i++) {
				double x = rnd.nextDouble() * w, y = rnd.nextDouble() * h, l = len * (0.6 + 0.8 * rnd.nextDouble());
				g.setStroke(new BasicStroke(0.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.setPaint(new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) (255 * alpha * (0.5 + 0.5 * rnd.nextDouble()))));
				for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 1; oy++) g.draw(new Line2D.Double(x + ox * w, y + oy * h, x + ox * w + dx * l / len, y + oy * h + l));
			}
		});
	}

	static Color col(int rgb, double a) {
		return new Color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, (int) Math.round(clamp(a) * 255));
	}

	static A thunderhead() {
		A a = new A("thunderhead");
		a.add("sky", paint((g, img) -> {
			for (int y = 0; y < H; y++)
				for (int x = 0; x < W; x++) {
					int c = ramp(y / (double) H, 0x070A14, 0x121A2E, 0x26324C, 0x4A5068, 0x2A2C3A);
					double d = CapeScenes.fbm(x * 0.012, y * 0.016, 3, 6) * 0.7 + (1 - y / 172.0) * 0.75 - 0.5;
					double puff = CapeScenes.fbm(x * 0.05, y * 0.06 + 3, 11, 4);
					double big = CapeScenes.fbm(x * 0.022, y * 0.03, 3, 5);
					double lit = CapeScenes.fbm(x * 0.022 + 0.2, y * 0.03 + 0.35, 3, 5) - big; // lit from below by the last light
					int cloud = mix(0x0A0D18, 0x55607E, clamp(0.3 + lit * 4.5 + (puff - 0.5) * 0.35 + (big - 0.5) * 0.5 + Math.pow(y / 172.0, 2) * 0.3));
					c = mix(c, cloud, smoothstep(0, 0.1, d));
					img.setRGB(x, y, 0xFF000000 | c);
				}
			CapeScenes.ridge(g, 236, 26, 0.03, 5, new Color(0x0C101A), new Color(0x05070C), 0.7);
			Random r = new Random(4);
			for (int i = 0; i < 9; i++) CapeScenes.add(img, 20 + r.nextInt(120), 238 + r.nextInt(8), 0xFFC878, 0.7);
		}));
		// Dark scud sliding across under the cloud.
		BufferedImage scud = each(320, H, (x, y) -> rgb(0x0A0D18, smoothstep(0.5, 0.72, tfbm(x, y, 320, H, 5, 5, 23, 5)) * 0.6 * smoothstep(200, 150, y)));
		a.add("scud", scud).scroll(5, 0);
		// Two places the lightning lives, each on its own beat: the cloud glows from inside, then the bolt.
		double[][] spots = {{52, 92, 7.3}, {114, 70, 11.9}};
		for (int k = 0; k < 2; k++) {
			double sx = spots[k][0], sy = spots[k][1];
			int kk = k;
			BufferedImage glow = each(W, H, (x, y) -> {
				double d = Math.hypot(x - sx, (y - sy) * 0.9) / 62;
				double n = CapeScenes.fbm(x * 0.04, y * 0.045, 50 + kk, 4);
				return rgb(mix(0x8A7CFF, 0xE8ECFF, clamp(1.2 - d * 1.6)), clamp(Math.pow(Math.max(0, 1 - d), 1.6) * (0.5 + n) * 1.2) * smoothstep(205, 170, y));
			});
			Random r = new Random(30 + k);
			BufferedImage bolt = draw(W, H, g -> {
				Path2D p = new Path2D.Double();
				double x = sx, y = sy + 18;
				p.moveTo(x, y);
				List<double[]> forks = new ArrayList<>();
				while (y < 232) {
					x += r.nextGaussian() * 5 + (80 - sx) * 0.03;
					y += 5 + r.nextDouble() * 8;
					p.lineTo(x, y);
					if (r.nextInt(4) == 0) forks.add(new double[] {x, y, r.nextBoolean() ? 1 : -1});
				}
				for (double[] f : forks) {
					double fx = f[0], fy = f[1];
					p.moveTo(fx, fy);
					for (int i = 0; i < 3 + r.nextInt(3); i++) {
						fx += f[2] * (3 + r.nextDouble() * 6);
						fy += 4 + r.nextDouble() * 7;
						p.lineTo(fx, fy);
					}
				}
				g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.setPaint(col(0x7F8CFF, 0.25));
				g.draw(p);
				g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.setPaint(col(0xB8C4FF, 0.7));
				g.draw(p);
				g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.setPaint(Color.WHITE);
				g.draw(p);
			});
			double p = spots[k][2], s = k == 0 ? 0.38 : 0.61;
			a.add("glow" + k, glow).blend("add").keys(p, 0, 0, s, 0, s + 0.006, 1, s + 0.03, 0.25, s + 0.04, 0.95, s + 0.07, 0.2, s + 0.076, 0.7, s + 0.13, 0);
			a.add("bolt" + k, bolt).blend("add").keys(p, 0, 0, s + 0.002, 0, s + 0.006, 1, s + 0.022, 0, s + 0.036, 0, s + 0.04, 1, s + 0.058, 0);
		}
		a.add("rain", streaks(W, 160, 1, 70, -3, 13, 0xB8C6E6, 0.3)).scroll(-48, 236);
		a.add("rain2", streaks(W, 192, 2, 90, -2, 8, 0x9FB0D6, 0.22)).scroll(-30, 168);
		a.still = 7.3 * 0.42;
		return a;
	}

	/** A drop of water on glass: dark at the top, bright at the bottom (it turns the view upside down), a glint. */
	static void drop(BufferedImage img, double cx, double cy, double r, boolean wrapY) {
		int h = img.getHeight();
		for (int y = (int) (cy - r - 1); y <= cy + r + 1; y++)
			for (int x = (int) (cx - r - 1); x <= cx + r + 1; x++) {
				double dx = (x + 0.5 - cx) / r, dy = (y + 0.5 - cy) / (r * 1.15), d = Math.hypot(dx, dy);
				if (d >= 1) continue;
				int c = mix(0x060A12, 0xD6E8FF, smoothstep(-0.5, 0.95, dy));
				over(img, x, wrapY ? Math.floorMod(y, h) : y, c, 0.55 * smoothstep(1, 0.75, d) + 0.1);
			}
		if (r > 1.4) over(img, (int) (cx - r * 0.35), wrapY ? Math.floorMod((int) (cy - r * 0.45), h) : (int) (cy - r * 0.45), 0xFFFFFF, 0.8);
	}

	static A rainyWindow() {
		A a = new A("rainy_window");
		Random rnd = new Random(14);
		int[] lights = {0xFFB347, 0xFF6A3D, 0xFFD98A, 0x4FD1C5, 0xE0465A, 0xFFF4E0, 0x6FA8FF, 0xFF9A3D};
		BufferedImage city = paint((g, img) -> {
			CapeScenes.vgrad(g, 0, H, new float[] {0f, 0.45f, 1f}, new Color[] {new Color(0x070D1A), new Color(0x12243A), new Color(0x090E1A)});
			for (int i = 0; i < 80; i++) {
				double x = rnd.nextDouble() * W, y = 40 + Math.pow(rnd.nextDouble(), 0.7) * 200, r = 4 + rnd.nextDouble() * 10;
				int c = lights[rnd.nextInt(lights.length)];
				double al = 0.12 + rnd.nextDouble() * 0.3;
				g.setPaint(col(c, al));
				g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
				g.setStroke(new BasicStroke(0.8f));
				g.setPaint(col(c, al * 0.7));
				g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
			}
		});
		a.add("city", blur(city, 1, false));
		// Traffic: lights sliding along the street below, out of focus.
		for (int k = 0; k < 2; k++) {
			int kk = k;
			BufferedImage cars = draw(320, H, g -> {
				for (int i = 0; i < 7; i++) {
					double x = rnd.nextDouble() * 320, y = 176 + rnd.nextDouble() * 44, r = 6 + rnd.nextDouble() * 5;
					int c = kk == 0 ? 0xFF3B30 : 0xFFF1D0;
					for (int o = -1; o <= 1; o++) {
						g.setPaint(col(c, 0.42));
						g.fill(new Ellipse2D.Double(x - r + o * 320, y - r, r * 2, r * 2));
						g.fill(new Ellipse2D.Double(x - r + r * 2.6 + o * 320, y - r, r * 2, r * 2));
					}
				}
			});
			a.add("cars" + k, cars).blend("screen").scroll(k == 0 ? 15 : -11, 0);
		}
		// Small drops that sit on the glass.
		BufferedImage still = img();
		for (int i = 0; i < 240; i++) drop(still, rnd.nextDouble() * W, rnd.nextDouble() * H, 0.8 + Math.pow(rnd.nextDouble(), 2.5) * 2.6, false);
		a.add("drops", still);
		// Drops that run: each wanders a little on its way down and leaves a wet trail of beads.
		double[][] runs = {{512, 7, 40, 2.5, 55}, {384, 4, 70, 2, 75}, {448, 5, 24, 3, 40}};
		for (int k = 0; k < runs.length; k++) {
			int th = (int) runs[k][0];
			BufferedImage run = img(W, th);
			for (int i = 0; i < runs[k][1]; i++) {
				double x = 8 + rnd.nextDouble() * (W - 16), y = rnd.nextDouble() * th, len = 60 + rnd.nextDouble() * 150, r = 2.2 + rnd.nextDouble() * 1.3;
				for (int d = 0; d < len; d++) {
					double al = 0.2 * (1 - d / len);
					over(run, (int) x, Math.floorMod((int) (y - d), th), 0xC6DCF6, al);
					over(run, (int) x + 1, Math.floorMod((int) (y - d), th), 0x0A1018, al * 0.8);
					if (d > 8 && rnd.nextInt(14) == 0) drop(run, x + rnd.nextDouble() - 0.5, y - d, 0.9 + rnd.nextDouble() * 0.8, true);
				}
				drop(run, x + 0.5, y, r, true);
			}
			a.add("run" + k, run).scroll(0, runs[k][2]).wave(runs[k][3], runs[k][4], 0);
		}
		a.still = 2;
		return a;
	}

	/** A lit neon tube along a shape: a wide soft glow on the wall, the coloured tube and its white-hot middle. */
	static BufferedImage neon(Shape s, int rgb) {
		BufferedImage wash = blur(draw(W, H, g -> {
			g.setStroke(new BasicStroke(13f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setPaint(col(rgb, 0.45));
			g.draw(s);
		}), 7, false);
		BufferedImage halo = blur(draw(W, H, g -> {
			g.setStroke(new BasicStroke(5.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setPaint(col(rgb, 0.8));
			g.draw(s);
		}), 2, false);
		BufferedImage tube = draw(W, H, g -> {
			g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setPaint(col(rgb, 1));
			g.draw(s);
			g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setPaint(col(mix(rgb, 0xFFFFFF, 0.8), 1));
			g.draw(s);
		});
		return stack(wash, halo, tube);
	}

	static Shape text(String s, Font font, double cx, double baseline, double width) {
		BufferedImage scratch = img(4, 4);
		Graphics2D g = scratch.createGraphics();
		Shape outline = font.createGlyphVector(g.getFontRenderContext(), s).getOutline();
		g.dispose();
		Rectangle2D b = outline.getBounds2D();
		double k = width > 0 ? width / b.getWidth() : 1;
		AffineTransform t = new AffineTransform();
		t.translate(cx - b.getCenterX() * k, baseline);
		t.scale(k, k);
		return t.createTransformedShape(outline);
	}

	static A neonNights() {
		A a = new A("neon_nights");
		Shape planet = new Ellipse2D.Double(58, 38, 44, 44);
		Shape ring = AffineTransform.getRotateInstance(Math.toRadians(-18), 80, 60).createTransformedShape(new Ellipse2D.Double(40, 50, 80, 20));
		Font font = new Font("Arial Rounded MT Bold", Font.PLAIN, 40);
		Shape pl = text("PL", font, 54, 144, 50), aa = text("A", font, 96.5, 144, 27), yy = text("Y", font, 127, 144, 26);
		java.awt.geom.Area steady = new java.awt.geom.Area(new BasicStroke(0.1f).createStrokedShape(pl));
		Shape[] chev = new Shape[3];
		for (int i = 0; i < 3; i++) {
			Path2D p = new Path2D.Double();
			p.moveTo(58, 166 + i * 22);
			p.lineTo(80, 180 + i * 22);
			p.lineTo(102, 166 + i * 22);
			chev[i] = p;
		}
		a.add("wall", paint((g, img) -> {
			for (int y = 0; y < H; y++)
				for (int x = 0; x < W; x++) {
					int row = y / 8, bx = (x + (row % 2) * 9) / 18;
					boolean mortar = y % 8 == 0 || (x + (row % 2) * 9) % 18 == 0;
					double tone = CapeScenes.hash(bx, row, 7), grain = CapeScenes.fbm(x * 0.5, y * 0.5, 3, 2);
					int c = mortar ? 0x0D0810 : mix(0x24121C, 0x3A1C26, tone * 0.8 + grain * 0.3);
					if (!mortar && y % 8 == 1) c = mix(c, 0x5A3040, 0.25); // a lit top edge on each brick
					double v = Math.hypot((x - 80) / 110.0, (y - 128) / 170.0);
					img.setRGB(x, y, 0xFF000000 | mix(c, 0x04030A, clamp(v * v * 0.9)));
				}
			// the tubes, unlit, and the wire that feeds them
			g.setStroke(new BasicStroke(1f));
			g.setPaint(new Color(0x15, 0x10, 0x18));
			g.draw(new Line2D.Double(104, 0, 104, 44));
			g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.setPaint(new Color(0x4A, 0x3C, 0x52));
			for (Shape s : new Shape[] {planet, ring, pl, aa, yy, chev[0], chev[1], chev[2]}) g.draw(s);
		}));
		a.add("planet", neon(planet, 0x2FE6FF)).blend("screen").keys(0.31, 0, 1, 0.5, 0.9);
		a.add("ring", neon(ring, 0xFF3D9A)).blend("screen").keys(6.1, 0, 1, 0.30, 1, 0.304, 0.1, 0.33, 0.1, 0.334, 1, 0.36, 1, 0.364, 0.2, 0.375, 1, 0.80, 1, 0.804, 0.3, 0.82, 1);
		Path2D ply = new Path2D.Double(pl);
		ply.append(yy, false);
		a.add("ply", neon(ply, 0xFFD23D)).blend("screen").keys(0.43, 0, 1, 0.5, 0.93);
		a.add("a", neon(aa, 0xFFD23D)).blend("screen").keys(4.7, 0, 1, 0.5, 1, 0.504, 0.05, 0.56, 0.05, 0.564, 1, 0.6, 1, 0.604, 0.05, 0.62, 0.05, 0.624, 1, 0.9, 1, 0.904, 0.25, 0.93, 1);
		for (int i = 0; i < 3; i++) {
			double t0 = 0.05 + i * 0.22;
			a.add("chevron" + i, neon(chev[i], 0xFF4FD8)).blend("screen").keys(1.6, 0, 0.07, t0 - 0.01, 0.07, t0, 1, t0 + 0.3, 1, t0 + 0.34, 0.07);
		}
		a.still = 1.6 * 0.6;
		return a;
	}

	static A fireflies() {
		A a = new A("fireflies");
		Random rnd = new Random(9);
		a.add("meadow", paint((g, img) -> {
			CapeScenes.vgrad(g, 0, 170, new float[] {0f, 0.45f, 0.8f, 1f}, new Color[] {new Color(0x081428), new Color(0x143A52), new Color(0x4A6A6A), new Color(0xE0A060)});
			CapeScenes.stars(img, rnd, 70, 80, 0.5f);
			CapeScenes.glow(g, 118, 150, 46, new Color(0xFF, 0xD0, 0x90, 90));
			CapeScenes.ridge(g, 172, 26, 0.035, 2, new Color(0x1C4048), new Color(0x10282E), 0.3);
			CapeScenes.ridge(g, 182, 20, 0.07, 5, new Color(0x0C2226), new Color(0x08181A), 0.2);
			g.setPaint(new GradientPaint(0, 180, new Color(0x0E2A22), 0, H, new Color(0x040C09)));
			g.fill(new Rectangle2D.Float(0, 184, W, H));
			// an old tree leaning in from the left
			g.setPaint(new Color(0x05100E));
			Path2D trunk = new Path2D.Double();
			trunk.moveTo(14, 200);
			trunk.curveTo(20, 150, 24, 120, 38, 84);
			trunk.lineTo(44, 86);
			trunk.curveTo(34, 124, 32, 160, 30, 200);
			trunk.closePath();
			g.fill(trunk);
			for (int i = 0; i < 46; i++) {
				double x = 34 + rnd.nextGaussian() * 26, y = 62 + rnd.nextGaussian() * 20, r = 7 + rnd.nextDouble() * 9;
				g.fill(new Ellipse2D.Double(x - r, y - r * 0.8, r * 2, r * 1.6));
			}
		}));
		BufferedImage low = each(W, H, (x, y) -> rgb(0xFFFFFF, smoothstep(60, 130, y)));
		double[][] set = {{4, -3, 2.9}, {-3, -2, 3.7}, {2, 2.5, 4.6}, {-5, 1, 5.9}, {1.5, -1.5, 7.1}};
		for (int k = 0; k < set.length; k++) {
			BufferedImage flies = img();
			for (int i = 0; i < 8; i++) {
				double x = rnd.nextDouble() * W, y = rnd.nextDouble() * H;
				dot(flies, x, y, 6.5, 0xA8E832, 0.5);
				dot(flies, x, y, 2.2, 0xF2FFB0, 1);
			}
			double o = k * 0.17;
			L l = a.add("flies" + k, flies).blend("add").scroll(set[k][0], set[k][1]).wave(6, 70 + k * 12, 0.13 + k * 0.03)
				.keys(set[k][2], 0, 0.04, 0.28, 1, 0.52, 1, 0.8, 0.04);
			l.mask = "fireflies_low";
			l.maskImg = low;
		}
		// Grass in front, so the lights pass behind the blades.
		a.add("grass", draw(W, H, g -> {
			for (int i = 0; i < 150; i++) {
				double x = rnd.nextDouble() * W, hgt = 16 + rnd.nextDouble() * 46, lean = rnd.nextGaussian() * 9;
				Path2D b = new Path2D.Double();
				b.moveTo(x - 1.4, H);
				b.quadTo(x + lean * 0.3, H - hgt * 0.6, x + lean, H - hgt);
				b.quadTo(x + lean * 0.4 + 1, H - hgt * 0.5, x + 1.4, H);
				b.closePath();
				g.setPaint(new Color(mix(0x030A07, 0x0C2A1C, rnd.nextDouble())));
				g.fill(b);
			}
		}));
		a.still = 1.2;
		return a;
	}

	/** The Stellar mark (branding/logo.png), size pixels across. */
	static BufferedImage logo(int size) throws Exception {
		BufferedImage src = ImageIO.read(new File("branding/logo.png"));
		// halve it step by step: a single big shrink would drop most of its pixels
		while (src.getWidth() / 2 >= size) {
			BufferedImage half = img(src.getWidth() / 2, src.getHeight() / 2);
			Graphics2D g = g2(half);
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.drawImage(src, 0, 0, half.getWidth(), half.getHeight(), null);
			g.dispose();
			src = half;
		}
		BufferedImage out = img(size, size);
		Graphics2D g = g2(out);
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
		g.drawImage(src, 0, 0, size, size, null);
		g.dispose();
		return out;
	}

	static Shape star4(double cx, double cy, double r, double waist) {
		Path2D p = new Path2D.Double();
		for (int i = 0; i < 8; i++) {
			double ang = i * Math.PI / 4 - Math.PI / 2, rr = i % 2 == 0 ? r : r * waist;
			if (i == 0) p.moveTo(cx + Math.cos(ang) * rr, cy + Math.sin(ang) * rr);
			else p.lineTo(cx + Math.cos(ang) * rr, cy + Math.sin(ang) * rr);
		}
		p.closePath();
		return p;
	}

	static A first100() throws Exception {
		A a = new A("first_100");
		Random rnd = new Random(100);
		BufferedImage velvet = paint((g, img) -> {
			for (int y = 0; y < H; y++)
				for (int x = 0; x < W; x++) {
					double nap = CapeScenes.fbm(x * 0.06, y * 0.012, 4, 4), d = Math.hypot((x - 80) / 80.0, (y - 116) / 120.0);
					int c = mix(0x06050D, 0x16132E, nap * 0.9);
					c = mix(c, 0x2A1C6A, clamp(0.55 - d * 0.6));
					c = mix(c, 0x020206, clamp(d * d * 0.55));
					img.setRGB(x, y, 0xFF000000 | c);
				}
		});
		// Everything gold, drawn flat first: border, laurels, the number, stars and the Stellar mark as a seal.
		BufferedImage mark = logo(30);
		BufferedImage flat = draw(W, H, g -> {
			g.setPaint(Color.WHITE);
			g.setStroke(new BasicStroke(2f));
			g.draw(new RoundRectangle2D.Double(7, 7, W - 14, H - 14, 10, 10));
			g.setStroke(new BasicStroke(0.8f));
			g.draw(new RoundRectangle2D.Double(11.5, 11.5, W - 23, H - 23, 6, 6));
			for (int[] c : new int[][] {{18, 18}, {W - 18, 18}, {18, H - 18}, {W - 18, H - 18}}) g.fill(star4(c[0], c[1], 6, 0.36));
			// laurel: leaves along two arcs that meet at the bottom
			for (int side = -1; side <= 1; side += 2) {
				for (int i = 0; i < 13; i++) {
					double ang = Math.toRadians(98 + i * 12.2), cx = 80 - side * Math.cos(ang) * 50, cy = 118 + Math.sin(ang) * 50;
					double grow = Math.atan2(Math.cos(ang), side * Math.sin(ang)); // the way the branch grows here
					for (int in = -1; in <= 1; in += 2) {
						AffineTransform t = new AffineTransform();
						t.translate(cx, cy);
						t.rotate(grow + in * 0.62);
						Path2D leaf = new Path2D.Double();
						leaf.moveTo(0, 0);
						leaf.quadTo(5, -3.4, 11.5, 0);
						leaf.quadTo(5, 3.4, 0, 0);
						g.fill(t.createTransformedShape(leaf));
					}
				}
				Path2D stem = new Path2D.Double();
				for (int i = 0; i <= 26; i++) {
					double ang = Math.toRadians(94 + i * 6.3);
					double x = 80 - side * Math.cos(ang) * 50, y = 118 + Math.sin(ang) * 50;
					if (i == 0) stem.moveTo(x, y);
					else stem.lineTo(x, y);
				}
				g.setStroke(new BasicStroke(1.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
				g.draw(stem);
			}
			g.fill(text("100", new Font("Georgia", Font.BOLD, 40), 80, 134, 68));
			g.fill(text("F I R S T", new Font("Georgia", Font.BOLD, 11), 80, 96, 46));
			g.fill(star4(80, 46, 13, 0.3));
			g.fill(star4(58, 54, 4.5, 0.34));
			g.fill(star4(102, 54, 4.5, 0.34));
			g.fill(new Rectangle2D.Double(52, 143, 56, 1));
			g.fill(text("P L A Y E R S", new Font("Georgia", Font.BOLD, 8), 80, 154, 50));
			g.setStroke(new BasicStroke(1.2f));
			g.draw(new Ellipse2D.Double(80 - 21, 206 - 21, 42, 42));
			g.setStroke(new BasicStroke(0.6f));
			g.draw(new Ellipse2D.Double(80 - 18.5, 206 - 18.5, 37, 37));
		});
		for (int y = 0; y < 30; y++) for (int x = 0; x < 30; x++) if ((mark.getRGB(x, y) >>> 24) > 40) flat.setRGB(65 + x, 191 + y, mark.getRGB(x, y) & 0xFF000000 | 0xFFFFFF);
		// Gold leaf: a rolling gradient with a hammered grain, lit from the top left.
		BufferedImage gold = each(W, H, (x, y) -> {
			int al = flat.getRGB(x, y) >>> 24;
			if (al == 0) return 0;
			double band = 0.5 + 0.5 * Math.sin((y * 0.11 + x * 0.05) + CapeScenes.fbm(x * 0.05, y * 0.05, 2, 3) * 3);
			int ul = x > 0 && y > 0 ? flat.getRGB(x - 1, y - 1) >>> 24 : 0, dr = x < W - 1 && y < H - 1 ? flat.getRGB(x + 1, y + 1) >>> 24 : 0;
			double bevel = (dr - ul) / 255.0;
			int c = ramp(clamp(band * 0.8 + 0.1 + bevel * 0.45), 0x5E3F0C, 0x9A701C, 0xD4A83A, 0xF6DC84, 0xFFF4C4);
			return al << 24 | c;
		});
		BufferedImage logoGold = each(30, 30, (x, y) -> {
			int p = mark.getRGB(x, y);
			double lum = ((p >> 16 & 255) * 0.3 + (p >> 8 & 255) * 0.5 + (p & 255) * 0.2) / 255;
			return p & 0xFF000000 | ramp(lum, 0x4A300A, 0xA87A20, 0xF2D070, 0xFFF6D0);
		});
		BufferedImage shadow = blur(each(W, H, (x, y) -> rgb(0x000000, (flat.getRGB(x, y) >>> 24) / 255.0 * 0.8)), 2, false);
		BufferedImage base = img();
		Graphics2D g = g2(base);
		g.drawImage(velvet, 0, 0, null);
		g.drawImage(shadow, 1, 2, null);
		g.drawImage(gold, 0, 0, null);
		g.drawImage(logoGold, 65, 191, null);
		g.dispose();
		a.add("base", base);
		BufferedImage glow = img();
		dot(glow, 80, 116, 84, 0x5B3BD6, 0.32);
		dot(glow, 80, 116, 46, 0x2F9BE8, 0.16);
		a.add("aura", glow).blend("add").keys(7, 0, 0.35, 0.5, 1);
		// A sheen that crosses the gold now and then, and only the gold.
		BufferedImage sheen = each(640, H, (x, y) -> {
			double d = Math.floorMod(x + y / 2, 640) - 320;
			return rgb(0xFFF6D8, Math.exp(-d * d / 420.0) * 0.85 + Math.exp(-(d - 46) * (d - 46) / 60.0) * 0.4);
		});
		a.add("sheen", sheen).blend("add").scroll(120, 0).mask("first_100_gold", each(W, H, (x, y) -> rgb(0xFFFFFF, (flat.getRGB(x, y) >>> 24) / 255.0)));
		List<double[]> pts = new ArrayList<>();
		pts.add(new double[] {80, 46, 9, 0xFFF6D0});
		while (pts.size() < 16) {
			int x = rnd.nextInt(W), y = rnd.nextInt(H);
			if ((flat.getRGB(x, y) >>> 24) > 200) pts.add(new double[] {x, y, 3 + rnd.nextInt(4), 0xFFF2C4});
		}
		a.add("sparkle", twinkle(pts, 10, 6)).blend("add").frames(10, 0.5, true);
		a.add("dust", specks(W, H, 5, 36, 0.8, 1.4, 0xFFD88A, 0.9)).blend("add").scroll(1.5, -7).wave(3, 90, 0.1).opacity(0.55);
		a.still = 3.3;
		return a;
	}

	static A stellarTester() throws Exception {
		A a = new A("stellar_tester");
		Random rnd = new Random(26);
		BufferedImage mark = logo(104);
		a.add("base", paint((g, img) -> {
			CapeScenes.vgrad(g, 0, H, new float[] {0f, 0.45f, 1f}, new Color[] {new Color(0x060A22), new Color(0x101C52), new Color(0x080C2A)});
			// blueprint grid
			for (int x = 0; x < W; x += 8) {
				g.setPaint(col(0x6FA8FF, x % 32 == 0 ? 0.16 : 0.06));
				g.fill(new Rectangle2D.Double(x, 0, x % 32 == 0 ? 1 : 0.6, H));
			}
			for (int y = 0; y < H; y += 8) {
				g.setPaint(col(0x6FA8FF, y % 32 == 0 ? 0.16 : 0.06));
				g.fill(new Rectangle2D.Double(0, y, W, y % 32 == 0 ? 1 : 0.6));
			}
			// a constellation drawn like a wiring plan
			int[][] stars = {{22, 30}, {48, 18}, {74, 34}, {112, 22}, {140, 44}, {26, 236}, {58, 244}, {98, 232}, {136, 240}};
			g.setStroke(new BasicStroke(0.7f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10, new float[] {3, 2}, 0));
			g.setPaint(col(0x7FE6FF, 0.5));
			for (int i = 0; i < stars.length - 1; i++) if (i != 4) g.draw(new Line2D.Double(stars[i][0], stars[i][1], stars[i + 1][0], stars[i + 1][1]));
			for (int[] s : stars) {
				g.setPaint(col(0x7FE6FF, 0.9));
				g.fill(star4(s[0], s[1], 3.4, 0.36));
			}
			CapeScenes.glow(g, 80, 112, 78, new Color(0x2A, 0x6B, 0xFF, 80));
			CapeScenes.glow(g, 92, 132, 50, new Color(0x8B, 0x5C, 0xF6, 70));
			// measuring marks: a circle and cross-hairs round the mark, brackets in the corners
			g.setStroke(new BasicStroke(0.7f));
			g.setPaint(col(0x7FE6FF, 0.45));
			g.draw(new Ellipse2D.Double(80 - 64, 110 - 64, 128, 128));
			for (int i = 0; i < 4; i++) {
				double ang = i * Math.PI / 2;
				g.draw(new Line2D.Double(80 + Math.cos(ang) * 60, 110 + Math.sin(ang) * 60, 80 + Math.cos(ang) * 70, 110 + Math.sin(ang) * 70));
			}
			g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_SQUARE, BasicStroke.JOIN_MITER));
			g.setPaint(col(0x7FE6FF, 0.95));
			for (int sx = -1; sx <= 1; sx += 2) for (int sy = -1; sy <= 1; sy += 2) {
				double x = sx < 0 ? 7 : W - 7, y = sy < 0 ? 7 : H - 7;
				Path2D p = new Path2D.Double();
				p.moveTo(x, y - sy * -12);
				p.lineTo(x, y);
				p.lineTo(x - sx * 12, y);
				g.draw(p);
			}
			g.drawImage(mark, 28, 58, null);
			// the name plate
			g.setPaint(col(0x050A26, 0.85));
			g.fill(new RoundRectangle2D.Double(24, 182, 112, 30, 6, 6));
			g.setStroke(new BasicStroke(1f));
			g.setPaint(new GradientPaint(24, 0, new Color(0x22E0FF), 136, 0, new Color(0xA070FF)));
			g.draw(new RoundRectangle2D.Double(24, 182, 112, 30, 6, 6));
			g.setPaint(new Color(0xEAF6FF));
			g.fill(text("TESTER", new Font("Consolas", Font.BOLD, 20), 80, 203.5, 86));
			g.setPaint(col(0x7FE6FF, 0.9));
			g.fill(text("PRE-LAUNCH CREW", new Font("Consolas", Font.BOLD, 8), 80, 224, 84));
		}));
		// A beam sweeping round the mark like a radar, and a broken ring turning the other way.
		BufferedImage sweep = each(360, 40, (u, v) -> v > 36 ? 0 : rgb(0x5FE0FF, (u < 70 ? Math.pow(u / 70.0, 2) * 0.34 : 0) * smoothstep(0, 8, v)));
		a.add("sweep", sweep).blend("add").scroll(40, 0).polar(80, 110, 71, 1, 0);
		BufferedImage dashes = each(360, 40, (u, v) -> v >= 37 && v <= 38 && (u / 20) % 2 == 0 ? rgb(0x9FEAFF, 0.9) : 0);
		a.add("ring", dashes).blend("add").scroll(-14, 0).polar(80, 110, 78, 1, 0);
		// A scan line passing down the whole cape.
		BufferedImage scan = each(W, 448, (x, y) -> rgb(0x7FE6FF, y < 30 ? Math.pow(y / 30.0, 3) * 0.3 : y == 30 ? 0.55 : 0));
		a.add("scan", scan).blend("add").scroll(0, 64);
		// The mark's sparkle, glinting.
		BufferedImage glint = draw(W, H, g -> {
			g.setPaint(col(0xFFFFFF, 0.95));
			g.fill(star4(116.5, 72.5, 15, 0.2));
		});
		a.add("glint", stack(blur(glint, 2, false), glint)).blend("add").keys(2.8, 0, 0.1, 0.45, 1, 0.6, 0.25);
		List<double[]> pts = new ArrayList<>();
		for (int i = 0; i < 14; i++) pts.add(new double[] {rnd.nextInt(W), rnd.nextInt(H), 2 + rnd.nextInt(4), 0xBFEFFF});
		a.add("twinkle", twinkle(pts, 8, 2)).blend("add").frames(8, 0.5, true);
		a.still = 4.9;
		return a;
	}

	// ---- older capes that now move: their picture stays, with moving layers on top

	static A silentNight() throws Exception {
		A a = new A("silent_night");
		a.art();
		Random rnd = new Random(1);
		List<double[]> pts = new ArrayList<>();
		for (int i = 0; i < 20; i++) pts.add(new double[] {rnd.nextInt(W), rnd.nextInt(130), 2 + rnd.nextInt(4), 0xFFFFFF});
		a.add("twinkle", twinkle(pts, 8, 4)).blend("add").frames(8, 0.5, true);
		a.add("snow_far", specks(W, H, 11, 110, 0.7, 1.1, 0xFFFFFF, 0.8)).scroll(-2, 14).wave(2, 130, 0.08).opacity(0.7);
		a.add("snow_mid", specks(W, H, 12, 60, 1.1, 1.7, 0xFFFFFF, 1)).scroll(-4, 24).wave(4, 100, 0.12);
		a.add("snow_near", specks(W, H, 13, 18, 1.8, 2.8, 0xFFFFFF, 0.95)).scroll(-7, 40).wave(7, 140, 0.15);
		return a;
	}

	static A sakura() throws Exception {
		A a = new A("sakura");
		a.art();
		Random rnd = new Random(2);
		for (int k = 0; k < 2; k++) {
			int count = k == 0 ? 16 : 8;
			double size = k == 0 ? 1 : 1.5;
			BufferedImage petals = draw(W, H, g -> {
				for (int i = 0; i < count; i++) {
					double x = rnd.nextDouble() * W, y = rnd.nextDouble() * H, ang = rnd.nextDouble() * Math.PI;
					g.setPaint(col(rnd.nextBoolean() ? 0xFFC4DE : 0xFFE4EF, 0.92));
					for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 1; oy++) {
						AffineTransform t = AffineTransform.getTranslateInstance(x + ox * W, y + oy * H);
						t.rotate(ang);
						g.fill(t.createTransformedShape(new Ellipse2D.Double(-2.6 * size, -1.5 * size, 5.2 * size, 3 * size)));
					}
				}
			});
			a.add("petals" + k, petals).scroll(k == 0 ? -9 : -15, k == 0 ? 19 : 31).wave(k == 0 ? 6 : 9, 120, 0.12 + k * 0.05);
		}
		return a;
	}

	static A lanternLane() throws Exception {
		A a = new A("lantern_lane");
		a.art();
		BufferedImage glow = img();
		dot(glow, 88, 44, 46, 0xFF5A20, 0.36);
		dot(glow, 88, 44, 22, 0xFFB060, 0.3);
		a.add("lantern", glow).blend("add").keys(4.1, 0, 0.45, 0.2, 1, 0.45, 0.6, 0.7, 0.92);
		a.add("rain", streaks(W, 160, 5, 60, -2, 12, 0xC8D8F0, 0.3)).scroll(-30, 220);
		a.add("rain2", streaks(W, 192, 6, 80, -1, 7, 0xA8B8D8, 0.22)).scroll(-18, 160);
		return a;
	}

	static A abyss() throws Exception {
		A a = new A("abyss");
		a.art();
		BufferedImage glow = img();
		dot(glow, 80, 62, 70, 0x2A6CFF, 0.3);
		a.add("glow", glow).blend("add").keys(5.2, 0, 0.2, 0.5, 1);
		a.add("drift", specks(W, H, 7, 60, 0.7, 1.2, 0xBFE6FF, 0.7)).blend("add").scroll(1.5, -6).wave(3, 90, 0.1).opacity(0.6);
		a.add("drift2", specks(W, H, 8, 22, 1.1, 1.9, 0x9FD6FF, 0.8)).blend("add").scroll(-2, -11).wave(5, 120, 0.08).opacity(0.6);
		return a;
	}

	static A goldenHour() throws Exception {
		A a = new A("golden_hour");
		L art = a.art();
		Random rnd = new Random(3);
		List<double[]> pts = new ArrayList<>();
		for (int tries = 0; pts.size() < 46 && tries < 20000; tries++) {
			int x = rnd.nextInt(W), y = rnd.nextInt(H), p = art.img.getRGB(x, y);
			if ((p >> 16 & 255) > 225 && (p >> 8 & 255) > 150) pts.add(new double[] {x, y, 2 + rnd.nextInt(3), 0xFFF2CC});
		}
		a.add("glints", twinkle(pts, 8, 5)).blend("add").frames(8, 0.28, true);
		return a;
	}
}
