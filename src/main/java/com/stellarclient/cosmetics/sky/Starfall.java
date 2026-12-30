package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;
import org.joml.Matrix4f;

/**
 * Starfall: a deep, clear night thick with twinkling stars and a faint river of light, where shooting stars streak
 * across all the time, now here, now there, showers pour down every minute and fireballs leave trails of sparks; by day a
 * clean high blue with wisps of cloud, where the brightest still show.
 */
final class Starfall extends SkyArt {
	private static final int WISPS = 2, STARS = 7, STREAK_COUNT = 22;
	private static final float FIRE_EVERY = 21;
	/** The fireball: where it starts, which way it goes (level, a little down) and the axis that carries it. */
	private static final float[] FIRE = dir(0, 0.62f), FIRE_ALONG = norm(0.94f, -0.34f * 0.784f, -0.34f * 0.62f), FIRE_AXIS = cross(FIRE, FIRE_ALONG);
	private int stars, streaks, fire, trail;
	/** A meteor shower every minute: a burst of extra streaks. */
	private final Meteors shower = new Meteors(3309, 14, 1.3f, 2.8f, 0.3f);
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
			period[k] = 4 + 5 * rnd.nextFloat();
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
	public int layers() {
		return 3;
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		if (layer == WISPS) {
			float k = 1 / Math.max(0.15f, y + 0.2f);
			float w = smooth(0.4f, 0.9f, fbm(x * k * 2.6f, y * 2, z * k * 0.8f, 5, 311) * 0.5f + 0.5f) * smooth(0.02f, 0.3f, y);
			return argb(Math.round(w * 165), 0xFFFFFFFF);
		}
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
		stars = starGroups(m, rnd, STARS, 1520, -0.06f, 1.4f, 4.6f, 0xFFFFFFFF, 0xFFD2E2FF, 0xFFFFF1DA, 0xFFC4D8FF, 0xFFFFE6C8);
		streaks = m.sections.size();
		for (int k = 0; k < STREAK_COUNT; k++) {
			m.begin();
			float[] d = start[k], a = along[k];
			m.longSprite(SkyAtlas.STREAK, d[0], d[1], d[2], 88, 22 + 9 * (k % 4), 1.7f + 0.6f * (k % 3), a[0], a[1], a[2], 0xFFFFFFFF);
		}
		// the fireball: a long burning tail with a glowing head, and the trail of sparks it leaves hanging
		float[] d = FIRE, a = FIRE_ALONG;
		fire = m.begin();
		m.longSprite(SkyAtlas.STREAK, d[0], d[1], d[2], 87, 58, 5.5f, a[0], a[1], a[2], 0xFFFFD9A0);
		m.longSprite(SkyAtlas.STREAK, d[0], d[1], d[2], 86, 34, 3, a[0], a[1], a[2], 0xFFFFFFFF);
		float[] head = norm(d[0] * 86 + a[0] * 24, d[1] * 86 + a[1] * 24, d[2] * 86 + a[2] * 24);
		m.sprite(SkyAtlas.GLOW, head[0], head[1], head[2], 88, 20, 0, 0xC0FFC070);
		trail = m.begin();
		for (int i = 0; i < 90; i++) {
			float go = -0.2f + 1.15f * rnd.nextFloat(), off = (rnd.nextFloat() - 0.5f) * 0.05f;
			float cs = (float) Math.cos(go), sn = (float) Math.sin(go);
			float[] p = norm(d[0] * cs + a[0] * sn + FIRE_AXIS[0] * off, d[1] * cs + a[1] * sn + FIRE_AXIS[1] * off, d[2] * cs + a[2] * sn + FIRE_AXIS[2] * off);
			m.sprite(SkyAtlas.DUST, p[0], p[1], p[2], 86, 0.8f + 1.8f * rnd.nextFloat(), 0, argb(110 + rnd.nextInt(140), rnd.nextBoolean() ? 0xFFFFC880 : 0xFFFFF0D8));
		}
		shower.mesh(m, 0xFFE4EEFF);
	}

	/** A streak's state at time t: {how far it has gone (radians), how bright, which pass}, or null when it's resting. */
	private float[] streak(int k, float t) {
		float local = t + offset[k];
		int pass = (int) Math.floor(local / period[k]);
		float in = local - pass * period[k];
		float life = 0.8f + 0.6f * hash(pass, k, 0, 305);
		if (in > life) return null;
		float a = sat(in / 0.08f) * sat((life - in) / 0.3f);
		return new float[] {in * (0.55f + 0.25f * hash(pass, k, 1, 305)), a, pass};
	}

	@Override
	public void frame(SkyFrame f) {
		// the sky wheels slowly round, its river of light with it
		float n = f.night, t = f.time, turn = t * 0.14f;
		f.layer(1, turn, f.under());
		f.layer(0, 0, f.day);
		billow(f, WISPS, t * 0.6f, 40, 24, 1, 3310, 1, 1, 1, f.day * 0.9f);
		twinkling(f, stars, STARS, yaw(turn), n);
		if (!f.animate) return;
		// about once a minute a shower of extra streaks; by day only the brightest show, faintly
		float burst = burst(t, 60, 16, 306);
		if (burst > 0.01f) shower.frame(f, burst, burst * 0.3f);
		float shown = n + 0.28f * f.day;
		for (int k = 0; k < STREAK_COUNT; k++) {
			float[] s = streak(k, t);
			if (s == null) continue;
			float spin = hash((int) s[2], k, 2, 305) * 360;
			Matrix4f m = yaw(spin).rotate(s[0], axis[k][0], axis[k][1], axis[k][2]);
			f.add(streaks + k, m, 1, 1, 1, shown * s[1]);
		}
		// every twenty seconds or so a fireball crosses the sky and leaves its sparks behind
		int pass = (int) Math.floor(t / FIRE_EVERY);
		float in = t - pass * FIRE_EVERY - (FIRE_EVERY - 8) * hash(pass, 3, 0, 307);
		if (in < 0 || in > 7) return;
		Matrix4f way = yaw(hash(pass, 4, 0, 307) * 360);
		float life = 2.1f, went = Math.min(in, life);
		float spark = sat(in / 0.6f) * sat((7 - in) / 4.2f);
		f.add(trail, new Matrix4f(way).translate(0, -0.5f * Math.max(0, in - 1), 0), 1, 1 - 0.1f * in, 1 - 0.13f * in, shown * spark * (0.75f + 0.25f * (float) Math.sin(t * 17)));
		if (in < life) {
			float a = sat(in / 0.15f) * sat((life - in) / 0.5f) * (0.88f + 0.12f * (float) Math.sin(t * 31));
			f.add(fire, new Matrix4f(way).rotate(went * 0.42f, FIRE_AXIS[0], FIRE_AXIS[1], FIRE_AXIS[2]), 1, 1, 1, shown * a);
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
