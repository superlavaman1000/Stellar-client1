package com.stellarclient.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * Icons for aura cosmetics: a soft glow in the aura's colour with its particles arranged the way the aura
 * moves (falling, orbiting, spiralling, rising). Uses Minecraft's particle sprites where they read well, and a
 * few small pixel sprites of our own (snowflake, light bulb, sparkle).
 */
final class AuraIcons {
	private static final String[] SNOWFLAKE = {
		"...W...",
		".W.W.W.",
		"..WWW..",
		"WWWBWWW",
		"..WWW..",
		".W.W.W.",
		"...W..."};
	private static final String[] BULB = {
		".DD.",
		".DD.",
		"CCCC",
		"CLCC",
		"CCCC",
		"CCCC",
		".CC."};
	private static final String[] SPARKLE = {
		"...W...",
		"...W...",
		"..WWW..",
		"WWWWWWW",
		"..WWW..",
		"...W...",
		"...W..."};

	private AuraIcons() {
	}

	static int[] draw(Cosmetic c, int size) {
		int[] px = new int[size * size];
		float s = size / 96f;
		switch (c) {
			case SNOWFALL -> {
				glow(px, size, 0xFF8FD8FF, 0.75f);
				float[][] flakes = {{20, 14, 3}, {58, 10, 2}, {78, 30, 3}, {36, 38, 4}, {14, 56, 2}, {66, 58, 3}, {44, 76, 3}, {82, 74, 2}, {24, 84, 2}};
				for (float[] f : flakes) pattern(px, size, SNOWFLAKE, f[0] * s, f[1] * s, (int) (f[2] * s), 0xFFFFFFFF, 0xFFBFE9FF);
			}
			case FESTIVE_LIGHTS -> {
				glow(px, size, 0xFFFFD45A, 0.55f);
				// A sagging wire with bulbs hanging off it, twice.
				int[] colors = {0xFFE0283A, 0xFF2ACB55, 0xFFFFD45A, 0xFF4FA8FF};
				for (int row = 0; row < 2; row++) {
					float y0 = (28 + row * 36) * s;
					for (int x = 4; x < size - 4; x++) {
						float t = (x - 4f) / (size - 8);
						int y = (int) (y0 + Math.sin(t * Math.PI * 2) * 4 * s + Math.sin(t * Math.PI) * 6 * s);
						blend(px, size, x, y, 0xFF1F3A22, 1f);
						blend(px, size, x, y + 1, 0xFF1F3A22, 0.6f);
					}
					for (int i = 0; i < 5; i++) {
						float t = (i + 0.5f) / 5;
						int x = (int) (4 + t * (size - 8));
						int y = (int) (y0 + Math.sin(t * Math.PI * 2) * 4 * s + Math.sin(t * Math.PI) * 6 * s);
						int col = colors[(i + row * 2) % colors.length];
						halo(px, size, x + 2 * s, y + 9 * s, 9 * s, col, 0.55f);
						pattern(px, size, BULB, x - 3 * s, y + 1, (int) Math.max(1, 2 * s), col, Voxels.mix(col, 0xFFFFFFFF, 0.6f), 0xFF3A3A40);
					}
				}
			}
			case TINSEL -> {
				glow(px, size, 0xFFFFC93D, 0.7f);
				for (int i = 0; i < 14; i++) {
					double a = i * 0.9;
					float x = (float) (48 + Math.cos(a) * 26) * s, y = (86 - i * 5.6f) * s;
					int sz = (int) ((Math.sin(a) > 0 ? 3 : 2) * s);
					pattern(px, size, SPARKLE, x, y, Math.max(1, sz), Math.sin(a) > 0 ? 0xFFFFF2B0 : 0xFFE0A21A, 0xFFFFFFFF);
				}
			}
			case HEARTS -> {
				glow(px, size, 0xFFFF6B8B, 0.6f);
				sprite(px, size, "heart", 30 * s, 50 * s, 4 * s, 0xFFFFFFFF);
				sprite(px, size, "heart", 60 * s, 26 * s, 3 * s, 0xFFFFFFFF);
				sprite(px, size, "heart", 14 * s, 16 * s, 2 * s, 0xFFFFFFFF);
				sprite(px, size, "heart", 70 * s, 64 * s, 2 * s, 0xFFFFFFFF);
			}
			case EMBERS -> {
				glow(px, size, 0xFFFF7A1F, 0.7f);
				ring(px, size, "flame", 8, 30, 12, 3.2f, 0xFFFFFFFF, s);
			}
			case SOUL_FIRE -> {
				glow(px, size, 0xFF3FD6E8, 0.65f);
				ring(px, size, "soul_fire_flame", 7, 30, 14, 3.2f, 0xFFFFFFFF, s);
			}
			case CHERRY_BLOSSOM -> {
				glow(px, size, 0xFFFFA8C8, 0.6f);
				int k = Math.max(1, Math.round(2 * s));
				// Two blossoms and petals drifting down around them.
				flower(px, size, 38 * s, 40 * s, 20 * s, 0.3, k);
				flower(px, size, 68 * s, 66 * s, 13 * s, 1.1, k);
				float[][] petals = {{70, 20, 0.9f}, {20, 72, 2.2f}, {82, 42, 4.0f}, {44, 82, 5.1f}, {14, 26, 1.6f}};
				for (float[] p : petals) petal(px, size, p[0] * s, p[1] * s, 6.5f * s, p[2], k);
			}
			case ENCHANTED -> {
				glow(px, size, 0xFFB18CF7, 0.85f);
				halo(px, size, 48 * s, 48 * s, 20 * s, 0xFFE9DDFF, 0.6f);
				// Glyphs streaming in along three spiral arms, shrinking and turning lavender as they near the centre.
				String[] glyphs = {"sga_a", "sga_d", "sga_g", "sga_k", "sga_n", "sga_r", "sga_t", "sga_x", "sga_e", "sga_m", "sga_p", "sga_v"};
				int n = 0;
				for (int arm = 0; arm < 4; arm++)
					for (int j = 0; j < 4; j++) {
						float t = j / 3f;
						double a = arm * Math.PI / 2 + t * 1.7 + 0.3;
						float r = 33 * (1 - 0.66f * t);
						float k = Math.max(1, (1.5f - 0.6f * t) * s);
						float gx = (float) (48 + Math.cos(a) * r) * s - 4 * Math.round(k), gy = (float) (48 + Math.sin(a) * r * 0.9) * s - 4 * Math.round(k);
						sprite(px, size, glyphs[n++ % glyphs.length], gx, gy, k, Voxels.mix(0xFFFFFFFF, 0xFFB18CF7, t));
					}
				int k = Math.max(1, Math.round(2 * s));
				pattern(px, size, SPARKLE, 48 * s - 3.5f * k, 48 * s - 3.5f * k, k, 0xFFFFFFFF, 0xFFFFFFFF);
			}
			case STARDUST_TRAIL -> {
				glow(px, size, 0xFF8B5CF6, 0.75f);
				for (int i = 0; i < 12; i++) {
					double a = i / 12.0 * Math.PI * 2;
					float x = (float) (48 + Math.cos(a) * 32) * s, y = (float) (48 + Math.sin(a) * 14) * s;
					int col = Voxels.mix(0xFFB18CF7, 0xFF22D3EE, (float) (0.5 + 0.5 * Math.cos(a)));
					halo(px, size, x, y, 5 * s, col, 0.8f);
					fillCircle(px, size, x, y, 1.6f * s, Voxels.mix(col, 0xFFFFFFFF, 0.5f));
				}
				pattern(px, size, SPARKLE, 44 * s, 40 * s, (int) Math.max(1, 3 * s), 0xFFFFFFFF, 0xFFE9DDFF);
				pattern(px, size, SPARKLE, 20 * s, 20 * s, (int) Math.max(1, 2 * s), 0xFFE0F7FF, 0xFFE0F7FF);
				pattern(px, size, SPARKLE, 70 * s, 66 * s, (int) Math.max(1, 2 * s), 0xFFE9DDFF, 0xFFE9DDFF);
			}
			case MELODY -> {
				glow(px, size, 0xFF5BE37A, 0.5f);
				int[] cols = {0xFF5BE37A, 0xFFFF5A8A, 0xFF4FA8FF, 0xFFFFD45A};
				float[][] notes = {{18, 54, 3}, {44, 30, 4}, {68, 50, 3}, {56, 8, 2}};
				for (int i = 0; i < notes.length; i++) sprite(px, size, "note", notes[i][0] * s, notes[i][1] * s, notes[i][2] * s, cols[i]);
			}
			default -> glow(px, size, c.rarity.color(), 0.6f);
		}
		return px;
	}

