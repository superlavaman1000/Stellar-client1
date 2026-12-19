package com.stellarclient.cosmetics.trim;

import static com.stellarclient.cosmetics.trim.TrimPatterns.ARM;
import static com.stellarclient.cosmetics.trim.TrimPatterns.BACK;
import static com.stellarclient.cosmetics.trim.TrimPatterns.BLUE;
import static com.stellarclient.cosmetics.trim.TrimPatterns.BODY;
import static com.stellarclient.cosmetics.trim.TrimPatterns.FRONT;
import static com.stellarclient.cosmetics.trim.TrimPatterns.GOLD;
import static com.stellarclient.cosmetics.trim.TrimPatterns.GREEN;
import static com.stellarclient.cosmetics.trim.TrimPatterns.HEAD;
import static com.stellarclient.cosmetics.trim.TrimPatterns.INNER;
import static com.stellarclient.cosmetics.trim.TrimPatterns.LEG;
import static com.stellarclient.cosmetics.trim.TrimPatterns.OUTER;
import static com.stellarclient.cosmetics.trim.TrimPatterns.RED;
import static com.stellarclient.cosmetics.trim.TrimPatterns.SNOW;
import static com.stellarclient.cosmetics.trim.TrimPatterns.TINT;
import static com.stellarclient.cosmetics.trim.TrimPatterns.TOP;

/**
 * The Winter Festival trims, drawn one pixel to the armor's pixel like every trim. Each has a part in the colour
 * you pick (TINT); where the look needs a colour of its own, that part is fixed: a candy cane's white stripes,
 * holly berries, gingerbread buttons and the bulbs of the fairy lights. Plain Java, no game classes.
 *
 * <p>Hand-drawn plates are strings, top row first: '.' nothing, '1' to '8' the picked colour at that shade
 * (dark to light), and letters for the fixed colours, shade 1 to 8 in order: 'A'-'H' snow white, 'I'-'P' red,
 * 'Q'-'X' green, 'a'-'h' gold, 'i'-'p' blue.
 */
final class Festive {
	static final int CANDY_CANE = 0, SNOWFLAKE = 1, HOLLY = 2, ICING = 3, RIBBON = 4, FAIRY_LIGHTS = 5;
	/** The fairy lights twinkle: one bulb in four dims, a different one each frame. */
	static final int TWINKLE_FRAMES = 4;

	private Festive() {
	}

	private static int v(int family, int shade) {
		return family << 4 | shade;
	}

	/** A hand-drawn plate's value at x, y (0 outside it). */
	private static int art(String[] rows, int x, int y) {
		if (y < 0 || y >= rows.length || x < 0 || x >= rows[y].length()) return 0;
		char c = rows[y].charAt(x);
		if (c >= '1' && c <= '8') return v(TINT, c - '0');
		if (c >= 'A' && c <= 'H') return v(SNOW, c - 'A' + 1);
		if (c >= 'I' && c <= 'P') return v(RED, c - 'I' + 1);
		if (c >= 'Q' && c <= 'X') return v(GREEN, c - 'Q' + 1);
		if (c >= 'a' && c <= 'h') return v(GOLD, c - 'a' + 1);
		if (c >= 'i' && c <= 'p') return v(BLUE, c - 'i' + 1);
		return 0;
	}

	/** A plate drawn the other way round (for backs, so they aren't the front again). */
	private static int mirrored(String[] rows, int x, int y, int w) {
		return art(rows, w - 1 - x, y);
	}

