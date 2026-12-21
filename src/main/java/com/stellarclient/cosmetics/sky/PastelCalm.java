package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Pastel Calm: a gentle sky in peach, blush and baby blue with soft round clouds; by night a hushed lavender sky
 * with soft stars. Still.
 */
final class PastelCalm extends SkyArt {
	private static final int STARS = 2;

	@Override
	public int paint(int layer, float x, float y, float z) {
		float d = clouds(x, y, z, 0.5f, 0.5f, 0.2f, 901);
		// lit from above: brighter where the cloud above is thinner
		float above = clouds(x, y + 0.025f, z, 0.5f, 0.5f, 0.2f, 901);
		float light = sat(0.55f + 0.9f * (d - above) + 0.25f * (fbm(x * 6, y * 6, z * 6, 3, 902) * 0.5f + 0.5f));
		if (layer == 0) {
			int c = sky(y, 0xFFFFE0CC, 0xFFF8C8D8, 0xFFD6C8F0, 0xFFA8C8F2, 0xFF8CB8EE);
			int cloud = mix(0xFFD8C4E8, 0xFFFFFCF8, light);
			return mix(c, cloud, d * 0.96f);
		}
		int c = sky(y, 0xFF6C6494, 0xFF4E4E84, 0xFF36396E, 0xFF262C5A, 0xFF1C2350);
		int cloud = mix(0xFF4A4878, 0xFF7C78A8, light);
		return mix(c, cloud, d * 0.6f);
	}

	@Override
	public void mesh(SkyMesh m) {
		m.begin();
		scatterStars(m, new Random(9909), 560, 0.02f, 1.6f, 4.0f, 0xFFFFFFFF, 0xFFFFDDEA, 0xFFD6E6FF);
	}

	@Override
	public void frame(SkyFrame f) {
		f.layer(1, 0, f.under());
		if (f.night > 0.01f) f.add(STARS, null, 1, 1, 1, f.night * 0.85f);
		f.layer(0, 0, f.day);
	}

	@Override
	public boolean animated() {
		return false;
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
