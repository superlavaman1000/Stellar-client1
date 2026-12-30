package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

/**
 * Stormfront: a heavy storm ceiling boiling overhead with torn scud racing under it and curtains of rain sweeping the
 * horizon, lit from inside by flashes of lightning, with forked bolts cracking down near and far.
 */
final class Stormfront extends SkyArt {
	/** Layer 2 is the cloud ceiling; layer 3 the same clouds lit by a flash. */
	private static final int CEILING = 2, LIT = 3, BOLT_COUNT = 4, FAR = 3;
	private static final float EVERY = 6.5f;
	private int bolts, far, scud, rain;

	@Override
	public int layers() {
		return 4;
	}

	private static float cover(float x, float y, float z) {
		return clouds(x, y, z, 0.85f, 0.66f, 0.42f, 401);
	}

	/** Shafts of rain hanging from the clouds: broad curtains of fine streaks, torn at the foot. */
	@Override
	public int strip(int k, float u, float v) {
		if (k == 1) return 0;
		double t = u * Math.PI * 2;
		float cu = (float) Math.cos(t), su = (float) Math.sin(t);
		float shaft = smooth(-0.2f, 0.6f, noise(cu * 3 + 0.5f * v, su * 3, 0.3f, 411));
		float streak = 0.72f + 0.28f * noise(cu * 70, su * 70, v * 0.8f, 412);
		return argb(Math.round(shaft * streak * smooth(0, 0.75f, v) * (1 - smooth(0.75f, 1, v) * 0.7f) * 190), 0xFFFFFFFF);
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
				int c = mix(0xFF343B49, 0xFFA2AABC, sat((1 - d) * 1.5f + detail * 0.4f - 0.25f));
				c = mix(c, 0xFF262B35, smooth(0.6f, 1, d) * 0.5f);
				return argb(Math.round(d * 0.97f * 255 * smooth(-0.02f, 0.1f, y)), c);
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
		bolts = m.sections.size();
		for (int k = 0; k < BOLT_COUNT; k++) {
			m.begin();
			float[] d = dir(k * 0.25f, 0.2f + 0.04f * k);
			m.sprite(SkyAtlas.GLOW, d[0], d[1] + 0.12f, d[2], 85, 80, 0, 0x90B8B4FF);
			m.upright(SkyAtlas.BOLT + k % 2, d[0], d[1], d[2], 84, 22 + 4 * k, 40 + 5 * (k % 2), 0xFFFFFFFF);
		}
		// far strikes: a small bolt under a patch of lit cloud
		far = m.sections.size();
		for (int k = 0; k < FAR; k++) {
			m.begin();
			float[] d = dir(0, 0.13f), c = dir(0.004f, 0.24f);
			m.sprite(SkyAtlas.GLOW, c[0], c[1], c[2], 88, 46 + 10 * k, 0, 0xA0C4C8FF);
			if (k > 0) m.upright(SkyAtlas.BOLT + k % 2, d[0], d[1], d[2], 87, 8, 17, 0xE0F0EEFF);
		}
		// torn scraps of low cloud, in two sets blown at different speeds
		scud = m.sections.size();
		java.util.Random rnd = new java.util.Random(4407);
		for (int s = 0; s < 2; s++) {
			m.begin();
			for (int i = 0; i < 26; i++) {
				float[] d = dir((i + rnd.nextFloat()) / 26, 0.1f + 0.5f * rnd.nextFloat() * rnd.nextFloat() + 0.12f * s);
				float w = 26 + 30 * rnd.nextFloat();
				m.upright(SkyAtlas.PUFF, d[0], d[1], d[2], 78 - 4 * s, w, w * 0.38f, argb(120 + rnd.nextInt(90), 0xFFFFFFFF));
			}
		}
		rain = m.sections.size();
		m.begin();
		m.band(0, 0, 1, -0.02f, 0.46f, 83, 96, 1, 0.5f, 3, 0, 0xFFFFFFFF, 0);
		m.begin();
		m.band(0, 0, 1, -0.02f, 0.34f, 81, 96, 2, 0.4f, 5, 1.4f, 0xD0FFFFFF, 0);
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
		f.layer(1, t * 0.2f, f.under());
		f.layer(0, t * 0.2f, day);
		float roll = t * 1.15f, shade = 0.44f + 0.56f * day;
		// a darker, higher deck behind the low ceiling, both boiling: masses swell up and tear apart as they roll
		billow(f, CEILING, roll * 0.5f, 38, 16, 1.25f, 406, shade * 0.6f, shade * 0.63f, shade * 0.72f, 0.8f);
		// far-off strikes flicker behind the near ceiling, each in its own patch of cloud
		if (f.animate) for (int k = 0; k < FAR; k++) {
			float every = 2.3f + 1.1f * k, local = t / every + k * 0.37f;
			int n = (int) Math.floor(local);
			float in = (local - n) * every - hash(n, k, 5, 407) * (every - 0.8f);
			if (in < 0 || in > 0.8f) continue;
			float fl = (float) Math.exp(-in * 9) + (in > 0.2f ? 0.6f * (float) Math.exp(-(in - 0.2f) * 8) : 0);
			f.addLit(far + k, yaw(360 * hash(n, k, 6, 407)), 1, 1, 1, sat(fl) * (0.75f + 0.25f * f.night));
		}
		billow(f, CEILING, roll, 27, 24, 1, 408, shade, shade, shade * 1.06f, 0.9f);
		float wet = shade * (0.66f + 0.2f * f.night);
		for (int k = 0; k < 2; k++)
			f.add(rain + k, yaw(t * (1.6f + 1.3f * k)), wet, wet * 1.05f, wet * 1.16f, 0.5f + 0.22f * (float) Math.sin(t * (0.23f + 0.1f * k) + k * 2));
		for (int k = 0; k < 2; k++)
			f.add(scud + k, yaw(t * (2.6f + 1.9f * k)).translate(0, 1.5f * (float) Math.sin(t * 0.3f + k), 0), shade * 0.36f, shade * 0.39f, shade * 0.46f, 0.7f);
		if (!f.animate) return;
		int[] strike = new int[1];
		float fl = flash(t, strike);
		if (fl <= 0.01f) return;
		f.addLit(LIT, yaw(roll), 1, 1, 1, fl * (0.5f + 0.3f * f.night));
		int k = Math.floorMod(strike[0], BOLT_COUNT);
		float spin = hash(strike[0], 2, 0, 404) * 360;
		f.addLit(bolts + k, yaw(spin), 1, 1, 1, sat(fl * 1.6f));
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
