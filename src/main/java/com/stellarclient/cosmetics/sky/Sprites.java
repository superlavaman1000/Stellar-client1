package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

/** The sprites every sky shares: a soft star, a shooting star's streak, four petals, two lightning bolts, a white patch, a glow, a
 * light ray, birds, a paper lantern, a hot-air balloon, a cloud puff, a mote of dust and a bubble. */
final class Sprites {
	private Sprites() {
	}

	static int generic(int k, float u, float v) {
		return switch (k) {
			case SkyAtlas.STAR -> star(u, v);
			case SkyAtlas.STREAK -> streak(u, v);
			case SkyAtlas.PETAL, SkyAtlas.PETAL + 1, SkyAtlas.PETAL + 2, SkyAtlas.PETAL + 3 -> petal(k - SkyAtlas.PETAL, u, v);
			case SkyAtlas.BOLT, SkyAtlas.BOLT + 1 -> bolt(k - SkyAtlas.BOLT, u, v);
			case SkyAtlas.WHITE -> 0xFFFFFFFF;
			case SkyAtlas.GLOW -> glow(u, v);
			case SkyAtlas.RAY -> ray(u, v);
			case SkyAtlas.BIRD, SkyAtlas.BIRD + 1 -> bird(k - SkyAtlas.BIRD, u, v);
			case SkyAtlas.LANTERN -> lantern(u, v);
			case SkyAtlas.BALLOON -> balloon(u, v);
			case SkyAtlas.PUFF -> puff(u, v);
			case SkyAtlas.DUST -> dust(u, v);
			case SkyAtlas.BUBBLE -> bubble(u, v);
			default -> 0x00FFFFFF;
		};
	}

	/** A point of light: a bright core in a soft glow, with faint rays. White, so stars are tinted when drawn. */
	static int star(float u, float v) {
		float x = u * 2 - 1, y = v * 2 - 1;
		float d = (float) Math.hypot(x, y);
		float core = (float) Math.exp(-d * d * 60);
		float glow = (float) Math.exp(-d * d * 7) * 0.4f;
		float rays = (float) (Math.exp(-x * x * 900) + Math.exp(-y * y * 900)) * sat(1 - d) * 0.25f;
		float a = sat(core + glow + rays) * sat((1 - d) * 3);
		return argb(Math.round(a * 255), 0xFFFFFF);
	}

	/** A wide soft glow with no core. White, tinted when drawn. */
	private static int glow(float u, float v) {
		float x = u * 2 - 1, y = v * 2 - 1, d = sat(1 - (x * x + y * y));
		return argb(Math.round(d * d * d * 255), 0xFFFFFF);
	}

	/** A shaft of light: it leaves its source at u = 0 and thins away towards u = 1. */
	private static int ray(float u, float v) {
		float y = (v * 2 - 1) / (0.25f + 0.75f * u);
		float a = sat(1 - y * y);
		return argb(Math.round(a * a * smooth(0, 0.12f, u) * (float) Math.pow(1 - u, 1.3) * 255), 0xFFFFFF);
	}

	/** A bird far off, seen from below: wings up (0) or down (1). White, tinted when drawn. */
	private static int bird(int i, float u, float v) {
		float x = Math.abs(u * 2 - 1), y = v * 2 - 1;
		// the wing: rises (or droops) to the wrist, then sweeps back to a point
		float wing = i == 0 ? -0.62f * (float) Math.sin(x * 2.1) + 0.12f * x : -0.2f * (float) Math.sin(x * 3.4) + 0.42f * x * x;
		float thick = 0.13f * (1 - x) + 0.025f;
		float a = sat((thick - Math.abs(y - wing)) / 0.04f) * sat((0.96f - x) / 0.05f);
		float body = sat((1 - (float) Math.hypot(x / 0.1f, (y - 0.02f) / 0.2f)) / 0.25f);
		return argb(Math.round(Math.max(a, body) * 255), 0xFFFFFF);
	}

