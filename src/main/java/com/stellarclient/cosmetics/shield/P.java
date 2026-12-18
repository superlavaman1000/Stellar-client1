package com.stellarclient.cosmetics.shield;

/** Painting maths for shield skins: colours, noise and distances. Plain Java, no game classes. */
public final class P {
	private P() {
	}

	public static float clamp(float v, float lo, float hi) {
		return v < lo ? lo : Math.min(v, hi);
	}

	public static float sat(float v) {
		return v < 0 ? 0 : Math.min(v, 1);
	}

	/** 0 below a, 1 above b, a smooth curve between. */
	public static float smooth(float a, float b, float x) {
		float t = sat((x - a) / (b - a));
		return t * t * (3 - 2 * t);
	}

	public static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	public static int rgb(int r, int g, int b) {
		return 0xFF000000 | clamp8(r) << 16 | clamp8(g) << 8 | clamp8(b);
	}

	private static int clamp8(int v) {
		return v < 0 ? 0 : Math.min(v, 255);
	}

	/** Blends every channel (alpha too) from a to b. */
	public static int mix(int a, int b, float t) {
		t = sat(t);
		int out = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int ca = (a >>> shift) & 255, cb = (b >>> shift) & 255;
			out |= clamp8(Math.round(ca + (cb - ca) * t)) << shift;
		}
		return out;
	}

	/** Scales the colour's brightness, keeping its alpha. */
	public static int mul(int c, float f) {
		return (c & 0xFF000000) | clamp8(Math.round(((c >> 16) & 255) * f)) << 16 | clamp8(Math.round(((c >> 8) & 255) * f)) << 8
			| clamp8(Math.round((c & 255) * f));
	}

	/** Adds light to a colour (f times d's channels), keeping its alpha. */
	public static int add(int c, int d, float f) {
		return (c & 0xFF000000) | clamp8(Math.round(((c >> 16) & 255) + ((d >> 16) & 255) * f)) << 16
			| clamp8(Math.round(((c >> 8) & 255) + ((d >> 8) & 255) * f)) << 8 | clamp8(Math.round((c & 255) + (d & 255) * f));
	}

	public static int alpha(int c, int a) {
		return clamp8(a) << 24 | (c & 0xFFFFFF);
	}

	/** A colour along evenly spaced stops, t from 0 to 1. */
	public static int ramp(float t, int... stops) {
		t = sat(t) * (stops.length - 1);
		int i = Math.min(stops.length - 2, (int) t);
		return mix(stops[i], stops[i + 1], t - i);
	}

	public static float hash(int x, int y, int seed) {
		int h = x * 374761393 + y * 668265263 + seed * 1274126177;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / (float) 0x1000000;
	}

	/** Smooth value noise, 0 to 1. */
	public static float noise(float x, float y, int seed) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		float fx = x - xi, fy = y - yi;
		fx = fx * fx * (3 - 2 * fx);
		fy = fy * fy * (3 - 2 * fy);
		float a = hash(xi, yi, seed), b = hash(xi + 1, yi, seed), c = hash(xi, yi + 1, seed), d = hash(xi + 1, yi + 1, seed);
		return lerp(lerp(a, b, fx), lerp(c, d, fx), fy);
	}

	/** Layered noise, 0 to 1. */
	public static float fbm(float x, float y, int octaves, int seed) {
		float sum = 0, amp = 0.5f, total = 0;
		for (int i = 0; i < octaves; i++) {
			sum += noise(x, y, seed + i * 17) * amp;
			total += amp;
			x *= 2.03f;
			y *= 2.03f;
			amp *= 0.5f;
		}
		return sum / total;
	}

	/**
	 * Cells scattered on a unit grid: out[0] distance to the nearest cell point, out[1] to the second nearest,
	 * out[2] a random number for the nearest cell, out[3] and out[4] its point.
	 */
	public static void cells(float x, float y, int seed, float[] out) {
		int xi = (int) Math.floor(x), yi = (int) Math.floor(y);
		float d1 = 99, d2 = 99, id = 0, px = 0, py = 0;
		for (int j = -1; j <= 1; j++) {
			for (int i = -1; i <= 1; i++) {
				int cx = xi + i, cy = yi + j;
				float qx = cx + 0.15f + 0.7f * hash(cx, cy, seed), qy = cy + 0.15f + 0.7f * hash(cx, cy, seed + 7);
				float d = (float) Math.hypot(qx - x, qy - y);
				if (d < d1) {
					d2 = d1;
					d1 = d;
					id = hash(cx, cy, seed + 13);
					px = qx;
					py = qy;
				} else if (d < d2) {
					d2 = d;
				}
			}
		}
		out[0] = d1;
		out[1] = d2;
		out[2] = id;
		out[3] = px;
		out[4] = py;
	}

	/** Distance outside (positive) or inside (negative) a box centred on the origin. */
	public static float box(float x, float y, float hw, float hh) {
		float dx = Math.abs(x) - hw, dy = Math.abs(y) - hh;
		float ox = Math.max(dx, 0), oy = Math.max(dy, 0);
		return (float) Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(dx, dy), 0);
	}

	public static float roundBox(float x, float y, float hw, float hh, float r) {
		return box(x, y, hw - r, hh - r) - r;
	}

	/** Distance from a point to the segment a to b. */
	public static float seg(float x, float y, float ax, float ay, float bx, float by) {
		float vx = bx - ax, vy = by - ay, wx = x - ax, wy = y - ay;
		float t = sat((wx * vx + wy * vy) / (vx * vx + vy * vy));
		return (float) Math.hypot(wx - vx * t, wy - vy * t);
	}

	public static float len(float x, float y) {
		return (float) Math.sqrt(x * x + y * y);
	}

	/** True inside a polygon given as x0, y0, x1, y1, ... */
	public static boolean poly(float x, float y, float... pts) {
		boolean in = false;
		int n = pts.length / 2;
		for (int i = 0, j = n - 1; i < n; j = i++) {
			float xi = pts[i * 2], yi = pts[i * 2 + 1], xj = pts[j * 2], yj = pts[j * 2 + 1];
			if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) in = !in;
		}
		return in;
	}

	/** Half the width of a heater shield at height y: straight sides down to the shoulder, then curving to a point. */
	public static float heater(float y, float halfWidth, float top, float shoulder, float bottom, float power) {
		if (y < top || y > bottom) return -1;
		if (y <= shoulder) return halfWidth;
		float t = (y - shoulder) / (bottom - shoulder);
		return halfWidth * (1 - (float) Math.pow(t, power));
	}
}
