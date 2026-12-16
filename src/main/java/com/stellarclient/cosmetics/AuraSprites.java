package com.stellarclient.cosmetics;

/**
 * The aura sprite sheet: every aura's little pictures (snowflakes, lights, sparkles, hearts, flames, petals,
 * runes, stars, notes) drawn here in one pixel-art style, so all the auras look like one set. Each sprite is
 * 16 x 16 with the same recipe: a pixel outline, a brighter middle, a near-white core and a two-pixel glow
 * around it. White sprites are tinted when drawn; the rest have their own colours.
 * <p>
 * Plain Java (no game classes), so the shop icons and the launcher pictures use the exact same pixels.
 */
public final class AuraSprites {
	public static final int CELL = 16, COLS = 8, ROWS = 4;
	public static final int WIDTH = CELL * COLS, HEIGHT = CELL * ROWS;

	public static final int SPARK = 0, ORB = 1, SNOWFLAKE = 2, BULB = 3, HEART = 4;
	/** Four frames each. */
	public static final int FLAME = 5, SOUL_FLAME = 9;
	public static final int PETAL = 13, PETAL_2 = 14;
	/** Four different runes. */
	public static final int RUNE = 15;
	public static final int STAR = 19, NOTE = 20, NOTES = 21, DOT = 22, FLAKE = 23, TINSEL = 24;

	private static int[] atlas;

	private AuraSprites() {
	}

	/** The sheet as ARGB pixels, WIDTH x HEIGHT (built once). */
	public static synchronized int[] atlas() {
		if (atlas == null) atlas = build();
		return atlas;
	}

	/** One sprite's ARGB pixel at x, y (0..15). */
	public static int pixel(int sprite, int x, int y) {
		int col = sprite % COLS, row = sprite / COLS;
		return atlas()[(row * CELL + y) * WIDTH + col * CELL + x];
	}

	@FunctionalInterface
	interface Shape {
		/** Whether the point (x right, y down, 0..16) is inside. */
		boolean in(double x, double y);
	}

	/** Outline, middle, core and glow colours. */
	record Palette(int edge, int mid, int core, int glow) {
	}

	static final Palette WHITE = new Palette(0xFFD9DCE6, 0xFFF1F2F7, 0xFFFFFFFF, 0xFFFFFFFF);

