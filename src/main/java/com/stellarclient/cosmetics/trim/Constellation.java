package com.stellarclient.cosmetics.trim;

import static com.stellarclient.cosmetics.trim.TrimPatterns.BOTTOM;
import static com.stellarclient.cosmetics.trim.TrimPatterns.FRONT;
import static com.stellarclient.cosmetics.trim.TrimPatterns.LEG;
import static com.stellarclient.cosmetics.trim.TrimPatterns.TOP;
import static com.stellarclient.cosmetics.trim.TrimPatterns.hash;

/**
 * The Constellation trim, drawn one pixel to the armor's pixel like every trim. Bright stars joined by faint
 * lines are scattered over every plate. The leggings and boots are hemmed at the top with a line of starlight,
 * and their fronts carry a drawn constellation: on the leggings a star at each outer edge and a line running
 * in to a bright star where the legs meet (both legs share the texture, mirrored, so the halves make a V),
 * and on the boots a four-pointed star under the hem. Plain Java, no game classes.
 */
final class Constellation {
	private Constellation() {
	}

	/**
	 * Hand-drawn fronts, 4 wide, top row first: '.' no trim, '1' to '8' a shade (dark to light), drawn for a
	 * plate this tall and cut or padded at the bottom for others.
	 */
	private static final String[] LEGGINGS_FRONT = {
		"5675",
		"....",
		"7...",
		".5..",
		"..5.",
		"...8",
		"..5.",
		".5..",
		"6..."};
	private static final String[] BOOTS_FRONT = {
		"5675",
		"....",
		".5..",
		"586.",
		".5..",
		"...6"};

	/** The shade (1 to 8, 0 for none) at a pixel of a plate w x h; see TrimPatterns. */
	static int shade(int part, int face, int x, int y, int w, int h, boolean rim, boolean hem) {
		if (face == BOTTOM) return 0;
		if (part == LEG && face == FRONT && w == 4) {
			// boots are the short leg plates (they cover only the foot)
			String[] art = h <= 7 ? BOOTS_FRONT : LEGGINGS_FRONT;
			if (y >= art.length) return 0;
			char c = art[y].charAt(x);
			return c == '.' ? 0 : c - '0';
		}
		// the leggings and boots are hemmed all round at the top, a line of starlight (as on the fronts)
		if (part == LEG && face != TOP && y == 0 && w == 4) return LEGGINGS_FRONT[0].charAt(x) - '0';
		return scatter(part, face, x, y);
	}

	/** Bright stars joined by faint lines: a star in some 3 x 3 cells, some with a soft glow, over faint diagonals. */
	private static int scatter(int part, int face, int x, int y) {
		int gx = x / 3, gy = y / 3;
		int cell = hash(gx, gy + part * 11, 21 + face);
		int sx = gx * 3 + cell % 3, sy = gy * 3 + (cell / 3) % 3;
		boolean star = (cell & 0x300) != 0 && (cell & 0x3000) != 0;
		if (star && x == sx && y == sy) return 8;
		if (star && Math.abs(x - sx) + Math.abs(y - sy) == 1 && (cell & 0x400) != 0) return 4;
		return (x + y) % 5 == 0 && (cell & 0x800) != 0 ? 3 : 0;
	}
}