	/** A paper sky lantern: a glowing barrel, brightest over its flame, in a warm halo. */
	private static int lantern(float u, float v) {
		float x = u * 2 - 1, y = v * 2 - 1;
		float half = 0.3f + 0.1f * (float) Math.cos(y * 2.2);
		float body = sat((half - Math.abs(x)) / 0.05f) * sat((0.5f - Math.abs(y + 0.02f)) / 0.05f);
		float flame = (float) Math.exp(-(x * x * 9 + (y - 0.32f) * (y - 0.32f) * 5));
		int c = mix(0xFFE8703A, 0xFFFFE9A8, sat(flame * 1.2f));
		c = mix(c, 0xFFB44A2A, sat((y - 0.42f) / 0.06f) * 0.7f);
		float r2 = x * x + y * y;
		float halo = sat(1 - r2) * (float) Math.exp(-r2 * 3) * 0.5f;
		return argb(Math.round(Math.max(body * 0.95f, halo) * 255), body > 0.05f ? mix(0xFFFFB060, c, body) : 0xFFFFB060);
	}

	/** A hot-air balloon with pale and tinted gores; its basket hangs below. Tinted when drawn. */
	private static int balloon(float u, float v) {
		float x = u * 2 - 1, y = v * 2 - 1;
		float cy = y + 0.3f, below = sat(cy / 0.75f);
		float half = cy < 0 ? (float) Math.sqrt(Math.max(0, 0.42f - cy * cy)) : 0.648f * (1 - below * below * 0.82f);
		float a = cy > -0.66f && cy < 0.72f ? sat((half - Math.abs(x)) / 0.03f) : 0;
		if (a > 0) {
			float across = x / Math.max(0.05f, half);
			int gore = (int) Math.floor((Math.asin(clamp(across, -1, 1)) / Math.PI + 0.5) * 7);
			int c = gore % 2 == 0 ? 0xFFFFFFFF : 0xFFC9C2D8;
			c = mul(c, 0.72f + 0.28f * sat(0.75f - across * 0.45f - cy * 0.35f));
			return argb(Math.round(a * 255), c);
		}
		float basket = sat((0.11f - Math.abs(x)) / 0.02f) * sat((0.08f - Math.abs(y - 0.8f)) / 0.02f);
		float ropes = y > 0.4f && y < 0.76f ? sat((0.014f - Math.abs(Math.abs(x) - 0.1f)) / 0.01f) * 0.8f : 0;
		return argb(Math.round(Math.max(basket, ropes) * 255), 0xFF8A6A58);
	}

	/** A small round cloud, lit from above. */
	private static int puff(float u, float v) {
		float x = u * 2 - 1, y = v * 2 - 1;
		float lumps = fbm(x * 2.2f, y * 2.6f, 0.4f, 4, 431) * 0.45f;
		float d = (float) Math.hypot(x * 1.05f, y * (y > 0 ? 2.6f : 1.7f));
		float a = smooth(0, 0.5f, 0.82f + lumps - d) * sat((1 - Math.abs(x)) * 6) * sat((1 - Math.abs(y)) * 6);
		return argb(Math.round(a * 235), mix(0xFFFFFFFF, 0xFFB9B4CC, sat(0.45f + y * 0.9f + lumps * 0.5f)));
	}

	/** A crisp mote: a tiny bright point in a small glow. */
	private static int dust(float u, float v) {
		float x = u * 2 - 1, y = v * 2 - 1, d2 = x * x + y * y;
		float a = sat((float) Math.exp(-d2 * 30) + 0.35f * (float) Math.exp(-d2 * 6)) * sat((1 - (float) Math.sqrt(d2)) * 4);
		return argb(Math.round(a * 255), 0xFFFFFF);
	}

