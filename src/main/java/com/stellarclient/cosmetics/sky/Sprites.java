package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

/** The sprites every sky shares: a soft star, a shooting star's streak, four petals, two lightning bolts and a white patch. */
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
