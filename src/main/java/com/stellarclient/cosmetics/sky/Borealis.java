package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;
import org.joml.Matrix4f;

/**
 * Borealis: a clear polar night with curtains of green and violet light rippling across the northern sky,
 * waving, stretching and changing colour as they go, with a crown of light overhead when they surge; by day a crisp,
 * deep arctic blue with thin high cloud streaming over and ice crystals glinting in the air.
 */
final class Borealis extends SkyArt {
	private static final int CIRRUS = 2, STARS = 6;
	/** A curtain is baked waving at STEPS moments of its wave, in PARTS overlapping stretches; neighbours fade into each other. */
	private static final int CURTAINS = 4, STEPS = 8, PARTS = 7;
	private static final float[] CROWN = dir(0.02f, 0.9f);
	private int stars, glow, curtains, crown, ice;
	private final Meteors meteors = new Meteors(1103, 4, 9, 18, 0.3f);

	@Override
	public int layers() {
		return 3;
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		if (layer == 0) {
			return sky(y, 0xFFA9CBEA, 0xFF6E9FD8, 0xFF3A70BE, 0xFF22509E);
		}
		if (layer == CIRRUS) {
			float k = 1 / Math.max(0.15f, y + 0.2f);
			float cirrus = smooth(0.35f, 0.85f, fbm(x * k * 0.9f, y * 2, z * k * 3.2f, 5, 11) * 0.5f + 0.5f) * smooth(0.03f, 0.35f, y);
			return argb(Math.round(cirrus * 150), 0xFFF4F8FF);
		}
		int c = sky(y, 0xFF123040, 0xFF0B1E30, 0xFF07122A, 0xFF040A18, 0xFF02050E);
		// a faint green airglow along the northern horizon
		float north = 0.5f + 0.5f * -z;
		c = add(c, 0xFF1E8A5E, (float) Math.exp(-sq((y - 0.06f) / 0.12f)) * (0.12f + 0.25f * north));
		return c;
	}

	private static float sq(float v) {
		return v * v;
	}

	@Override
	public int strip(int k, float u, float v) {
		double t = u * Math.PI * 2;
		float cu = (float) Math.cos(t), su = (float) Math.sin(t);
		if (k == 0) {
			// curtain: fine vertical rays, bright along the lower edge, fading upwards into violet
			float rays = noise(cu * 20, su * 20, v * 0.7f, 21) * 0.5f + 0.5f;
			float rays2 = noise(cu * 46, su * 46, v * 0.4f, 22) * 0.5f + 0.5f;
			float cluster = noise(cu * 3.5f, su * 3.5f, 0.2f, 23) * 0.5f + 0.5f;
			float edge = 0.88f + 0.035f * noise(cu * 3, su * 3, 0.7f, 24) + 0.02f * noise(cu * 11, su * 11, 0.2f, 26);
			float body = v < edge ? (float) Math.exp(-(edge - v) * 3.0f) : sat(1 - (v - edge) / 0.05f);
			float i = body * (0.25f + 0.75f * rays * rays) * (0.55f + 0.45f * rays2) * (0.15f + 0.85f * smooth(0.2f, 0.8f, cluster));
			int c = ramp(sat(v), 0xFFB26BFF, 0xFF8E7CFF, 0xFF45E0B4, 0xFF6CFFA8, 0xFF9CFFC4);
			c = mix(c, 0xFFFF8FC8, smooth(0.93f, 0.99f, v) * 0.6f);
			return argb(Math.round(sat(i * 1.25f) * 245), c);
		}
		// the rarer curtain: tall rays of rose and violet, softer at the foot
		float rays = noise(cu * 24, su * 24, v * 0.5f, 31) * 0.5f + 0.5f;
		float cluster = noise(cu * 3, su * 3, 0.6f, 25) * 0.5f + 0.5f;
		float body = v < 0.86f ? (float) Math.exp(-(0.86f - v) * 2.4f) : sat(1 - (v - 0.86f) / 0.12f);
		float i = body * (0.2f + 0.8f * rays * rays) * (0.2f + 0.8f * smooth(0.2f, 0.8f, cluster));
		return argb(Math.round(sat(i * 1.2f) * 225), ramp(sat(v), 0xFF6C5CFF, 0xFFA45CFF, 0xFFFF6CC8, 0xFFFF9CB4));
	}

