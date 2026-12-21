package com.stellarclient.cosmetics.sky;

/**
 * The painting kit for the skies: smooth 3D noise (so a sky painted from directions has no seams), fractal
 * noise, colour mixing and ramps. Colours are ARGB ints; positions are directions (unit vectors, y up).
 */
final class SkyPaint {
	private SkyPaint() {
	}

	// ------------------------------------------------------------------ numbers

	static float clamp(float v, float lo, float hi) {
		return v < lo ? lo : v > hi ? hi : v;
	}

	static float sat(float v) {
		return v < 0 ? 0 : v > 1 ? 1 : v;
	}

	static float smooth(float e0, float e1, float v) {
		float t = sat((v - e0) / (e1 - e0));
		return t * t * (3 - 2 * t);
	}

	static float lerp(float a, float b, float t) {
		return a + (b - a) * t;
	}

	/** Stable pseudo-random number in [0, 1) for three integers and a salt. */
	static float hash(int x, int y, int z, int salt) {
		int h = x * 374761393 + y * 668265263 + z * 1440662683 + salt * 1274126177;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / (float) 0x1000000;
	}

	private static float grad(int ix, int iy, int iz, int salt, float dx, float dy, float dz) {
		int h = (int) (hash(ix, iy, iz, salt) * 12);
		// the twelve edge directions of a cube
		return switch (h) {
			case 0 -> dx + dy;
			case 1 -> -dx + dy;
			case 2 -> dx - dy;
			case 3 -> -dx - dy;
			case 4 -> dx + dz;
			case 5 -> -dx + dz;
			case 6 -> dx - dz;
			case 7 -> -dx - dz;
			case 8 -> dy + dz;
			case 9 -> -dy + dz;
			case 10 -> dy - dz;
			default -> -dy - dz;
		};
	}

	private static float fade(float t) {
		return t * t * t * (t * (t * 6 - 15) + 10);
	}

	/** Smooth gradient noise, about -1 to 1. */
	static float noise(float x, float y, float z, int salt) {
		int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
		float fx = x - ix, fy = y - iy, fz = z - iz;
		float u = fade(fx), v = fade(fy), w = fade(fz);
		float n000 = grad(ix, iy, iz, salt, fx, fy, fz);
		float n100 = grad(ix + 1, iy, iz, salt, fx - 1, fy, fz);
		float n010 = grad(ix, iy + 1, iz, salt, fx, fy - 1, fz);
		float n110 = grad(ix + 1, iy + 1, iz, salt, fx - 1, fy - 1, fz);
		float n001 = grad(ix, iy, iz + 1, salt, fx, fy, fz - 1);
		float n101 = grad(ix + 1, iy, iz + 1, salt, fx - 1, fy, fz - 1);
		float n011 = grad(ix, iy + 1, iz + 1, salt, fx, fy - 1, fz - 1);
		float n111 = grad(ix + 1, iy + 1, iz + 1, salt, fx - 1, fy - 1, fz - 1);
		float x00 = lerp(n000, n100, u), x10 = lerp(n010, n110, u), x01 = lerp(n001, n101, u), x11 = lerp(n011, n111, u);
		return lerp(lerp(x00, x10, v), lerp(x01, x11, v), w);
	}

	/** Fractal noise: octaves of noise, each twice as fine and half as strong; about -1 to 1. */
	static float fbm(float x, float y, float z, int octaves, int salt) {
		float sum = 0, amp = 0.5f, norm = 0;
		for (int i = 0; i < octaves; i++) {
			sum += amp * noise(x, y, z, salt + i * 31);
			norm += amp;
			amp *= 0.5f;
			x = x * 2.03f + 1.7f;
			y = y * 2.03f - 3.1f;
			z = z * 2.03f + 0.6f;
		}
		return sum / norm * 1.6f;
	}

	/** Ridged fractal noise, 0 to 1: thin bright ridges (filaments, dust lanes). */
	static float ridge(float x, float y, float z, int octaves, int salt) {
		float sum = 0, amp = 0.5f, norm = 0;
		for (int i = 0; i < octaves; i++) {
			float n = 1 - Math.abs(noise(x, y, z, salt + i * 37));
			sum += amp * n * n;
			norm += amp;
			amp *= 0.5f;
			x = x * 2.07f + 0.3f;
			y = y * 2.07f + 1.9f;
			z = z * 2.07f - 2.4f;
		}
		return sum / norm;
	}

	// ------------------------------------------------------------------ colour

	static int rgb(int r, int g, int b) {
		return 0xFF000000 | clampByte(r) << 16 | clampByte(g) << 8 | clampByte(b);
	}

	static int argb(int a, int rgb) {
		return clampByte(a) << 24 | (rgb & 0xFFFFFF);
	}

	private static int clampByte(int v) {
		return v < 0 ? 0 : v > 255 ? 255 : v;
	}

