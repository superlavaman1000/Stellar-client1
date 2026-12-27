package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;
import org.joml.Matrix4f;

/**
 * Starfall: a deep, clear night thick with twinkling stars and a faint river of light, where shooting stars streak
 * across every few seconds, now here, now there; by day a clean high blue.
 */
final class Starfall extends SkyArt {
	private static final int STARS_A = 2, STARS_B = 3, STARS_C = 4, STREAKS = 5, STREAK_COUNT = 8;
	/** A meteor shower every couple of minutes: a burst of extra streaks for about ten seconds. */
	private final Meteors shower = new Meteors(3309, 10, 1.6f, 3.4f, 0.3f);
	/** Each streak's start direction, the way it falls, the axis that carries it and how long its turn is. */
	private final float[][] start = new float[STREAK_COUNT][], along = new float[STREAK_COUNT][], axis = new float[STREAK_COUNT][];
	private final float[] period = new float[STREAK_COUNT], offset = new float[STREAK_COUNT];
	/** The river of light's axis (the normal of its great circle). */
	private static final float[] RIVER = norm(0.42f, 0.5f, 0.76f);

	Starfall() {
		Random rnd = new Random(3303);
		for (int k = 0; k < STREAK_COUNT; k++) {
			float[] d = dir(rnd.nextFloat(), 0.4f + 0.4f * rnd.nextFloat());
			// a direction across the line of sight, mostly downwards and to one side
			float side = rnd.nextBoolean() ? 1 : -1;
			float[] east = norm(-d[2], 0, d[0]);
			float[] down = cross(cross(d, new float[] {0, -1, 0}), d);
			down = norm(down[0], down[1], down[2]);
			float mixAmt = 0.45f + 0.35f * rnd.nextFloat();
			float[] a = norm(down[0] * mixAmt + east[0] * side * (1 - mixAmt), down[1] * mixAmt, down[2] * mixAmt + east[2] * side * (1 - mixAmt));
			// keep it at right angles to the line of sight
			float dot = a[0] * d[0] + a[1] * d[1] + a[2] * d[2];
			a = norm(a[0] - d[0] * dot, a[1] - d[1] * dot, a[2] - d[2] * dot);
			start[k] = d;
			along[k] = a;
			float[] ax = cross(d, a);
			axis[k] = norm(ax[0], ax[1], ax[2]);
			period[k] = 9 + 9 * rnd.nextFloat();
			offset[k] = rnd.nextFloat() * period[k];
		}
	}

	private static float[] norm(float x, float y, float z) {
		float l = (float) Math.sqrt(x * x + y * y + z * z);
		return new float[] {x / l, y / l, z / l};
	}

	private static float[] cross(float[] a, float[] b) {
		return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		if (layer == 0) return sky(y, 0xFFB0CFEC, 0xFF7AAEE2, 0xFF4381CC, 0xFF2C62B2, 0xFF214E98);
		int c = sky(y, 0xFF1B2846, 0xFF111B34, 0xFF0A1126, 0xFF060A1A, 0xFF03060F);
		float across = x * RIVER[0] + y * RIVER[1] + z * RIVER[2];
		float river = (float) Math.exp(-across * across / 0.03f) * (0.55f + 0.45f * fbm(x * 3, y * 3, z * 3, 5, 301));
		river *= 1 - 0.5f * smooth(0.6f, 0.95f, ridge(x * 4, y * 4, z * 4, 4, 302)) * (float) Math.exp(-across * across / 0.004f);
		c = add(c, 0xFF8C9CD0, sat(river) * 0.2f);
		return add(c, 0xFFFFFFFF, stars(x, y, z, 280, 0.4f, 0.2f, 303) * 0.18f * (0.4f + river));
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(3304);
		m.begin();
		scatterStars(m, rnd, 700, -0.06f, 1.4f, 4.0f, 0xFFFFFFFF, 0xFFD2E2FF, 0xFFFFF1DA);
		m.begin();
		scatterStars(m, rnd, 520, -0.06f, 1.4f, 4.6f, 0xFFFFFFFF, 0xFFC4D8FF);
		m.begin();
		scatterStars(m, rnd, 300, 0.0f, 1.8f, 5.8f, 0xFFFFFFFF, 0xFFFFE6C8, 0xFFBFD6FF);
		for (int k = 0; k < STREAK_COUNT; k++) {
			m.begin();
			float[] d = start[k], a = along[k];
			m.longSprite(SkyAtlas.STREAK, d[0], d[1], d[2], 88, 22 + 10 * (k % 3), 1.5f + 0.4f * (k % 2), a[0], a[1], a[2], 0xFFFFFFFF);
		}
		shower.mesh(m, 0xFFE4EEFF);
	}

	/** How strong the shower is now: 0 most of the time, up to 1 for about ten seconds every 140. */
	private static float showerStrength(float t) {
		float period = 140, in = t % period;
		float at = 20 + 90 * hash((int) (t / period), 0, 0, 306);
		float d = (in - at) / 6;
		return d < -1 || d > 1 ? 0 : 0.5f + 0.5f * (float) Math.cos(d * Math.PI);
	}

	/** A streak's state at time t: {how far it has gone (radians), how bright, which pass}, or null when it's resting. */
	private float[] streak(int k, float t) {
		float local = t + offset[k];
		int pass = (int) Math.floor(local / period[k]);
		float in = local - pass * period[k];
		float life = 0.75f + 0.35f * hash(pass, k, 0, 305);
		if (in > life) return null;
		float a = sat(in / 0.08f) * sat((life - in) / 0.3f);
		return new float[] {in * (0.55f + 0.25f * hash(pass, k, 1, 305)), a, pass};
	}

	@Override
	public void frame(SkyFrame f) {
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
		float n = f.night, t = f.time;
		if (n < 0.01f) return;
		f.add(STARS_A, null, 1, 1, 1, n * twinkle(t, 1.3f, 0, 0.25f));
		f.add(STARS_B, null, 1, 1, 1, n * twinkle(t, 2.4f, 2, 0.5f));
		f.add(STARS_C, null, 1, 1, 1, n * twinkle(t, 0.8f, 4, 0.3f));
		if (!f.animate) return;
		float burst = showerStrength(t);
		if (burst > 0.01f) shower.frame(f, burst);
		for (int k = 0; k < STREAK_COUNT; k++) {
			float[] s = streak(k, t);
			if (s == null) continue;
			float spin = hash((int) s[2], k, 2, 305) * 360;
			Matrix4f m = yaw(spin).rotate(s[0], axis[k][0], axis[k][1], axis[k][2]);
			f.add(STREAKS + k, m, 1, 1, 1, n * s[1]);
		}
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureTime() {
		// a moment with a shooting star in the picture's view
		for (int i = 0; i < 4000; i++) {
			float t = i * 0.05f;
			for (int k = 0; k < STREAK_COUNT; k++) {
				float[] s = streak(k, t);
				if (s == null || s[1] < 0.9f) continue;
				float spin = hash((int) s[2], k, 2, 305);
				float az = azimuth(start[k][0], start[k][2]) - spin;
				az -= (float) Math.floor(az);
				float off = Math.abs(az - pictureAzimuth());
				if (Math.min(off, 1 - off) < 0.05f && start[k][1] < 0.62f) return t;
			}
		}
		return 20;
	}

	@Override
	public float pictureAzimuth() {
		return 0.08f;
	}

	@Override
	public float picturePitch() {
		return 0.5f;
	}
}