	private static int[] build() {
		int[] px = new int[WIDTH * HEIGHT];
		draw(px, SPARK, (x, y) -> Math.sqrt(Math.abs(x - 8)) + Math.sqrt(Math.abs(y - 8)) <= 2.72, WHITE);
		draw(px, ORB, (x, y) -> Math.hypot(x - 8, y - 8) <= 4.4, WHITE);
		draw(px, SNOWFLAKE, snowflake(6.6, true), new Palette(0xFFA9DDF7, 0xFFE4F6FF, 0xFFFFFFFF, 0xFFBFE9FF));
		draw(px, FLAKE, snowflake(4.6, false), new Palette(0xFFB8E4FA, 0xFFEFF9FF, 0xFFFFFFFF, 0xFFBFE9FF));
		draw(px, BULB, (x, y) -> sq((x - 8) / 3.5) + sq((y - 9.8) / 4.4) <= 1 || x >= 6 && x <= 10 && y >= 3.2 && y <= 6, WHITE);
		// the bulb's screw cap stays grey (tinting only darkens it)
		for (int y = 3; y <= 5; y++) for (int x = 6; x <= 9; x++) set(px, BULB, x, y, y == 4 ? 0xFF6D6F7A : 0xFF8E909C);
		// two round lobes and a point
		draw(px, HEART, (x, y) -> Math.hypot(x - 5.3, y - 6.3) <= 3.1 || Math.hypot(x - 10.7, y - 6.3) <= 3.1
			|| y >= 6.3 && y <= 13.8 && Math.abs(x - 8) <= 5.75 * (13.8 - y) / 7.5, new Palette(0xFFE0245E, 0xFFFF5C8D, 0xFFFFC2D6, 0xFFFF7AA8));
		for (int f = 0; f < 4; f++) {
			draw(px, FLAME + f, flame(f), new Palette(0xFFE2421C, 0xFFFF9A2B, 0xFFFFF0B3, 0xFFFF7A1F));
			draw(px, SOUL_FLAME + f, flame(f + 2), new Palette(0xFF1F6BFF, 0xFF3FD6FF, 0xFFE6FFFF, 0xFF34C8FF));
		}
		draw(px, PETAL, petal(0.55), new Palette(0xFFE7759F, 0xFFF7A8C6, 0xFFFFE3EE, 0xFFFFB3CF));
		draw(px, PETAL_2, petal(-0.9), new Palette(0xFFE7759F, 0xFFF7A8C6, 0xFFFFE3EE, 0xFFFFB3CF));
		double[][][] runes = {
			{{5, 3, 5, 13}, {5, 3, 11, 6}, {5, 8, 11, 6}, {5, 8, 11, 13}},
			{{4, 3, 12, 3}, {8, 3, 8, 13}, {4, 13, 12, 13}, {5, 8, 11, 8}},
			{{4, 3, 12, 13}, {12, 3, 4, 13}, {8, 3, 8, 6}, {8, 10, 8, 13}},
			{{8, 3, 8, 13}, {8, 3, 4, 7}, {8, 3, 12, 7}, {5, 11, 11, 11}},
		};
		for (int i = 0; i < 4; i++) draw(px, RUNE + i, strokes(runes[i], 0.85), WHITE);
		draw(px, STAR, (x, y) -> {
			double dx = x - 8, dy = y - 8.4, r = Math.hypot(dx, dy), a = Math.atan2(dy, dx) + Math.PI / 2;
			double k = Math.abs(Math.cos(2.5 * a));
			return r <= 3.0 + 4.0 * Math.pow(k, 2.2);
		}, WHITE);
		draw(px, NOTE, (x, y) -> rotEllipse(x, y, 6.2, 11.6, 2.6, 1.9, -0.35) || x >= 7.8 && x <= 9.0 && y >= 3 && y <= 11.6
			|| segment(x, y, 8.4, 3.4, 11.6, 6.6) <= 0.8, WHITE);
		draw(px, NOTES, (x, y) -> rotEllipse(x, y, 4.6, 12.0, 2.2, 1.6, -0.35) || rotEllipse(x, y, 10.8, 11.0, 2.2, 1.6, -0.35)
			|| x >= 6.0 && x <= 7.0 && y >= 4.2 && y <= 12 || x >= 12.2 && x <= 13.2 && y >= 3.2 && y <= 11
			|| segment(x, y, 6.5, 4.4, 12.7, 3.4) <= 0.95, WHITE);
		draw(px, DOT, (x, y) -> Math.hypot(x - 8, y - 8) <= 1.7, WHITE);
		draw(px, TINSEL, (x, y) -> Math.abs(x - 8) / 3.0 + Math.abs(y - 8) / 6.0 <= 1, WHITE);
		return px;
	}

	static Shape snowflake(double len, boolean branches) {
		java.util.List<double[]> segs = new java.util.ArrayList<>();
		for (int k = 0; k < 6; k++) {
			double a = k * Math.PI / 3;
			double ex = 8 + Math.cos(a) * len, ey = 8 + Math.sin(a) * len;
			segs.add(new double[] {8, 8, ex, ey});
			if (branches) {
				double bx = 8 + Math.cos(a) * len * 0.6, by = 8 + Math.sin(a) * len * 0.6;
				for (int s = -1; s <= 1; s += 2) {
					double b = a + s * 0.75;
					segs.add(new double[] {bx, by, bx + Math.cos(b) * 2.2, by + Math.sin(b) * 2.2});
				}
			}
		}
		return strokes(segs.toArray(new double[0][]), 0.6);
	}

	static Shape strokes(double[][] segs, double half) {
		return (x, y) -> {
			for (double[] s : segs) if (segment(x, y, s[0], s[1], s[2], s[3]) <= half) return true;
			return false;
		};
	}

