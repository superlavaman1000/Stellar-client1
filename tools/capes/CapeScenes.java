import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/**
 * Paints the scene capes (160 x 256, the cape's 10 x 16 face at 16x) into
 * src/main/resources/assets/stellar/textures/cosmetics/capes.
 * Run from the repo root: java tools/capes/CapeScenes.java [name]
 */
public class CapeScenes {
	static final int W = 160, H = 256;

	public static void main(String[] args) throws Exception {
		String only = args.length > 0 ? args[0] : null;
		String[] names = {"silent_night", "winter_aurora", "gift_wrap", "synthwave", "nebula", "saturn", "sakura", "lighthouse", "dunes", "volcano"};
		for (String n : names) {
			if (only != null && !only.equals(n)) continue;
			BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = img.createGraphics();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			switch (n) {
				case "silent_night" -> silentNight(g, img);
				case "winter_aurora" -> winterAurora(g, img);
				case "gift_wrap" -> giftWrap(g, img);
				case "synthwave" -> synthwave(g, img);
				case "nebula" -> nebula(g, img);
				case "saturn" -> saturn(g, img);
				case "sakura" -> sakura(g, img);
				case "lighthouse" -> lighthouse(g, img);
				case "dunes" -> dunes(g, img);
				default -> volcano(g, img);
			}
			g.dispose();
			vignette(img, 0.28f);
			File out = new File("src/main/resources/assets/stellar/textures/cosmetics/capes/" + n + ".png");
			ImageIO.write(img, "png", out);
			System.out.println("Wrote " + out);
		}
	}

	// ---------------------------------------------------------------- helpers

	static Color c(int rgb) {
		return new Color(rgb);
	}

