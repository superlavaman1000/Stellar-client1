package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import java.util.Random;
import org.joml.Matrix4f;

/**
 * Ringed Giant: a vast banded planet hangs over the northern horizon, half in shadow, turning before your eyes: its
 * storms come round, its broad rings wheel about it and glitter, and a small pale moon swings round it, now in front,
 * now behind. In daylight it stays as a ghost in the blue; at night stars twinkle and shooting stars fall behind it.
 */
final class RingedGiant extends SkyArt {
	private static final int STARS = 7, ARCS = 12;
	private int stars, halo, ball, shade, ghost, arcs, ringShade, moon, moonGhost;
	private final Meteors meteors = new Meteors(8810, 4, 8, 17, 0.3f);
	private static final float[] PLANET = dir(0.03f, 0.36f);
	private static final float RADIUS = 0.27f, MOON_RADIUS = 0.034f, TILT = 0.38f, OPEN = 0.24f, FAR = 90;
	/** The ball's radius where it hangs, and where its rings begin and end (in planet radii). */
	private static final float SIZE = FAR * (float) Math.tan(RADIUS), INNER = 1.28f, OUTER = 2.3f;
	/** Sunlight comes from the upper left, in the planet's own frame (right, up, towards us). */
	private static final float[] LIGHT = {-0.62f, 0.38f, 0.69f};

	/** The turning surface: k 0 is the cloud bands wrapped round the ball (v from pole to pole), k 1 the rings (v from the inner edge out). */
	@Override
	public int strip(int k, float u, float v) {
		double t = u * Math.PI * 2;
		float cu = (float) Math.cos(t), su = (float) Math.sin(t);
		if (k == 1) {
			float r = INNER + (OUTER - INNER) * v;
			// clumps and gaps round the rings, so you can see them wheel
			float clump = 0.72f + 0.5f * noise(cu * 5, su * 5, r * 5, 805) + 0.3f * noise(cu * 17, su * 17, r * 12, 806);
			int c = mix(0xFFEFDDC2, 0xFFB8A48C, smooth(1.4f, 2.2f, r));
			c = mix(c, 0xFF9C7C62, smooth(0.2f, 0.7f, noise(cu * 3, su * 3, r * 9, 807)) * 0.45f);
			return argb(Math.round(sat(ringAt(r) * clump) * 240), c);
		}
		float e = (float) (v * Math.PI), lat = (float) Math.cos(e), wide = (float) Math.sin(e);
		float x = cu * wide, z = su * wide;
		// bands, their edges torn into eddies
		float bend = 0.06f * fbm(x * 3.5f, lat * 9, z * 3.5f, 5, 801) + 0.025f * fbm(x * 11, lat * 20, z * 11, 4, 808);
		int c = ramp(sat((lat + bend) * 0.5f + 0.5f), 0xFFB08A6C, 0xFFC89A6A, 0xFFEAD2AE, 0xFFB98258, 0xFFF4E4CA, 0xFFC0824E, 0xFFEFD9B4, 0xFFCFA678, 0xFFE6CCA4, 0xFFAE7A52, 0xFF9C8478);
		c = mix(c, 0xFFFFF4E0, smooth(0.55f, 1, fbm(x * 6, lat * 22, z * 6, 5, 802) * 0.5f + 0.5f) * 0.45f);
		c = mix(c, 0xFF8E5A3A, smooth(0.6f, 1, fbm(x * 5 + 3, lat * 18, z * 5, 4, 809) * 0.5f + 0.5f) * 0.4f);
		// great storms: a red one, and pale ovals
		float[][] storms = {{0.18f, 0.63f, 0.075f, 0.085f}, {0.55f, 0.4f, 0.035f, 0.05f}, {0.72f, 0.22f, 0.022f, 0.032f}, {0.83f, 0.68f, 0.045f, 0.055f}, {0.38f, 0.3f, 0.03f, 0.045f}};
		for (int i = 0; i < storms.length; i++) {
			float[] s = storms[i];
			float du = Math.abs(u - s[0]), dx = Math.min(du, 1 - du) / s[2], dy = (v - s[1]) / s[3], d = (float) Math.sqrt(dx * dx + dy * dy);
			if (d > 1.6f) continue;
			float swirl = 0.5f + 0.5f * (float) Math.sin(d * 11 + 2 * Math.atan2(dy, dx));
			int eye = i == 0 ? mix(0xFFC2502E, 0xFFEFA078, swirl * 0.6f) : mix(0xFFFFF2DC, 0xFFD8B48C, swirl * 0.5f);
			c = mix(c, eye, 1 - smooth(0.65f, 1, d));
			c = mix(c, 0xFFFFEBD0, 0.55f * (float) Math.exp(-sq((d - 1.1f) / 0.14f)));
		}
		return c;
	}

