package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Amber Horizon: an endless golden hour, the sky melting from amber at the horizon through rose to lavender
 * overhead, with three decks of gold-edged clouds swelling and drifting past each other, beams of light swinging up from
 * the low sun, motes of gold in the air and flocks of birds winging home; at night a dusky afterglow never quite fades.
 */
final class AmberHorizon extends SkyArt {
	private static final int CLOUDS = 2, STARS = 5, FLOCKS = 4;
	private int stars, sun, beams, motes;
	private final int[] flocks = new int[FLOCKS];
	private final Meteors meteors = new Meteors(6608, 3, 11, 21, 0.35f);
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
		Random rnd = new Random(6606);
		stars = starGroups(m, rnd, STARS, 420, 0.1f, 1.4f, 3.8f, 0xFFFFFFFF, 0xFFFFE8D0);
		sun = m.begin();
		m.sprite(SkyAtlas.GLOW, GLOW[0], GLOW[1] + 0.03f, GLOW[2], 90, 130, 0, 0x78FFC060);
		m.sprite(SkyAtlas.GLOW, GLOW[0], GLOW[1] + 0.03f, GLOW[2], 89, 52, 0, 0xA0FFE6A8);
		// beams fanning up from the sun, in two sets that swing across each other
		beams = m.sections.size();
		for (int s = 0; s < 2; s++) {
			m.begin();
			for (int k = 0; k < 9; k++) {
				float turn = -1.35f + 2.7f * (k + 0.2f + 0.6f * rnd.nextFloat()) / 9;
				m.ray(GLOW, turn, 0.05f, 87, 70 + 60 * rnd.nextFloat(), 16 + 20 * rnd.nextFloat(), argb(120 + rnd.nextInt(90), rnd.nextBoolean() ? 0xFFFFE2A0 : 0xFFFFC8A0));
			}
		}
		for (int k = 0; k < FLOCKS; k++) flocks[k] = flock(m, rnd, 9 + 4 * k, k % 2 == 0 ? 1 : -1, 0.24f + 0.09f * k, 4.6f - 0.7f * k, 0xFF3C2636);
		motes = shell(m, rnd, 150, SkyAtlas.DUST, 1, 22, 66, 1.0f, 2.4f, 130, false, 0xFFFFE8B0, 0xFFFFD088);
		meteors.mesh(m, 0xFFFFE6C8);
	}

	/** A flock: birds in a loose V flying west (way 1) or east (-1) as seen looking north, in three groups that beat their wings each in their own time, wings up and wings down. */
	private static int flock(SkyMesh m, Random rnd, int birds, int way, float y, float size, int color) {
		int first = m.sections.size();
		float[][] at = new float[birds][];
		for (int i = 0; i < birds; i++) {
			int side = i % 2 == 0 ? 1 : -1, back = (i + 1) / 2;
			at[i] = new float[] {way * back * 0.0095f + 0.003f * rnd.nextFloat(), y + side * back * 0.013f + 0.008f * rnd.nextFloat(), size * (0.8f + 0.4f * rnd.nextFloat())};
		}
		for (int g = 0; g < 3; g++)
			for (int pose = 0; pose < 2; pose++) {
				m.begin();
				for (int i = g; i < birds; i += 3) {
					float[] d = dir(at[i][0], at[i][1]);
					m.upright(SkyAtlas.BIRD + pose, d[0], d[1], d[2], 82, at[i][2], at[i][2] * 0.8f, color);
				}
			}
		return first;
	}

	/** Draws a flock flying round the sky, rising and sinking, beating its wings and now and then gliding. */
	private static void fly(SkyFrame f, int first, float turn, float bob, float shade, float a) {
		for (int g = 0; g < 3; g++) {
			boolean glide = Math.sin(f.time * 0.55f + g * 0.9f + bob) > 0.55;
			int pose = !glide && Math.sin(f.time * 9.5f + g * 2.1f + bob) > 0 ? 1 : 0;
			f.add(first + g * 2 + pose, yaw(turn).translate(0, 2.2f * (float) Math.sin(f.time * 0.31f + bob) + 0.5f * (float) Math.sin(f.time * 0.9f + g), 0), shade, shade, shade, a);
		}
	}

	@Override
	public void frame(SkyFrame f) {
		float t = f.time;
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
		twinkling(f, stars, STARS, yaw(t * 0.06f), f.night * 0.85f);
		float lit = 0.34f + 0.66f * f.day, g = lit * (0.92f + 0.08f * f.day), b = lit * (1.02f + 0.1f * f.night), glow = 0.25f + 0.75f * f.day;
		f.add(sun, squeeze(GLOW, 1 + 0.08f * (float) Math.sin(t * 0.45f)), 1, 1, 1, glow * (0.7f + 0.2f * (float) Math.sin(t * 0.45f)));
		// the highest, thinnest deck, then the beams, then the nearer decks passing in front of them
		billow(f, CLOUDS, t * 0.35f, 60, 14, 1.35f, 6601, lit * 1.05f, g * 1.02f, b * 1.04f, 0.5f);
		for (int s = 0; s < 2; s++) {
			float swing = (s == 0 ? 11 : -14) * (float) Math.sin(t * (0.13f + 0.04f * s) + s);
			f.add(beams + s, round(GLOW, swing), 1, 1, 1, glow * (0.62f + 0.36f * (float) Math.sin(t * (0.37f + 0.12f * s) + s * 2.6f)));
		}
		billow(f, CLOUDS, t * 0.75f, 48, 20, 1.14f, 6602, lit, g * 0.98f, b, 0.5f);
		for (int k = FLOCKS - 1; k >= 0; k--) {
			float way = k % 2 == 0 ? 1 : -1;
			fly(f, flocks[k], way * t * (3.4f - 0.5f * k) + 250 + 97 * k, k * 1.9f, 0.45f + 0.55f * f.day, 0.35f + 0.55f * f.day);
			if (k == 2) billow(f, CLOUDS, t * 1.3f, 40, 26, 0.95f, 6603, lit, g, b, 0.8f);
		}
		meteors.frame(f, 0.8f, 0);
		f.horizon();
		fall(f, motes, -1.3f, t * 1.5f + 8 * (float) Math.sin(t * 0.12f), 1, 1, 1, (0.45f + 0.25f * (float) Math.sin(t * 0.9f)) * (0.5f + 0.5f * f.day));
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
