package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Amber Horizon: an endless golden hour, the sky melting from amber at the horizon through rose to lavender
 * overhead, with gold-edged clouds drifting slowly by; at night a dusky violet afterglow that never quite fades.
 */
final class AmberHorizon extends SkyArt {
	private static final int CLOUDS = 2, STARS = 3;
	private final Meteors meteors = new Meteors(6608, 2, 18, 32, 0.35f);
	private static final float[] GLOW = dir(0.75f, 0.04f);

	@Override
	public int layers() {
		return 3;
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		float sunward = glow(x, y, z, GLOW, 0.75f);
		if (layer == 0) {
			int c = sky(y, 0xFFFFB45C, 0xFFF89868, 0xFFE0849A, 0xFFA486C2, 0xFF6A74B8, 0xFF4A5CA4);
			return add(c, 0xFFFFC880, sunward * 0.35f);
		}
		if (layer == 1) {
			int c = sky(y, 0xFF7A3E4C, 0xFF4E2C50, 0xFF2C2048, 0xFF161636, 0xFF0B0D24);
			return add(c, 0xFF9C4A2C, sunward * 0.3f);
		}
		// drifting clouds: shadowed violet-grey bodies with bright gold edges, warmest low down
		float d = clouds(x, y, z, 0.7f, 0.5f, 0.3f, 601);
		float detail = fbm(x * 6, y * 6, z * 6, 4, 602) * 0.5f + 0.5f;
		float edge = sat((1 - d) * 1.6f - 0.1f + detail * 0.3f);
		int body = mix(0xFFFFB494, 0xFFD8A2C4, smooth(0.04f, 0.45f, y));
		body = mix(body, 0xFFD49AA6, smooth(0.55f, 1, d) * 0.35f);
		int rim = mix(0xFFFFE0A0, 0xFFFFD6C8, smooth(0.1f, 0.7f, y));
		int c = mix(body, rim, sat(edge * 1.3f));
		return argb(Math.round(d * 0.95f * 255 * smooth(-0.02f, 0.08f, y)), c);
	}

	@Override
	public void mesh(SkyMesh m) {
		m.begin();
		scatterStars(m, new Random(6606), 320, 0.12f, 1.4f, 3.6f, 0xFFFFFFFF, 0xFFFFE8D0);
		meteors.mesh(m, 0xFFFFE6C8);
	}

	@Override
	public void frame(SkyFrame f) {
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
		if (f.night > 0.01f) f.add(STARS, null, 1, 1, 1, f.night * 0.8f * twinkle(f.time, 1.6f, 0, 0.3f));
		float lit = 0.34f + 0.66f * f.day;
		float g = lit * (0.92f + 0.08f * f.day), b = lit * (1.02f + 0.1f * f.night);
		// a higher, thinner deck drifting slower behind the near clouds, so they pass each other with depth
		f.add(CLOUDS, yaw(f.time * 0.28f + 137).scale(1, 1.18f, 1), lit * 1.04f, g * 1.02f, b, 0.42f);
		f.add(CLOUDS, yaw(f.time * 0.55f), lit, g, b, 1);
		meteors.frame(f, 0.8f);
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
		return 0.72f;
	}

	@Override
	public float picturePitch() {
		return 0.32f;
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF4A3038, 0xFF0C0A12, night);
	}
}
