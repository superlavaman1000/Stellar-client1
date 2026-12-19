package com.stellarclient.cosmetics.trim;

import static com.stellarclient.cosmetics.trim.TrimPatterns.BACK;
import static com.stellarclient.cosmetics.trim.TrimPatterns.BOTTOM;
import static com.stellarclient.cosmetics.trim.TrimPatterns.FRONT;
import static com.stellarclient.cosmetics.trim.TrimPatterns.H;
import static com.stellarclient.cosmetics.trim.TrimPatterns.INNER;
import static com.stellarclient.cosmetics.trim.TrimPatterns.LEG;
import static com.stellarclient.cosmetics.trim.TrimPatterns.OUTER;
import static com.stellarclient.cosmetics.trim.TrimPatterns.W;
import static com.stellarclient.cosmetics.trim.TrimPatterns.hash;

/**
 * The Constellation trim, painted at S pixels to the armor texel so its stars and lines can be finer than the
 * armor's own pixels. Every plate carries a scatter of stars (the bright ones with a twinkle of light rays)
 * over faint streaks of starlight and specks of distant stars. The fronts and outsides of the legs carry
 * whole figures joined by lines: a hunter with his belt and sword down each leg, a cluster of seven stars on
 * each boot, a W of five across the toes, a dipper down the outside of the leggings and a lyre on the boots.
 * Plain Java, no game classes.
 */
final class Constellation {
	static final int S = 4;

	private Constellation() {
	}

	/**
	 * A figure drawn on a plate: stars {x, y, size} on a grid 16 wide and {@code tall} high (stretched to the
	 * plate), size 0 a speck to 3 a bright star with rays, and the lines between them by star index.
	 */
	private record Figure(int tall, int[][] stars, int[][] lines) {
	}

	/** Down the front of the leggings: the hunter (shoulders, belt, sword, feet, raised club); the lower part hides under boots. */
	private static final Figure HUNTER = new Figure(36,
		new int[][] {{8, 4, 1}, {3, 8, 3}, {13, 9, 2}, {6, 14, 2}, {8, 13, 2}, {10, 12, 2}, {8, 16, 0}, {8, 18, 1}, {8, 20, 0}, {4, 21, 2}, {12, 21, 3},
			{1, 4, 1}, {14, 5, 0}, {5, 28, 1}, {11, 31, 2}, {8, 34, 0}},
		new int[][] {{0, 1}, {0, 2}, {1, 3}, {2, 5}, {3, 4}, {4, 5}, {3, 9}, {5, 10}, {1, 11}, {2, 12}, {6, 7}, {7, 8}, {13, 14}, {14, 15}});

	/** The front of the boots: a cluster of seven at the top, and a W of five bright stars across the toes. */
	private static final Figure CLUSTER_AND_W = new Figure(24,
		new int[][] {{6, 4, 1}, {8, 3, 0}, {9, 5, 1}, {7, 7, 0}, {10, 7, 0}, {5, 6, 0}, {8, 6, 0},
			{1, 13, 3}, {4, 19, 2}, {8, 14, 2}, {11, 20, 2}, {14, 12, 3}},
		new int[][] {{7, 8}, {8, 9}, {9, 10}, {10, 11}});

	/** Down the outside of the leggings: a dipper, its bowl at the top and its handle bending down. */
	private static final Figure DIPPER = new Figure(36,
		new int[][] {{4, 4, 2}, {12, 5, 2}, {12, 11, 2}, {4, 10, 2}, {5, 15, 1}, {8, 18, 2}, {7, 22, 3}, {9, 29, 1}, {5, 33, 0}},
		new int[][] {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {3, 4}, {4, 5}, {5, 6}, {7, 8}});

	/** The outside of the boots: a lyre, a bright star over a small parallelogram. */
	private static final Figure LYRE = new Figure(24,
		new int[][] {{4, 4, 3}, {8, 9, 1}, {12, 10, 1}, {11, 17, 1}, {7, 16, 1}, {13, 3, 0}},
		new int[][] {{0, 1}, {0, 2}, {1, 2}, {2, 3}, {3, 4}, {4, 1}});

	/** The figure for a plate, or null for the scattered stars. Boots are the leg plates that start low down. */
	private static Figure figure(int part, int face, int top) {
		if (part != LEG) return null;
		boolean boot = top > 2;
		if (face == FRONT) return boot ? CLUSTER_AND_W : HUNTER;
		if (face == OUTER) return boot ? LYRE : DIPPER;
		return null;
	}

	static byte[] paint(boolean[] mask, int[][] faces) {
		int ow = W * S;
		byte[] out = new byte[ow * H * S];
		for (int[] f : faces) {
			int face = f[5], part = f[4];
			if (face == BOTTOM) continue;
			// The armor's reach on this plate, in texels.
			int x0 = f[2], x1 = -1, y0 = f[3], y1 = -1;
			for (int y = 0; y < f[3]; y++) {
				for (int x = 0; x < f[2]; x++) {
					if (!mask[(f[1] + y) * W + f[0] + x]) continue;
					x0 = Math.min(x0, x);
					x1 = Math.max(x1, x);
					y0 = Math.min(y0, y);
					y1 = Math.max(y1, y);
				}
			}
			if (x1 < 0) continue;
			int w = x1 - x0 + 1, h = y1 - y0 + 1, pw = w * S, ph = h * S;
			byte[] plate = new byte[pw * ph];
			Figure fig = figure(part, face, y0);
			if (fig != null) draw(plate, pw, ph, fig);
			else scatter(plate, pw, ph, w, h, part, face);
			dust(plate, pw, ph, part, face, fig != null);
			for (int py = 0; py < ph; py++) {
				for (int px = 0; px < pw; px++) {
					int s = plate[py * pw + px];
					if (s <= 0) continue;
					int tx = f[0] + x0 + px / S, ty = f[1] + y0 + py / S;
					if (!mask[ty * W + tx]) continue;
					// lit from above: a touch lighter at the top of a plate, darker at its foot and on the back
					if (py < ph / 3) s++;
					else if (py >= ph - ph / 4) s--;
					if (face == BACK || face == INNER) s--;
					out[((f[1] + y0) * S + py) * ow + (f[0] + x0) * S + px] = (byte) Math.max(1, Math.min(8, s));
				}
			}
		}
		return out;
	}

