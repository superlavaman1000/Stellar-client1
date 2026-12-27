package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;

/**
 * Ringed Giant: a vast banded planet hangs over the northern horizon, half in shadow, its broad rings tilted across
 * it, with a small pale moon nearby; in daylight it stays as a ghost in the blue. The giant drifts and its glow
 * breathes, the stars turn slowly and twinkle, and now and then a shooting star falls.
 */
final class RingedGiant extends SkyArt {
	private static final int STARS = 4, STARS_B = 5, HALO = 6;
	private final Meteors meteors = new Meteors(8810, 3, 15, 28, 0.3f);
	private static final float[] PLANET = dir(0.03f, 0.36f), MOON = dir(0.13f, 0.6f);
	private static final float RADIUS = 0.27f, MOON_RADIUS = 0.032f, TILT = 0.38f, OPEN = 0.24f;
	/** Sunlight comes from the upper left, in the planet's own frame (right, up, towards us). */
	private static final float[] LIGHT = {-0.62f, 0.38f, 0.69f};

	/** Coordinates across the sky round a centre: {right, up}, in radians, roughly. */
	private static float[] local(float x, float y, float z, float[] c) {
		float[] right = {-c[2], 0, c[0]};
		float rl = (float) Math.sqrt(right[0] * right[0] + right[2] * right[2]);
		right[0] /= rl;
		right[2] /= rl;
		// up = right x c, pointing skywards
		float[] up = new float[] {right[1] * c[2] - right[2] * c[1], right[2] * c[0] - right[0] * c[2], right[0] * c[1] - right[1] * c[0]};
		if (up[1] < 0) up = new float[] {-up[0], -up[1], -up[2]};
		float dot = x * c[0] + y * c[1] + z * c[2];
		if (dot <= 0) return new float[] {9, 9};
		// gnomonic: where the direction meets the plane touching the sky at c
		float px = x / dot - c[0], py = y / dot - c[1], pz = z / dot - c[2];
		return new float[] {px * right[0] + py * right[1] + pz * right[2], px * up[0] + py * up[1] + pz * up[2]};
	}

	/** The planet, its rings and its moon at a direction (ARGB, alpha is how much they cover). */
	private static int bodies(float x, float y, float z) {
		float[] l = local(x, y, z, PLANET);
		float cs = (float) Math.cos(TILT), sn = (float) Math.sin(TILT);
		// in the planet's frame: tilted so its bands and rings lean
		float px = (l[0] * cs + l[1] * sn) / RADIUS, py = (-l[0] * sn + l[1] * cs) / RADIUS;
		float rho2 = px * px + py * py;
		int out = 0;
		// the rings, behind the planet first
		float ry = py / OPEN, rr = (float) Math.sqrt(px * px + ry * ry);
		float ring = ringAt(rr);
		boolean ringFront = py < 0;
		if (ring > 0 && !ringFront) out = over(out, ringColor(rr, ring, px, py, false));
		if (rho2 < 1.02f) {
			float nz = (float) Math.sqrt(Math.max(0, 1 - rho2));
			float lambert = px * LIGHT[0] + py * LIGHT[1] + nz * LIGHT[2];
			float shade = 0.05f + 0.95f * smooth(-0.12f, 0.45f, lambert);
			float lat = py + 0.05f * fbm(px * 3, py * 9, 0.5f, 4, 801);
			int band = ramp(sat(lat * 0.5f + 0.5f), 0xFFC89A6A, 0xFFEAD2AE, 0xFFB98258, 0xFFF0DEC2, 0xFFCFA678, 0xFFE6CCA4, 0xFFAE7A52);
			band = mix(band, 0xFFF6EAD6, smooth(0.6f, 1, fbm(px * 6, py * 14, 1.5f, 4, 802) * 0.5f + 0.5f) * 0.35f);
			// a great storm, low on the lit side
			float storm = (float) Math.exp(-(sq(px + 0.32f) / 0.012f + sq(py + 0.36f) / 0.004f));
			band = mix(band, 0xFFD27A54, storm * 0.8f);
			int c = mul(band, shade);
			// a thin haze of atmosphere round the lit edge
			c = add(c, 0xFFFFE6C8, (float) Math.pow(1 - nz, 3) * sat(lambert + 0.3f) * 0.5f);
			// the rings' shadow across the bands
			float shadowY = py - 0.18f;
			if (Math.abs(shadowY) < 0.05f && ringAt(Math.abs(px) * 1.05f + 1.3f) > 0) c = mul(c, 0.55f);
			float edge = sat((1.02f - rho2) / 0.03f);
			out = over(out, argb(Math.round(edge * 255), c));
		}
		if (ring > 0 && ringFront) out = over(out, ringColor(rr, ring, px, py, true));
		// the moon
		float[] m = local(x, y, z, MOON);
		float mx = m[0] / MOON_RADIUS, my = m[1] / MOON_RADIUS, m2 = mx * mx + my * my;
		if (m2 < 1.05f) {
			float nz = (float) Math.sqrt(Math.max(0, 1 - m2));
			float lambert = mx * LIGHT[0] + my * LIGHT[1] + nz * LIGHT[2];
			float craters = smooth(0.2f, 0.7f, fbm(mx * 2.5f + 9, my * 2.5f, nz * 2.5f, 4, 803) * 0.5f + 0.5f);
			int c = mul(mix(0xFFD8DEE8, 0xFF9AA2B2, craters * 0.6f), 0.06f + 0.94f * smooth(-0.1f, 0.5f, lambert));
			out = over(out, argb(Math.round(sat((1.05f - m2) / 0.05f) * 255), c));
		}
		return out;
	}