	static int alpha(int c) {
		return c >>> 24;
	}

	/** Blends a to b, alpha too. */
	static int mix(int a, int b, float t) {
		t = sat(t);
		int aa = a >>> 24, ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
		int ba = b >>> 24, br = b >> 16 & 255, bg = b >> 8 & 255, bb = b & 255;
		return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
	}

	/** Adds light: c plus add's colour times k (alpha kept). */
	static int add(int c, int add, float k) {
		int r = (c >> 16 & 255) + Math.round((add >> 16 & 255) * k);
		int g = (c >> 8 & 255) + Math.round((add >> 8 & 255) * k);
		int b = (c & 255) + Math.round((add & 255) * k);
		return (c & 0xFF000000) | clampByte(r) << 16 | clampByte(g) << 8 | clampByte(b);
	}

	/** Scales the colour's brightness (alpha kept). */
	static int mul(int c, float k) {
		return (c & 0xFF000000) | clampByte(Math.round((c >> 16 & 255) * k)) << 16 | clampByte(Math.round((c >> 8 & 255) * k)) << 8
			| clampByte(Math.round((c & 255) * k));
	}

	/** Paints over: top's alpha says how much of it covers c (the result is opaque if c was). */
	static int over(int c, int top) {
		float a = (top >>> 24) / 255f;
		if (a <= 0) return c;
		int ca = c >>> 24;
		float outA = a + ca / 255f * (1 - a);
		if (outA <= 0) return 0;
		float k = a / outA;
		int r = Math.round((c >> 16 & 255) + ((top >> 16 & 255) - (c >> 16 & 255)) * k);
		int g = Math.round((c >> 8 & 255) + ((top >> 8 & 255) - (c >> 8 & 255)) * k);
		int b = Math.round((c & 255) + ((top & 255) - (c & 255)) * k);
		return Math.round(outA * 255) << 24 | clampByte(r) << 16 | clampByte(g) << 8 | clampByte(b);
	}

	/** Evenly spaced colour stops from t = 0 to 1. */
	static int ramp(float t, int... stops) {
		t = sat(t) * (stops.length - 1);
		int i = Math.min(stops.length - 2, (int) t);
		return mix(stops[i], stops[i + 1], t - i);
	}

	/**
	 * A sky gradient by elevation (y, -1 to 1): horizon at y = 0, then the given stops spread over 0 to 1 with
	 * the first ones squeezed towards the horizon (skies change fastest near it).
	 */
	static int sky(float y, int... stops) {
		float e = (float) Math.pow(sat(y), 0.55);
		return ramp(e, stops);
	}

	/** How far round the sky (0 to 1) a direction is: north (-z) is 0, east (+x) 0.25. */
	static float azimuth(float x, float z) {
		float a = (float) (Math.atan2(x, -z) / (Math.PI * 2));
		return a < 0 ? a + 1 : a;
	}

	/** The angle in radians between a direction and another (both unit vectors). */
	static float angle(float x, float y, float z, float ax, float ay, float az) {
		return (float) Math.acos(clamp(x * ax + y * ay + z * az, -1, 1));
	}

	/**
	 * Cells of stars on the sphere for pictures (the real sky draws its stars as sprites): returns the light of
	 * the stars near a direction, 0 to about 1. density is cells across a cube face; chance how many cells hold a star.
	 */
	static float stars(float x, float y, float z, float density, float chance, float size, int salt) {
		float ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
		float u, v;
		int face;
		if (ax >= ay && ax >= az) {
			face = x > 0 ? 0 : 1;
			u = y / ax;
			v = z / ax;
		} else if (ay >= az) {
			face = y > 0 ? 2 : 3;
			u = x / ay;
			v = z / ay;
		} else {
			face = z > 0 ? 4 : 5;
			u = x / az;
			v = y / az;
		}
		float gu = (u * 0.5f + 0.5f) * density, gv = (v * 0.5f + 0.5f) * density;
		int cu = (int) Math.floor(gu), cv = (int) Math.floor(gv);
		float best = 0;
		for (int du = -1; du <= 1; du++)
			for (int dv = -1; dv <= 1; dv++) {
				int iu = cu + du, iv = cv + dv;
				if (hash(iu, iv, face, salt) > chance) continue;
				float px = iu + 0.15f + 0.7f * hash(iu, iv, face, salt + 1), py = iv + 0.15f + 0.7f * hash(iu, iv, face, salt + 2);
				float d = (float) Math.hypot(gu - px, gv - py);
				float b = 0.35f + 0.65f * hash(iu, iv, face, salt + 3);
				float s = size * (0.6f + 0.8f * hash(iu, iv, face, salt + 4));
				float l = b * (float) Math.exp(-d * d / (s * s));
				if (l > best) best = l;
			}
		return best;
	}
}