	private static void put(byte[] plate, int pw, int ph, int x, int y, int shade) {
		if (x < 0 || y < 0 || x >= pw || y >= ph) return;
		if (plate[y * pw + x] < shade) plate[y * pw + x] = (byte) shade;
	}

	/**
	 * A star centred on a pixel: 0 a speck, 1 a small star, 2 a star with a soft edge, 3 a bright star with
	 * rays of light (the twinkle) out along both axes.
	 */
	private static void star(byte[] plate, int pw, int ph, int x, int y, int size) {
		switch (size) {
			case 0 -> put(plate, pw, ph, x, y, 6);
			case 1 -> {
				put(plate, pw, ph, x, y, 8);
				for (int[] d : AXES) put(plate, pw, ph, x + d[0], y + d[1], 3);
			}
			case 2 -> {
				put(plate, pw, ph, x, y, 8);
				for (int[] d : AXES) put(plate, pw, ph, x + d[0], y + d[1], 6);
			}
			default -> {
				put(plate, pw, ph, x, y, 8);
				for (int[] d : AXES) {
					put(plate, pw, ph, x + d[0], y + d[1], 7);
					put(plate, pw, ph, x + 2 * d[0], y + 2 * d[1], 5);
					put(plate, pw, ph, x + 3 * d[0], y + 3 * d[1], 3);
				}
				for (int[] d : DIAGONALS) put(plate, pw, ph, x + d[0], y + d[1], 3);
			}
		}
	}

	private static final int[][] AXES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
	private static final int[][] DIAGONALS = {{1, 1}, {-1, 1}, {1, -1}, {-1, -1}};

	/** A figure: its lines first (stopping short of each star, as on a star chart), then its stars over them. */
	private static void draw(byte[] plate, int pw, int ph, Figure fig) {
		double sx = (pw - 1) / 15.0, sy = (ph - 1) / (double) (fig.tall() - 1);
		int[][] at = new int[fig.stars().length][];
		for (int i = 0; i < at.length; i++) {
			int[] s = fig.stars()[i];
			at[i] = new int[] {(int) Math.round(s[0] * sx), (int) Math.round(s[1] * sy), s[2]};
		}
		for (int[] l : fig.lines()) {
			int[] a = at[l[0]], b = at[l[1]];
			double len = Math.hypot(b[0] - a[0], b[1] - a[1]);
			double gapA = a[2] >= 2 ? 2.2 : 1.6, gapB = b[2] >= 2 ? 2.2 : 1.6;
			for (double d = gapA; d <= len - gapB; d += 0.25) {
				double t = d / len;
				put(plate, pw, ph, (int) Math.round(a[0] + (b[0] - a[0]) * t), (int) Math.round(a[1] + (b[1] - a[1]) * t), 4);
			}
		}
		for (int[] s : at) star(plate, pw, ph, s[0], s[1], s[2]);
	}

	/**
	 * The scattered stars on every other plate: one star in some 3 x 3 texel cells, the brighter ones with
	 * rays, over faint diagonal streaks of starlight.
	 */
	private static void scatter(byte[] plate, int pw, int ph, int w, int h, int part, int face) {
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int gx = x / 3, gy = y / 3;
				int cell = hash(gx, gy + part * 11, 21 + face);
				if ((x + y) % 5 == 0 && (cell & 0x800) != 0) {
					// a fine streak through the texel, joining the next one along the diagonal
					for (int i = 0; i < S; i++) put(plate, pw, ph, x * S + i, y * S + S - 1 - i, 4);
				}
			}
		}
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int gx = x / 3, gy = y / 3;
				int cell = hash(gx, gy + part * 11, 21 + face);
				int sx = gx * 3 + cell % 3, sy = gy * 3 + (cell / 3) % 3;
				boolean lit = (cell & 0x300) != 0 && (cell & 0x3000) != 0;
				if (!lit || x != sx || y != sy) continue;
				// a whole-texel star, as bold as the armor's own pixels: a 2 x 2 core in the texel's middle
				boolean bright = (cell & 0x400) != 0;
				int cx = x * S + 1, cy = y * S + 1;
				for (int k = 0; k < 4; k++) star(plate, pw, ph, cx + (k & 1), cy + (k >> 1), bright ? 3 : 2);
			}
		}
	}

	/** Specks of faint, far-off stars between the others (fewer around a figure, so it stays clear). */
	private static void dust(byte[] plate, int pw, int ph, int part, int face, boolean figure) {
		int every = figure ? 70 : 48;
		for (int y = 0; y < ph; y++) {
			for (int x = 0; x < pw; x++) {
				int r = hash(x, y + part * 97, 300 + face);
				if (r % every != 0) continue;
				// not right beside another star
				boolean near = false;
				for (int dy = -1; dy <= 1 && !near; dy++)
					for (int dx = -1; dx <= 1; dx++)
						if (x + dx >= 0 && y + dy >= 0 && x + dx < pw && y + dy < ph && plate[(y + dy) * pw + x + dx] >= 4) near = true;
				if (!near) put(plate, pw, ph, x, y, (r >> 8 & 3) == 0 ? 6 : 4);
			}
		}
	}
}