	/**
	 * The painted value (see TrimPatterns.family) of festive pattern k at a pixel of a plate w x h, or 0; the
	 * pixel is on the armor. frame is the animation frame, or -1 for still (every light lit).
	 */
	static int shade(int k, int part, int face, int x, int y, int w, int h, boolean rim, boolean hem, int frame) {
		boolean side = face == OUTER || face == FRONT || face == INNER || face == BACK;
		if (!side && !(part == HEAD && face == TOP)) return 0;
		boolean boot = part == LEG && h <= 7, chest = part == BODY && h >= 9;
		return switch (k) {
			case CANDY_CANE -> candyCane(part, face, x, y, w, h, rim, boot, chest);
			case SNOWFLAKE -> snowflake(part, face, x, y, w, h, boot, chest);
			case HOLLY -> holly(part, face, x, y, w, h, boot, chest);
			case ICING -> icing(part, face, x, y, w, h, boot, chest);
			case RIBBON -> ribbon(part, face, x, y, w, h, boot, chest);
			default -> fairyLights(part, face, x, y, w, h, boot, chest, frame);
		};
	}

	// ---------------------------------------------------------------- shared shapes

	/**
	 * How far a swag (a string hung between two hooks) has dipped at x below its hooks: a U across eight
	 * pixels on the wide plates, a shallow one across four on the narrow ones.
	 */
	private static int dip(int x, int w) {
		return w >= 8 ? new int[] {0, 1, 2, 2, 2, 2, 1, 0}[x & 7] : new int[] {0, 1, 1, 0}[x & 3];
	}

	// ---------------------------------------------------------------- Candy Cane

	/** Red (the picked colour) and white stripes, running on the slant. */
	private static int stripe(int x, int y) {
		return ((x + y) & 3) < 2 ? v(TINT, 6) : v(SNOW, 7);
	}

	/**
	 * Candy Cane: striped bands at the cuffs, the hem, round the brow and the boots, a striped sash across the
	 * chest, and a striped candy stick down the front of each leg.
	 */
	private static int candyCane(int part, int face, int x, int y, int w, int h, boolean rim, boolean boot, boolean chest) {
		if (face == TOP) return rim ? stripe(x, y) : 0;
		if (chest && (face == FRONT || face == BACK)) {
			int sx = face == BACK ? w - 1 - x : x;
			// the sash: two pixels wide, from the right shoulder down to the left hip, its stripes across it
			int d = y - sx;
			if (d == 0 || d == 1) return (sx & 1) == 0 ? v(TINT, 6) : v(SNOW, 7);
			return y == h - 1 ? stripe(x, y) : 0;
		}
		if (chest) return y == h - 1 ? stripe(x, y) : 0;
		if (part == ARM) return y >= h - 2 ? stripe(x, y) : 0;
		if (boot) return y <= 1 ? stripe(x, y) : 0;
		if (part == LEG) return face == FRONT && (x == 1 || x == 2) ? stripe(x, y) : 0;
		return y <= 1 ? stripe(x, y) : 0;
	}

	// ---------------------------------------------------------------- Snowflake

	/** The chest: a big flake, a small one and specks of falling snow. */
	private static final String[] FLAKES_CHEST = {
		"...6....",
		".6.7.6..",
		"..787...",
		"67888765",
		"..787...",
		".6.7.6..",
		"...6....",
		"......6.",
		".5...686",
		"......6.",
		"........"};
	/** A small flake on a narrow plate (arms, sides of the body and legs). */
	private static final String[] FLAKE_NARROW = {
		"....",
		"..6.",
		".686",
		"..6.",
		"5...",
		"....",
		"....",
		"..5.",
		".686",
		"..5."};
	private static final String[] FLAKES_HELMET = {
		".6....6.",
		"686..686",
		".6....6."};
	private static final String[] FLAKE_LEGGINGS = {
		"",
		".6..",
		"686.",
		".6..",
		"....",
		"...6"};
	/** The boots: a flake, and snow on the toes. */
	private static final String[] FLAKE_BOOTS = {
		"....",
		"..6.",
		".686",
		"..6.",
		"....",
		"7667"};