	/** How solid the rings are at a distance from the planet's centre (in planet radii): bands with a dark gap. */
	private static float ringAt(float r) {
		if (r < 1.28f || r > 2.3f) return 0;
		float a = smooth(1.28f, 1.36f, r) * (1 - smooth(2.18f, 2.3f, r));
		a *= 1 - 0.9f * (float) Math.exp(-sq((r - 1.86f) / 0.035f));
		a *= 0.55f + 0.45f * (noise(r * 40, 0.3f, 0.7f, 804) * 0.5f + 0.5f);
		return sat(a);
	}

	private static int ringColor(float r, float a, float px, float py, boolean front) {
		int c = mix(0xFFE8D6BC, 0xFFB8A48C, smooth(1.4f, 2.2f, r));
		// the planet's shadow falls on the rings behind it
		if (!front && px * px + py * py / 0.6f < 1.2f && px > 0) c = mul(c, 0.35f);
		return argb(Math.round(a * 235), c);
	}

	private static float sq(float v) {
		return v * v;
	}

	@Override
	public int layers() {
		return 4;
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		switch (layer) {
			case 0 -> {
				return sky(y, 0xFFC2DAEE, 0xFF92BCE6, 0xFF6096D8, 0xFF4174C0);
			}
			case 1 -> {
				int c = sky(y, 0xFF1E3C4E, 0xFF14293C, 0xFF0C192A, 0xFF070E1A, 0xFF040810);
				return add(c, 0xFF3A6A80, glow(x, y, z, PLANET, 0.5f) * 0.12f);
			}
			case 2 -> {
				return bodies(x, y, z);
			}
			default -> {
				// by day only the lit parts show, pale, like the moon in daylight
				int b = bodies(x, y, z);
				float lum = ((b >> 16 & 255) * 0.3f + (b >> 8 & 255) * 0.59f + (b & 255) * 0.11f) / 255f;
				float a = (b >>> 24) / 255f * smooth(0.12f, 0.75f, lum) * 0.45f;
				return argb(Math.round(a * 255), add(b, 0xFFFFFFFF, 0.25f));
			}
		}
	}

	@Override
	public void mesh(SkyMesh m) {
		m.begin();
		Random rnd = new Random(8808);
		scatterStars(m, rnd, 1000, -0.06f, 1.4f, 4.4f, 0xFFFFFFFF, 0xFFD8E8FF, 0xFFFFEFD8);
		m.begin();
		scatterStars(m, rnd, 380, -0.06f, 1.4f, 3.6f, 0xFFFFFFFF, 0xFFCFE0FF);
		// a soft glow round the giant, drawn behind it
		m.begin();
		m.sprite(SkyAtlas.STAR, PLANET[0], PLANET[1], PLANET[2], 92, 92, 0, 0x7CA8C8FF);
		meteors.mesh(m, 0xFFFFFFFF);
	}

	@Override
	public void frame(SkyFrame f) {
		float t = f.time, n = f.night;
		// the giant (and its moon) drift a little to and fro; the stars behind turn slowly
		float drift = 2.6f * (float) Math.sin(t * 0.012f) + 0.8f * (float) Math.sin(t * 0.031f + 2);
		float turn = t * 0.03f;
		f.layer(1, 0, f.under());
		if (n > 0.01f) {
			f.add(STARS, yaw(turn), 1, 1, 1, n * twinkle(t, 1.1f, 0, 0.2f));
			f.add(STARS_B, yaw(turn), 1, 1, 1, n * twinkle(t, 2.5f, 1.4f, 0.5f));
			f.add(HALO, yaw(drift), 1, 1, 1, n * (0.5f + 0.15f * (float) Math.sin(t * 0.21f)));
			meteors.frame(f, 0.85f);
		}
		f.layer(2, drift, n);
		f.layer(0, 0, f.day);
		f.layer(3, drift, f.day);
	}

	@Override
	public boolean animated() {
		return true;
	}

	@Override
	public float pictureAzimuth() {
		return 0.055f;
	}

	@Override
	public float picturePitch() {
		return 0.38f;
	}
}
