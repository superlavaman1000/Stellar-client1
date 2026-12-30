package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Galactic Core: the heart of the galaxy rising in the south, a blazing golden bulge whose arms of countless stars,
 * torn by dark dust lanes, arch right across the sky. The whole sky wheels round; at its heart stars whirl in a spiral,
 * sparks are drawn in along it and vanish, and beams of light turn about a core that pulses like a heartbeat.
 */
final class GalacticCore extends SkyArt {
	private static final int STARS = 7, RINGS = 3, INFALL = 4;
	private int stars, core, beams, whirl, infall;
	private final Meteors meteors = new Meteors(5507, 4, 9, 18, 0.25f);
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
		stars = starGroups(m, rnd, STARS, 1520, -0.06f, 1.4f, 4.6f, 0xFFFFFFFF, 0xFFD6E2FF, 0xFFFFEAD0, 0xFFFFD2B0);
		core = m.begin();
		m.sprite(SkyAtlas.GLOW, CORE[0], CORE[1], CORE[2], 90, 60, 0, 0x78FFC07A);
		m.sprite(SkyAtlas.GLOW, CORE[0], CORE[1], CORE[2], 89, 34, 0, 0xC8FFE2B0);
		m.sprite(SkyAtlas.STAR, CORE[0], CORE[1], CORE[2], 88, 20, 0, 0xE0FFF6E6);
		beams = m.sections.size();
		for (int s = 0; s < 2; s++) {
			m.begin();
			int count = 7 + 4 * s;
			for (int k = 0; k < count; k++)
				m.ray(CORE, (float) ((k + 0.5f * rnd.nextFloat()) * Math.PI * 2 / count), 0.01f, 86, 46 + 26 * rnd.nextFloat(), 6 + 7 * rnd.nextFloat(),
					argb(80 + rnd.nextInt(70), rnd.nextBoolean() ? 0xFFFFD49A : 0xFFFFC8E0));
		}
		// the whirlpool: two arms of stars wound round the core, in rings that turn faster the nearer they are
		whirl = m.sections.size();
		for (int s = 0; s < RINGS; s++) {
			m.begin();
			for (int i = 0; i < 360; i++) {
				float away = clamp((s + 0.5f + 0.75f * (float) rnd.nextGaussian()) / RINGS, 0, 1.15f), off = 0.05f + 0.47f * away;
				float turn = (i % 2) * 3.1416f + 3.2f * (float) Math.log(off / 0.05f) + (float) rnd.nextGaussian() * (0.5f - 0.2f * away);
				float[] p = SkyMesh.around(CORE, turn, off, 1);
				int c = ramp(away + 0.3f * rnd.nextFloat(), 0xFFFFF4DC, 0xFFFFD49A, 0xFFF0A8D8, 0xFF9CB4FF);
				m.sprite(SkyAtlas.DUST, p[0], p[1], p[2], 85, 1.2f + 2.2f * rnd.nextFloat() * rnd.nextFloat(), 0, argb(Math.round((110 + rnd.nextInt(140)) * (1 - 0.45f * sat(away))), c));
			}
			// their glow: strongest in the middle of each ring's stretch, so the rings melt into each other
			for (int i = 0; i < 28; i++) {
				float in = (i / 2 + 0.5f) / 14, away = (s - 0.35f + in * 1.7f) / RINGS;
				if (away < 0) continue;
				float off = 0.05f + 0.47f * away;
				float[] p = SkyMesh.around(CORE, (i % 2) * 3.1416f + 3.2f * (float) Math.log(off / 0.05f) + 0.12f * (float) rnd.nextGaussian(), off, 1);
				m.sprite(SkyAtlas.GLOW, p[0], p[1], p[2], 86, 11 + 17 * away, 0, argb(Math.round(105 * (float) Math.sin(in * Math.PI) * (1 - 0.6f * away)), ramp(away, 0xFFFFE0B0, 0xFFF08ED0, 0xFF7E8CFF)));
			}
		}
		// sparks drawn in: each set shrinks towards the core as it turns
		infall = m.sections.size();
		for (int s = 0; s < INFALL; s++) {
			m.begin();
			for (int i = 0; i < 60; i++) {
				float[] p = SkyMesh.around(CORE, rnd.nextFloat() * 6.283f, 0.3f + 0.5f * rnd.nextFloat(), 1);
				m.sprite(SkyAtlas.DUST, p[0], p[1], p[2], 84, 1.2f + 1.8f * rnd.nextFloat(), 0, argb(150 + rnd.nextInt(100), rnd.nextBoolean() ? 0xFFFFE6C0 : 0xFFC8D4FF));
			}
		}
		meteors.mesh(m, 0xFFFFF0DC);
	}

	@Override
	public void frame(SkyFrame f) {
		// the whole sky wheels round, as the real night sky does but quicker (a turn in forty minutes)
		float t = f.time, turn = t * 0.15f, n = f.night, shown = n + 0.22f * f.day;
		f.layer(1, turn, f.under());
		f.layer(0, turn, f.day);
		twinkling(f, stars, STARS, yaw(turn), n);
		// a heartbeat: two swells close together, then a rest
		float beat = t * 0.32f;
		beat -= (float) Math.floor(beat);
		float pulse = !f.animate ? 0.5f : (float) (Math.exp(-Math.pow((beat - 0.2) / 0.09, 2)) + 0.6 * Math.exp(-Math.pow((beat - 0.45) / 0.12, 2)));
		for (int s = 0; s < 2; s++)
			f.add(beams + s, yaw(turn).mul(round(CORE, t * (s == 0 ? 3.2f : -2.1f))), 1, 1, 1, shown * (0.3f + 0.35f * pulse + 0.15f * (float) Math.sin(t * 0.7f + s * 2)));
		for (int s = 0; s < RINGS; s++)
			f.add(whirl + s, yaw(turn).mul(round(CORE, -t * (7.5f - 2.6f * s))), 1, 1, 1, shown * (0.72f + 0.2f * (float) Math.sin(t * (1.1f + 0.3f * s) + s)));
		if (f.animate) for (int s = 0; s < INFALL; s++) {
			float in = t / 13 + s / (float) INFALL;
			in -= (float) Math.floor(in);
			float k = (float) Math.pow(1 - in, 1.5) * 0.97f + 0.03f;
			f.add(infall + s, yaw(turn).mul(round(CORE, -260 * in * in)).mul(squeeze(CORE, k)), 1, 1, 1, shown * sat(in / 0.25f) * sat((1 - in) / 0.12f));
		}
		f.add(core, yaw(turn).mul(squeeze(CORE, 0.92f + 0.2f * pulse)), 1, 0.97f, 0.92f, shown * (0.5f + 0.45f * pulse));
		meteors.frame(f, 0.9f, 0);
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
