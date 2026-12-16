package com.stellarclient.cosmetics;

import java.util.ArrayList;
import java.util.List;

/**
 * Icons for aura cosmetics: the aura itself, frozen at a good moment and drawn with the same sprites and
 * the same pattern as in the world ({@link AuraPattern}, {@link AuraSprites}), over a soft glow in its
 * colour. Seen from a little above, so rings read as rings.
 */
final class AuraIcons {
	private AuraIcons() {
	}

	/** The glow colour behind each icon. */
	private static int glowColour(Cosmetic c) {
		return switch (c) {
			case SNOWFALL -> 0xFF8FD8FF;
			case FESTIVE_LIGHTS -> 0xFFFFD45A;
			case TINSEL -> 0xFFFFC94A;
			case HEARTS -> 0xFFFF5C8D;
			case EMBERS -> 0xFFFF7A1F;
			case SOUL_FIRE -> 0xFF34C8FF;
			case CHERRY_BLOSSOM -> 0xFFFFA8C8;
			case ENCHANTED -> 0xFFA77BFF;
			case STARDUST_TRAIL -> 0xFF8B5CF6;
			case MELODY -> 0xFF5BE37A;
			default -> 0xFFFFFFFF;
		};
	}

	/** The moment (ticks) each icon shows. */
	private static double moment(Cosmetic c) {
		return switch (c) {
			case HEARTS -> 41;
			case MELODY -> 30;
			case STARDUST_TRAIL -> 20;
			default -> 60;
		};
	}

	private record Placed(double depth, double sx, double sy, int sprite, int tint, double px, float alpha) {
	}

	static int[] draw(Cosmetic c, int size) {
		int[] px = new int[size * size];
		halo(px, size, size / 2f, size / 2f, size * 0.48f, glowColour(c), 0.42f);
		// Fit the aura (about 2 blocks across and 2.8 tall) into the square, seen from a little above.
		double k = size / 3.1, cx = size / 2.0, floor = size * 0.9;
		double yaw = Math.toRadians(25), cos = Math.cos(yaw), sin = Math.sin(yaw);
		List<Placed> list = new ArrayList<>();
		AuraPattern.emit(c, moment(c), 0.6, c == Cosmetic.STARDUST_TRAIL ? 0.15 : 0, 0, 1.0, (x, y, z, sprite, tint, sz, alpha, rot) -> {
			double rx = x * cos - z * sin, rz = x * sin + z * cos;
			list.add(new Placed(rz, cx + rx * k, floor - y * k + rz * k * 0.22, sprite, tint, Math.max(6, sz * k), alpha));
		});
		list.sort((a, b) -> Double.compare(a.depth, b.depth));
		for (Placed p : list) sprite(px, size, p);
		return px;
	}

	/** Draws one sprite scaled to p.px pixels (nearest neighbour, so it stays pixel art). */
	private static void sprite(int[] px, int size, Placed p) {
		int w = (int) Math.round(p.px);
		int x0 = (int) Math.round(p.sx - w / 2.0), y0 = (int) Math.round(p.sy - w / 2.0);
		for (int y = 0; y < w; y++)
			for (int x = 0; x < w; x++) {
				int sx = x * AuraSprites.CELL / w, sy = y * AuraSprites.CELL / w;
				int c = AuraSprites.pixel(p.sprite, sx, sy);
				if (c >>> 24 == 0) continue;
				blend(px, size, x0 + x, y0 + y, tint(c, p.tint), p.alpha);
			}
	}

	/** Multiplies a sprite pixel by a tint, like the game does. */
	static int tint(int c, int t) {
		int r = ((c >> 16) & 255) * ((t >> 16) & 255) / 255;
		int g = ((c >> 8) & 255) * ((t >> 8) & 255) / 255;
		int b = (c & 255) * (t & 255) / 255;
		return (c & 0xFF000000) | r << 16 | g << 8 | b;
	}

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

	private static void halo(int[] px, int size, float cx, float cy, float r, int color, float strength) {
		for (int y = (int) (cy - r); y <= (int) (cy + r); y++)
			for (int x = (int) (cx - r); x <= (int) (cx + r); x++) {
				double d = Math.hypot(x + 0.5 - cx, y + 0.5 - cy) / r;
				if (d >= 1) continue;
				blend(px, size, x, y, color | 0xFF000000, (float) ((1 - d) * (1 - d)) * strength);
			}
	}
}