	static Color c(int rgb, int alpha) {
		return new Color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, alpha);
	}

	static void vgrad(Graphics2D g, float y0, float y1, float[] stops, Color[] colors) {
		g.setPaint(new LinearGradientPaint(0, y0, 0, y1, stops, colors));
		g.fill(new Rectangle2D.Float(0, y0, W, y1 - y0 + 1));
	}

	static void glow(Graphics2D g, float x, float y, float r, Color inner) {
		Color outer = new Color(inner.getRed(), inner.getGreen(), inner.getBlue(), 0);
		g.setPaint(new RadialGradientPaint(new Point2D.Float(x, y), r, new float[] {0f, 1f}, new Color[] {inner, outer}));
		g.fill(new Ellipse2D.Float(x - r, y - r, r * 2, r * 2));
	}

	static double hash(int x, int y, int seed) {
		long h = x * 374761393L + y * 668265263L + seed * 2147483647L;
		h = (h ^ (h >>> 13)) * 1274126177L;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / (double) 0x1000000;
	}

	static double smooth(double t) {
		return t * t * (3 - 2 * t);
	}

	static double noise(double x, double y, int seed) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		double fx = smooth(x - xi), fy = smooth(y - yi);
		double a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
		return (a + (b - a) * fx) + ((c + (d - c) * fx) - (a + (b - a) * fx)) * fy;
	}

	static double fbm(double x, double y, int seed, int oct) {
		double v = 0, amp = 0.5, f = 1, norm = 0;
		for (int i = 0; i < oct; i++) {
			v += noise(x * f, y * f, seed + i * 17) * amp;
			norm += amp;
			amp *= 0.5;
			f *= 2.03;
		}
		return v / norm;
	}

	static int mix(int a, int b, double t) {
		t = Math.max(0, Math.min(1, t));
		int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int gg = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
		return r << 16 | gg << 8 | bl;
	}

	/** Blends colour rgb over the pixel with opacity a (0..1). */
	static void blend(BufferedImage img, int x, int y, int rgb, double a) {
		if (x < 0 || y < 0 || x >= W || y >= H || a <= 0) return;
		a = Math.min(1, a);
		int p = img.getRGB(x, y);
		img.setRGB(x, y, 0xFF000000 | mix(p & 0xFFFFFF, rgb, a));
	}

	/** Adds light (screen blend) of colour rgb with strength a. */
	static void add(BufferedImage img, int x, int y, int rgb, double a) {
		if (x < 0 || y < 0 || x >= W || y >= H || a <= 0) return;
		int p = img.getRGB(x, y);
		int r = Math.min(255, ((p >> 16) & 255) + (int) (((rgb >> 16) & 255) * a));
		int gg = Math.min(255, ((p >> 8) & 255) + (int) (((rgb >> 8) & 255) * a));
		int b = Math.min(255, (p & 255) + (int) ((rgb & 255) * a));
		img.setRGB(x, y, 0xFF000000 | r << 16 | gg << 8 | b);
	}

	static void stars(BufferedImage img, Random rnd, int count, float yMax, float bright) {
		for (int i = 0; i < count; i++) {
			int x = rnd.nextInt(W), y = (int) (rnd.nextFloat() * yMax);
			double b = Math.pow(rnd.nextDouble(), 2.2) * bright;
			int col = rnd.nextInt(5) == 0 ? 0xFFE6C8 : rnd.nextInt(4) == 0 ? 0xC8DCFF : 0xFFFFFF;
			add(img, x, y, col, 0.35 + b);
			if (b > 0.55) {
				add(img, x + 1, y, col, b * 0.35);
				add(img, x - 1, y, col, b * 0.35);
				add(img, x, y + 1, col, b * 0.35);
				add(img, x, y - 1, col, b * 0.35);
			}
		}
	}

	/** A bright star with long thin spikes. */
	static void sparkle(BufferedImage img, int cx, int cy, int len, int col) {
		for (int d = -len; d <= len; d++) {
			double a = Math.pow(1 - Math.abs(d) / (double) (len + 1), 2.2);
			add(img, cx + d, cy, col, a);
			add(img, cx, cy + d, col, a);
		}
		for (int y = -3; y <= 3; y++)
			for (int x = -3; x <= 3; x++) add(img, cx + x, cy + y, col, Math.max(0, 0.6 - Math.hypot(x, y) / 4));
	}

	/** A ridge line filled down to the bottom. */
	static void ridge(Graphics2D g, double base, double amp, double scale, int seed, Color top, Color bottom, double sharp) {
		GeneralPath p = new GeneralPath();
		p.moveTo(0, H);
		double minY = H;
		for (int x = 0; x <= W; x += 2) {
			double n = fbm(x * scale, 0.5, seed, 5);
			if (sharp > 0) n = 1 - Math.abs(n * 2 - 1) * sharp + (1 - sharp) * n;
			double y = base - n * amp;
			minY = Math.min(minY, y);
			p.lineTo(x, y);
		}
		p.lineTo(W, H);
		p.closePath();
		g.setPaint(new GradientPaint(0, (float) minY, top, 0, (float) (base + 30), bottom));
		g.fill(p);
	}

	static void pine(Graphics2D g, double x, double baseY, double h, Color col, Color snow) {
		double w = h * 0.42;
		int tiers = 4;
		for (int i = 0; i < tiers; i++) {
			double t0 = i / (double) tiers;
			double ty = baseY - h * (0.18 + t0 * 0.82);
			double tw = w * (1 - t0 * 0.7);
			double tb = baseY - h * (t0 * 0.75);
			Path2D tri = new Path2D.Double();
			tri.moveTo(x, ty);
			tri.lineTo(x + tw / 2, tb);
			tri.lineTo(x - tw / 2, tb);
			tri.closePath();
			g.setPaint(col);
			g.fill(tri);
			if (snow != null) {
				Path2D cap = new Path2D.Double();
				cap.moveTo(x, ty);
				cap.lineTo(x + tw * 0.22, ty + (tb - ty) * 0.42);
				cap.quadTo(x, ty + (tb - ty) * 0.52, x - tw * 0.22, ty + (tb - ty) * 0.42);
				cap.closePath();
				g.setPaint(snow);
				g.fill(cap);
			}
		}
		g.setPaint(col.darker());
		g.fill(new Rectangle2D.Double(x - h * 0.03, baseY - h * 0.08, h * 0.06, h * 0.1));
	}

	static void snowfall(BufferedImage img, Random rnd, int count) {
		for (int i = 0; i < count; i++) {
			int x = rnd.nextInt(W), y = rnd.nextInt(H);
			double s = rnd.nextDouble();
			add(img, x, y, 0xFFFFFF, 0.5 + s * 0.4);
			if (s > 0.65) {
				add(img, x + 1, y, 0xFFFFFF, 0.5);
				add(img, x, y + 1, 0xFFFFFF, 0.5);
				add(img, x + 1, y + 1, 0xFFFFFF, 0.4);
			}
		}
	}

	static void vignette(BufferedImage img, float strength) {
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double dx = (x - W / 2.0) / (W / 2.0), dy = (y - H / 2.0) / (H / 2.0);
				double d = Math.min(1, Math.sqrt(dx * dx * 0.9 + dy * dy * 0.6));
				double k = Math.pow(d, 2.4) * strength;
				blend(img, x, y, 0x000000, k);
			}
	}

	// ---------------------------------------------------------------- scenes

	static void silentNight(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(1225);
		vgrad(g, 0, H, new float[] {0f, 0.55f, 0.8f, 1f}, new Color[] {c(0x070D2A), c(0x13245A), c(0x2F4A8A), c(0x3B5A99)});
		stars(img, rnd, 230, 170, 0.9f);
		// Moon with a soft halo.
		glow(g, 112, 52, 70, c(0xFFF1C8, 70));
		glow(g, 112, 52, 34, c(0xFFF6DD, 120));
		g.setPaint(new GradientPaint(100, 40, c(0xFFFBEA), 124, 66, c(0xF2DFA8)));
		g.fill(new Ellipse2D.Float(97, 37, 30, 30));
		g.setPaint(c(0xE9D49A, 90));
		g.fill(new Ellipse2D.Float(104, 44, 6, 5));
		g.fill(new Ellipse2D.Float(114, 55, 5, 4));
		// Distant hills.
		ridge(g, 168, 22, 0.018, 4, c(0x5B77B3), c(0x3E5A96), 0);
		ridge(g, 186, 18, 0.025, 9, c(0x8DA6D6), c(0x6F8BC4), 0);
		// The village on the hill.
		int[][] houses = {{22, 178, 18, 14}, {44, 174, 16, 18}, {70, 179, 22, 13}, {98, 176, 15, 16}, {118, 180, 20, 12}};
		for (int[] h : houses) house(g, img, h[0], h[1], h[2], h[3]);
		// Church with a steeple.
		g.setPaint(c(0x1B2550));
		g.fill(new Rectangle2D.Float(84, 150, 10, 28));
		Path2D spire = new Path2D.Float();
		spire.moveTo(82, 151);
		spire.lineTo(89, 132);
		spire.lineTo(96, 151);
		spire.closePath();
		g.fill(spire);
		g.setPaint(c(0xFFF3C4));
		g.fill(new Rectangle2D.Float(88.5f, 128, 1, 4));
		g.fill(new Rectangle2D.Float(87.5f, 129.5f, 3, 1));
		g.setPaint(c(0xFFC861));
		g.fill(new Ellipse2D.Float(86.5f, 155, 5, 6));
		glow(g, 89, 158, 10, c(0xFFC861, 110));
		// Snow-capped pines in front of the village.
		for (int i = 0; i < 9; i++) pine(g, 6 + i * 19 + rnd.nextInt(6), 206 + rnd.nextInt(6), 24 + rnd.nextInt(14), c(0x10294A), c(0xE6EEFF));
		// Foreground snow.
		Path2D snow = new Path2D.Float();
		snow.moveTo(0, H);
		snow.lineTo(0, 212);
		snow.curveTo(40, 202, 80, 222, 120, 210);
		snow.curveTo(140, 205, 152, 210, 160, 208);
		snow.lineTo(160, H);
		snow.closePath();
		g.setPaint(new GradientPaint(0, 205, c(0xF2F6FF), 0, H, c(0xA9BDE6)));
		g.fill(snow);
		// Footpath glow and falling snow.
		snowfall(img, rnd, 170);
	}

	static void house(Graphics2D g, BufferedImage img, int x, int y, int w, int h) {
		g.setPaint(c(0x1E2A5C));
		g.fill(new Rectangle2D.Float(x, y, w, h));
		Path2D roof = new Path2D.Float();
		roof.moveTo(x - 2, y + 1);
		roof.lineTo(x + w / 2f, y - h * 0.55f);
		roof.lineTo(x + w + 2, y + 1);
		roof.closePath();
		g.setPaint(c(0xEAF1FF));
		g.fill(roof);
		g.setPaint(c(0x1E2A5C));
		g.fill(new Rectangle2D.Float(x + w * 0.7f, y - h * 0.5f, 3, 6));
		// Warm windows.
		int win = w >= 18 ? 2 : 1;
		for (int i = 0; i < win; i++) {
			float wx = x + 3 + i * (w - 9) / Math.max(1, win - 1f) * (win > 1 ? 1 : 0) + (win == 1 ? w / 2f - 3 : 0);
			glow(g, wx + 2.5f, y + h / 2f, 9, c(0xFFB84D, 90));
			g.setPaint(c(0xFFD27A));
			g.fill(new Rectangle2D.Float(wx, y + h / 2f - 2.5f, 5, 5));
			g.setPaint(c(0x1E2A5C));
			g.fill(new Rectangle2D.Float(wx + 2, y + h / 2f - 2.5f, 1, 5));
		}
		// Chimney smoke.
		for (int i = 0; i < 6; i++) {
			g.setPaint(c(0xC9D4F0, 40 - i * 5));
			g.fill(new Ellipse2D.Float(x + w * 0.7f - 1 + i * 1.6f, y - h * 0.5f - 6 - i * 5, 5 + i, 4 + i * 0.6f));
		}
	}

	static void winterAurora(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(2024);
		vgrad(g, 0, H, new float[] {0f, 0.6f, 1f}, new Color[] {c(0x040A18), c(0x0B1F33), c(0x17364A)});
		stars(img, rnd, 260, 200, 0.85f);
		// Aurora curtains.
		for (int y = 0; y < 190; y++) {
			for (int x = 0; x < W; x++) {
				double band = 52 + Math.sin(x * 0.035 + 0.6) * 22 + fbm(x * 0.02, 1.3, 77, 3) * 40;
				double d = (y - band) / 70.0;
				if (d < -0.15 || d > 1.2) continue;
				double streak = Math.pow(fbm(x * 0.16, y * 0.01, 31, 3), 1.4);
				double fade = d < 0 ? Math.max(0, 1 + d / 0.15) : Math.pow(1 - d / 1.2, 1.6);
				double k = fade * (0.35 + streak * 0.9);
				int col = mix(0x5CFFB0, 0x2EC6FF, d);
				if (d > 0.7) col = mix(col, 0xB06BFF, (d - 0.7) / 0.5);
				add(img, x, y, col, k * 0.55);
			}
		}
		// Mountains and forest.
		ridge(g, 182, 40, 0.012, 3, c(0xB4C9E0), c(0x3E5878), 1.2);
		ridge(g, 188, 20, 0.03, 8, c(0x3F5C7A), c(0x2A4560), 0);
		for (int i = 0; i < 14; i++) pine(g, rnd.nextInt(W), 200 + rnd.nextInt(10), 22 + rnd.nextInt(12), c(0x183049), c(0xCFE0F2));
		for (int i = 0; i < 8; i++) pine(g, i * 22 + rnd.nextInt(10), 228 + rnd.nextInt(8), 40 + rnd.nextInt(16), c(0x0B1A2B), c(0xE8F1FF));
		Path2D snow = new Path2D.Float();
		snow.moveTo(0, H);
		snow.lineTo(0, 232);
		snow.curveTo(50, 224, 100, 240, 160, 228);
		snow.lineTo(160, H);
		snow.closePath();
		g.setPaint(new GradientPaint(0, 226, c(0xDDEBFA), 0, H, c(0x8FB0D0)));
		g.fill(snow);
		// The aurora's light on the snow.
		for (int y = 228; y < H; y++)
			for (int x = 0; x < W; x++) add(img, x, y, 0x5CFFB0, 0.06 * fbm(x * 0.05, y * 0.05, 5, 2));
	}

	static void giftWrap(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(7);
		// Paper with a soft sheen.
		vgrad(g, 0, H, new float[] {0f, 0.5f, 1f}, new Color[] {c(0xC4162E), c(0xA80F24), c(0x8A0A1C)});
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double sheen = Math.max(0, 1 - Math.abs((x + y * 0.6) - 120) / 60.0);
				add(img, x, y, 0xFF6070, sheen * 0.12);
			}
		// Pattern: little gold stars and white snowflakes on a diagonal grid.
		for (int gy = -1; gy < 12; gy++)
			for (int gx = -1; gx < 8; gx++) {
				int x = gx * 24 + (gy % 2 == 0 ? 0 : 12), y = gy * 24 + 6;
				if ((gx + gy) % 2 == 0) flake(img, x, y, 4, 0xFFFFFF, 0.75);
				else star5(g, x, y, 4.2, c(0xFFD45A));
			}
		// Ribbon: vertical and horizontal bands with a shine and shadow.
		int rx = 68, rw = 24, ry = 104, rh = 24;
		ribbon(g, rx, 0, rw, H, true);
		ribbon(g, 0, ry, W, rh, false);
		// Bow.
		double cx = 80, cy = 112;
		bowLoop(g, cx, cy, -1);
		bowLoop(g, cx, cy, 1);
		Path2D tail1 = new Path2D.Double();
		tail1.moveTo(cx - 4, cy + 4);
		tail1.lineTo(cx - 26, cy + 46);
		tail1.lineTo(cx - 16, cy + 42);
		tail1.lineTo(cx - 12, cy + 52);
		tail1.lineTo(cx + 3, cy + 6);
		tail1.closePath();
		Path2D tail2 = new Path2D.Double();
		tail2.moveTo(cx + 4, cy + 4);
		tail2.lineTo(cx + 24, cy + 48);
		tail2.lineTo(cx + 15, cy + 44);
		tail2.lineTo(cx + 9, cy + 54);
		tail2.lineTo(cx - 3, cy + 6);
		tail2.closePath();
		g.setPaint(new GradientPaint(0, (float) cy, c(0xF7C948), 0, (float) cy + 50, c(0xC8901A)));
		g.fill(tail1);
		g.fill(tail2);
		g.setPaint(new GradientPaint((float) cx - 7, (float) cy - 7, c(0xFFE58A), (float) cx + 7, (float) cy + 7, c(0xD89B1E)));
		g.fill(new RoundRectangle2D.Double(cx - 8, cy - 8, 16, 16, 7, 7));
		glow(g, (float) cx - 3, (float) cy - 3, 6, c(0xFFFFFF, 140));
		// Gift tag.
		g.setPaint(c(0xF6EBD6));
		Path2D tag = new Path2D.Double();
		tag.moveTo(104, 150);
		tag.lineTo(132, 150);
		tag.lineTo(140, 160);
		tag.lineTo(132, 170);
		tag.lineTo(104, 170);
		tag.closePath();
		g.fill(tag);
		g.setPaint(c(0xC8901A));
		g.setStroke(new BasicStroke(1f));
		g.draw(new java.awt.geom.Line2D.Double(92, 122, 133, 160));
		g.setPaint(c(0xA80F24));
		g.fill(new Ellipse2D.Double(131, 158, 4, 4));
		star5(g, 117, 160, 5.5, c(0xC4162E));
		snowfall(img, rnd, 0);
	}

	static void ribbon(Graphics2D g, int x, int y, int w, int h, boolean vertical) {
		g.setPaint(c(0x000000, 60));
		g.fill(new Rectangle2D.Float(x + (vertical ? 2 : 0), y + (vertical ? 0 : 2), w, h));
		if (vertical) g.setPaint(new GradientPaint(x, 0, c(0xD89B1E), x + w, 0, c(0xB07A12)));
		else g.setPaint(new GradientPaint(0, y, c(0xFFD45A), 0, y + h, c(0xC8901A)));
		g.fill(new Rectangle2D.Float(x, y, w, h));
		g.setPaint(c(0xFFF2B8, 150));
		if (vertical) g.fill(new Rectangle2D.Float(x + 5, y, 3, h));
		else g.fill(new Rectangle2D.Float(x, y + 5, w, 3));
		g.setPaint(c(0x8A5A0C, 120));
		if (vertical) {
			g.fill(new Rectangle2D.Float(x, y, 1, h));
			g.fill(new Rectangle2D.Float(x + w - 1, y, 1, h));
		} else {
			g.fill(new Rectangle2D.Float(x, y, w, 1));
			g.fill(new Rectangle2D.Float(x, y + h - 1, w, 1));
		}
	}

	static void bowLoop(Graphics2D g, double cx, double cy, int side) {
		Path2D loop = new Path2D.Double();
		loop.moveTo(cx, cy);
		loop.curveTo(cx + side * 10, cy - 38, cx + side * 50, cy - 34, cx + side * 44, cy - 6);
		loop.curveTo(cx + side * 40, cy + 12, cx + side * 14, cy + 6, cx, cy);
		loop.closePath();
		g.setPaint(new GradientPaint((float) cx, (float) cy - 30, c(0xFFE07A), (float) (cx + side * 40), (float) cy + 10, c(0xC8901A)));
		g.fill(loop);
		Path2D inner = new Path2D.Double();
		inner.moveTo(cx + side * 6, cy - 2);
		inner.curveTo(cx + side * 14, cy - 26, cx + side * 38, cy - 24, cx + side * 36, cy - 8);
		inner.curveTo(cx + side * 30, cy + 2, cx + side * 16, cy, cx + side * 6, cy - 2);
		g.setPaint(c(0x8A5A0C, 150));
		g.fill(inner);
		g.setPaint(c(0xFFF2B8, 170));
		g.setStroke(new BasicStroke(1.4f));
		Path2D hl = new Path2D.Double();
		hl.moveTo(cx + side * 8, cy - 12);
		hl.curveTo(cx + side * 16, cy - 30, cx + side * 34, cy - 30, cx + side * 40, cy - 18);
		g.draw(hl);
	}

	static void flake(BufferedImage img, int cx, int cy, int r, int col, double a) {
		for (int i = 0; i < 6; i++) {
			double ang = i * Math.PI / 3;
			for (int d = 0; d <= r; d++) {
				int x = (int) Math.round(cx + Math.cos(ang) * d), y = (int) Math.round(cy + Math.sin(ang) * d);
				blend(img, x, y, col, a);
			}
			int bx = (int) Math.round(cx + Math.cos(ang) * r * 0.6), by = (int) Math.round(cy + Math.sin(ang) * r * 0.6);
			blend(img, bx + (int) Math.round(Math.cos(ang + 1) * 1.5), by + (int) Math.round(Math.sin(ang + 1) * 1.5), col, a * 0.8);
			blend(img, bx + (int) Math.round(Math.cos(ang - 1) * 1.5), by + (int) Math.round(Math.sin(ang - 1) * 1.5), col, a * 0.8);
		}
	}

	static void star5(Graphics2D g, double cx, double cy, double r, Color col) {
		Path2D p = new Path2D.Double();
		for (int i = 0; i < 10; i++) {
			double a = -Math.PI / 2 + i * Math.PI / 5;
			double rr = i % 2 == 0 ? r : r * 0.45;
			if (i == 0) p.moveTo(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr);
			else p.lineTo(cx + Math.cos(a) * rr, cy + Math.sin(a) * rr);
		}
		p.closePath();
		g.setPaint(col);
		g.fill(p);
	}

	static void synthwave(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(1984);
		int horizon = 150;
		vgrad(g, 0, horizon, new float[] {0f, 0.45f, 0.8f, 1f}, new Color[] {c(0x0B0221), c(0x2A0A4A), c(0xB01C6E), c(0xFF7A45)});
		stars(img, rnd, 120, 90, 0.7f);
		// Striped sun.
		float sx = 80, sy = 112, sr = 40;
		glow(g, sx, sy, 80, c(0xFF4FA0, 90));
		for (int y = (int) (sy - sr); y <= sy + sr; y++) {
			double t = (y - (sy - sr)) / (2 * sr);
			if (y > sy - 4) {
				int band = (int) ((y - sy) / 7);
				double gapH = 1 + band * 0.8;
				if ((y - sy) % 7 < gapH) continue;
			}
			double half = Math.sqrt(Math.max(0, sr * sr - (y - sy) * (y - sy)));
			int col = mix(0xFFE45E, 0xFF2E88, t);
			for (int x = (int) (sx - half); x <= sx + half; x++) blend(img, x, y, col, 1);
		}
		// Purple mountains with neon edges.
		GeneralPath m = new GeneralPath();
		m.moveTo(0, horizon);
		double[][] pts = {{0, 128}, {18, 118}, {32, 132}, {48, 110}, {62, 136}, {98, 136}, {112, 114}, {128, 126}, {142, 104}, {160, 124}};
		for (double[] p : pts) m.lineTo(p[0], p[1]);
		m.lineTo(160, horizon);
		m.closePath();
		g.setPaint(new GradientPaint(0, 104, c(0x3A0E63), 0, horizon, c(0x1A0533)));
		g.fill(m);
		g.setStroke(new BasicStroke(1f));
		g.setPaint(c(0xFF5BD1));
		GeneralPath edge = new GeneralPath();
		edge.moveTo(pts[0][0], pts[0][1]);
		for (double[] p : pts) edge.lineTo(p[0], p[1]);
		g.draw(edge);
		// The grid floor.
		vgrad(g, horizon, H, new float[] {0f, 1f}, new Color[] {c(0x1B0536), c(0x07010F)});
		glow(g, 80, horizon, 70, c(0xFF2E88, 120));
		g.setPaint(c(0xFF4FD8));
		for (int i = -12; i <= 12; i++) {
			g.setStroke(new BasicStroke(1f));
			g.draw(new java.awt.geom.Line2D.Double(80 + i * 4, horizon, 80 + i * 40, H));
		}
		double z = 1;
		for (int i = 0; i < 14; i++) {
			double y = horizon + 120.0 / z * 0.9 - 8;
			z += 0.55 + i * 0.12;
			double yy = horizon + (H - horizon) * Math.pow(i / 13.0, 1.8);
			g.setPaint(c(0xFF4FD8, 120 + i * 9));
			g.draw(new java.awt.geom.Line2D.Double(0, yy, W, yy));
			if (y < 0) break;
		}
		g.setPaint(c(0xFFFFFF, 160));
		g.draw(new java.awt.geom.Line2D.Double(0, horizon, W, horizon));
	}

	static void nebula(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(42);
		g.setPaint(c(0x03030C));
		g.fill(new Rectangle2D.Float(0, 0, W, H));
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double wx = x * 0.012 + fbm(x * 0.01, y * 0.01, 3, 4) * 1.6;
				double wy = y * 0.012 + fbm(x * 0.01 + 5, y * 0.01, 4, 4) * 1.6;
				double n = fbm(wx, wy, 11, 6);
				double n2 = fbm(wx * 1.7 + 3, wy * 1.7, 23, 5);
				double dust = fbm(x * 0.03, y * 0.03, 51, 4);
				double k = Math.pow(Math.max(0, n - 0.30) / 0.70, 1.2);
				int col = mix(0x5B1BB5, 0xE0389C, n2);
				col = mix(col, 0x2FD2FF, Math.max(0, (n - 0.62) * 2.2));
				col = mix(col, 0xFFB35C, Math.max(0, (n2 - 0.68) * 2.5));
				double lane = Math.max(0, Math.min(1, (dust - 0.55) / 0.15));
				double a = k * 2.1 * (1 - lane * 0.55);
				add(img, x, y, col, a);
			}
		stars(img, rnd, 420, H, 0.9f);
		sparkle(img, 96, 98, 14, 0xFFF4E0);
		sparkle(img, 40, 180, 9, 0xD4E6FF);
		sparkle(img, 128, 210, 7, 0xFFE0F2);
		sparkle(img, 30, 40, 6, 0xFFFFFF);
	}

	static void saturn(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(6);
		vgrad(g, 0, H, new float[] {0f, 1f}, new Color[] {c(0x05060F), c(0x0D1022)});
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) add(img, x, y, 0x3A2A6A, Math.pow(fbm(x * 0.02, y * 0.02, 9, 4), 3) * 0.6);
		stars(img, rnd, 300, H, 0.85f);
		double cx = 82, cy = 120, r = 40;
		double tilt = -0.32;
		// The ring behind the planet.
		ring(img, cx, cy, r, tilt, true);
		// The planet: bands and shading.
		for (int y = (int) (cy - r); y <= cy + r; y++)
			for (int x = (int) (cx - r); x <= cx + r; x++) {
				double dx = (x - cx) / r, dy = (y - cy) / r;
				double d = dx * dx + dy * dy;
				if (d > 1) continue;
				double lat = dy * Math.cos(tilt) + dx * Math.sin(tilt);
				double band = Math.sin(lat * 14 + fbm(x * 0.05, y * 0.2, 2, 3) * 2.5);
				int col = mix(0xE8CF9A, 0xC49A5C, 0.5 + band * 0.5);
				col = mix(col, 0xF5E6C4, Math.max(0, Math.sin(lat * 5)) * 0.3);
				double nz = Math.sqrt(1 - d);
				double light = Math.max(0, dx * -0.55 + dy * -0.35 + nz * 0.75);
				col = mix(0x000000, col, 0.18 + light * 0.95);
				blend(img, x, y, col, d > 0.96 ? (1 - d) / 0.04 : 1);
			}
		// The ring in front.
		ring(img, cx, cy, r, tilt, false);
		// A little moon.
		g.setPaint(new GradientPaint(126, 196, c(0xD8DCE6), 136, 206, c(0x6E7488)));
		g.fill(new Ellipse2D.Float(124, 194, 12, 12));
		sparkle(img, 30, 52, 8, 0xE8F0FF);
	}

	/** Saturn's rings, either the half behind the planet or the half in front. */
	static void ring(BufferedImage img, double cx, double cy, double r, double tilt, boolean back) {
		double cos = Math.cos(tilt), sin = Math.sin(tilt);
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				double dx = x - cx, dy = y - cy;
				double u = dx * cos + dy * sin, v = -dx * sin + dy * cos;
				double rr = Math.hypot(u / 1.0, v / 0.26);
				if (rr < r * 1.25 || rr > r * 2.05) continue;
				boolean behind = v < 0;
				if (behind != back) continue;
				if (!back && Math.hypot(dx, dy) > r) {
					// fine: in front, outside the planet disc too
				}
				if (back && Math.hypot(dx, dy) < r) continue;
				double t = (rr - r * 1.25) / (r * 0.8);
				double bands = 0.6 + 0.4 * Math.sin(t * 40) * Math.sin(t * 9 + 1);
				if (t > 0.55 && t < 0.6) bands *= 0.15; // the Cassini gap
				int col = mix(0xE9D6A8, 0xA88A60, t);
				double a = bands * (t < 0.05 ? t / 0.05 : t > 0.95 ? (1 - t) / 0.05 : 1) * 0.9;
				double shade = Math.hypot(dx, dy) < r * 1.05 && !back ? 0.85 : 1;
				blend(img, x, y, mix(0, col, shade), a);
			}
	}

	static void sakura(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(404);
		vgrad(g, 0, H, new float[] {0f, 0.5f, 1f}, new Color[] {c(0x5B6EA8), c(0xD9A4C4), c(0xFAD9DA)});
		glow(g, 98, 82, 60, c(0xFFF4F0, 110));
		g.setPaint(c(0xFFF8F2));
		g.fill(new Ellipse2D.Float(80, 64, 36, 36));
		// Distant pagoda and hills in the haze.
		ridge(g, 214, 30, 0.015, 12, c(0xB38AB8), c(0xA07CA8), 0);
		g.setPaint(c(0x7D5A8A, 210));
		for (int i = 0; i < 4; i++) {
			float w = 26 - i * 5, y = 196 - i * 12;
			Path2D roof = new Path2D.Float();
			roof.moveTo(40 - w / 2 - 4, y);
			roof.quadTo(40, y - 7, 40 + w / 2 + 4, y);
			roof.lineTo(40 + w / 2, y + 2);
			roof.lineTo(40 - w / 2, y + 2);
			roof.closePath();
			g.fill(roof);
			g.fill(new Rectangle2D.Float(40 - w / 2 + 3, y + 2, w - 6, 9));
		}
		g.fill(new Rectangle2D.Float(39.5f, 140, 1, 12));
		// Branches from the top left and the right.
		g.setPaint(c(0x2B1A22));
		branch(g, rnd, -4, 20, 0.35, 58, 7, 0);
		branch(g, rnd, 166, 150, Math.PI + 0.45, 52, 6, 0);
		// Blossoms clustered on the branch tips.
		for (double[] b : BLOSSOMS) blossom(g, rnd, b[0], b[1], b[2]);
		// Falling petals.
		for (int i = 0; i < 26; i++) petal(g, rnd.nextInt(W), rnd.nextInt(H), rnd.nextDouble() * Math.PI, 2 + rnd.nextDouble() * 1.5);
	}

	static final java.util.List<double[]> BLOSSOMS = new java.util.ArrayList<>();

	static void branch(Graphics2D g, Random rnd, double x, double y, double ang, double len, double width, int depth) {
		double ex = x + Math.cos(ang) * len, ey = y + Math.sin(ang) * len;
		double mx = (x + ex) / 2 + Math.sin(ang) * len * 0.12, my = (y + ey) / 2 - Math.cos(ang) * len * 0.12;
		g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		Path2D p = new Path2D.Double();
		p.moveTo(x, y);
		p.quadTo(mx, my, ex, ey);
		g.setPaint(c(0x2B1A22));
		g.draw(p);
		if (depth >= 4 || len < 10) {
			BLOSSOMS.add(new double[] {ex, ey, 7 + rnd.nextDouble() * 5});
			return;
		}
		if (depth >= 2) BLOSSOMS.add(new double[] {mx, my, 5 + rnd.nextDouble() * 4});
		int kids = 2 + (rnd.nextInt(3) == 0 ? 1 : 0);
		for (int i = 0; i < kids; i++) {
			double na = ang + (rnd.nextDouble() - 0.5) * 1.3 + (i - (kids - 1) / 2.0) * 0.45;
			branch(g, rnd, ex, ey, na, len * (0.6 + rnd.nextDouble() * 0.2), Math.max(1, width * 0.65), depth + 1);
		}
	}

	static void blossom(Graphics2D g, Random rnd, double cx, double cy, double r) {
		int n = (int) (r * 1.4);
		for (int i = 0; i < n; i++) {
			double a = rnd.nextDouble() * Math.PI * 2, d = rnd.nextDouble() * r;
			double x = cx + Math.cos(a) * d, y = cy + Math.sin(a) * d;
			double s = 2.2 + rnd.nextDouble() * 1.6;
			int base = rnd.nextInt(3) == 0 ? 0xFFFFFF : rnd.nextBoolean() ? 0xFFC2D8 : 0xF7A1C2;
			for (int k = 0; k < 5; k++) {
				double pa = k * Math.PI * 2 / 5 + a;
				g.setPaint(c(base, 235));
				g.fill(new Ellipse2D.Double(x + Math.cos(pa) * s * 0.7 - s * 0.55, y + Math.sin(pa) * s * 0.7 - s * 0.55, s * 1.1, s * 1.1));
			}
			g.setPaint(c(0xE0577F));
			g.fill(new Ellipse2D.Double(x - 0.8, y - 0.8, 1.6, 1.6));
		}
	}

	static void petal(Graphics2D g, double x, double y, double ang, double s) {
		java.awt.geom.AffineTransform old = g.getTransform();
		g.translate(x, y);
		g.rotate(ang);
		g.setPaint(c(0xFFC2D8, 220));
		g.fill(new Ellipse2D.Double(-s, -s * 0.55, s * 2, s * 1.1));
		g.setTransform(old);
	}

	static void lighthouse(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(88);
		vgrad(g, 0, H, new float[] {0f, 0.6f, 1f}, new Color[] {c(0x0A1420), c(0x14283A), c(0x0B1A28)});
		// Storm clouds.
		for (int y = 0; y < 150; y++)
			for (int x = 0; x < W; x++) {
				double n = fbm(x * 0.018, y * 0.03, 14, 5);
				blend(img, x, y, mix(0x1C3346, 0x47667E, n), Math.max(0, n - 0.42) * 1.6);
			}
		// Moonlight through a gap.
		glow(g, 34, 40, 40, c(0xD8E8F2, 70));
		g.setPaint(c(0xEEF5FA));
		g.fill(new Ellipse2D.Float(26, 32, 16, 16));
		// Sea.
		vgrad(g, 168, H, new float[] {0f, 1f}, new Color[] {c(0x123048), c(0x06121E)});
		for (int y = 168; y < H; y++)
			for (int x = 0; x < W; x++) {
				double w = Math.sin(x * 0.12 + y * 0.9 + fbm(x * 0.05, y * 0.1, 7, 3) * 6);
				if (w > 0.82) blend(img, x, y, 0x9FC4D8, (w - 0.82) * 3 * (1 - (y - 168) / 120.0) + 0.05);
			}
		// The beam, sweeping left.
		Path2D beam = new Path2D.Float();
		beam.moveTo(118, 92);
		beam.lineTo(-20, 60);
		beam.lineTo(-20, 120);
		beam.closePath();
		g.setPaint(new GradientPaint(118, 92, c(0xFFF3C4, 150), 0, 92, c(0xFFF3C4, 0)));
		g.fill(beam);
		// Rocks and the lighthouse.
		Path2D rock = new Path2D.Float();
		rock.moveTo(80, H);
		rock.lineTo(88, 200);
		rock.lineTo(100, 182);
		rock.lineTo(116, 168);
		rock.lineTo(136, 172);
		rock.lineTo(150, 186);
		rock.lineTo(160, 184);
		rock.lineTo(160, H);
		rock.closePath();
		g.setPaint(new GradientPaint(100, 170, c(0x2A3540), 140, 240, c(0x0C1218)));
		g.fill(rock);
		Path2D tower = new Path2D.Float();
		tower.moveTo(110, 172);
		tower.lineTo(113, 100);
		tower.lineTo(123, 100);
		tower.lineTo(126, 172);
		tower.closePath();
		g.setPaint(new GradientPaint(110, 0, c(0xF2F2EE), 126, 0, c(0xA9AFB5)));
		g.fill(tower);
		g.setPaint(c(0xC2283A));
		for (int i = 0; i < 3; i++) {
			float y0 = 114 + i * 20;
			float k0 = (y0 - 100) / 72f * 3, k1 = (y0 + 9 - 100) / 72f * 3;
			Path2D stripe = new Path2D.Float();
			stripe.moveTo(113 - k0, y0);
			stripe.lineTo(123 + k0, y0);
			stripe.lineTo(123 + k1, y0 + 9);
			stripe.lineTo(113 - k1, y0 + 9);
			stripe.closePath();
			g.fill(stripe);
		}
		g.setPaint(c(0x1A2028));
		g.fill(new Rectangle2D.Float(110, 98, 16, 3));
		g.fill(new Rectangle2D.Float(112, 84, 12, 3));
		Path2D cap = new Path2D.Float();
		cap.moveTo(111, 84);
		cap.lineTo(118, 76);
		cap.lineTo(125, 84);
		cap.closePath();
		g.fill(cap);
		glow(g, 118, 92, 26, c(0xFFE9A8, 200));
		g.setPaint(c(0xFFF8DC));
		g.fill(new Rectangle2D.Float(114, 87, 8, 10));
		// Rain.
		g.setStroke(new BasicStroke(0.6f));
		for (int i = 0; i < 140; i++) {
			int x = rnd.nextInt(W + 40) - 20, y = rnd.nextInt(H);
			g.setPaint(c(0xB8D0E0, 60 + rnd.nextInt(60)));
			g.draw(new java.awt.geom.Line2D.Float(x, y, x - 3, y + 8));
		}
	}

	static void dunes(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(33);
		vgrad(g, 0, 170, new float[] {0f, 0.45f, 0.8f, 1f}, new Color[] {c(0x1E1240), c(0x5A2A6E), c(0xE0745A), c(0xFFC07A)});
		stars(img, rnd, 90, 80, 0.6f);
		// Crescent moon.
		g.setPaint(c(0xFFF1D6));
		g.fill(new Ellipse2D.Float(104, 30, 22, 22));
		g.setPaint(new Color(0x2E1A50));
		g.fill(new Ellipse2D.Float(110, 27, 22, 22));
		glow(g, 112, 40, 24, c(0xFFE7C2, 50));
		// Dune layers, far to near, each with a lit face and a shadow face.
		double[][] layers = {{150, 0.012, 11, 0xC9685A, 0x7A3A5A}, {176, 0.016, 21, 0xE08A5E, 0x8E4256}, {204, 0.02, 31, 0xF2A766, 0x9C4A4E},
			{236, 0.024, 41, 0xF7BC74, 0xA85A4A}};
		for (double[] l : layers) {
			int light = (int) l[3], shadow = (int) l[4];
			double[] crest = new double[W + 1];
			for (int x = 0; x <= W; x++) crest[x] = l[0] - fbm(x * l[1], 0.3, (int) l[2], 2) * 50 + 22;
			for (int x = 0; x < W; x++) {
				// The slope tells which side faces the setting sun.
				double slope = (crest[Math.min(W, x + 8)] - crest[Math.max(0, x - 8)]) / 16.0;
				double lit = Math.max(0, Math.min(1, 0.55 - slope * 2.2));
				for (int y = (int) crest[x]; y < H; y++) {
					double depth = Math.min(1, (y - crest[x]) / 46.0);
					int col = mix(mix(shadow, light, lit), shadow, depth * 0.55);
					blend(img, x, y, col, 1);
				}
				blend(img, x, (int) crest[x], 0xFFE3B0, 0.7);
			}
		}
		// A small caravan on a far crest.
		g.setPaint(c(0x2A1630));
		for (int i = 0; i < 3; i++) camel(g, 40 + i * 9, 160 - i * 0.6);
	}

	static void camel(Graphics2D g, double x, double y) {
		g.fill(new Ellipse2D.Double(x - 3, y - 5, 6, 3));
		g.fill(new Ellipse2D.Double(x - 1.5, y - 7, 3, 3));
		g.fill(new Rectangle2D.Double(x + 2.4, y - 8, 1, 4));
		g.fill(new Rectangle2D.Double(x + 2.4, y - 8.5, 2.2, 1.2));
		g.fill(new Rectangle2D.Double(x - 2.5, y - 3, 0.8, 3));
		g.fill(new Rectangle2D.Double(x + 1.7, y - 3, 0.8, 3));
	}

	static void volcano(Graphics2D g, BufferedImage img) {
		Random rnd = new Random(666);
		vgrad(g, 0, H, new float[] {0f, 0.55f, 1f}, new Color[] {c(0x0D0507), c(0x3A0D0A), c(0x5A1608)});
		// Ash clouds lit from below.
		for (int y = 0; y < 160; y++)
			for (int x = 0; x < W; x++) {
				double n = fbm(x * 0.02, y * 0.025, 17, 5);
				double lit = Math.max(0, 1 - Math.hypot(x - 80, y - 110) / 120.0);
				int col = mix(0x241414, 0xE0581E, lit * lit);
				blend(img, x, y, col, Math.max(0, n - 0.4) * 1.7);
			}
		// The plume of fire and lava bombs.
		glow(g, 80, 104, 70, c(0xFF6A1F, 120));
		for (int i = 0; i < 70; i++) {
			double a = -Math.PI / 2 + (rnd.nextDouble() - 0.5) * 1.6;
			double d = rnd.nextDouble() * 80;
			int x = (int) (80 + Math.cos(a) * d * 0.9), y = (int) (108 + Math.sin(a) * d);
			int col = rnd.nextBoolean() ? 0xFFD04A : 0xFF7A2A;
			add(img, x, y, col, 0.9);
			add(img, x + 1, y, col, 0.5);
			add(img, x, y + 1, col, 0.4);
		}
		// The cone.
		Path2D cone = new Path2D.Float();
		cone.moveTo(-10, H);
		cone.lineTo(22, 200);
		cone.lineTo(62, 118);
		cone.lineTo(70, 112);
		cone.lineTo(90, 112);
		cone.lineTo(98, 118);
		cone.lineTo(138, 196);
		cone.lineTo(170, H);
		cone.closePath();
		g.setPaint(new GradientPaint(80, 112, c(0x2A1512), 80, H, c(0x0E0807)));
		g.fill(cone);
		// Glowing crater and lava streams.
		glow(g, 80, 114, 22, c(0xFFB040, 220));
		g.setPaint(c(0xFFD86A));
		g.fill(new Ellipse2D.Float(68, 110, 24, 5));
		lava(g, img, rnd, 76, 116, 52, 240);
		lava(g, img, rnd, 86, 116, 112, 236);
		lava(g, img, rnd, 81, 116, 86, 250);
		// Foreground rocks and a lava river.
		Path2D river = new Path2D.Float();
		river.moveTo(0, 244);
		river.curveTo(50, 236, 100, 252, 160, 240);
		river.lineTo(160, 250);
		river.curveTo(100, 260, 50, 246, 0, 254);
		river.closePath();
		g.setPaint(new GradientPaint(0, 240, c(0xFFC04A), 0, 256, c(0xE0401A)));
		g.fill(river);
	}

	static void lava(Graphics2D g, BufferedImage img, Random rnd, double x0, double y0, double x1, double y1) {
		double x = x0, y = y0;
		int steps = 90;
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			double tx = x0 + (x1 - x0) * t + Math.sin(t * 9 + x0) * 4 * t;
			double ty = y0 + (y1 - y0) * t;
			double w = 1.2 + t * 2.2;
			for (int dy = (int) -w; dy <= w; dy++)
				for (int dx = (int) -w; dx <= w; dx++) {
					double d = Math.hypot(dx, dy) / w;
					if (d > 1) continue;
					add(img, (int) (tx + dx), (int) (ty + dy), d < 0.5 ? 0xFFE07A : 0xFF6A1F, (1 - d) * 0.9);
				}
			x = tx;
			y = ty;
		}
	}
}
