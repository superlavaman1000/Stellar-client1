package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

/**
 * Stormfront: a heavy storm ceiling rolling slowly overhead, lit from inside by flashes of lightning that flicker
 * through the clouds, with forked bolts cracking down to the horizon.
 */
final class Stormfront extends SkyArt {
	/** Layer 2 is the cloud ceiling; layer 3 the same clouds lit by a flash. */
	private static final int CEILING = 2, LIT = 3, BOLTS = 4, BOLT_COUNT = 4;
	private static final float EVERY = 7.5f;

	@Override
	public int layers() {
		return 4;
	}

	private static float cover(float x, float y, float z) {
		return clouds(x, y, z, 0.85f, 0.66f, 0.42f, 401);
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		float mottle = fbm(x * 2.5f, y * 2.5f, z * 2.5f, 5, 402) * 0.5f + 0.5f;
		switch (layer) {
			case 0 -> {
				int c = sky(y, 0xFF8E97A4, 0xFF616A78, 0xFF48505E, 0xFF3A414E);
				return mix(c, 0xFF2C323C, mottle * 0.35f);
			}
			case 1 -> {
				int c = sky(y, 0xFF1E2532, 0xFF151A25, 0xFF0E121B, 0xFF0A0D14);
				return mix(c, 0xFF07090E, mottle * 0.4f);
			}
			case CEILING -> {
				float d = cover(x, y, z);
				float detail = ridge(x * 5, y * 5, z * 5, 4, 403);
				int c = mix(0xFF3B4250, 0xFF8890A2, sat((1 - d) * 1.4f + detail * 0.25f - 0.15f));
				c = mix(c, 0xFF262B35, smooth(0.6f, 1, d) * 0.5f);
				return argb(Math.round(d * 0.95f * 255 * smooth(-0.02f, 0.1f, y)), c);
			}
			default -> {
				// lit from inside: thin parts glow brightest, the edges catch a violet rim
				float d = cover(x, y, z);
				float thin = sat(1 - d * 0.8f);
				int c = mix(0xFFE4E8FF, 0xFFB8A8FF, smooth(0.5f, 1, d));
				float a = d * (0.55f + 0.45f * thin) * (0.5f + 0.5f * mottle) * smooth(-0.02f, 0.1f, y);
				return argb(Math.round(sat(a) * 235), c);
			}
		}
	}

	@Override
	public void mesh(SkyMesh m) {
		for (int k = 0; k < BOLT_COUNT; k++) {
			m.begin();
			float[] d = dir(k * 0.25f, 0.2f + 0.04f * k);
			m.upright(SkyAtlas.BOLT + k % 2, d[0], d[1], d[2], 84, 22 + 4 * k, 40 + 5 * (k % 2), 0xFFFFFFFF);
		}
	}

	/** The flash's brightness at time t (two quick flickers, then dark) and which strike it is. */
	private static float flash(float t, int[] strike) {
		int n = (int) Math.floor(t / EVERY);
		float at = n * EVERY + 1 + hash(n, 0, 0, 404) * (EVERY - 3);
		float in = t - at;
		strike[0] = n;
		if (in < 0 || in > 1.2f) return 0;
		float first = (float) Math.exp(-in * 11);
		float second = in > 0.16f ? 0.8f * (float) Math.exp(-(in - 0.16f) * 7) : 0;
		float third = hash(n, 1, 0, 404) > 0.5f && in > 0.42f ? 0.45f * (float) Math.exp(-(in - 0.42f) * 9) : 0;
		return sat(first + second + third);
	}

	@Override
	public void frame(SkyFrame f) {
		float t = f.time, day = f.day;
		f.layer(1, 0, f.under());
		f.layer(0, 0, day);
		float roll = t * 0.45f;
		float shade = 0.32f + 0.68f * day;
		// a darker, higher deck rolling slower behind the low ceiling, for depth
		f.add(CEILING, yaw(roll * 0.55f + 160).scale(1, 1.25f, 1), shade * 0.78f, shade * 0.8f, shade * 0.86f, 0.5f);
		f.add(CEILING, yaw(roll), shade, shade, shade * 1.04f, 1);
		if (!f.animate) return;
		// faint sheet lightning far off, flickering inside distant clouds between the big strikes
		int tick = (int) Math.floor(t * 6);
		if (hash(tick, 7, 0, 405) > 0.955f) {
			float fade = 1 - (t * 6 - tick);
			f.addLit(LIT, yaw(roll + 120 + 140 * hash(tick, 8, 0, 405)), 0.85f, 0.9f, 1, 0.22f * fade * (0.6f + 0.4f * f.night));
		}
		int[] strike = new int[1];
		float fl = flash(t, strike);
		if (fl <= 0.01f) return;
		f.addLit(LIT, yaw(roll), 1, 1, 1, fl * (0.65f + 0.35f * f.night));
		int k = Math.floorMod(strike[0], BOLT_COUNT);
		float spin = hash(strike[0], 2, 0, 404) * 360;
		f.addLit(BOLTS + k, yaw(spin), 1, 1, 1, sat(fl * 1.6f));
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureNight() {
		return 0.8f;
	}

	@Override
	public float pictureTime() {
		// a strike in the picture's view, caught in its first flicker
		int[] strike = new int[1];
		for (int n = 0; n < 400; n++) {
			float at = n * EVERY + 1 + hash(n, 0, 0, 404) * (EVERY - 3);
			flash(at, strike);
			int k = Math.floorMod(n, BOLT_COUNT);
			float az = k * 0.25f - hash(n, 2, 0, 404);
			az -= (float) Math.floor(az);
			float off = Math.abs(az - pictureAzimuth());
			if (Math.min(off, 1 - off) < 0.03f) return at + 0.03f;
		}
		return 20;
	}

	@Override
	public float pictureAzimuth() {
		return 0.92f;
	}

	@Override
	public float picturePitch() {
		return 0.3f;
	}

	@Override
	public int fog(float night) {
		return mix(0xFF8C939C, 0xFF14171C, night);
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF26302A, 0xFF08090C, night);
	}
}
