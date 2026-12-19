package com.stellarclient.cosmetics.shield;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The artwork on every shield skin's face, painted like a banner pattern on a plain vanilla shield. Units are
 * shield texels: x from -5 (left) to 5, y from -10 (top) to 10, the centre at 0, 0 (the inside of the vanilla
 * plate's one-texel wooden rim). Plain Java, no game classes.
 */
public final class ShieldFaces {
	private static final Map<String, Supplier<Face>> ALL = new LinkedHashMap<>();

	static {
		ALL.put("DOOR_SHIELD", Door::new);
		ALL.put("VIKING_SHIELD", Viking::new);
		ALL.put("OBSIDIAN_SHIELD", Obsidian::new);
		ALL.put("RIOT_SHIELD", Riot::new);
		ALL.put("CRYSTAL_SHIELD", Crystal::new);
		ALL.put("FROZEN_SHIELD", Frozen::new);
		ALL.put("STELLAR_SHIELD", Stellar::new);
		ALL.put("STAINED_GLASS_SHIELD", StainedGlass::new);
		ALL.put("DRAGON_SCALE_SHIELD", Dragon::new);
		ALL.put("ROYAL_SHIELD", Royal::new);
		ALL.put("MOLTEN_SHIELD", Molten::new);
		ALL.put("GALAXY_SHIELD", Galaxy::new);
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

	/** Oak planks per pale, four sunk panels outlined in dark oak, iron straps and a brass ring knocker. */
	static final class Door extends Face {
		@Override
		public int color(float x, float y) {
			int base = 0xFF9A6B3C, dark = 0xFF5C3A1E;
			float px = x / 2.5f + 10;
			int plank = (int) Math.floor(px);
			float grain = P.fbm(x * 2 + plank * 7, y * 0.3f, 3, 4);
			int c = P.mix(dark, base, 0.45f + 0.45f * grain + (P.hash(plank, 0, 3) - 0.5f) * 0.2f);
			float seam = Math.abs(px - Math.round(px)) * 2.5f;
			if (seam < 0.12f) c = P.mul(c, 0.6f);
			// four panels
			for (float py : new float[] {-4.6f, 4.6f}) {
				for (float pxc : new float[] {-2.4f, 2.4f}) {
					float d = P.box(x - pxc, y - py, 1.6f, 3.6f);
					if (d < 0) c = P.mul(c, 0.86f + 0.1f * P.sat(-d * 2));
					c = outline(c, 0xFF3B2412, d, 0.12f);
					if (d > 0 && d < 0.4f) c = P.mul(c, 1.12f);
				}
			}
			// iron straps
			for (float sy : new float[] {-8.6f, 0, 8.6f}) {
				float d = Math.abs(y - sy) - 0.45f;
				c = over(c, P.mul(0xFF5E6268, 0.9f + 0.2f * P.noise(x * 3, y * 3, 9)), d);
				c = outline(c, 0xFF2A2C30, d, 0.06f);
				for (float nx = -4.2f; nx <= 4.3f; nx += 2.8f) {
					float nd = P.len(x - nx, y - sy) - 0.22f;
					c = over(c, 0xFFA8ADB4, nd);
				}
			}
			// brass ring knocker
			float rd = Math.abs(P.len(x - 2.4f, y - 0.9f) - 0.9f) - 0.18f;
			c = over(c, 0xFFD9A43A, rd);
			c = outline(c, 0xFF6B4A12, rd, 0.04f);
			float bd = P.len(x - 2.4f, y) - 0.4f;
			c = over(c, 0xFFE8C060, bd);
			return c;
		}

		/** How brightly the glint on the brass knocker shines at a point (0 off the brass). */
		static float glint(float x, float y, float t) {
			float rd = Math.abs(P.len(x - 2.4f, y - 0.9f) - 0.9f) - 0.18f;
			float bd = P.len(x - 2.4f, y) - 0.4f;
			if (rd > 0.05f && bd > 0.05f) return -1;
			float a = (float) Math.atan2(y - 0.9f, x - 2.4f);
			float g = P.sat(1 - angle(a, t * 1.3f) / 0.7f);
			return g * g;
		}

		// A slow warm light sweeps over the oak; a glint runs round the brass ring like lantern light.
		@Override
		public int animate(int c, float x, float y, float t) {
			float s = sweep(x, y, t, 7, 1.8f);
			if (s > 0) c = P.add(c, 0xFFFFE0A8, s * 0.3f);
			float g = glint(x, y, t);
			if (g > 0) c = P.mix(c, 0xFFFFF4C8, g * 0.85f);
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float g = glint(x, y, t);
			if (g < 0) return 0;
			return P.alpha(0xFFFFC860, Math.round(30 + 150 * g));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}

	/** Red and cream gyronny swirled into a pinwheel, a blue bordure of studs and an iron boss. */
	static final class Viking extends Face {
		@Override
		public int color(float x, float y) {
			return at(x, y, 0);
		}

		// The pinwheel turns slowly behind the bordure and boss.
		@Override
		public int animate(int c, float x, float y, float t) {
			return t == 0 ? c : at(x, y, -t * 0.35f);
		}

		static int at(float x, float y, float turn) {
			float sy = y * 0.55f;
			float r = P.len(x, sy);
			float a = (float) Math.atan2(sy, x) + r * 0.45f + turn;
			a = (float) (a - Math.PI * 2 * Math.floor((a + Math.PI) / (Math.PI * 2)));
			int sector = (int) Math.floor((a + Math.PI) / (Math.PI / 3));
			int c = (sector & 1) == 0 ? 0xFFB3261E : 0xFFE8DCC0;
			float wear = P.fbm(x * 1.2f, y * 1.2f, 3, 12);
			if (wear > 0.68f) c = P.mix(c, 0xFF8A6440, 0.5f);
			// division lines
			float k = (float) ((a + Math.PI) / (Math.PI / 3));
			float dl = Math.abs(k - Math.round(k)) * (float) (Math.PI / 3) * r;
			c = outline(c, 0xFF3A1A12, dl, 0.03f);
			// blue bordure with studs
			float e = Math.min(5 - Math.abs(x), 10 - Math.abs(y));
			if (e < 1.1f) {
				c = P.mul(0xFF22406E, 0.9f + 0.15f * P.noise(x * 4, y * 4, 2));
				float along = Math.abs(x) > 3.9f ? y : x;
				float m = along / 1.6f - (float) Math.floor(along / 1.6f) - 0.5f;
				float sd = P.len(m * 1.6f, e - 0.55f) - 0.28f;
				c = over(c, 0xFFD8C890, sd);
			}
			c = outline(c, 0xFF141E30, e - 1.1f, 0.06f);
			// boss
			float bd = P.len(x, y * 0.95f) - 1.6f;
			int boss = P.mul(0xFF8E939A, 1.15f - 0.25f * P.len(x + 0.5f, y + 0.6f));
			c = over(c, boss, bd);
			c = outline(c, 0xFF2A2C30, bd, 0.1f);
			return c;
		}
	}

	/** Black obsidian with a violet chevron and three crying-obsidian tears that glow. */
	static final class Obsidian extends Face {
		@Override
		public int color(float x, float y) {
			float n = P.fbm(x * 0.9f, y * 0.9f, 4, 31);
			int c = P.ramp(n, 0xFF0B0714, 0xFF1C1030, 0xFF2E1A4A);
			float[] k = new float[5];
			P.cells(x * 0.6f, y * 0.6f, 33, k);
			if (k[1] - k[0] < 0.05f) c = P.mul(c, 1.5f);
			// chevron
			float cy = y - 1.5f + Math.abs(x) * 0.9f;
			float d = Math.abs(cy) - 1.1f;
			c = over(c, P.mix(0xFF5B2D91, 0xFF7E46C4, n), d);
			c = outline(c, 0xFFB98CF0, d, 0.05f);
			// tears
			c = over(c, 0xFF8F4FE0, tear(x, y));
			return c;
		}

		static float tear(float x, float y) {
			float best = 9;
			float[][] at = {{0, -6}, {-2.6f, 5.5f}, {2.6f, 5.5f}};
			for (float[] p : at) {
				float dx = x - p[0], dy = y - p[1];
				float d = dy < 0 && dy > -2.4f ? Math.abs(dx) - 0.8f * (float) Math.sqrt(P.sat(1 + dy / 2.4f)) : P.len(dx, dy) - 0.8f;
				if (dy < 0 && dy > -0.8f) d = Math.min(d, P.len(dx, dy) - 0.8f);
				best = Math.min(best, d);
			}
			return best;
		}

		/** The drops falling from the tears: the strength (0 to 1) of the nearest drop at a point. */
		static float drops(float x, float y, float t) {
			float best = 0;
			float[][] at = {{0, -6}, {-2.6f, 5.5f}, {2.6f, 5.5f}};
			for (int i = 0; i < at.length; i++) {
				float ph = (t * 0.42f + i * 0.37f) % 1;
				float fall = ph * ph * (i == 0 ? 6.5f : 3.0f);
				float r = 0.42f * (1 - ph * 0.35f);
				float dx = x - at[i][0], dy = y - (at[i][1] + 0.55f + fall);
				float d = P.len(dx, dy < 0 ? dy * 0.6f : dy) - r;
				float fade = P.sat(ph * 8) * P.sat((1 - ph) * 4);
				best = Math.max(best, P.sat(0.5f - d * 5) * fade);
			}
			return best;
		}

		// Drops gather at the tears, run down the face and fade; the tears pulse.
		@Override
		public int animate(int c, float x, float y, float t) {
			float d = drops(x, y, t);
			return d > 0 ? P.mix(c, 0xFFA060F0, d) : c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float d = tear(x, y);
			float pulse = 0.7f + 0.3f * (float) Math.sin(t * 1.6f);
			float a = Math.max(P.sat(0.6f - d * 1.2f) * pulse, drops(x, y, t) * 0.9f);
			return P.alpha(0xFFB070FF, Math.round(a * 200));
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

	/** Gunmetal field, a yellow and black hazard bend and a white chief with a visor slot. */
	static final class Riot extends Face {
		@Override
		public int color(float x, float y) {
			int c = P.mul(0xFF2C3036, 0.92f + 0.12f * P.noise(x * 0.6f, y * 0.6f, 5));
			// chief
			float cd = -(y + 5.5f);
			if (y < -5.5f) c = 0xFFDCDDD8;
			c = outline(c, 0xFF111316, cd, 0.08f);
			float slot = P.roundBox(x, y + 7.8f, 3.4f, 0.55f, 0.5f);
			c = over(c, 0xFF1A1D22, slot);
			// bolts
			for (float bx : new float[] {-3.8f, 3.8f}) {
				for (float by : new float[] {-3.8f, 8.4f}) {
					float d = P.len(x - bx, y - by) - 0.3f;
					c = over(c, 0xFF9CA2A8, d);
				}
			}
			return c;
		}

		// The hazard stripes scroll along the bend; a red scan light sweeps to and fro in the visor slot.
		@Override
		public int animate(int c, float x, float y, float t) {
			if (y > -5.5f) {
				float u = (x * 0.7f + y * 0.7f) - 1.5f;
				float band = Math.abs(u) - 1.6f;
				if (band < 0.3f) {
					float s = (x * 0.7f - y * 0.7f) / 1.1f - t * 0.6f;
					int stripe = ((int) Math.floor(s) & 1) == 0 ? 0xFFF2C21B : 0xFF16171A;
					c = over(c, stripe, band);
					c = outline(c, 0xFF0E0F11, band, 0.07f);
					c = over(c, 0xFF9CA2A8, P.len(x + 3.8f, y - 8.4f) - 0.3f);
				}
			}
			float g = scan(x, y, t);
			return g > 0 ? P.mix(c, 0xFFFF4A3A, g * 0.9f) : c;
		}

		static float scan(float x, float y, float t) {
			if (P.roundBox(x, y + 7.8f, 3.4f, 0.55f, 0.5f) > -0.05f) return 0;
			float sx = 2.9f * (float) Math.sin(t * 1.7f);
			return P.sat(1 - Math.abs(x - sx) / 1.1f);
		}

		@Override
		public int glow(float x, float y, float t) {
			float g = scan(x, y, t);
			return g <= 0 ? 0 : P.alpha(0xFFFF3A2A, Math.round(60 + 170 * g));
		}

		@Override
		public boolean glows() {
			return true;
		}
	}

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

	/** Ice blue fading to white, a dancetty chief of icicles, a six-armed snowflake and a frost bordure. */
	static final class Frozen extends Face {
		@Override
		public int color(float x, float y) {
			int c = P.ramp((y + 10) / 20f, 0xFFEAF6FF, 0xFF8FC7EC, 0xFF3F7FC0);
			c = P.mul(c, 0.96f + 0.08f * P.fbm(x, y, 3, 51));
			// icicle chief (zig-zag)
			float m = x / 1.25f - (float) Math.floor(x / 1.25f);
			float tooth = -7.4f + (1 - Math.abs(m - 0.5f) * 2) * 2.2f * (0.7f + 0.6f * P.hash((int) Math.floor(x / 1.25f), 0, 52));
			float cd = y - tooth;
			c = over(c, 0xFFF6FBFF, cd);
			c = outline(c, 0xFF6FA6D6, cd, 0.06f);
			// snowflake
			float fx = x, fy = y - 1.5f;
			float r = P.len(fx, fy);
			float a = (float) Math.atan2(fy, fx);
			float seg = (float) (Math.PI / 3);
			float la = a - seg * Math.round(a / seg);
			float ax = (float) Math.cos(la) * r, ay = (float) Math.abs(Math.sin(la)) * r;
			float d = ax < 4 && ax > -0.1f ? ay - 0.22f : r - 4 + 0.22f;
			d = Math.min(d, P.seg(ax, ay, 2.1f, 0, 2.9f, 0.85f) - 0.17f);
			d = Math.min(d, P.seg(ax, ay, 1.1f, 0, 1.6f, 0.6f) - 0.15f);
			d = Math.min(d, P.seg(ax, ay, 3.2f, 0, 3.7f, 0.5f) - 0.13f);
			d = Math.min(d, Math.abs(fx) / 1 + Math.abs(fy) - 0.9f);
			c = over(c, 0xFFFFFFFF, d);
			c = outline(c, 0xFF2D5E99, d, 0.05f);
			return c;
		}

		// The frost round the edge creeps in and draws back; snow drifts down the face.
		@Override
		public int animate(int c, float x, float y, float t) {
			float e = Math.min(5 - Math.abs(x), 10 - Math.abs(y));
			if (e < 1.45f && y > -7) {
				float reach = 0.3f + 0.5f * (0.5f - 0.5f * (float) Math.cos(t * 0.55f));
				float frost = P.fbm(x * 2.5f, y * 2.5f, 3, 55);
				float d = e - (reach + frost * 0.7f);
				if (d < 0.1f) c = P.mix(c, 0xFFFFFFFF, 0.75f * P.sat(0.5f - d * 5));
			}
			float s = snow(x, y, t);
			return s > 0 ? P.mix(c, 0xFFFFFFFF, s * 0.75f) : c;
		}

		static float snow(float x, float y, float t) {
			float fy = y - t * 1.1f;
			float fx = x + 0.35f * (float) Math.sin(fy * 0.6f + t * 0.8f);
			return stars(fx, fy, 1.4f, 0.3f, -1, 57);
		}

		@Override
		public int glow(float x, float y, float t) {
			float s = snow(x, y, t);
			return P.alpha(0xFFE8F6FF, Math.round(s * 150));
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

	/** Coloured panes in lead cames under a gold bordure, with a pointed lancet in the middle. */
	static final class StainedGlass extends Face {
		private static final int[] PANES = {0xFFC8282E, 0xFF2D5BC8, 0xFFE8B428, 0xFF2E9E4E, 0xFF8A3CC0, 0xFF2EB4C8};

		@Override
		public int color(float x, float y) {
			// lancet arch in the centre
			float lancet = arch(x, y);
			int c;
			float lead;
			if (lancet < 0) {
				int row = (int) Math.floor((y + 10) / 2.2f);
				float fy = (y + 10) / 2.2f - row;
				int col = x < 0 ? 0 : 1;
				c = PANES[(row * 2 + col + 3) % PANES.length];
				lead = Math.min(Math.abs(x), Math.min(fy, 1 - fy) * 2.2f);
			} else {
				float u = x / 1.9f + y / 2.8f, v = -x / 1.9f + y / 2.8f;
				int iu = (int) Math.floor(u), iv = (int) Math.floor(v);
				c = PANES[(int) (P.hash(iu, iv, 71) * PANES.length)];
				c = P.mul(c, 0.75f);
				float fu = u - iu, fv = v - iv;
				lead = Math.min(Math.min(fu, 1 - fu), Math.min(fv, 1 - fv)) * 1.6f;
			}
			c = P.mul(c, 0.85f + 0.3f * P.fbm(x * 1.5f, y * 1.5f, 2, 72));
			c = P.mix(c, 0xFFFFFFFF, P.sat(0.3f - P.len(x + 2, y + 5) * 0.06f));
			c = over(c, 0xFF22201E, lead - 0.12f);
			c = outline(c, 0xFF22201E, lancet, 0.12f);
			c = outline(c, 0xFFD8B048, lancet, 0.05f);
			// gold bordure
			float e = Math.min(5 - Math.abs(x), 10 - Math.abs(y));
			c = over(c, P.mul(0xFFD8B048, 0.9f + 0.2f * P.noise(x * 3, y * 3, 73)), e - 0.6f);
			c = outline(c, 0xFF6E5210, e - 0.6f, 0.05f);
			return c;
		}

		// Sunlight drifts slowly through the panes, and now and then a brighter beam slants across them.
		@Override
		public int animate(int c, float x, float y, float t) {
			float e = Math.min(5 - Math.abs(x), 10 - Math.abs(y));
			if (e < 0.6f) return c;
			float lx = 2.6f * (float) Math.sin(t * 0.43f), ly = 6.5f * (float) Math.sin(t * 0.29f + 1.1f);
			float l = P.sat(1 - P.len(x - lx, (y - ly) * 0.7f) / 4.2f);
			l = l * l * (3 - 2 * l) * 0.55f + sweep(x, y, t, 9, 2.2f) * 0.35f;
			if (t == 0) l = 0;
			return l > 0 ? P.add(P.mul(c, 1 + l * 0.55f), 0xFFFFF6E0, l * 0.1f) : c;
		}

		static float arch(float x, float y) {
			float hw = 2.4f;
			if (y > -3) return Math.max(Math.abs(x) - hw, y - 8);
			// pointed top: two circles
			float r = 4.2f;
			float d1 = P.len(x - (hw - r), y + 3) - r, d2 = P.len(x + (hw - r), y + 3) - r;
			return Math.max(Math.max(d1, d2), Math.abs(x) - hw);
		}
	}

	/** Green papellony (overlapping scales) under a bone pale, with an amber dragon's eye that glows. */
	static final class Dragon extends Face {
		@Override
		public int color(float x, float y) {
			float sw = 1.7f, sh = 1.0f, rad = 1.05f;
			int c = 0xFF0E3A1C;
			int r0 = (int) Math.floor(y / sh);
			for (int row = r0 + 1; row >= r0 - 1; row--) {
				float off = (row & 1) == 0 ? 0 : sw / 2;
				int col = Math.round((x + off) / sw);
				float fx = x + off - col * sw, fy = y - row * sh;
				float d = P.len(fx, fy) / rad;
				if (fy < -0.05f || d >= 1) continue;
				float h = P.hash(col, row, 81);
				c = P.mix(0xFF2E8A40, 0xFF6CC860, P.sat(0.9f - d) * 0.9f + h * 0.15f);
				c = P.mix(c, 0xFF0E3A1C, P.sat((d - 0.8f) * 5));
				if (fy > 0.75f && d < 0.8f) c = P.mul(c, 0.8f);
				break;
			}
			// bone pale (spine)
			float sp = Math.abs(x) - 0.9f;
			if (sp < 0) {
				float m = y / 1.5f - (float) Math.floor(y / 1.5f);
				int bone = P.mix(0xFFE8DDBC, 0xFFB8A880, Math.abs(x) / 0.9f);
				if (m < 0.12f) bone = 0xFF6E6248;
				c = bone;
			}
			c = outline(c, 0xFF0A2612, sp, 0.06f);
			// eye
			float ed = eye(x, y);
			int iris = P.ramp(P.sat(P.len(x, y + 4.5f) / 1.9f), 0xFFFFE070, 0xFFF0A020, 0xFFB05010);
			c = over(c, iris, ed);
			float pupil = Math.abs(x) * 3.2f + Math.abs(y + 4.5f) / 1.7f * 0.9f - 0.6f;
			c = over(c, 0xFF1A0A04, pupil);
			c = outline(c, 0xFF1A0A04, ed, 0.12f);
			return c;
		}

		static float eye(float x, float y) {
			return P.len(x / 2.6f, (y + 4.5f) / 1.5f) * 1.5f - 1.5f;
		}

		/** How far the eyelids are closed at time t: a blink every few seconds, now and then a double one. */
		static float lid(float t) {
			float ph = t % 4.6f;
			if (ph < 0.32f) return (float) Math.sin(ph / 0.32f * Math.PI);
			if ((int) (t / 4.6f) % 3 == 1 && ph > 0.45f && ph < 0.77f) return (float) Math.sin((ph - 0.45f) / 0.32f * Math.PI);
			return 0;
		}

		/** True where the closing lids cover the eye. */
		static boolean covered(float x, float y, float t) {
			float lid = lid(t);
			if (lid <= 0) return false;
			float hh = 1.5f * (float) Math.sqrt(P.sat(1 - (x / 2.6f) * (x / 2.6f)));
			return Math.abs(y + 4.5f) > hh * (1 - lid);
		}

		// The eye blinks; a shimmer of light runs down the scales.
		@Override
		public int animate(int c, float x, float y, float t) {
			float ed = eye(x, y);
			if (ed < -0.05f) {
				float lid = lid(t);
				if (lid > 0) {
					float hh = 1.5f * (float) Math.sqrt(P.sat(1 - (x / 2.6f) * (x / 2.6f)));
					float edge = Math.abs(y + 4.5f) - hh * (1 - lid);
					if (edge > 0) c = P.mix(0xFF3E9A4A, 0xFF1E5A2A, P.sat(Math.abs(y + 4.5f) / 1.5f));
					c = outline(c, 0xFF0A2612, edge, 0.07f);
				}
				return c;
			}
			if (Math.abs(x) > 1.0f && ed > 0.15f) {
				float w = (float) Math.sin(y * 0.8f + x * 0.35f - t * 2.2f);
				if (w > 0 && t != 0) {
					w = w * w;
					w = w * w * w;
					c = P.add(c, 0xFFA8F098, w * 0.28f);
				}
			}
			return c;
		}

		@Override
		public int glow(float x, float y, float t) {
			float ed = eye(x, y);
			float pupil = Math.abs(x) * 3.2f + Math.abs(y + 4.5f) / 1.7f * 0.9f - 0.6f;
			if (ed > 0.1f || pupil < 0 || covered(x, y, t)) return 0;
			float pulse = 0.65f + 0.35f * (float) Math.sin(t * 1.2f);
			return P.alpha(0xFFFFB040, Math.round(150 * pulse));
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

	/** Azure semy of gold dots, a gold bordure with scrolls, a crown in chief and a ruby on a gold lozenge. */
	static final class Royal extends Face {
		@Override
		public int color(float x, float y) {
			int c = P.mul(0xFF1F3C9A, 0.9f + 0.15f * P.fbm(x * 0.8f, y * 0.8f, 3, 91));
			// damask: diagonal lattice of fine gold lines
			float u = (x + y * 0.5f) / 1.6f, v = (x - y * 0.5f) / 1.6f;
			float lu = Math.abs(u - Math.round(u)), lv = Math.abs(v - Math.round(v));
			if (Math.min(lu, lv) < 0.05f) c = P.mix(c, 0xFF6A7CC8, 0.5f);
			float du = Math.abs(u - Math.round(u) - 0) + Math.abs(v - Math.round(v));
			float dot = P.len((u - (float) Math.floor(u) - 0.5f) * 1.6f, (v - (float) Math.floor(v) - 0.5f) * 1.6f) - 0.16f;
			c = over(c, 0xFFE8C058, dot);
			// gold bordure with a dark line inside
			float e = Math.min(5 - Math.abs(x), 10 - Math.abs(y));
			int gold = P.mix(0xFFB8862A, 0xFFF2D27A, 0.5f + 0.5f * (float) Math.sin((x - y) * 1.7f));
			c = over(c, gold, e - 0.85f);
			c = outline(c, 0xFF4A3008, e - 0.85f, 0.06f);
			c = outline(c, 0xFF7A5A18, e - 0.35f, 0.04f);
			// lozenge
			float ld = (Math.abs(x) / 2.4f + Math.abs(y - 1.5f) / 3.8f - 1) * 2.4f;
			c = over(c, gold, ld);
			c = outline(c, 0xFF4A3008, ld, 0.07f);
			float rd = (Math.abs(x) / 1.2f + Math.abs(y - 1.5f) / 1.9f - 1) * 1.2f;
			int ruby = P.mix(0xFFE0304A, 0xFF7A0A1C, P.sat((x + y - 1.5f) * 0.2f + 0.5f));
			if (Math.abs(x) + Math.abs(y - 1.5f) < 0.5f && x < 0) ruby = 0xFFFFA0B0;
			c = over(c, ruby, rd);
			c = outline(c, 0xFF3A0610, rd, 0.05f);
			// crown in chief
			float cd = crown(x, y + 6.2f);
			c = over(c, P.mix(0xFFF2D27A, 0xFFC0902C, (y + 7.5f) / 2.5f), cd);
			c = outline(c, 0xFF4A3008, cd, 0.06f);
			for (float jx : new float[] {-1.2f, 0, 1.2f}) c = over(c, jx == 0 ? 0xFFE0304A : 0xFF3070E0, P.len(x - jx, y + 5.4f) - 0.22f);
			// lower fleurs
			for (float fx : new float[] {-2.6f, 2.6f}) {
				float fd = fleur(x - fx, y - 6.8f);
				c = over(c, gold, fd);
				c = outline(c, 0xFF4A3008, fd, 0.05f);
			}
			return c;
		}

		/** True on the gold: the bordure, the lozenge, the crown, the fleurs and the dots. */
		static boolean gold(float x, float y) {
			if (Math.min(5 - Math.abs(x), 10 - Math.abs(y)) < 0.85f) return true;
			if (crown(x, y + 6.2f) < 0.05f) return true;
			float ld = (Math.abs(x) / 2.4f + Math.abs(y - 1.5f) / 3.8f - 1) * 2.4f;
			float rd = (Math.abs(x) / 1.2f + Math.abs(y - 1.5f) / 1.9f - 1) * 1.2f;
			if (ld < 0.05f) return rd > 0;
			if (fleur(x - 2.6f, y - 6.8f) < 0.05f || fleur(x + 2.6f, y - 6.8f) < 0.05f) return true;
			float u = (x + y * 0.5f) / 1.6f, v = (x - y * 0.5f) / 1.6f;
			return P.len((u - (float) Math.floor(u) - 0.5f) * 1.6f, (v - (float) Math.floor(v) - 0.5f) * 1.6f) < 0.2f;
		}

		// A glint of light sweeps across the gold; the ruby catches it as it passes.
		@Override
		public int animate(int c, float x, float y, float t) {
			float s = sweep(x, y, t, 6, 1.4f);
			float rd = (Math.abs(x) / 1.2f + Math.abs(y - 1.5f) / 1.9f - 1) * 1.2f;
			// the ruby glows softly between sweeps
			if (rd < 0) return t == 0 ? c : P.add(c, 0xFFFF90A0, s * 0.35f + 0.14f * (0.5f - 0.5f * (float) Math.cos(t * 1.8f)));
			if (s <= 0) return c;
			return gold(x, y) ? P.mix(c, 0xFFFFF6D0, s * 0.7f) : P.add(c, 0xFF4A5AA0, s * 0.12f);
		}

		static float crown(float x, float y) {
			// band
			float band = P.box(x, y - 0.8f, 1.9f, 0.45f);
			// three points
			float pts = 9;
			for (float px : new float[] {-1.6f, 0, 1.6f}) {
				float h = px == 0 ? 1.8f : 1.3f;
				float d = Math.max(Math.abs(x - px) * (h / 0.55f) + (y - 0.4f) * 1 + 0, -(y - 0.4f) - h) ;
				d = Math.max(Math.abs(x - px) - 0.55f * (1 - (0.4f - y) / h), y - 0.5f);
				d = Math.max(d, -(y - 0.4f) - h);
				pts = Math.min(pts, d);
				pts = Math.min(pts, P.len(x - px, y - 0.4f + h + 0.15f) - 0.22f);
			}
			return Math.min(band, pts);
		}

		static float fleur(float x, float y) {
			float petal = P.len(x * 1.6f, y + 0.4f) - 0.7f;
			float side = Math.min(P.len(x - 0.55f, y + 0.1f) - 0.32f, P.len(x + 0.55f, y + 0.1f) - 0.32f);
			float stem = P.box(x, y + 0.2f, 0.75f, 0.12f);
			return Math.min(Math.min(petal, side), stem);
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
