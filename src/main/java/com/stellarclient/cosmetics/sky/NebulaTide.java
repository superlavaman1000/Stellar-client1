package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Nebula Tide: deep space washed with clouds of magenta, violet and teal gas, laced with dark dust and bright
 * filaments, while a second veil of glowing wisps drifts slowly the other way across it; by day a violet-blue sky
 * with the nebula's ghost still showing.
 */
final class NebulaTide extends SkyArt {
	private static final int STARS_A = 3, STARS_B = 4, BRIGHT = 5;
	private final Meteors meteors = new Meteors(2205, 3, 15, 27, 0.25f);

	@Override
	public int layers() {
		return 3;
	}

	/** The nebula's colour and how dense it is at a direction. */
	private static int gas(float x, float y, float z, float[] density) {
		float n1 = fbm(x * 1.5f, y * 1.5f, z * 1.5f, 6, 201);
		float n2 = fbm(x * 1.1f + 4, y * 1.1f, z * 1.1f, 4, 202);
		float d = smooth(-0.25f, 0.85f, n1);
		float lanes = ridge(x * 2.2f, y * 2.2f, z * 2.2f, 5, 203);
		d *= 1 - 0.65f * smooth(0.55f, 0.9f, lanes);
		density[0] = d;
		int c = ramp(n2 * 0.5f + 0.5f, 0xFF2A1466, 0xFF6A1F96, 0xFFC8388E, 0xFFFF6E8A, 0xFF35C8D8);
		float fil = (float) Math.pow(ridge(x * 3.1f + 2, y * 3.1f, z * 3.1f, 5, 204), 5);
		return add(c, 0xFFFFD8F0, fil * d * 0.9f);
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		float[] d = new float[1];
		if (layer == 2) {
			// the drifting veil: thin glowing wisps, see-through between them
			float n = fbm(x * 2.4f - 3, y * 2.4f, z * 2.4f + 1, 6, 211);
			float w = smooth(0.15f, 0.75f, n) * (0.6f + 0.4f * ridge(x * 4, y * 4, z * 4, 4, 212));
			int c = ramp(fbm(x * 0.9f, y * 0.9f, z * 0.9f, 3, 213) * 0.5f + 0.5f, 0xFF7C4DFF, 0xFFFF5FA8, 0xFF5FE6FF);
			return argb(Math.round(w * 170), add(c, 0xFFFFFFFF, w * 0.25f));
		}
		int g = gas(x, y, z, d);
		if (layer == 0) {
			int c = sky(y, 0xFFCFC8F2, 0xFFA3A2EA, 0xFF7276D8, 0xFF4E4CB8, 0xFF3A3698);
			return add(c, g, d[0] * 0.16f);
		}
		int c = sky(y, 0xFF140E30, 0xFF0D0A24, 0xFF080616, 0xFF05040E);
		c = add(c, g, d[0] * 0.62f);
		return add(c, 0xFFFFFFFF, stars(x, y, z, 260, 0.35f, 0.22f, 214) * 0.22f);
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(2202);
		m.begin();
		scatterStars(m, rnd, 600, -0.06f, 1.5f, 4.2f, 0xFFFFFFFF, 0xFFFFDDF2, 0xFFCDE8FF);
		m.begin();
		scatterStars(m, rnd, 420, -0.06f, 1.4f, 3.4f, 0xFFFFFFFF, 0xFFE0D4FF);
		m.begin();
		scatterStars(m, rnd, 36, 0.05f, 5, 8.5f, 0xFFFFC2E6, 0xFFB8E4FF, 0xFFFFFFFF);
		meteors.mesh(m, 0xFFFFE2F6);
	}

	@Override
	public void frame(SkyFrame f) {
		float t = f.time;
		float base = t * 0.1f;
		f.layer(1, base, f.under());
		f.layer(0, base, f.day);
		float n = f.night;
		if (n > 0.01f) {
			f.add(STARS_A, yaw(base), 1, 1, 1, n * twinkle(t, 1.2f, 0.5f, 0.2f));
			f.add(STARS_B, yaw(base), 1, 1, 1, n * twinkle(t, 2.6f, 2.2f, 0.45f));
			f.add(BRIGHT, yaw(base), 1, 1, 1, n * twinkle(t, 0.7f, 1, 0.25f));
			// the bright stars' own slower shimmer, a little out of step
			f.add(BRIGHT, yaw(base + 0.15f), 1, 0.9f, 1, n * 0.35f * twinkle(t, 0.31f, 2.6f, 0.9f));
			meteors.frame(f, 0.85f);
		}
		f.layer(2, -t * 0.32f + 25 * (float) Math.sin(t * 0.004f), 0.18f + 0.72f * n);
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureAzimuth() {
		return 0.15f;
	}

	@Override
	public float picturePitch() {
		return 0.55f;
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF3A3466, 0xFF0A0816, night);
	}
}