	/** Each curtain: strip, azimuths, elevations, distance, repeats, fold, waves, opacity. */
	private static final float[][] CURTAIN = {
		{1, 0.70f, 1.36f, 0.2f, 1.1f, 84, 1, 0.95f, 2.1f, 215},
		{0, 0.76f, 1.26f, 0.13f, 0.74f, 80, 1.25f, 1.05f, 2.6f, 255},
		{0, 0.90f, 1.42f, 0.26f, 1.0f, 77, 1.6f, 1.12f, 3.1f, 235},
		{0, 0.52f, 0.88f, 0.11f, 0.56f, 82, 0.9f, 0.95f, 2.2f, 225}};

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(1101);
		stars = starGroups(m, rnd, STARS, 1100, -0.06f, 1.5f, 4.4f, 0xFFFFFFFF, 0xFFD4E4FF, 0xFFFFF0DC, 0xFFC8DCFF);
		// soft light behind the curtains
		glow = m.begin();
		for (int k = 0; k < 7; k++) {
			float[] d = dir(0.74f + 0.085f * k, 0.3f + 0.08f * (k % 3));
			m.upright(SkyAtlas.GLOW, d[0], d[1], d[2], 90, 74, 52, k % 3 == 1 ? 0x5A7A6CFF : 0x6A2FD39A);
		}
		curtains = m.sections.size();
		for (float[] c : CURTAIN)
			for (int step = 0; step < STEPS; step++)
				for (int p = 0; p < PARTS; p++) {
					m.begin();
					float w = 1f / (PARTS - 1);
					m.bandPart((int) c[0], c[1], c[2], c[3], c[4], c[5], 40, c[6], c[7], c[8], (float) (step * Math.PI * 2 / STEPS),
						argb((int) c[9], 0xFFFFFF), 0.18f, (p - 1) * w, (p + 1) * w, true, 0.075f);
				}
		// the crown: rays fanning out from a point high overhead, in two sets that turn against each other
		crown = m.sections.size();
		for (int s = 0; s < 2; s++) {
			m.begin();
			m.sprite(SkyAtlas.GLOW, CROWN[0], CROWN[1], CROWN[2], 83, 60, 0, s == 0 ? 0x605CF0B8 : 0x60A88CFF);
			for (int k = 0; k < 26; k++) {
				float turn = (float) ((k + rnd.nextFloat() * 0.8f) * Math.PI * 2 / 26);
				int c = ramp(rnd.nextFloat(), 0xFF6CFFA8, 0xFF45E0D0, 0xFFA88CFF, 0xFFFF8FC8);
				m.ray(CROWN, turn, -0.02f + 0.16f * rnd.nextFloat(), 82, 26 + 44 * rnd.nextFloat(), 12 + 14 * rnd.nextFloat(), argb(50 + rnd.nextInt(70), c));
			}
		}
		ice = shell(m, rnd, 170, SkyAtlas.DUST, 1, 24, 70, 0.7f, 1.5f, 120, false, 0xFFFFFFFF, 0xFFE4F2FF);
		shell(m, rnd, 170, SkyAtlas.DUST, 1, 24, 70, 0.7f, 1.7f, 120, false, 0xFFFFFFFF, 0xFFD8ECFF);
		meteors.mesh(m, 0xFFE8FFF4);
	}

	@Override
	public void frame(SkyFrame f) {
		f.layer(1, 0, f.under());
		f.layer(0, 0, f.day);
		float n = f.night, t = f.time;
		billow(f, CIRRUS, t * 0.5f, 46, 22, 1, 1105, 1, 1, 1, f.day);
		// ice crystals: two shells sinking slowly, glinting by turns
		for (int k = 0; k < 2; k++)
			fall(f, ice + k, 1.1f + 0.5f * k, t * (0.8f - 1.7f * k), 1, 1, 1, f.day * (0.35f + 0.5f * (float) Math.pow(0.5 + 0.5 * Math.sin(t * (1.3f + 0.4f * k) + k * 2), 2)));
		if (n < 0.01f) return;
		twinkling(f, stars, STARS, yaw(t * 0.08f), n);
		meteors.frame(f, 0.8f, 0);
		// every half minute or so the lights surge: brighter, quicker and full of rose and violet for a while
		float surge = burst(t, 34, 15, 1104);
		f.add(glow, yaw((float) Math.sin(t * 0.07f) * 8), 1, 1, 1, n * (0.62f + 0.2f * (float) Math.sin(t * 0.41f)) * (1 + 0.5f * surge));
		for (int s = 0; s < 2; s++)
			f.add(crown + s, round(CROWN, t * (s == 0 ? 2.4f : -1.7f)), 1, 1, 1,
				n * (0.08f + 0.72f * surge) * (0.7f + 0.3f * (float) Math.sin(t * 1.3f + s * 2)));
		for (int k = 0; k < CURTAINS; k++) {
			float phase = t * (0.42f + 0.1f * k) * (k % 2 == 0 ? 1 : -1) + k * 2.7f;
			phase -= (float) Math.floor(phase / STEPS) * STEPS;
			int step = (int) phase % STEPS;
			float to = smooth(0, 1, phase - (int) phase), drift = (float) Math.sin(t * (0.06f + 0.017f * k) + k) * 9;
			// the rose curtain comes and goes; the green ones breathe
			float level = k == 0 ? sat(0.25f + 0.45f * (float) Math.sin(t * 0.11f + 0.6f) + 0.8f * surge) : (0.8f + 0.2f * (float) Math.sin(t * 0.27f + k * 2.1f)) * (1 + 0.3f * surge);
			for (int p = 0; p < PARTS; p++) {
				// brightness, height and colour run along the curtain as waves
				float wave = 0.5f + 0.5f * (float) Math.sin(t * (1.15f + 0.2f * k) - p * 1.25f + k * 1.9f);
				float slow = 0.5f + 0.5f * (float) Math.sin(t * 0.33f + p * 0.8f + k);
				float a = n * level * (0.34f + 0.42f * wave + 0.3f * slow);
				float tall = 0.88f + 0.2f * slow + 0.14f * wave * (1 + surge);
				float hue = 0.5f + 0.5f * (float) Math.sin(t * 0.19f + p * 0.7f + k * 1.4f);
				float r = k == 0 ? 0.75f + 0.25f * hue : 0.62f + 0.38f * hue, g = k == 0 ? 0.8f + 0.2f * hue : 1 - 0.12f * surge, b = k == 0 ? 1 : 1 - 0.4f * hue + 0.4f * surge * hue;
				Matrix4f place = yaw(drift).scale(1, tall, 1);
				int at = curtains + k * STEPS * PARTS;
				f.add(at + step * PARTS + p, place, r, g, b, a * (1 - to));
				f.add(at + (step + 1) % STEPS * PARTS + p, place, r, g, b, a * to);
			}
		}
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureTime() {
		for (float t = 0; t < 300; t += 0.5f) if (burst(t, 34, 15, 1104) > 0.6f) return t;
		return 20;
	}

	@Override
	public float picturePitch() {
		return 0.46f;
	}

	@Override
	public int pictureGround(float night) {
		return mix(0xFF2E4A5A, 0xFF0A141C, night);
	}
}