	/** How solid the rings are at a distance from the planet's centre (in planet radii): bands with dark gaps. */
	private static float ringAt(float r) {
		if (r < INNER || r > OUTER) return 0;
		float a = smooth(1.28f, 1.36f, r) * (1 - smooth(2.18f, 2.3f, r));
		a *= 1 - 0.92f * (float) Math.exp(-sq((r - 1.86f) / 0.035f));
		a *= 1 - 0.6f * (float) Math.exp(-sq((r - 1.55f) / 0.014f));
		a *= 0.55f + 0.45f * (noise(r * 40, 0.3f, 0.7f, 804) * 0.5f + 0.5f);
		return sat(a);
	}

	private static float sq(float v) {
		return v * v;
	}

	@Override
	public int paint(int layer, float x, float y, float z) {
		if (layer == 0) return sky(y, 0xFFC2DAEE, 0xFF92BCE6, 0xFF6096D8, 0xFF4174C0);
		int c = sky(y, 0xFF1E3C4E, 0xFF14293C, 0xFF0C192A, 0xFF070E1A, 0xFF040810);
		return add(c, 0xFF3A6A80, glow(x, y, z, PLANET, 0.5f) * 0.12f);
	}

	/** How lit a point of a ball is, seen from the front (x, y across its disc). */
	private static float lit(float x, float y) {
		float z = (float) Math.sqrt(Math.max(0, 1 - x * x - y * y));
		return smooth(-0.12f, 0.45f, x * LIGHT[0] + y * LIGHT[1] + z * LIGHT[2]);
	}

	/** The daytime sky's colour behind a point across the planet's disc. */
	private int behind(float x, float y, float radius) {
		float[][] b = SkyMesh.across(PLANET);
		float k = (float) Math.tan(radius), l = 0;
		float[] p = new float[3];
		for (int i = 0; i < 3; i++) {
			p[i] = PLANET[i] + (b[0][i] * x + b[1][i] * y) * k;
			l += p[i] * p[i];
		}
		l = (float) Math.sqrt(l);
		return paint(0, p[0] / l, p[1] / l, p[2] / l);
	}

	@Override
	public void mesh(SkyMesh m) {
		Random rnd = new Random(8808);
		stars = starGroups(m, rnd, STARS, 1380, -0.06f, 1.4f, 4.4f, 0xFFFFFFFF, 0xFFD8E8FF, 0xFFFFEFD8, 0xFFCFE0FF);
		// a soft glow round the giant, drawn behind it
		halo = m.begin();
		m.flat(SkyAtlas.GLOW, 0, 0, SIZE * 3.6f, 0x8CA8C8FF);
		m.flat(SkyAtlas.GLOW, -SIZE * 0.25f, SIZE * 0.15f, SIZE * 2.7f, 0x80FFE2BC);
		ball = m.begin();
		m.ball(0, SIZE, 72, 36);
		// night on its far side, a haze of air round its lit edge, and the rings' shadow across it
		shade = m.begin();
		m.dome(SIZE * 1.012f, 56, 18, (x, y) -> {
			float l = lit(x, y), edge = (float) Math.pow(Math.min(1, x * x + y * y), 5);
			float shadow = 0.5f * (float) Math.exp(-sq((y - 0.2f - 0.12f * x * x) / 0.05f)) * l;
			int air = mix(0xFF020306, 0xFFFFE6C8, l * edge * 0.9f);
			return argb(Math.round(255 * Math.max(Math.max((1 - l) * 0.95f, shadow), l * edge * 0.42f)), air);
		});
		// by day: the sky's blue lies over it, all but hiding the unlit side
		ghost = m.begin();
		m.dome(SIZE * 1.02f, 56, 18, (x, y) -> argb(Math.round(255 * (1 - 0.5f * lit(x, y))), behind(x, y, RADIUS)));
		// the rings in arcs, each with a few glints of ice
		arcs = m.sections.size();
		for (int k = 0; k < ARCS; k++) {
			m.begin();
			float from = (float) (k * Math.PI * 2 / ARCS), to = (float) ((k + 1) * Math.PI * 2 / ARCS);
			m.ringPart(1, SIZE * INNER, SIZE * OUTER, from, to, 10, (x, y) -> 0xFFFFFFFF);
			for (int i = 0; i < 9; i++) {
				float a = from + (to - from) * rnd.nextFloat(), r = SIZE * (INNER + 0.08f + (OUTER - INNER - 0.16f) * rnd.nextFloat());
				m.flat(SkyAtlas.DUST, (float) Math.cos(a) * r, (float) Math.sin(a) * r, 1.6f + 2.4f * rnd.nextFloat(), argb(150 + rnd.nextInt(100), 0xFFFFFAEE));
			}
		}
		// the planet's shadow over the rings behind it
		ringShade = m.begin();
		m.ringPart(1, SIZE * INNER, SIZE * OUTER, 0.62f, 1.5f, 16, (x, y) -> {
			float a = (float) Math.atan2(y, x);
			return argb(Math.round(225 * smooth(0.62f, 0.85f, a) * (1 - smooth(1.25f, 1.5f, a))), 0xFF020306);
		});
		float ms = FAR * (float) Math.tan(MOON_RADIUS);
		moon = m.begin();
		m.dome(ms, 30, 10, (x, y) -> {
			float craters = smooth(0.2f, 0.7f, fbm(x * 2.5f + 9, y * 2.5f, 0.5f, 4, 803) * 0.5f + 0.5f);
			return mul(mix(0xFFE4E9F2, 0xFF9AA2B2, craters * 0.6f), 0.07f + 0.93f * lit(x, y));
		});
		moonGhost = m.begin();
		m.dome(ms, 30, 10, (x, y) -> argb(Math.round(150 * lit(x, y)), 0xFFF4F8FF));
		meteors.mesh(m, 0xFFFFFFFF);
	}

