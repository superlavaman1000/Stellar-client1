package com.stellarclient.cosmetics.shield;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The artwork on every shield skin's face, painted like a banner pattern on a plain vanilla shield. Units are
 * shield texels: x from -5 (left) to 5, y from -10 (top) to 10, the centre at 0, 0 (the inside of the vanilla
 * plate's one-texel wooden rim). Plain Java, no game classes. More faces live in SkyFaces and EmblemFaces.
 */
public final class ShieldFaces {
	private static final Map<String, Supplier<Face>> ALL = new LinkedHashMap<>();

	static {
		ALL.put("CRYSTAL_SHIELD", Crystal::new);
		ALL.put("STELLAR_SHIELD", Stellar::new);
		ALL.put("MOLTEN_SHIELD", Molten::new);
		ALL.put("GALAXY_SHIELD", Galaxy::new);
		ALL.put("SHOOTING_STARS_SHIELD", SkyFaces.ShootingStars::new);
		ALL.put("SNOWFALL_SHIELD", SkyFaces.Snowfall::new);
		ALL.put("YIN_YANG_SHIELD", EmblemFaces.YinYang::new);
		ALL.put("PHOENIX_SHIELD", EmblemFaces.Phoenix::new);
		ALL.put("LOTUS_SHIELD", EmblemFaces.Lotus::new);
		ALL.put("CHERRY_DRIFT_SHIELD", SkyFaces.CherryDrift::new);
		ALL.put("RED_CLOUD_SHIELD", EmblemFaces.RedCloud::new);
		ALL.put("CLOUDS_SHIELD", SkyFaces.Clouds::new);
		ALL.put("DHARMA_WHEEL_SHIELD", EmblemFaces.DharmaWheel::new);
	}

	private ShieldFaces() {
	}

	/** A fresh face for the cosmetic id, or null if there isn't one. */
	public static Face create(String id) {
		Supplier<Face> s = ALL.get(id);
		return s == null ? null : s.get();
	}

	public static Iterable<String> ids() {
		return ALL.keySet();
	}

	/** One skin's artwork. */
	public abstract static class Face {
		/** The painted colour at a point (opaque). */
		public abstract int color(float x, float y);

		/** Light the face gives off by itself (alpha is its strength) at time t in seconds. */
		public int glow(float x, float y, float t) {
			return 0;
		}

		public boolean glows() {
			return false;
		}

		/**
		 * The face at time t in seconds: the moving parts drawn over base, the still colour from {@link #color}
		 * (kept so it is worked out only once). t = 0 is the still picture shown with animation off.
		 */
		public int animate(int base, float x, float y, float t) {
			return base;
		}

		/** True when the face or its glow changes with time (every skin does). */
		public boolean animated() {
			return true;
		}
	}

	/**
	 * A soft diagonal band of light that sweeps across the face once every period seconds and then rests:
	 * 0 to 1 at a point.
	 */
	static float sweep(float x, float y, float t, float period, float width) {
		float p = (t % period) / period;
		float pos = -13 + p * 40;
		float d = Math.abs(x * 0.8f + y * 0.6f - pos) / width;
		if (d >= 1) return 0;
		return (1 - d * d) * (1 - d * d);
	}

	/** How far apart two angles are, 0 to pi. */
	static float angle(float a, float b) {
		float d = (float) ((a - b) % (Math.PI * 2));
		if (d < 0) d += (float) (Math.PI * 2);
		return d > Math.PI ? (float) (Math.PI * 2) - d : d;
	}

	// ------------------------------------------------------------------ painting helpers

	/** Paints shape over c where the signed distance d is negative, with a one-pixel soft edge. */
	static int over(int c, int shape, float d) {
		return P.mix(c, shape, P.sat(0.5f - d * 5));
	}

	/** A dark outline of the given width round a shape with signed distance d. */
	static int outline(int c, int ink, float d, float width) {
		return P.mix(c, ink, P.sat(0.5f - (Math.abs(d) - width) * 5));
	}

	/** Woven cloth: a faint thread pattern and soft folds, so a face reads like a banner. */
	static int cloth(int c, float x, float y) {
		float weave = ((int) Math.floor(x * 4) + (int) Math.floor(y * 4) & 1) == 0 ? 1.02f : 0.98f;
		float fold = 0.96f + 0.06f * (float) Math.sin(x * 0.9f + 1.3f) * (float) Math.cos(y * 0.25f);
		return P.mul(c, weave * fold);
	}

	/** Darker towards the rim, as if the face sits a little under it. */
	static int rimShade(int c, float x, float y) {
		float e = Math.min(5 - Math.abs(x), 10 - Math.abs(y));
		return e < 0.5f ? P.mul(c, 0.72f + 0.56f * e) : c;
	}

	/** Distance to a regular star with n points, outer radius r and inner radius ri (negative inside). */
	static float star(float x, float y, int n, float r, float ri, float turn) {
		float a = (float) Math.atan2(y, x) + turn;
		float seg = (float) (Math.PI * 2 / n);
		float k = a / seg - (float) Math.floor(a / seg);
		float f = Math.abs(k - 0.5f) * 2; // 1 at a point, 0 between points
		float edge = P.lerp(ri, r, f * f);
		return P.len(x, y) - edge;
	}

	/** Twinkling stars scattered on a grid of cells: brightness 0 to 1 at a point. */
	static float stars(float x, float y, float cell, float density, float t, int seed) {
		float gx = x / cell, gy = y / cell;
		int ix = (int) Math.floor(gx), iy = (int) Math.floor(gy);
		if (P.hash(ix, iy, seed) > density) return 0;
		float sx = ix + 0.25f + 0.5f * P.hash(ix, iy, seed + 1), sy = iy + 0.25f + 0.5f * P.hash(ix, iy, seed + 2);
		float d = P.len(gx - sx, gy - sy) * cell;
		float size = 0.16f + 0.14f * P.hash(ix, iy, seed + 3);
		float tw = t < 0 ? 1 : 0.45f + 0.55f * (0.5f + 0.5f * (float) Math.sin(t * (1.5f + 2 * P.hash(ix, iy, seed + 4)) + 6.28f * P.hash(ix, iy, seed + 5)));
		float core = P.sat(1 - d / size);
		float cross = P.sat(1 - Math.min(Math.abs(gx - sx), Math.abs(gy - sy)) * cell / 0.07f) * P.sat(1 - d / (size * 2.4f));
		return Math.max(core, cross * 0.7f) * tw;
	}

	// ------------------------------------------------------------------ the faces

	/** Lozengy in pale crystal tints, each diamond cut into facets, with glints that twinkle. */
	static final class Crystal extends Face {
		@Override
		public int color(float x, float y) {
			float u = x / 2.5f + y / 4f, v = -x / 2.5f + y / 4f;
			int iu = (int) Math.floor(u), iv = (int) Math.floor(v);
			float fu = u - iu, fv = v - iv;
			float h = P.hash(iu, iv, 41);
			int base = P.ramp(h, 0xFF9FE6F2, 0xFFC4D7FF, 0xFFE0C8FF, 0xFFB8F5E6);
			// facet: lighter toward top-left half
			float facet = fu + fv < 1 ? (fu > fv ? 1.08f : 1.16f) : (fu > fv ? 0.86f : 0.95f);
			int c = P.mul(base, facet);
			float edge = Math.min(Math.min(fu, 1 - fu), Math.min(fv, 1 - fv));
			c = outline(c, 0xFF5D7FA8, edge * 2.5f, 0.07f);
			if (edge < 0.08f) c = P.mix(c, 0xFFFFFFFF, 0.2f);
			// central gem
			float gd = Math.abs(x) / 2.2f + Math.abs(y) / 3.6f - 1;
			c = over(c, P.mix(0xFF6FD6F0, 0xFFFFFFFF, P.sat(-(x + y) * 0.12f + 0.2f)), gd * 2);
			c = outline(c, 0xFF30608C, gd * 2, 0.08f);
			return c;
		}

		// A band of light travels across the lozenges, lighting a facet at a time; the gem catches it too.
		@Override
		public int animate(int c, float x, float y, float t) {
			float gd = Math.abs(x) / 2.2f + Math.abs(y) / 3.6f - 1;
			float s;
			if (gd < 0) {
				s = sweep(x, y, t, 5, 1.6f) * 0.55f;
			} else {
				float u = x / 2.5f + y / 4f, v = -x / 2.5f + y / 4f;
				float fu = u - (float) Math.floor(u), fv = v - (float) Math.floor(v);
				// the centre of the facet (a quarter of the lozenge) this point is in
				float cu = (float) Math.floor(u) + (fu > fv ? 0.7f : 0.3f), cv = (float) Math.floor(v) + (fu > fv ? 0.3f : 0.7f);
				if (fu + fv >= 1) {
					cu += 0.15f;
					cv += 0.15f;
				}
				s = sweep((cu - cv) * 1.25f, (cu + cv) * 2, t, 5, 2.4f) * 0.4f;
			}
			return s > 0 ? P.add(c, 0xFFFFFFFF, s) : c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float s = stars(x, y, 1.7f, 0.45f, t, 44);
			return P.alpha(0xFFFFFFFF, Math.round(s * 230));
		}

		@Override
		public boolean glows() {
			return true;
		}

		@Override
		public boolean animated() {
			return true;
		}
	}

	/** Midnight field, a cyan to purple bordure, a ring of stars and a lit Stellar four-point star. */
	static final class Stellar extends Face {
		@Override
		public int color(float x, float y) {
			int c = P.ramp((y + 10) / 20f, 0xFF0D1438, 0xFF141A4A, 0xFF1F1250);
			float neb = P.fbm(x * 0.5f, y * 0.4f, 4, 61);
			c = P.add(c, 0xFF3A2A80, P.sat(neb - 0.45f) * 0.9f);
			float st = stars(x, y, 1.3f, 0.35f, -1, 62);
			c = P.mix(c, 0xFFFFFFFF, st * 0.5f);
			// bordure: cyan at the top to purple at the bottom
			float e = Math.min(5 - Math.abs(x), 10 - Math.abs(y));
			int rim = P.mix(0xFF29D8F0, 0xFFA040F0, (y + 10) / 20f);
			c = over(c, rim, e - 0.9f);
			c = outline(c, 0xFF0A0E26, e - 0.9f, 0.06f);
			return c;
		}

		// The orbit ring turns, its colours and a bright comet travelling round it; the star pulses.
		@Override
		public int animate(int c, float x, float y, float t) {
			float oy = (y + 0.5f) * 0.62f;
			float od = Math.abs(P.len(x, oy) - 3.2f) - 0.12f;
			if (od < 0.3f) {
				float a = (float) Math.atan2(oy, x);
				float spin = t * 0.9f;
				int ring = P.mix(0xFF4FE3FF, 0xFFC07CFF, 0.5f + 0.5f * (float) Math.cos(a - spin));
				ring = P.mix(ring, 0xFFFFFFFF, comet(a, spin));
				c = over(c, ring, od);
			}
			float sd = emblem(x, y);
			if (sd < 0.3f) {
				c = over(c, P.mix(0xFFFFFFFF, 0xFF8EEBFF, P.sat(P.len(x, y + 0.5f) / 3)), sd);
				c = outline(c, 0xFF0A0E26, sd, 0.06f);
			}
			return c;
		}

		static float comet(float a, float spin) {
			float g = P.sat(1 - angle(a, spin + 1.2f) / 0.55f);
			return g * g;
		}

		static float emblem(float x, float y) {
			float ax = Math.abs(x), ay = Math.abs(y + 0.5f);
			// concave four point star
			float d = (float) Math.sqrt(ax) + (float) Math.sqrt(ay * 0.62f) - 1.75f;
			return d * 1.4f;
		}

		@Override
		public int glow(float x, float y, float t) {
			float sd = emblem(x, y);
			float pulse = 0.7f + 0.3f * (float) Math.sin(t * 2);
			float a = P.sat(0.5f - sd * 0.9f) * pulse;
			float s = stars(x, y, 1.3f, 0.35f, t, 62);
			int g = P.alpha(0xFF9FF0FF, Math.round(a * 220));
			if (s * 200 > a * 220) g = P.alpha(0xFFFFFFFF, Math.round(s * 200));
			float oy = (y + 0.5f) * 0.62f;
			float od = Math.abs(P.len(x, oy) - 3.2f) - 0.12f;
			if (od < 0.15f && sd > 0.1f) {
				float cm = comet((float) Math.atan2(oy, x), t * 0.9f) * P.sat(0.5f - od * 4);
				if (cm * 230 > (g >>> 24)) g = P.alpha(0xFFE8FBFF, Math.round(cm * 230));
			}
			return g;
		}

		@Override
		public boolean glows() {
			return true;
		}

		@Override
		public boolean animated() {
			return true;
		}
	}

	/** Basalt plates on lava: glowing cracks between them and a fire gradient rising from the base. */
	static final class Molten extends Face {
		private final float[] k = new float[5];

		@Override
		public int color(float x, float y) {
			float n = P.fbm(x * 1.3f, y * 1.3f, 3, 101);
			int rock = P.ramp(n, 0xFF141012, 0xFF2A2224, 0xFF3C3030);
			float heat = P.sat((y + 2) / 12f);
			return P.add(rock, 0xFF801808, heat * 0.5f);
		}

		/** How the lava in the cracks moves: a slowly falling pattern, about 0.5 on average. */
		static float flow(float x, float y, float t) {
			return P.noise(x * 0.9f, y * 0.9f - t * 1.3f, 105) * 0.65f + P.noise(x * 2.1f + 7, y * 2.1f - t * 2.6f, 106) * 0.35f;
		}

		// Lava pours down the cracks between the plates, brightening and dimming as it goes.
		@Override
		public int animate(int rock, float x, float y, float t) {
			float crack = crack(x, y);
			float heat = P.sat((y + 2) / 12f);
			float m = P.sat(1 - crack * 3.2f + heat * 0.5f);
			if (m <= 0) return rock;
			float f = flow(x, y, t) - 0.5f;
			int lava = P.ramp(P.sat(1 - crack * 4 + f * 0.9f), 0xFFB02008, 0xFFF06010, 0xFFFFD040);
			return P.mix(rock, lava, P.sat(m + f * 0.25f));
		}

		float crack(float x, float y) {
			P.cells(x * 0.42f + 3, y * 0.42f, 103, k);
			return (k[1] - k[0]) / 0.42f * 0.5f;
		}

		@Override
		public int glow(float x, float y, float t) {
			float crack = crack(x, y);
			float heat = P.sat((y + 2) / 12f);
			float flow = P.sat(0.25f + flow(x, y, t) * 1.1f);
			float a = P.sat(1 - crack * 3.2f + heat * 0.3f) * flow;
			return P.alpha(P.mix(0xFFFF5010, 0xFFFFD040, flow), Math.round(a * 210));
		}

		@Override
		public boolean glows() {
			return true;
		}

		@Override
		public boolean animated() {
			return true;
		}
	}

	/** Deep space shading from indigo to black, a spiral galaxy in the middle and stars that twinkle. */
	static final class Galaxy extends Face {
		@Override
		public int color(float x, float y) {
			int c = P.ramp((y + 10) / 20f, 0xFF120A2E, 0xFF06061A, 0xFF1A0830);
			float neb = P.fbm(x * 0.45f + 4, y * 0.35f, 4, 111);
			c = P.add(c, 0xFF6A2A90, P.sat(neb - 0.5f) * 1.2f);
			c = P.add(c, 0xFF1A6AA0, P.sat(P.fbm(x * 0.5f, y * 0.5f + 9, 3, 113) - 0.55f) * 1.2f);
			return c;
		}

		// The spiral turns slowly over the nebula; the stars twinkle.
		@Override
		public int animate(int c, float x, float y, float t) {
			float g = galaxy(x, y, t * 0.3f);
			c = P.mix(c, P.mix(0xFF8C7CFF, 0xFFFFF0F8, g * g), P.sat(g * 1.3f));
			return P.mix(c, 0xFFFFFFFF, stars(x, y, 1.1f, 0.4f, -1, 114) * 0.7f);
		}

		static float galaxy(float x, float y, float turn) {
			float gx = x, gy = (y - 0.5f) * 0.55f;
			float r = P.len(gx, gy);
			float a = (float) Math.atan2(gy, gx) - turn;
			float arms = 0.5f + 0.5f * (float) Math.cos(2 * a - r * 2.6f);
			float fall = (float) Math.exp(-r * 0.6f);
			float core = (float) Math.exp(-r * r * 3.5f);
			return P.sat(arms * arms * fall * 0.9f + core);
		}

		@Override
		public int glow(float x, float y, float t) {
			float s = stars(x, y, 1.1f, 0.4f, t, 114);
			float core = (float) Math.exp(-P.len(x, (y - 0.5f) * 0.55f) * 3) * (0.8f + 0.2f * (float) Math.sin(t));
			float a = Math.max(s, core * 0.8f);
			return P.alpha(0xFFFFF4FF, Math.round(a * 220));
		}

		@Override
		public boolean glows() {
			return true;
		}

		@Override
		public boolean animated() {
			return true;
		}
	}
}
