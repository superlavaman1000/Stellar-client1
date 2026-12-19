package com.stellarclient.cosmetics.trim;

/**
 * Stellar's own armor trim patterns, drawn straight onto the armor texture's layout (64 x 32: helmet at the
 * top left, chestplate and arms in the middle, legs at the bottom left). A pattern only says which pixels of
 * each plate carry trim and how bright; the armor's own shape masks it, so it fits every armor material.
 * Plain Java, no game classes.
 */
public final class TrimPatterns {
	public static final int W = 64, H = 32;
	public static final int HEAD = 0, BODY = 1, ARM = 2, LEG = 3;
	public static final int TOP = 0, BOTTOM = 1, OUTER = 2, FRONT = 3, INNER = 4, BACK = 5;

	/** Each plate's place in the texture: x, y, w, h, part, face. */
	private static final int[][] FACES = {
		{8, 0, 8, 8, HEAD, TOP}, {16, 0, 8, 8, HEAD, BOTTOM}, {0, 8, 8, 8, HEAD, OUTER}, {8, 8, 8, 8, HEAD, FRONT}, {16, 8, 8, 8, HEAD, INNER}, {24, 8, 8, 8, HEAD, BACK},
		{40, 0, 8, 8, HEAD, TOP}, {48, 0, 8, 8, HEAD, BOTTOM}, {32, 8, 8, 8, HEAD, OUTER}, {40, 8, 8, 8, HEAD, FRONT}, {48, 8, 8, 8, HEAD, INNER}, {56, 8, 8, 8, HEAD, BACK},
		{20, 16, 8, 4, BODY, TOP}, {28, 16, 8, 4, BODY, BOTTOM}, {16, 20, 4, 12, BODY, OUTER}, {20, 20, 8, 12, BODY, FRONT}, {28, 20, 4, 12, BODY, INNER}, {32, 20, 8, 12, BODY, BACK},
		{44, 16, 4, 4, ARM, TOP}, {48, 16, 4, 4, ARM, BOTTOM}, {40, 20, 4, 12, ARM, OUTER}, {44, 20, 4, 12, ARM, FRONT}, {48, 20, 4, 12, ARM, INNER}, {52, 20, 4, 12, ARM, BACK},
		{4, 16, 4, 4, LEG, TOP}, {8, 16, 4, 4, LEG, BOTTOM}, {0, 20, 4, 12, LEG, OUTER}, {4, 20, 4, 12, LEG, FRONT}, {8, 20, 4, 12, LEG, INNER}, {12, 20, 4, 12, LEG, BACK}};

	public static final String[] IDS = {"TRIM_EDGELINE", "TRIM_CHEVRON", "TRIM_FANG", "TRIM_IVY", "TRIM_CIRCUIT", "TRIM_RUNIC", "TRIM_CONSTELLATION", "TRIM_REGAL",
		// the Winter Festival trims (see Festive)
		"TRIM_CANDY_CANE", "TRIM_SNOWFLAKE", "TRIM_HOLLY", "TRIM_ICING", "TRIM_RIBBON", "TRIM_FAIRY_LIGHTS"};

	/**
	 * The colour a painted pixel takes: TINT is the colour you picked for the trim; the others are fixed, for
	 * festive trims whose look needs a colour of its own (a candy cane's white, a holly berry's red). A painted
	 * value holds the colour in its high bits and the shade (1 to 8) in its low four.
	 */
	public static final int TINT = 0, SNOW = 1, RED = 2, GREEN = 3, GOLD = 4, BLUE = 5;

	/** The colour (TINT, SNOW, ...) of a painted value. */
	public static int family(int value) {
		return value >> 4;
	}

	/** The shade (1 to 8) of a painted value. */
	public static int shadeOf(int value) {
		return value & 15;
	}

	/** How many frames a pattern's animation has (1: it stands still). */
	public static int frames(int pattern) {
		return pattern == index("TRIM_FAIRY_LIGHTS") ? Festive.TWINKLE_FRAMES : 1;
	}

	private TrimPatterns() {
	}

	public static int index(String id) {
		for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i;
		return -1;
	}

	/** The first festive pattern's index; they are painted by Festive. */
	private static final int FESTIVE = 8;

	static int hash(int x, int y, int seed) {
		int h = x * 374761393 + y * 668265263 + seed * 1274126177;
		h = (h ^ (h >>> 13)) * 1274126177;
		return (h ^ (h >>> 16)) & 0xFFFF;
	}

	/** Paints a pattern standing still (an animated one with every light lit); see the other paint. */
	public static byte[] paint(int pattern, boolean[] mask) {
		return paint(pattern, mask, -1);
	}

