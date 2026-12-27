package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Borealis: a clear polar night with curtains of green and violet light rippling across the northern sky,
 * folding and shimmering as they drift; by day a crisp, deep arctic blue with thin high cloud.
 */
final class Borealis extends SkyArt {
	private static final int STARS_A = 2, STARS_B = 3, GLOW = 4, CURTAIN_A = 5, CURTAIN_B = 6, CURTAIN_C = 7;
	private final Meteors meteors = new Meteors(1103, 3, 14, 26, 0.3f);

	@Override
	public int paint(int layer, float x, float y, float z) {
		if (layer == 0) {
			int c = sky(y, 0xFFA9CBEA, 0xFF6E9FD8, 0xFF3A70BE, 0xFF22509E);
			float k = 1 / Math.max(0.15f, y + 0.2f);
			float cirrus = smooth(0.35f, 0.85f, fbm(x * k * 0.9f, y * 2, z * k * 3.2f, 5, 11) * 0.5f + 0.5f) * smooth(0.03f, 0.35f, y);
			return mix(c, 0xFFF4F8FF, cirrus * 0.45f);
		}
		int c = sky(y, 0xFF123040, 0xFF0B1E30, 0xFF07122A, 0xFF040A18, 0xFF02050E);
		// a faint green airglow along the northern horizon
		float north = 0.5f + 0.5f * -z;
		c = add(c, 0xFF1E8A5E, (float) Math.exp(-sq((y - 0.06f) / 0.12f)) * (0.12f + 0.25f * north));
		return c;
	}

	private static float sq(float v) {
		return v * v;
	}

	@Override
	public int strip(int k, float u, float v) {
		double t = u * Math.PI * 2;
		float cu = (float) Math.cos(t), su = (float) Math.sin(t);
		if (k == 0) {
			// curtain: fine vertical rays, bright along the lower edge, fading upwards into violet
			float rays = noise(cu * 20, su * 20, v * 0.7f, 21) * 0.5f + 0.5f;
			float rays2 = noise(cu * 46, su * 46, v * 0.4f, 22) * 0.5f + 0.5f;
			float cluster = noise(cu * 3.5f, su * 3.5f, 0.2f, 23) * 0.5f + 0.5f;
			float edge = 0.88f + 0.035f * noise(cu * 3, su * 3, 0.7f, 24) + 0.02f * noise(cu * 11, su * 11, 0.2f, 26);
			float body = v < edge ? (float) Math.exp(-(edge - v) * 3.0f) : sat(1 - (v - edge) / 0.05f);
			float i = body * (0.25f + 0.75f * rays * rays) * (0.55f + 0.45f * rays2) * (0.15f + 0.85f * smooth(0.2f, 0.8f, cluster));
			int c = ramp(sat(v), 0xFFB26BFF, 0xFF8E7CFF, 0xFF45E0B4, 0xFF6CFFA8, 0xFF9CFFC4);
			c = mix(c, 0xFFFF8FC8, smooth(0.93f, 0.99f, v) * 0.6f);
			return argb(Math.round(sat(i * 1.25f) * 245), c);
		}
		// soft glow behind the curtains
		float cluster = noise(cu * 2.5f, su * 2.5f, 0.6f, 25) * 0.5f + 0.5f;
		float i = (float) Math.exp(-sq((v - 0.72f) / 0.24f)) * (0.4f + 0.6f * cluster);
		return argb(Math.round(i * 150), mix(0xFF2FD39A, 0xFF7A6CFF, sat(0.7f - v)));
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(1101);
		m.begin();
		scatterStars(m, rnd, 650, -0.06f, 1.5f, 4.4f, 0xFFFFFFFF, 0xFFD4E4FF, 0xFFFFF0DC);
		m.begin();
		scatterStars(m, rnd, 450, -0.06f, 1.5f, 3.6f, 0xFFFFFFFF, 0xFFC8DCFF);
		m.begin();
		m.band(1, 0.70f, 1.40f, 0.03f, 0.70f, 86, 72, 1, 0.3f, 1.5f, 0.4f, 0xFFFFFFFF, 0.22f);
		m.begin();
		m.band(0, 0.80f, 1.24f, 0.09f, 0.80f, 80, 160, 1.3f, 1.5f, 2.6f, 0.0f, 0xFFFFFFFF, 0.18f);
		m.begin();
		m.band(0, 0.92f, 1.40f, 0.22f, 1.08f, 77, 160, 1.6f, 1.7f, 3.3f, 1.3f, 0xE6FFFFFF, 0.18f);
		m.begin();
		m.band(0, 0.56f, 0.86f, 0.07f, 0.55f, 82, 120, 0.9f, 1.3f, 2.2f, 2.1f, 0xD8FFFFFF, 0.22f);
		meteors.mesh(m, 0xFFE8FFF4);
	}

	@Override
	public void frame(SkyFrame f) {
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
		float n = f.night, t = f.time;
		if (n < 0.01f) return;
		float turn = t * 0.03f;
		f.add(STARS_A, yaw(turn), 1, 1, 1, n * twinkle(t, 1.1f, 0, 0.15f));
		f.add(STARS_B, yaw(turn), 1, 1, 1, n * twinkle(t, 2.3f, 1.7f, 0.4f));
		meteors.frame(f, 0.8f);
		// now and then the lights surge: brighter, quicker and a little more violet for a few seconds
		float surge = surge(t);
		f.add(GLOW, yaw((float) Math.sin(t * 0.02f) * 4), 1, 1, 1, n * (0.75f + 0.25f * (float) Math.sin(t * 0.13f)) * (1 + 0.35f * surge));
		int[] curtains = {CURTAIN_A, CURTAIN_B, CURTAIN_C};
		float[][] tints = {{1, 1, 1}, {0.92f, 1, 0.96f}, {0.9f, 0.82f, 1}};
		for (int k = 0; k < 3; k++) {
			float pulse = (0.72f + 0.28f * (float) Math.sin(t * (0.19f + 0.05f * k) + k * 2.1f)) * (1 + 0.45f * surge);
			float drift = (float) Math.sin(t * (0.031f + 0.009f * k) + k) * 6;
			float s = 0.5f + 0.5f * (float) Math.sin(t * (0.8f + 0.2f * k) + k * 1.3f);
			float[] c = {tints[k][0] * (1 + 0.12f * surge), tints[k][1] * (1 - 0.1f * surge), tints[k][2]};
			f.add(curtains[k], yaw(drift), c[0], c[1], c[2], n * pulse * (0.5f + 0.45f * s));
			f.add(curtains[k], yaw(drift + 1.1f + 0.7f * (float) Math.sin(t * 0.43f + k)), c[0], c[1], c[2], n * pulse * (0.5f + 0.45f * (1 - s)) * 0.75f);
		}
	}

	/** 0 most of the time; rises and falls over a few seconds about every 50 seconds. */
	private static float surge(float t) {
		float period = 50, in = t % period;
		float at = 8 + 30 * hash((int) (t / period), 0, 0, 1104);
		float d = (in - at) / 4.5f;
		return d < -1 || d > 1 ? 0 : 0.5f + 0.5f * (float) Math.cos(d * Math.PI);
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float picturePitch() {
		return 0.46f;
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF2E4A5A, 0xFF0A141C, night);
	}
}