	/** The planet's place in the sky: x to the right, y up, z towards us, flattened so its rings don't loom. */
	private static Matrix4f place(float[] c, float far) {
		float[][] b = SkyMesh.across(c);
		return new Matrix4f(b[0][0], b[0][1], b[0][2], 0, b[1][0], b[1][1], b[1][2], 0, -c[0], -c[1], -c[2], 0, c[0] * far, c[1] * far, c[2] * far, 1).scale(1, 1, 0.08f);
	}

	@Override
	public void frame(SkyFrame f) {
		float t = f.time, n = f.night;
		// the giant drifts a little to and fro; the stars behind turn
		float drift = 3 * (float) Math.sin(t * 0.03f) + 0.8f * (float) Math.sin(t * 0.09f + 2);
		f.layer(1, 0, f.under());
		twinkling(f, stars, STARS, yaw(t * 0.08f), n);
		meteors.frame(f, 0.85f, 0);
		f.layer(0, 0, f.day);
		Matrix4f at = yaw(drift).mul(place(PLANET, FAR)).rotateZ(TILT);
		f.add(halo, at, 1, 1, 1, n * (0.62f + 0.2f * (float) Math.sin(t * 0.5f)));
		// the moon's own orbit, wider than the rings and leaning the other way
		float round = t * 0.085f + 2.2f, mx = 2.75f * SIZE * (float) Math.cos(round), my = 0.62f * SIZE * (float) Math.sin(round);
		org.joml.Vector3f p = yaw(drift).mul(place(PLANET, FAR)).rotateZ(-0.16f).transformPosition(mx, my, 0, new org.joml.Vector3f()).normalize();
		Matrix4f moonAt = place(new float[] {p.x, p.y, p.z}, FAR).scale(1 - 0.16f * (float) Math.sin(round));
		boolean moonBehind = Math.sin(round) > 0;
		if (moonBehind) moon(f, moonAt);
		// the rings wheel in their own plane; the far half goes behind the ball, the near half before it
		float wheel = t * 0.075f;
		Matrix4f plane = new Matrix4f(at).rotateX(-(float) Math.acos(OPEN)), rings = new Matrix4f(plane).rotateZ(wheel);
		float ringAlpha = n + 0.42f * f.day;
		for (int k = 0; k < ARCS; k++) if (Math.sin((k + 0.5) * Math.PI * 2 / ARCS + wheel) > 0) f.add(arcs + k, rings, 1, 1, 1, ringAlpha);
		f.add(ringShade, plane, 1, 1, 1, n * 0.85f);
		f.add(ball, new Matrix4f(at).rotateX((float) Math.asin(OPEN)).rotateY(t * 0.11f), 1, 1, 1, 1);
		f.add(shade, at, 1, 1, 1, n);
		f.add(ghost, at, 1, 1, 1, f.day);
		for (int k = 0; k < ARCS; k++) if (Math.sin((k + 0.5) * Math.PI * 2 / ARCS + wheel) <= 0) f.add(arcs + k, rings, 1, 1, 1, ringAlpha);
		if (!moonBehind) moon(f, moonAt);
	}

	private void moon(SkyFrame f, Matrix4f at) {
		f.add(moon, at, 1, 1, 1, f.night);
		f.add(moonGhost, at, 1, 1, 1, f.day);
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