	/** A teardrop flame; the frame sways the tip and changes its height. */
	static Shape flame(int frame) {
		double[] sway = {0.0, 1.2, 0.3, -1.0, 0.6, -0.4};
		double[] tipY = {2.2, 3.0, 2.0, 2.8, 2.4, 3.2};
		double sw = sway[frame % sway.length], ty = tipY[frame % tipY.length];
		double cy = 11.2, r = 3.7;
		return (x, y) -> {
			if (Math.hypot(x - 8, y - cy) <= r) return true;
			if (y < ty || y > cy) return false;
			double f = (y - ty) / (cy - ty);
			double half = r * Math.pow(f, 0.85);
			double mid = 8 + sw * (1 - f) * (1 - f);
			return Math.abs(x - mid) <= half;
		};
	}

	static Shape petal(double angle) {
		return (x, y) -> rotEllipse(x, y, 8, 8, 5.0, 2.9, angle)
			&& Math.hypot(x - (8 + Math.cos(angle) * 5.0), y - (8 + Math.sin(angle) * 5.0)) > 1.4;
	}

	static boolean rotEllipse(double x, double y, double cx, double cy, double rx, double ry, double a) {
		double dx = x - cx, dy = y - cy;
		double u = dx * Math.cos(a) + dy * Math.sin(a), v = -dx * Math.sin(a) + dy * Math.cos(a);
		return sq(u / rx) + sq(v / ry) <= 1;
	}

	static double segment(double px, double py, double ax, double ay, double bx, double by) {
		double dx = bx - ax, dy = by - ay;
		double t = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy);
		t = Math.max(0, Math.min(1, t));
		return Math.hypot(ax + dx * t - px, ay + dy * t - py);
	}

	static double sq(double d) {
		return d * d;
	}

	/**
	 * Draws a shape into its cell: pixels at least half covered are the body (outline, middle, core by how
	 * deep inside they are), and the pixels around it glow.
	 */
	private static void draw(int[] px, int sprite, Shape shape, Palette p) {
		boolean[] body = new boolean[CELL * CELL];
		for (int y = 0; y < CELL; y++)
			for (int x = 0; x < CELL; x++) {
				int hits = 0;
				for (int sy = 0; sy < 4; sy++)
					for (int sx = 0; sx < 4; sx++) if (shape.in(x + (sx + 0.5) / 4, y + (sy + 0.5) / 4)) hits++;
				body[y * CELL + x] = hits >= 8;
			}
		int[] inner = distance(body, true), outer = distance(body, false);
		for (int y = 0; y < CELL; y++)
			for (int x = 0; x < CELL; x++) {
				int i = y * CELL + x;
				int c;
				if (body[i]) {
					c = inner[i] <= 1 ? p.edge : inner[i] == 2 ? p.mid : p.core;
				} else if (outer[i] == 1) {
					c = (0x70 << 24) | (p.glow & 0xFFFFFF);
				} else if (outer[i] == 2) {
					c = (0x26 << 24) | (p.glow & 0xFFFFFF);
				} else {
					c = 0;
				}
				set(px, sprite, x, y, c);
			}
	}

	/** Steps (8 directions) from each pixel to the nearest pixel that isn't {@code from}'s kind. */
	private static int[] distance(boolean[] body, boolean from) {
		int[] d = new int[CELL * CELL];
		for (int i = 0; i < d.length; i++) d[i] = body[i] == from ? 99 : 0;
		for (int pass = 0; pass < 6; pass++) {
			for (int y = 0; y < CELL; y++)
				for (int x = 0; x < CELL; x++) {
					int i = y * CELL + x;
					if (d[i] == 0) continue;
					int best = d[i];
					for (int dy = -1; dy <= 1; dy++)
						for (int dx = -1; dx <= 1; dx++) {
							int nx = x + dx, ny = y + dy;
							int n = nx < 0 || ny < 0 || nx >= CELL || ny >= CELL ? (from ? 0 : 99) : d[ny * CELL + nx];
							best = Math.min(best, n + 1);
						}
					d[i] = best;
				}
		}
		return d;
	}

	private static void set(int[] px, int sprite, int x, int y, int argb) {
		int col = sprite % COLS, row = sprite / COLS;
		px[(row * CELL + y) * WIDTH + col * CELL + x] = argb;
	}
}
