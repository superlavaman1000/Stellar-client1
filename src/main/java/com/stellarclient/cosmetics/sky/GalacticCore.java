package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Galactic Core: the heart of the galaxy rising in the south, a blazing golden bulge whose arms of countless stars,
 * torn by dark dust lanes, arch right across the sky. The whole sky wheels slowly round, the core breathes and the
 * odd shooting star falls.
 */
final class GalacticCore extends SkyArt {
	private static final int STARS = 2, STARS_B = 3, CORE_GLOW = 4;
	private final Meteors meteors = new Meteors(5507, 3, 16, 30, 0.25f);
	/** The core's direction, and the normal of the plane the galaxy's band lies in. */
	private static final float[] CORE = dir(0.5f, 0.24f);
	private static final float[] PLANE;

	static {
		float[] tilt = {0.82f, 0.38f, 0.1f};
		float[] n = {CORE[1] * tilt[2] - CORE[2] * tilt[1], CORE[2] * tilt[0] - CORE[0] * tilt[2], CORE[0] * tilt[1] - CORE[1] * tilt[0]};
		float l = (float) Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
		PLANE = new float[] {n[0] / l, n[1] / l, n[2] / l};
	}

	/** The galaxy's light at a direction (ARGB, alpha is how much). */
	private static int galaxy(float x, float y, float z) {
		float across = x * PLANE[0] + y * PLANE[1] + z * PLANE[2];
		float core = glow(x, y, z, CORE, 0.34f), heart = glow(x, y, z, CORE, 0.09f);
		// the band widens towards the core
		float width = 0.1f + 0.12f * core;
		float band = (float) Math.exp(-across * across / (width * width));
		float clumps = fbm(x * 3.4f, y * 3.4f, z * 3.4f, 6, 501) * 0.5f + 0.5f;
		float light = band * (0.35f + 0.65f * clumps) + core * 0.8f + heart * 1.2f;
		// dust lanes along the middle of the band, darkest over the core
		float lanes = smooth(0.5f, 0.92f, ridge(x * 5.5f, y * 5.5f, z * 5.5f, 5, 502));
		float laneBand = (float) Math.exp(-sq(across - 0.012f) / sq(width * 0.42f));
		light *= 1 - 0.82f * lanes * laneBand;
		light *= 1 - 0.45f * laneBand * smooth(0.3f, 0.8f, fbm(x * 8, y * 8, z * 8, 4, 503) * 0.5f + 0.5f);
		int c = mix(0xFF8E9CD6, 0xFFFFD49A, sat(core * 1.3f));
		c = mix(c, 0xFFFFF4E4, sat(heart * 1.5f));
		c = mix(c, 0xFFE58ECB, smooth(0.6f, 0.95f, clumps) * band * 0.35f);
		float grain = stars(x, y, z, 300, 0.6f, 0.2f, 504) * band;
		return argb(Math.round(sat(light * 0.85f + grain * 0.5f) * 255), add(c, 0xFFFFFFFF, grain * 0.4f));
	}

	private static float sq(float v) {
		return v * v;
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		int g = galaxy(x, y, z);
		float a = (g >>> 24) / 255f;
		if (layer == 0) return add(sky(y, 0xFFA6C6EA, 0xFF6F9EDA, 0xFF4171C2, 0xFF2C52A2), g, a * 0.12f);
		int c = sky(y, 0xFF141A30, 0xFF0C1022, 0xFF070914, 0xFF04050C);
		return over(c, argb(Math.round(a * 255), g));
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(5505);
		m.begin();
		scatterStars(m, rnd, 1100, -0.06f, 1.4f, 4.6f, 0xFFFFFFFF, 0xFFD6E2FF, 0xFFFFEAD0, 0xFFFFD2B0);
		m.begin();
		scatterStars(m, rnd, 420, -0.06f, 1.4f, 3.8f, 0xFFFFFFFF, 0xFFFFE2C0);
		// the core's breathing glow
		m.begin();
		m.sprite(SkyAtlas.STAR, CORE[0], CORE[1], CORE[2], 90, 46, 0, 0xB4FFD49A);
		m.sprite(SkyAtlas.STAR, CORE[0], CORE[1], CORE[2], 89, 18, 0, 0xC8FFF2DC);
		meteors.mesh(m, 0xFFFFF0DC);
	}

	@Override
	public void frame(SkyFrame f) {
		// the whole sky wheels slowly round, as the real night sky does (a turn every two hours)
		float t = f.time, turn = t * 0.05f, n = f.night;
		f.layer(1, turn, f.under());
		f.layer(0, turn, f.day);
		if (n < 0.01f) return;
		f.add(STARS, yaw(turn), 1, 1, 1, n * twinkle(t, 1.2f, 0, 0.22f));
		f.add(STARS_B, yaw(turn), 1, 1, 1, n * twinkle(t, 2.7f, 1.9f, 0.5f));
		f.add(CORE_GLOW, yaw(turn), 1, 0.97f, 0.92f, n * (0.42f + 0.18f * (float) Math.sin(t * 0.33f) + 0.08f * (float) Math.sin(t * 1.1f + 1)));
		meteors.frame(f, 0.9f);
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureAzimuth() {
		return 0.5f;
	}

	@Override
	public float picturePitch() {
		return 0.4f;
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF30402E, 0xFF07080C, night);
	}
}
