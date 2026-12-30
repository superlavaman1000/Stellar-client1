package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Nebula Tide: deep space washed with clouds of magenta, violet and teal gas, laced with dark dust and bright
 * filaments. Veils of glowing wisps form, flow and melt across it, knots of gas swell and dim in changing colours, and
 * stardust streams past; by day a violet-blue sky with the nebula's ghost still flowing.
 */
final class NebulaTide extends SkyArt {
	private static final int VEIL = 2, STARS = 6, KNOTS = 9, DUST = 3;
	private final float[][] knot = new float[KNOTS][];
	private int stars, bright, knots, dust;
	private final Meteors meteors = new Meteors(2205, 4, 9, 18, 0.25f);

	@Override
	public int layers() {
		return 3;
	}

	/** The nebula's colour and how dense it is at a direction. */
	private static int gas(float x, float y, float z, float[] density) {
		float n1 = fbm(x * 1.5f, y * 1.5f, z * 1.5f, 6, 201);
		float n2 = fbm(x * 1.1f + 4, y * 1.1f, z * 1.1f, 4, 202);
		float d = smooth(-0.25f, 0.85f, n1);
		float lanes = ridge(x * 2.2f, y * 2.2f, z * 2.2f, 5, 203);
		d *= 1 - 0.65f * smooth(0.55f, 0.9f, lanes);
		density[0] = d;
		int c = ramp(n2 * 0.5f + 0.5f, 0xFF2A1466, 0xFF6A1F96, 0xFFC8388E, 0xFFFF6E8A, 0xFF35C8D8);
		float fil = (float) Math.pow(ridge(x * 3.1f + 2, y * 3.1f, z * 3.1f, 5, 204), 5);
		return add(c, 0xFFFFD8F0, fil * d * 0.9f);
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		float[] d = new float[1];
		if (layer == 2) {
			// the drifting veil: thin glowing wisps, see-through between them
			float n = fbm(x * 2.4f - 3, y * 2.4f, z * 2.4f + 1, 6, 211);
			float w = smooth(0.15f, 0.75f, n) * (0.6f + 0.4f * ridge(x * 4, y * 4, z * 4, 4, 212));
			int c = ramp(fbm(x * 0.9f, y * 0.9f, z * 0.9f, 3, 213) * 0.5f + 0.5f, 0xFF7C4DFF, 0xFFFF5FA8, 0xFF5FE6FF);
			return argb(Math.round(w * 170), add(c, 0xFFFFFFFF, w * 0.25f));
		}
		int g = gas(x, y, z, d);
		if (layer == 0) {
			int c = sky(y, 0xFFCFC8F2, 0xFFA3A2EA, 0xFF7276D8, 0xFF4E4CB8, 0xFF3A3698);
			return add(c, g, d[0] * 0.16f);
		}
		int c = sky(y, 0xFF140E30, 0xFF0D0A24, 0xFF080616, 0xFF05040E);
		c = add(c, g, d[0] * 0.62f);
		return add(c, 0xFFFFFFFF, stars(x, y, z, 260, 0.35f, 0.22f, 214) * 0.22f);
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(2202);
		stars = starGroups(m, rnd, STARS, 1020, -0.06f, 1.5f, 4.2f, 0xFFFFFFFF, 0xFFFFDDF2, 0xFFCDE8FF, 0xFFE0D4FF);
		bright = starGroups(m, rnd, 3, 42, 0.05f, 5, 8.5f, 0xFFFFC2E6, 0xFFB8E4FF, 0xFFFFFFFF);
		// knots of gas, each its own section so it can swell and dim by itself
		knots = m.sections.size();
		int[] hues = {0xFFFF4FA0, 0xFF35C8E8, 0xFF8A5CFF, 0xFFFF7A8A};
		for (int k = 0; k < KNOTS; k++) {
			m.begin();
			float[] d = knot[k] = dir((k + 0.6f * rnd.nextFloat()) / KNOTS, 0.18f + 0.55f * rnd.nextFloat());
			// a ragged heap of soft glows rather than one round one
			for (int i = 0; i < 9; i++) {
				float[] p = SkyMesh.around(d, rnd.nextFloat() * 6.283f, 0.34f * (float) Math.sqrt(rnd.nextFloat()), 1);
				int c = mix(hues[k % 4], hues[(k + 1 + i % 2) % 4], 0.6f * rnd.nextFloat());
				m.upright(SkyAtlas.GLOW, p[0], p[1], p[2], 90, 26 + 34 * rnd.nextFloat(), 18 + 20 * rnd.nextFloat(), argb(48 + rnd.nextInt(52), c));
			}
			for (int i = 0; i < 14; i++) {
				float[] p = SkyMesh.around(d, rnd.nextFloat() * 6.283f, 0.3f * rnd.nextFloat(), 1);
				m.sprite(SkyAtlas.DUST, p[0], p[1], p[2], 88, 1.2f + 1.6f * rnd.nextFloat(), 0, argb(150 + rnd.nextInt(100), mix(0xFFFFFFFF, hues[k % 4], 0.35f)));
			}
		}
		dust = m.sections.size();
		for (int k = 0; k < DUST; k++) {
			m.begin();
			for (int i = 0; i < 230; i++) {
				float[] d = dir(rnd.nextFloat(), -0.3f + 1.3f * rnd.nextFloat());
				int[] tints = {0xFFFFC8EC, 0xFFB8ECFF, 0xFFD8C4FF, 0xFFFFFFFF};
				m.sprite(SkyAtlas.DUST, d[0], d[1], d[2], 80 - 12 * k, 0.8f + 0.5f * k + rnd.nextFloat(), 0, argb(90 + rnd.nextInt(150), tints[rnd.nextInt(4)]));
			}
		}
		meteors.mesh(m, 0xFFFFE2F6);
	}

