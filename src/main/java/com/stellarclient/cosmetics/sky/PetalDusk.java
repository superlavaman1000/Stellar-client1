package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;
import org.joml.Matrix4f;

/**
 * Petal Dusk: a soft pink and violet dusk with blossom petals drifting down all around, swirling gently as they
 * fall; by night a deep plum sky where the petals glimmer faintly.
 */
final class PetalDusk extends SkyArt {
	private static final int STARS = 2, PETALS = 3, SHELLS = 3;
	/** How tall each falling shell of petals is (world units): one copy above another, so the fall never ends. */
	private static final float SPAN = 90;
	private static final float[] SPEED = {2.6f, 3.4f, 2.1f}, SWIRL = {1.6f, -2.3f, 2.9f};

	@Override
	public int paint(int layer, float x, float y, float z) {
		float wisp = smooth(0.45f, 0.9f, fbm(x * 1.2f / Math.max(0.2f, y + 0.25f), y * 3, z * 1.2f / Math.max(0.2f, y + 0.25f), 5, 701) * 0.5f + 0.5f)
			* smooth(0.02f, 0.3f, y) * (1 - smooth(0.5f, 0.9f, y));
		if (layer == 0) {
			int c = sky(y, 0xFFFFCCD8, 0xFFF6AAC6, 0xFFD69CD4, 0xFFA092D8, 0xFF6E78C8);
			return mix(c, 0xFFFFE2EC, wisp * 0.55f);
		}
		int c = sky(y, 0xFF5A2E56, 0xFF3A2250, 0xFF221844, 0xFF140F30, 0xFF0B0920);
		return mix(c, 0xFF6A3A66, wisp * 0.4f);
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(7707);
		m.begin();
		scatterStars(m, rnd, 380, 0.05f, 1.4f, 3.4f, 0xFFFFFFFF, 0xFFFFDCEA);
		for (int s = 0; s < SHELLS; s++) {
			m.begin();
			int count = 240;
			for (int i = 0; i < count; i++) {
				float dist = 34 + 40 * rnd.nextFloat();
				float y = -14 + SPAN * rnd.nextFloat();
				float a = (float) (rnd.nextFloat() * Math.PI * 2);
				float h = dist;
				float px = (float) Math.sin(a) * h, pz = (float) -Math.cos(a) * h;
				float l = (float) Math.sqrt(px * px + y * y + pz * pz);
				float size = (1.0f + 1.3f * rnd.nextFloat()) * (0.8f + s * 0.15f);
				int alpha = 170 + rnd.nextInt(80);
				m.sprite(SkyAtlas.PETAL + rnd.nextInt(4), px / l, y / l, pz / l, l, size, rnd.nextFloat() * 6.28f, argb(alpha, 0xFFFFFF));
			}
		}
	}

	@Override
	public void frame(SkyFrame f) {
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
		float t = f.time, n = f.night;
		if (n > 0.01f) {
			f.add(STARS, yaw(t * 0.03f), 1, 1, 1, n * twinkle(t, 1.4f, 0, 0.3f));
		}
		float glow = 0.8f + 0.2f * f.day;
		float alpha = 0.7f + 0.22f * f.day;
		for (int s = 0; s < SHELLS; s++) {
			float fall = (t * SPEED[s]) % SPAN;
			// gusts now and then whirl the petals round faster, then let them settle
			float swirl = t * SWIRL[s] + 7 * (float) Math.sin(t * 0.11f + s) + 22 * (float) Math.sin(t * 0.045f + s * 0.7f) + 9 * (float) Math.sin(t * 0.17f + s * 2.3f);
			Matrix4f lower = yaw(swirl).translate(0, -fall, 0);
			Matrix4f upper = yaw(swirl).translate(0, SPAN - fall, 0);
			f.add(PETALS + s, lower, glow, glow * 0.9f, glow, alpha);
			f.add(PETALS + s, upper, glow, glow * 0.9f, glow, alpha);
		}
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureNight() {
		return 0.15f;
	}

	@Override
	public float pictureAzimuth() {
		return 0.6f;
	}

	@Override
	public float picturePitch() {
		return 0.3f;
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF4A3A58, 0xFF0E0A14, night);
	}
}
