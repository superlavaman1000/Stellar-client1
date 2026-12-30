package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Petal Dusk: a soft pink and violet dusk with rosy clouds flowing by and blossom petals drifting down all around,
 * caught up now and then in a gust that streams across the sky; by night a deep plum sky where paper lanterns rise
 * among the glimmering petals and fireflies blink low down.
 */
final class PetalDusk extends SkyArt {
	private static final int CLOUDS = 2, STARS = 5, SHELLS = 5, FLIES = 5;
	private static final float[] SPEED = {3.4f, 4.6f, 2.7f, 5.4f, 3.9f}, SWIRL = {2.6f, -3.4f, 4.1f, 3.2f, -2.2f};
	private int stars, petals, gust, lanterns, flies;
	private final Meteors meteors = new Meteors(7711, 2, 14, 26, 0.35f);

	@Override
	public int layers() {
		return 3;
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		float wisp = smooth(0.45f, 0.9f, fbm(x * 1.2f / Math.max(0.2f, y + 0.25f), y * 3, z * 1.2f / Math.max(0.2f, y + 0.25f), 5, 701) * 0.5f + 0.5f)
			* smooth(0.02f, 0.3f, y) * (1 - smooth(0.5f, 0.9f, y));
		if (layer == CLOUDS) return argb(Math.round(wisp * 200), 0xFFFFFFFF);
		if (layer == 0) return sky(y, 0xFFFFCCD8, 0xFFF6AAC6, 0xFFD69CD4, 0xFFA092D8, 0xFF6E78C8);
		return sky(y, 0xFF5A2E56, 0xFF3A2250, 0xFF221844, 0xFF140F30, 0xFF0B0920);
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(7707);
		stars = starGroups(m, rnd, STARS, 480, 0.05f, 1.4f, 3.6f, 0xFFFFFFFF, 0xFFFFDCEA);
		petals = m.sections.size();
		for (int s = 0; s < SHELLS; s++) shell(m, rnd, 190, SkyAtlas.PETAL, 4, 34 - s, 76, 0.8f + s * 0.12f, 1.9f + s * 0.25f, 165, false, 0xFFFFFFFF);
		// a gust: a long ribbon of petals, thick in the middle, streaming round the sky
		gust = m.begin();
		for (int i = 0; i < 300; i++) {
			float along = rnd.nextFloat(), lie = (float) rnd.nextGaussian();
			float[] d = dir(along * 0.42f, sat(0.34f + 0.12f * (float) Math.sin(along * 9) + 0.055f * lie));
			m.sprite(SkyAtlas.PETAL + rnd.nextInt(4), d[0], d[1], d[2], 48 + 22 * rnd.nextFloat(), 0.9f + 1.3f * rnd.nextFloat(), rnd.nextFloat() * 6.28f,
				argb(Math.round(230 * smooth(0, 0.25f, Math.min(along, 1 - along))), 0xFFFFFFFF));
		}
		lanterns = m.sections.size();
		for (int s = 0; s < 3; s++) shell(m, rnd, 17, SkyAtlas.LANTERN, 1, 52, 84, 4.4f - 0.8f * s, 7 - s, 215, true, 0xFFFFFFFF, 0xFFFFE8D8);
		flies = m.sections.size();
		for (int s = 0; s < FLIES; s++) {
			m.begin();
			for (int i = 0; i < 22; i++) {
				float[] d = dir(rnd.nextFloat(), 0.02f + 0.3f * rnd.nextFloat() * rnd.nextFloat());
				m.sprite(SkyAtlas.DUST, d[0], d[1], d[2], 60, 1.6f + 1.4f * rnd.nextFloat(), 0, 0xFFF6FF9C);
			}
		}
		meteors.mesh(m, 0xFFFFE0F0);
	}

	@Override
	public void frame(SkyFrame f) {
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
		float t = f.time, n = f.night;
		twinkling(f, stars, STARS, yaw(t * 0.06f), n);
		meteors.frame(f, 0.7f, 0);
		// rosy clouds in two decks; their colour warms and cools
		float warm = 0.5f + 0.5f * (float) Math.sin(t * 0.14f), lit = 0.3f + 0.7f * f.day;
		billow(f, CLOUDS, t * 0.4f, 52, 16, 1.25f, 7701, lit * 0.98f, lit * (0.8f + 0.08f * warm - 0.24f * n), lit * (0.95f - 0.05f * warm + 0.1f * n), 0.55f);
		billow(f, CLOUDS, t * 0.9f, 41, 24, 1, 7702, lit, lit * (0.88f + 0.05f * warm - 0.26f * n), lit * (0.93f + 0.12f * n), 0.75f);
		f.horizon();
		for (int s = 0; s < 3; s++) {
			float sway = t * (0.8f - 0.55f * s) + 6 * (float) Math.sin(t * 0.09f + s * 2);
			fall(f, lanterns + s, -(1.5f + 0.5f * s), sway, 1, 0.94f + 0.06f * (float) Math.sin(t * 2.1f + s), 0.9f, sat(n * 1.3f - 0.15f) * (0.86f + 0.12f * (float) Math.sin(t * 3.3f + s * 2)));
		}
		if (n > 0.05f) for (int s = 0; s < FLIES; s++) {
			float blink = (float) Math.pow(0.5 + 0.5 * Math.sin(t * (1.5f + 0.23f * s) + s * 1.9f), 3);
			f.add(flies + s, yaw(t * (0.9f - 0.5f * s) + 3 * (float) Math.sin(t * 0.5f + s)).translate(0, 1.6f * (float) Math.sin(t * 0.7f + s * 1.4f), 0), 1, 1, 1, n * blink);
		}
		// petals: the wind freshens and drops, whirling every shell round and tilting its fall
		float glow = 0.8f + 0.2f * f.day, alpha = 0.72f + 0.22f * f.day;
		for (int s = 0; s < SHELLS; s++) {
			float swirl = t * SWIRL[s] + 7 * (float) Math.sin(t * 0.21f + s) + 26 * (float) Math.sin(t * 0.075f + s * 0.7f) + 9 * (float) Math.sin(t * 0.33f + s * 2.3f);
			fall(f, petals + s, SPEED[s], swirl, glow, glow * (0.9f + 0.05f * (float) Math.sin(t * 1.7f + s)), glow, alpha);
		}
		float gusty = burst(t, 19, 12, 7703);
		if (f.animate && gusty > 0.01f) {
			int pass = (int) Math.floor(t / 19);
			for (int k = 0; k < 2; k++)
				f.add(gust, yaw(360 * hash(pass, k, 1, 7703) - t * (17 + 6 * k)).translate(0, (3 + 2 * k) * (float) Math.sin(t * 0.8f + k * 2), 0).scale(1, 1 + 0.25f * (float) Math.sin(t * 0.6f + k), 1),
					glow, glow * 0.92f, glow, gusty * alpha);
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