	@Override
	public void frame(SkyFrame f) {
		float t = f.time, n = f.night, base = t * 0.22f, shown = 0.3f + 0.7f * n;
		f.layer(1, base, f.under());
		f.layer(0, base, f.day);
		for (int k = 0; k < KNOTS; k++) {
			float swell = 0.5f + 0.5f * (float) Math.sin(t * (0.36f + 0.05f * k) + k * 2.2f);
			float sway = 5 * (float) Math.sin(t * 0.09f + k * 1.3f);
			f.add(knots + k, yaw(base + sway).mul(squeeze(knot[k], 0.75f + 0.55f * swell)), 1, 1, 1, shown * (0.15f + 0.85f * swell * swell));
		}
		if (n > 0.01f) {
			twinkling(f, stars, STARS, yaw(base), n);
			twinkling(f, bright, 3, yaw(base), n);
			meteors.frame(f, 0.85f, 0);
		}
		// two veils flowing against each other, their colours turning slowly
		for (int k = 0; k < 2; k++) {
			float hue = (float) (t * 0.13f + k * 2.4f);
			float r = 0.82f + 0.18f * (float) Math.sin(hue), g = 0.8f + 0.2f * (float) Math.sin(hue + 2.1f), b = 0.88f + 0.12f * (float) Math.sin(hue + 4.2f);
			billow(f, VEIL, t * (k == 0 ? -0.9f : 0.7f), 34 + 13 * k, k == 0 ? -34 : 26, 1 + 0.2f * k, 2206 + k, r, g, b, (k == 0 ? 0.85f : 0.6f) * (0.24f + 0.76f * n));
		}
		// stardust streaming past, the nearer motes faster
		for (int k = 0; k < DUST; k++) {
			float flow = t * (0.9f + 0.9f * k);
			f.add(dust + k, yaw(flow).rotateX((float) Math.toRadians(14 - 10 * k)), 1, 1, 1, (0.25f + 0.75f * n) * (0.5f + 0.3f * (float) Math.sin(t * (0.7f + 0.3f * k) + k * 2)));
		}
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureAzimuth() {
		return 0.15f;
	}

	@Override
	public float picturePitch() {
		return 0.55f;
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF3A3466, 0xFF0A0816, night);
	}
}
