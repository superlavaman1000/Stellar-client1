package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Pastel Calm: a gentle sky in peach, blush and baby blue where soft round clouds puff up and float by, hot-air balloons
 * bob along, bubbles drift up and a rainbow comes and goes; by night a hushed lavender sky with softly sparkling stars.
 */
final class PastelCalm extends SkyArt {
	private static final int CLOUDS = 2, STARS = 7, BALLOONS = 6;
	private int stars, balloons, bubbles, rainbow, puffs;
	private final Meteors meteors = new Meteors(9911, 3, 12, 24, 0.35f);

	@Override
	public int layers() {
		return 3;
	}

	/** The rainbow, red outside. */
	@Override
	public int strip(int k, float u, float v) {
		if (k == 1) return 0;
		int c = ramp(v, 0xFFFF9AA8, 0xFFFFC79A, 0xFFFFF0A8, 0xFFB4F0C0, 0xFFA8D8FF, 0xFFC4B4FF);
		return argb(Math.round(230 * smooth(0, 0.18f, v) * (1 - smooth(0.82f, 1, v))), c);
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		if (layer == 0) return sky(y, 0xFFFFE0CC, 0xFFF8C8D8, 0xFFD6C8F0, 0xFFA8C8F2, 0xFF8CB8EE);
		if (layer == 1) return sky(y, 0xFF6C6494, 0xFF4E4E84, 0xFF36396E, 0xFF262C5A, 0xFF1C2350);
		float d = clouds(x, y, z, 0.5f, 0.5f, 0.2f, 901);
		// lit from above: brighter where the cloud above is thinner
		float above = clouds(x, y + 0.025f, z, 0.5f, 0.5f, 0.2f, 901);
		float light = sat(0.55f + 0.9f * (d - above) + 0.25f * (fbm(x * 6, y * 6, z * 6, 3, 902) * 0.5f + 0.5f));
		return argb(Math.round(d * 0.96f * 255 * smooth(-0.02f, 0.06f, y)), mix(0xFFD8C4E8, 0xFFFFFCF8, light));
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(9909);
		stars = starGroups(m, rnd, STARS, 860, 0.02f, 1.6f, 4.4f, 0xFFFFFFFF, 0xFFFFDDEA, 0xFFD6E6FF, 0xFFE2ECFF);
		// the rainbow stands opposite the clouds' brightest side, its foot below the horizon
		rainbow = m.begin();
		m.arch(0, dir(0.36f, -0.12f), 0.62f, 0.72f, -1.6f, 1.6f, 48, 88, 0xFFFFFFFF, 0.1f);
		balloons = m.sections.size();
		int[] silks = {0xFFFFB4C4, 0xFFFFD9A0, 0xFFB4E4D0, 0xFFB8C8FF, 0xFFE0B8F4, 0xFFFFC8A8};
		for (int k = 0; k < BALLOONS; k++) {
			m.begin();
			float[] d = dir(0, 0.2f + 0.075f * k);
			float size = 15 - 1.9f * k;
			m.upright(SkyAtlas.BALLOON, d[0], d[1], d[2], 80, size, size, silks[k]);
		}
		// a few round puffs of cloud nearer by, floating past the rest
		puffs = m.sections.size();
		for (int s = 0; s < 2; s++) {
			m.begin();
			for (int i = 0; i < 9; i++) {
				float[] d = dir((i + 0.7f * rnd.nextFloat()) / 9, 0.12f + 0.4f * rnd.nextFloat());
				float w = 15 + 17 * rnd.nextFloat();
				m.upright(SkyAtlas.PUFF, d[0], d[1], d[2], 76, w, w * 0.6f, argb(185 + rnd.nextInt(60), 0xFFFFFFFF));
			}
		}
		bubbles = m.sections.size();
		for (int s = 0; s < 2; s++) shell(m, rnd, 40, SkyAtlas.BUBBLE, 1, 24, 66, 1.4f, 4.2f, 150, true, 0xFFFFFFFF);
		meteors.mesh(m, 0xFFFFE4F0);
	}

	@Override
	public void frame(SkyFrame f) {
		float t = f.time, n = f.night, lit = 0.42f + 0.58f * f.day;
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
		twinkling(f, stars, STARS, yaw(t * 0.05f), n);
		meteors.frame(f, 0.7f, 0);
		// for part of every minute and a bit a rainbow shows
		f.add(rainbow, null, 1, 1, 1, f.day * 0.72f * sat(burst(t, 75, 44, 9912) * 1.8f));
		// far clouds puffing up and melting; the colour of their light slowly turns from peach to blue and back
		float hue = 0.5f + 0.5f * (float) Math.sin(t * 0.12f);
		float r = lit * (0.96f + 0.04f * hue - 0.2f * n), g = lit * (0.97f - 0.22f * n), b = lit * (1 - 0.05f * hue + 0.2f * n);
		billow(f, CLOUDS, t * 0.4f, 58, 14, 1.3f, 9902, r, g, b, 0.55f * (1 - 0.35f * n));
		for (int k = BALLOONS - 1; k >= 0; k--) {
			if (k == 1) billow(f, CLOUDS, t * 0.95f, 46, 22, 1, 9903, r, g, b, 0.9f * (1 - 0.35f * n));
			float way = k % 3 == 1 ? -1 : 1, go = 66 * k + 100 + way * t * (0.95f - 0.09f * k);
			float bob = 2.4f * (float) Math.sin(t * (0.36f + 0.05f * k) + k * 1.7f);
			// by night the burners light the silk from inside, flaring now and then
			float burner = n * (0.24f + 0.3f * (float) Math.pow(0.5 + 0.5 * Math.sin(t * (0.9f + 0.13f * k) + k * 2.3f), 6));
			f.add(balloons + k, yaw(-go).translate(0, bob, 0), lit + burner, lit + 0.75f * burner, lit + 0.4f * burner, 0.96f);
		}
		for (int s = 0; s < 2; s++)
			f.add(puffs + s, yaw(t * (1.5f + 0.9f * s)).translate(0, 1.2f * (float) Math.sin(t * 0.4f + s * 2), 0), r, g, b * 1.02f, 0.85f - 0.25f * n);
		f.horizon();
		for (int s = 0; s < 2; s++)
			fall(f, bubbles + s, -(2.2f + 0.9f * s), t * (1.4f - 2.5f * s) + 9 * (float) Math.sin(t * 0.17f + s), 1, 1, 1, 0.62f * f.day + 0.16f * n);
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureNight() {
		return 0;
	}

	@Override
	public float pictureAzimuth() {
		return 0.3f;
	}

	@Override
	public float picturePitch() {
		return 0.3f;
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF7FA294, 0xFF151A2A, night);
	}
}
