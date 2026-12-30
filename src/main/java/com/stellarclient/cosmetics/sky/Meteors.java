package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;
import org.joml.Matrix4f;

/**
 * Shooting stars any night sky can have: a few streaks, each crossing the sky now and then at its own pace, starting
 * somewhere new every pass (the streak's section is turned round the vertical by a hash of the pass). Starfall has
 * its own, busier shower; the other skies add a quieter one of these.
 */
final class Meteors {
	private final int count;
	private final float[][] start, along, axis;
	private final float[] period, offset, length;
	private final int salt;
	private int first = -1;

	/** count streaks, each coming round every minPeriod to maxPeriod seconds, from minY up. */
	Meteors(long seed, int count, float minPeriod, float maxPeriod, float minY) {
		this.count = count;
		this.salt = (int) (seed & 0xFFFF);
		start = new float[count][];
		along = new float[count][];
		axis = new float[count][];
		period = new float[count];
		offset = new float[count];
		length = new float[count];
		Random rnd = new Random(seed);
		for (int k = 0; k < count; k++) {
			float[] d = SkyArt.dir(rnd.nextFloat(), minY + (0.85f - minY) * rnd.nextFloat());
			// across the line of sight, mostly downwards and to one side
			float side = rnd.nextBoolean() ? 1 : -1;
			float[] east = norm(-d[2], 0, d[0]);
			float[] down = cross(cross(d, new float[] {0, -1, 0}), d);
			down = norm(down[0], down[1], down[2]);
			float m = 0.45f + 0.35f * rnd.nextFloat();
			float[] a = norm(down[0] * m + east[0] * side * (1 - m), down[1] * m, down[2] * m + east[2] * side * (1 - m));
			float dot = a[0] * d[0] + a[1] * d[1] + a[2] * d[2];
			a = norm(a[0] - d[0] * dot, a[1] - d[1] * dot, a[2] - d[2] * dot);
			start[k] = d;
			along[k] = a;
			float[] ax = cross(d, a);
			axis[k] = norm(ax[0], ax[1], ax[2]);
			period[k] = minPeriod + (maxPeriod - minPeriod) * rnd.nextFloat();
			offset[k] = rnd.nextFloat() * period[k];
			length[k] = 16 + 14 * rnd.nextFloat();
		}
	}

	/** Adds the streaks' sections (one each) to the mesh. */
	void mesh(SkyMesh m, int color) {
		for (int k = 0; k < count; k++) {
			int s = m.begin();
			if (k == 0) first = s;
			float[] d = start[k], a = along[k];
			m.longSprite(SkyAtlas.STREAK, d[0], d[1], d[2], 88, length[k], 1.3f + 0.5f * (k % 2), a[0], a[1], a[2], color);
		}
	}

	/** Draws the streaks crossing the sky right now, this strong by night and by day. */
	void frame(SkyFrame f, float byNight, float byDay) {
		float alpha = f.night * byNight + f.day * byDay;
		if (first < 0 || !f.animate || alpha < 0.03f) return;
		for (int k = 0; k < count; k++) {
			float local = f.time + offset[k];
			int pass = (int) Math.floor(local / period[k]);
			float in = local - pass * period[k];
			float life = 0.7f + 0.4f * hash(pass, k, 0, salt);
			if (in > life) continue;
			float a = sat(in / 0.08f) * sat((life - in) / 0.3f);
			float travel = in * (0.5f + 0.3f * hash(pass, k, 1, salt));
			float spin = hash(pass, k, 2, salt) * 360;
			Matrix4f mat = SkyArt.yaw(spin).rotate(travel, axis[k][0], axis[k][1], axis[k][2]);
			f.add(first + k, mat, 1, 1, 1, a * alpha);
		}
	}

	private static float[] norm(float x, float y, float z) {
		float l = (float) Math.sqrt(x * x + y * y + z * z);
		return new float[] {x / l, y / l, z / l};
	}

	private static float[] cross(float[] a, float[] b) {
		return new float[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}
}