	/** Snowflake: little flakes falling over every plate, a big one on the chest and snow on the toes. */
	private static int snowflake(int part, int face, int x, int y, int w, int h, boolean boot, boolean chest) {
		if (face == TOP) return 0;
		if (chest && face == FRONT) return art(FLAKES_CHEST, x, y);
		if (chest && face == BACK) return mirrored(FLAKES_CHEST, x, y, w);
		if (part == HEAD) return face == FRONT || face == BACK ? art(FLAKES_HELMET, x, y) : art(FLAKES_HELMET, x - 2, y + 1);
		if (boot) return face == FRONT ? art(FLAKE_BOOTS, x, y) : y == h - 1 ? v(TINT, 6) : 0;
		if (part == LEG && face == FRONT) return art(FLAKE_LEGGINGS, x, y);
		if (w == 4) return face == INNER ? 0 : face == BACK ? mirrored(FLAKE_NARROW, x, y + 3, w) : art(FLAKE_NARROW, x, y);
		return 0;
	}

	// ---------------------------------------------------------------- Holly

	/**
	 * A garland of holly hung in swags from row top: leaves along the swag, pointed leaf tips standing up from
	 * it, and a pair of red berries at the bottom of each swag.
	 */
	private static int garland(int x, int y, int top, int w) {
		int d = dip(x, w), lowest = w >= 8 ? 2 : 1;
		if (y == top + d) return v(TINT, d == lowest ? 6 : 7);
		boolean middle = w >= 8 ? (x & 7) == 3 || (x & 7) == 4 : (x & 3) == 1 || (x & 3) == 2;
		if (middle && y == top + lowest + 1) return v(RED, (x & 1) == 1 ? 6 : 5);
		// a leaf tip standing up beside the berries
		boolean tip = w >= 8 && ((x & 7) == 2 || (x & 7) == 5);
		return tip && y == top + d - 1 ? v(TINT, 5) : 0;
	}

	/** The chest: a sprig, two leaves either side of a cluster of berries. */
	private static final String[] HOLLY_CHEST = {
		"",
		"",
		"",
		"56....65",
		".67NN76.",
		"..6MM6..",
		".6....6."};
	/** Down each leg: a leaf and a berry. */
	private static final String[] HOLLY_LEGGINGS = {
		"",
		"",
		"",
		"5...",
		".6.N",
		"..6M",
		".6.."};

	/** Holly: garlands round the helmet, shoulders, leggings and boots, and sprigs on the chest and legs. */
	private static int holly(int part, int face, int x, int y, int w, int h, boolean boot, boolean chest) {
		if (face == TOP) return 0;
		if (chest && face == FRONT) return art(HOLLY_CHEST, x, y);
		if (chest) return garland(x, y, 1, w);
		if (part == LEG && !boot) return face == FRONT ? art(HOLLY_LEGGINGS, x, y) : 0;
		// on the brow the swags hang from the middle, so the berries sit beside the face, not on the nose
		if (part == HEAD && face == FRONT) return garland(x + 4, y, 1, w);
		return garland(x, y, boot ? 0 : 1, w);
	}

	// ---------------------------------------------------------------- Icing

	/** A wavy line of icing from row top: down two and back up over six pixels. */
	private static int wave(int x, int y, int top) {
		int d = new int[] {0, 0, 1, 2, 2, 1}[Math.floorMod(x, 6)];
		return y == top + d ? v(TINT, d == 0 ? 8 : d == 1 ? 7 : 6) : 0;
	}

	/** The chest: three gumdrop buttons down the middle. */
	private static final String[] GUMDROPS = {
		"",
		"",
		"",
		"...NM...",
		"",
		"",
		"...VU...",
		"",
		"",
		"...NM..."};