	// ---- drawing helpers (ARGB, straight alpha) ----

	private static void blend(int[] px, int size, int x, int y, int color, float a) {
		if (x < 0 || y < 0 || x >= size || y >= size || a <= 0) return;
		a *= (color >>> 24) / 255f;
		int i = y * size + x;
		int dst = px[i];
		float da = (dst >>> 24) / 255f;
		float oa = a + da * (1 - a);
		if (oa <= 0) return;
		int r = (int) ((((color >> 16) & 255) * a + ((dst >> 16) & 255) * da * (1 - a)) / oa);
		int g = (int) ((((color >> 8) & 255) * a + ((dst >> 8) & 255) * da * (1 - a)) / oa);
		int b = (int) (((color & 255) * a + (dst & 255) * da * (1 - a)) / oa);
		px[i] = Math.min(255, (int) (oa * 255)) << 24 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
	}

	/** The soft round glow behind everything. */
	private static void glow(int[] px, int size, int color, float strength) {
		halo(px, size, size / 2f, size / 2f, size * 0.48f, color, strength * 0.55f);
	}

	private static void halo(int[] px, int size, float cx, float cy, float r, int color, float strength) {
		for (int y = (int) (cy - r); y <= (int) (cy + r); y++)
			for (int x = (int) (cx - r); x <= (int) (cx + r); x++) {
				double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy) / r;
				if (d >= 1) continue;
				blend(px, size, x, y, color | 0xFF000000, (float) ((1 - d) * (1 - d)) * strength);
			}
	}

	/**
	 * A five-petal blossom in chunky pixels (k screen pixels each): notched petals that are pale at the tips
	 * and deeper pink inside, around a golden centre.
	 */
	private static void flower(int[] px, int size, float cx, float cy, float r, double rot, int k) {
		for (int gy = (int) Math.floor((cy - r * 1.1f) / k); gy <= (int) Math.ceil((cy + r * 1.1f) / k); gy++)
			for (int gx = (int) Math.floor((cx - r * 1.1f) / k); gx <= (int) Math.ceil((cx + r * 1.1f) / k); gx++) {
				float x = (gx + 0.5f) * k - cx, y = (gy + 0.5f) * k - cy;
				double d = Math.hypot(x, y) / r;
				int col = 0;
				if (d < 0.2) col = d < 0.1 ? 0xFFFFE9A8 : 0xFFF5B83D;
				else {
					for (int i = 0; i < 5; i++) {
						double a = rot + i * Math.PI * 2 / 5;
						double u = (x * Math.cos(a) + y * Math.sin(a)) / r, v = (-x * Math.sin(a) + y * Math.cos(a)) / r;
						boolean in = Math.pow((u - 0.55) / 0.47, 2) + Math.pow(v / 0.34, 2) <= 1;
						boolean notch = Math.hypot(u - 1.03, v) < 0.15;
						if (in && !notch) {
							col = Voxels.mix(0xFFE45C92, 0xFFFFDDEA, (float) Math.min(1, Math.max(0, (u - 0.15) / 0.8)));
							// Darker veins near the centre.
							if (Math.abs(v) < 0.04 && u < 0.5) col = Voxels.mix(col, 0xFFC93D76, 0.5f);
							break;
						}
					}
				}
				if (col != 0) fillCell(px, size, gx, gy, k, col);
			}
	}

	/** One falling petal: a notched oval pointing along angle rot. */
	private static void petal(int[] px, int size, float cx, float cy, float r, double rot, int k) {
		for (int gy = (int) Math.floor((cy - r) / k); gy <= (int) Math.ceil((cy + r) / k); gy++)
			for (int gx = (int) Math.floor((cx - r) / k); gx <= (int) Math.ceil((cx + r) / k); gx++) {
				float x = (gx + 0.5f) * k - cx, y = (gy + 0.5f) * k - cy;
				double u = (x * Math.cos(rot) + y * Math.sin(rot)) / r, v = (-x * Math.sin(rot) + y * Math.cos(rot)) / r;
				if (u * u + Math.pow(v / 0.62, 2) > 1 || Math.hypot(u - 1.0, v) < 0.28) continue;
				fillCell(px, size, gx, gy, k, Voxels.mix(0xFFEC79A6, 0xFFFFD6E6, (float) Math.min(1, Math.max(0, (u + 1) / 2))));
			}
	}

	private static void fillCell(int[] px, int size, int gx, int gy, int k, int col) {
		for (int dy = 0; dy < k; dy++)
			for (int dx = 0; dx < k; dx++) blend(px, size, gx * k + dx, gy * k + dy, col, 1f);
	}

	private static void fillCircle(int[] px, int size, float cx, float cy, float r, int color) {
		for (int y = (int) (cy - r - 1); y <= (int) (cy + r + 1); y++)
			for (int x = (int) (cx - r - 1); x <= (int) (cx + r + 1); x++) {
				double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy);
				if (d <= r) blend(px, size, x, y, color, 1f);
				else if (d <= r + 1) blend(px, size, x, y, color, (float) (r + 1 - d));
			}
	}

	/** A pixel pattern: W = main colour, B/L = second colour, C = main, D = third colour. Scaled by k. */
	private static void pattern(int[] px, int size, String[] rows, float x0, float y0, int k, int main, int second) {
		pattern(px, size, rows, x0, y0, k, main, second, 0xFF333338);
	}

	private static void pattern(int[] px, int size, String[] rows, float x0, float y0, int k, int main, int second, int third) {
		k = Math.max(1, k);
		for (int r = 0; r < rows.length; r++)
			for (int c = 0; c < rows[r].length(); c++) {
				char ch = rows[r].charAt(c);
				int col = switch (ch) {
					case 'W', 'C' -> main;
					case 'B', 'L' -> second;
					case 'D' -> third;
					default -> 0;
				};
				if (col == 0) continue;
				for (int dy = 0; dy < k; dy++)
					for (int dx = 0; dx < k; dx++) blend(px, size, (int) x0 + c * k + dx, (int) y0 + r * k + dy, col, 1f);
			}
	}

	/** A vanilla particle sprite at (x, y), scaled k times, tinted. */
	private static void sprite(int[] px, int size, String name, float x, float y, float k, int tint) {
		NativeImage img = CosmeticIcons.sprite(name);
		if (img == null) return;
		int kk = Math.max(1, Math.round(k));
		for (int sy = 0; sy < img.getHeight(); sy++)
			for (int sx = 0; sx < img.getWidth(); sx++) {
				int p = img.getPixel(sx, sy);
				if ((p >>> 24) == 0) continue;
				int r = ((p >> 16) & 255) * ((tint >> 16) & 255) / 255;
				int g = ((p >> 8) & 255) * ((tint >> 8) & 255) / 255;
				int b = (p & 255) * (tint & 255) / 255;
				int col = (p & 0xFF000000) | r << 16 | g << 8 | b;
				for (int dy = 0; dy < kk; dy++)
					for (int dx = 0; dx < kk; dx++) blend(px, size, (int) x + sx * kk + dx, (int) y + sy * kk + dy, col, 1f);
			}
	}

	/** Sprites around an ellipse (a ring at the feet), the back ones smaller. */
	private static void ring(int[] px, int size, String name, int n, float rx, float ry, float k, int tint, float s) {
		for (int i = 0; i < n; i++) {
			double a = i / (double) n * Math.PI * 2 - Math.PI / 2;
			float depth = (float) (0.5 + 0.5 * Math.sin(a));
			float kk = k * (0.7f + 0.3f * depth) * s;
			float x = (float) (48 + Math.cos(a) * rx) * s - 4 * kk, y = (float) (52 + Math.sin(a) * ry) * s - 4 * kk;
			sprite(px, size, name, x, y, kk, tint);
		}
	}
}