	/** A soap bubble: a thin rim, a shine at the upper left. */
	private static int bubble(float u, float v) {
		float x = u * 2 - 1, y = v * 2 - 1, d = (float) Math.hypot(x, y);
		float rim = (float) Math.exp(-(d - 0.8f) * (d - 0.8f) * 260) * 0.8f;
		float shine = (float) Math.exp(-((x + 0.38f) * (x + 0.38f) + (y + 0.4f) * (y + 0.4f)) * 40) * 0.9f;
		int c = mix(0xFFFFC8E8, 0xFFBFE6FF, sat(0.5f + 0.5f * (x + y)));
		return argb(Math.round(sat(rim + shine + (d < 0.8f ? 0.08f : 0)) * 255), mix(c, 0xFFFFFFFF, sat(shine)));
	}

	/** A shooting star: a bright head at u = 1 and a tail thinning to nothing at u = 0. */
	static int streak(float u, float v) {
		float y = (v * 2 - 1);
		float width = 0.08f + 0.5f * u * u * u;
		float body = (float) Math.exp(-y * y / (width * width * 0.25f)) * (float) Math.pow(u, 1.6);
		float head = (float) Math.exp(-((u - 0.94f) * (u - 0.94f) * 350 + y * y * 30));
		float a = sat(body * 0.85f + head);
		int c = mix(0xFFB8D4FF, 0xFFFFFFFF, sat(u * 1.2f - 0.1f));
		return argb(Math.round(a * sat((1 - u) * 18) * 255), c);
	}

	/** A blossom petal, one of four shapes and shades of pink, with a notch at its tip. */
	static int petal(int i, float u, float v) {
		float x = u * 2 - 1, y = v * 2 - 1;
		float sx = 0.62f + 0.08f * i, sy = 0.92f;
		// teardrop: wide at the top, pointed at the bottom
		float w = sx * (0.35f + 0.65f * sat((1 - y) * 0.6f)) * sat((y + 1) * 1.6f);
		float inside = w - Math.abs(x);
		// the notch at the top
		float notch = 0.16f - (float) Math.hypot(x, y + 0.92f - 0.05f);
		float edge = Math.min(inside, -notch) / 0.08f;
		if (y < -sy) edge = Math.min(edge, (y + sy + 0.05f) / 0.05f);
		float a = sat(edge);
		int[] tints = {0xFFFFC4DA, 0xFFFFB0CC, 0xFFFFD6E4, 0xFFF9A2C2};
		int c = mix(tints[i], 0xFFFFFFFF, sat(0.4f - Math.abs(x) * 0.6f + (y + 1) * 0.05f));
		c = mix(c, 0xFFE0789E, sat((1 - y) * 0.25f - 0.2f));
		return argb(Math.round(a * 235), c);
	}

	/** A lightning bolt from the top (v = 0) down, jagged, with a branch, a white core and a violet glow. */
	static int bolt(int i, float u, float v) {
		float x = u * 2 - 1;
		float path = boltPath(i, v);
		float d = Math.abs(x - path);
		float branchStart = 0.38f + 0.12f * i;
		if (v > branchStart) {
			float bp = path + (v - branchStart) * (i == 0 ? 0.9f : -0.8f) + 0.05f * (float) Math.sin(v * 41 + i);
			float fade = sat(1 - (v - branchStart) / 0.35f);
			d = Math.min(d, Math.abs(x - bp) / Math.max(0.05f, fade));
		}
		float core = (float) Math.exp(-d * d * 2500);
		float glow = (float) Math.exp(-d * d * 60) * 0.55f;
		float a = sat(core + glow) * sat(v * 30) * sat((1 - v) * 4);
		int c = mix(0xFFC8B8FF, 0xFFFFFFFF, sat(core * 1.4f));
		return argb(Math.round(a * 255), c);
	}

	private static float boltPath(int i, float v) {
		float x = 0;
		// jagged: a few sharp zigzags with finer jitter on top
		for (int k = 1; k <= 3; k++) {
			float f = 2.5f * k * k + i;
			x += (float) (Math.asin(Math.sin(v * f * Math.PI + i * 1.3 + k)) / (Math.PI / 2)) * 0.18f / k;
		}
		x += noise(v * 22, i * 3.1f, 0.5f, 401) * 0.05f;
		return x * 0.9f;
	}
}