	/**
	 * Icing: like a gingerbread cookie's. Icing drips from the top of the helmet, wavy lines go round the
	 * cuffs, the hem, the legs and the boots, and three gumdrop buttons go down the chest.
	 */
	private static int icing(int part, int face, int x, int y, int w, int h, boolean boot, boolean chest) {
		if (face == TOP) return 0;
		if (part == HEAD) {
			// a line of icing along the top, dripping down here and there
			if (y == 0) return v(TINT, 8);
			if (y == 1) return x % 3 != 2 ? v(TINT, 7) : 0;
			return y == 2 && x % 3 == 0 && (x / 3) % 2 == 0 ? v(TINT, 6) : 0;
		}
		if (chest) {
			if (face == FRONT && art(GUMDROPS, x, y) != 0) return art(GUMDROPS, x, y);
			return wave(x, y, h - 3);
		}
		if (part == ARM) return wave(x, y, h - 3);
		if (boot) return wave(x, y, 0);
		if (part == LEG) return wave(x, y, 2);
		return 0;
	}

	// ---------------------------------------------------------------- Ribbon

	/** The chest: a bow where the ribbons cross. */
	private static final String[] BOW = {
		"...86...",
		"...86...",
		"...86...",
		"6......6",
		"776..677",
		"77688677",
		"776..677",
		"6......6",
		"..6..6..",
		".6....6.",
		"........"};

	/** A ribbon round a plate: two rows, light over dark. */
	private static int band(int y, int top) {
		return y == top ? v(TINT, 7) : y == top + 1 ? v(TINT, 5) : 0;
	}

	/** Ribbon: your armor wrapped like a gift, ribbons crossing over your armor and a bow on the chest. */
	private static int ribbon(int part, int face, int x, int y, int w, int h, boolean boot, boolean chest) {
		boolean across = w == 8 && (x == 3 || x == 4);
		if (face == TOP) return part == HEAD && (across || y == 3 || y == 4) ? v(TINT, x == 3 || y == 3 ? 8 : 6) : 0;
		if (part == HEAD) return across ? v(TINT, x == 3 ? 8 : 6) : 0;
		if (chest) {
			if (face == FRONT) return art(BOW, x, y);
			if (across) return v(TINT, x == 3 ? 8 : 6);
			return band(y, 4);
		}
		if (part == ARM) return band(y, 1);
		if (boot) return band(y, 1);
		if (part == LEG) {
			if (face == FRONT && x == 1) return v(TINT, 8);
			if (face == FRONT && x == 2) return v(TINT, 6);
			return band(y, 3);
		}
		return band(y, 1);
	}

	// ---------------------------------------------------------------- Fairy Lights

	/**
	 * A string of lights hung in swags from row top, a bulb (two pixels tall) hanging from the wire on each side
	 * of a swag's bottom, red, gold, green and blue in turn. When it twinkles, one bulb in four is dimmed, a
	 * different one each frame.
	 */
	private static int lights(int x, int y, int top, int w, int seed, int frame) {
		int d = dip(x, w);
		if (y == top + d) return v(TINT, 5);
		boolean hangs = w >= 8 ? (x & 7) == 2 || (x & 7) == 5 : (x & 3) == 1;
		int below = y - (top + d);
		if (!hangs || below < 1 || below > 2) return 0;
		int bulb = x / 4 + seed;
		int family = new int[] {RED, GOLD, GREEN, BLUE}[Math.floorMod(bulb, 4)];
		boolean dim = frame >= 0 && Math.floorMod(bulb * 3 + frame, TWINKLE_FRAMES) == 0;
		return v(family, dim ? (below == 1 ? 3 : 2) : below == 1 ? 7 : 6);
	}

	/** Fairy Lights: strings of coloured bulbs looped round the helmet, chest, arms, leggings and boots; they twinkle. */
	private static int fairyLights(int part, int face, int x, int y, int w, int h, boolean boot, boolean chest, int frame) {
		if (face == TOP) return 0;
		int seed = part * 7 + face * 3;
		if (chest) return Math.max(lights(x, y, 0, w, seed, frame), lights(x, y, 5, w, seed + 2, frame));
		if (boot) return lights(x, y, 0, w, seed, frame);
		if (part == LEG) return lights(x, y, 1, w, seed, frame);
		return lights(x, y, 0, w, seed, frame);
	}
}