	/**
	 * Paints a pattern for one armor layer at one frame of its animation (see frames). mask says where the armor
	 * is (W x H); the result holds a painted value (a colour and a shade 1 to 8, dark to light, see family and
	 * shadeOf) where there is trim and 0 elsewhere.
	 */
	public static byte[] paint(int pattern, boolean[] mask, int frame) {
		byte[] out = new byte[W * H];
		for (int[] f : FACES) {
			// The armor's reach on this plate: trim follows the armor, not the whole plate (boots are short).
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
			int w = x1 - x0 + 1, h = y1 - y0 + 1;
			for (int y = y0; y <= y1; y++) {
				for (int x = x0; x <= x1; x++) {
					int i = (f[1] + y) * W + f[0] + x;
					if (!mask[i]) continue;
					// on the rim: next to a pixel with no armor, or at the plate's border
					// and on a hem: the armor's top or bottom edge there (a thinner line than the whole rim)
					boolean rim = false, hem = false;
					for (int k = 0; k < 4; k++) {
						int nx = x + (k == 0 ? 1 : k == 1 ? -1 : 0), ny = y + (k == 2 ? 1 : k == 3 ? -1 : 0);
						if (nx < 0 || ny < 0 || nx >= f[2] || ny >= f[3] || !mask[(f[1] + ny) * W + f[0] + nx]) {
							rim = true;
							if (k >= 2) hem = true;
						}
					}
					int v = pattern >= FESTIVE ? Festive.shade(pattern - FESTIVE, f[4], f[5], x - x0, y - y0, w, h, rim, hem, frame)
						: shade(pattern, f[4], f[5], x - x0, y - y0, w, h, rim, hem);
					if (v <= 0) continue;
					int s = shadeOf(v);
					// lit from above: a touch lighter at the top of a plate, darker at its foot and on the back
					if (y - y0 < h / 3) s++;
					else if (y - y0 >= h - h / 4) s--;
					if (f[5] == BACK || f[5] == INNER || f[5] == BOTTOM) s--;
					out[i] = (byte) (family(v) << 4 | Math.max(1, Math.min(8, s)));
				}
			}
		}
		return out;
	}

	/** The shade (1 to 8, 0 for none) of a pattern at a pixel of a plate w x h; the pixel is on the armor. */
	private static int shade(int pattern, int part, int face, int x, int y, int w, int h, boolean rim, boolean hem) {
		boolean side = face == OUTER || face == FRONT || face == INNER || face == BACK;
		int cx2 = 2 * x - (w - 1); // twice the distance from the plate's centre line
		int ax = Math.abs(cx2) / 2;
		switch (pattern) {
			case 0: // Edgeline: a line along the top and bottom edge of every plate, a ring on the crown
				return side ? (hem ? 6 : 0) : part == HEAD && face == TOP && rim ? 5 : 0;
			case 1: { // Chevron: stacked V stripes pointing down
				if (!side) return 0;
				int v = y - ax + 60;
				return v % 5 == 0 ? 7 : v % 5 == 1 ? 4 : 0;
			}
			case 2: { // Fang: teeth biting in from the top and bottom of each plate
				if (!side) return (x + y) % 2 == 0 && rim ? 5 : 0;
				int tooth = x % 3 == 1 ? 2 : 1;
				if (y < tooth) return y == tooth - 1 && tooth == 2 ? 7 : 6;
				if (h - 1 - y < tooth && h > 4) return 5;
				return 0;
			}
			case 3: { // Ivy: a vine winding up each plate, a leaf every few pixels
				if (!side) return 0;
				int sway = w >= 8 ? new int[] {0, 1, 2, 2, 1, 0, -1, -2, -2, -1}[y % 10] : new int[] {0, 1, 1, 0, 0, -1, -1, 0}[y % 8];
				int vine = (w - 1) / 2 + sway;
				if (x == vine) return 5;
				if (y % 3 == 1 && (x == vine + ((y / 3) % 2 == 0 ? 1 : -1))) return 7;
				if (w >= 8 && y % 6 == 4 && x == vine + ((y / 6) % 2 == 0 ? -2 : 2)) return 6;
				return 0;
			}
			case 4: { // Circuit: traces with right-angle turns and bright solder points
				if (!side) return rim && (x + y) % 3 == 0 ? 5 : 0;
				int cell = hash(x / 3, y / 4 + part * 7, 3 + face);
				boolean vert = x % 3 == 1 && (cell & 3) != 0;
				boolean horiz = y % 4 == 2 && (cell & 12) != 0;
				if (vert && horiz) return 8;
				if (vert || horiz) return 5;
				return 0;
			}
			case 5: { // Runic: a band of glyphs between two lines
				if (!side) return 0;
				int mid = part == HEAD ? Math.min(h - 3, 2) : part == LEG ? h - 4 : h / 2 - 2;
				int by = y - mid;
				if (by == -2 || by == 4) return 4;
				if (by < 0 || by > 2) return 0;
				int glyph = hash(x / 2, part * 5 + face, 9);
				return ((glyph >> (by * 2 + x % 2)) & 1) == 1 ? 7 : 0;
			}
			case 6: // Constellation: bright stars joined by faint lines, a drawn one down the legs
				return Constellation.shade(part, face, x, y, w, h, rim, hem);
			default: { // Regal: a fine border, a dotted inner line, and a diamond on the chest and brow
				if (!side) return part == HEAD && face == TOP && rim ? 6 : 0;
				if (hem) return 6;
				if (w >= 8 && (part == BODY || part == HEAD) && (face == FRONT || face == BACK)) {
					int cy = part == HEAD ? h / 2 - 1 : h / 2 - 1;
					int d = ax + Math.abs(y - cy);
					if (d == 0) return 8;
					if (d == 2) return 7;
				}
				boolean inner = y == 1 || y == h - 2;
				return inner && x % 2 == 0 ? 4 : 0;
			}
		}
	}
}
