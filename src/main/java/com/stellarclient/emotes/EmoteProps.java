package com.stellarclient.emotes;

import com.stellarclient.cosmetics.voxel.Voxels;
import com.stellarclient.emotes.EmoteExtras.Prop;

/**
 * The voxel props emotes bring along, built in skin pixels (author frame: +x the player's left, +y up, +z
 * forward). Ground props have their origin on the ground under the player's feet; hand props have theirs at the
 * shoulder joint of the arm that holds them, the way {@link EmoteExtras} anchors them.
 */
final class EmoteProps {
	private EmoteProps() {
	}

	// ------------------------------------------------------------------ building in pixels

	/** Every voxel inside the pixel box (x0, y0, z0) to (x1, y1, z1). */
	private static void box(Voxels v, float x0, float y0, float z0, float x1, float y1, float z1, Voxels.Paint p) {
		float r = v.res;
		int ax = Math.round(Math.min(x0, x1) / r), bx = Math.round(Math.max(x0, x1) / r) - 1;
		int ay = Math.round(Math.min(y0, y1) / r), by = Math.round(Math.max(y0, y1) / r) - 1;
		int az = Math.round(Math.min(z0, z1) / r), bz = Math.round(Math.max(z0, z1) / r) - 1;
		v.box(ax, ay, az, Math.max(ax, bx), Math.max(ay, by), Math.max(az, bz), p);
	}

	private static void box(Voxels v, float x0, float y0, float z0, float x1, float y1, float z1, int argb) {
		box(v, x0, y0, z0, x1, y1, z1, Voxels.solid(argb));
	}

	/** A round tube between two points (pixels). */
	private static void tube(Voxels v, float ax, float ay, float az, float bx, float by, float bz, float r, Voxels.Paint p) {
		float k = 1 / v.res;
		v.tube((ax * k) - 0.5, (ay * k) - 0.5, (az * k) - 0.5, (bx * k) - 0.5, (by * k) - 0.5, (bz * k) - 0.5, r * k, r * k, p);
	}

	private static void sphere(Voxels v, float x, float y, float z, float r, Voxels.Paint p) {
		float k = 1 / v.res;
		v.sphere(x * k - 0.5, y * k - 0.5, z * k - 0.5, r * k, p);
	}

	/** A round tube along a curve given in pixels. */
	private static void sweep(Voxels v, Voxels.Curve curve, float r, int steps, Voxels.Paint p) {
		v.sweep(t -> {
			double[] c = curve.at(t);
			return new double[] {c[0] / v.res - 0.5, c[1] / v.res - 0.5, c[2] / v.res - 0.5};
		}, t -> r / v.res, steps, (t, x, y, z) -> p.at(x, y, z));
	}

	/** Voxel centre to pixels. */
	private static float px(Voxels v, int i) {
		return (i + 0.5f) * v.res;
	}

	// ------------------------------------------------------------------ the sleigh

	private static final int RED = 0xFFB3202A, RED_DARK = 0xFF7E141C, RED_LIGHT = 0xFFD43A40, VELVET = 0xFF5A1022;
	private static final int GOLD = 0xFFEDC04E, GOLD_DARK = 0xFFB98A2E, GOLD_LIGHT = 0xFFFFE08A;

	/** How high the sleigh's sides are at a point along it (z, pixels): low in the middle, up at the back and front. */
	private static float sleighTop(float z) {
		if (z < -5) return 17;
		if (z < 5) return 17 - (z + 5) / 10 * 4;
		return 13 + (z - 5) / 8 * 6;
	}

	/** A red sleigh with gold trim and curled gold runners, a velvet seat, and gifts piled in the back. */
	static final Prop SLEIGH = EmoteExtras.prop(v -> {
		Voxels.Paint red = Voxels.speckle(RED, 0.05f, 3);
		// Sides: a gold edge along the top and the bottom, and a gold scroll painted on the outside.
		for (int side = -1; side <= 1; side += 2) {
			final boolean left = side > 0;
			float x0 = side < 0 ? -11 : 9, x1 = x0 + 2;
			for (float z = -16; z < 13.9f; z += v.res) {
				float top = sleighTop(z + v.res / 2);
				float zz = z;
				box(v, x0, 4, zz, x1, top, zz + v.res, (x, y, vz) -> {
					float py = px(v, y), pz = px(v, vz), pxx = px(v, x);
					if (py > top - 1.1f || py < 5.1f) return GOLD;
					boolean outer = left ? pxx > 10.4f : pxx < -10.4f;
					if (outer) {
						// the scroll: a ring with a curl inside it, in the middle of the side
						double d = Math.hypot(pz - 1, py - 10.5);
						if (d > 3.6 && d < 4.6 || Math.hypot(pz - 2, py - 11.2) < 1.3) return GOLD;
						if (Math.abs(py - 10.5) < 0.4 && (pz < -4 && pz > -12 || pz > 6 && pz < 12)) return GOLD_DARK;
					}
					return red.at(x, y, vz);
				});
			}
		}
		// Floor, back and front.
		box(v, -9, 4, -16, 9, 6, 14, RED_DARK);
		box(v, -11, 4, -17, 11, 18, -16, (x, y, z) -> px(v, y) > 16.9f || px(v, y) < 5.1f ? GOLD : red.at(x, y, z));
		// The front rolls over at the top in a scroll, gold at its ends.
		box(v, -9, 4, 13, 9, 18, 15, red);
		tube(v, -10.5f, 18.5f, 14.8f, 10.5f, 18.5f, 14.8f, 2.4f, (x, y, z) -> Math.abs(px(v, x)) > 9.2f ? GOLD : px(v, y) > 19.6f ? RED_LIGHT : RED);
		tube(v, -9.5f, 18.5f, 14.8f, 9.5f, 18.5f, 14.8f, 0.9f, Voxels.solid(GOLD_DARK));
		// The seat: a velvet cushion and a padded back.
		box(v, -9, 6, -3, 9, 8.5f, 5, Voxels.speckle(VELVET, 0.08f, 5));
		box(v, -9, 6, -5, 9, 19, -3, (x, y, z) -> px(v, y) > 17.9f ? GOLD : Voxels.speckle(VELVET, 0.08f, 6).at(x, y, z));
		// Runners: gold bars on struts, curling up at the front.
		for (int side = -1; side <= 1; side += 2) {
			float rx = side * 8;
			box(v, rx - 0.75f, 0, -15, rx + 0.75f, 1.5f, 15, GOLD);
			for (float z : new float[] {-11, -1, 9}) box(v, rx - 0.5f, 1.5f, z, rx + 0.5f, 4, z + 1.5f, GOLD_DARK);
			sweep(v, t -> {
				double a = -Math.PI / 2 + t * Math.PI * 1.4;
				double r = 4.6 - t * 1.6;
				return new double[] {rx, 5.35 + Math.sin(a) * r, 15 + Math.cos(a) * r};
			}, 0.8f, 48, Voxels.solid(GOLD));
			// a gold bell and a red bow at each front corner
			sphere(v, side * 12.2f, 15.5f, 10.5f, 1.4f, (x, y, z) -> px(v, y) < 14.6f ? GOLD_DARK : GOLD);
			box(v, side * 12.2f - 0.25f, 16.5f, 10.25f, side * 12.2f + 0.25f, 17.5f, 10.75f, GOLD_DARK);
			box(v, side * 11 - 1.5f, 17, 9.5f, side * 11 + 1.5f, 18.5f, 11.5f, RED_LIGHT);
		}
		// Gifts in the back.
		gift(v, -9, 6, -15.5f, -1, 14, -7, 0xFF2E8F55, 0xFFE0303F);
		gift(v, 0, 6, -15, 9, 12, -6, 0xFF3D6FD9, GOLD);
		gift(v, 1.5f, 12, -13, 7.5f, 17.5f, -7.5f, 0xFF8E4CC2, 0xFFF4F1EA);
		gift(v, -7, 14, -14, -2.5f, 18, -9.5f, 0xFFF4F1EA, 0xFFE0303F);
	}, 0.5f);

	/** A wrapped gift box with ribbon bands crossing over it and a little bow on top. */
	private static void gift(Voxels v, float x0, float y0, float z0, float x1, float y1, float z1, int paper, int ribbon) {
		float cx = (x0 + x1) / 2, cz = (z0 + z1) / 2;
		Voxels.Paint wrap = Voxels.speckle(paper, 0.05f, 9);
		box(v, x0, y0, z0, x1, y1, z1, (x, y, z) -> Math.abs(px(v, x) - cx) < 0.8f || Math.abs(px(v, z) - cz) < 0.8f ? ribbon : wrap.at(x, y, z));
		box(v, cx - 1.6f, y1, cz - 0.5f, cx - 0.4f, y1 + 1.5f, cz + 0.5f, ribbon);
		box(v, cx + 0.4f, y1, cz - 0.5f, cx + 1.6f, y1 + 1.5f, cz + 0.5f, ribbon);
	}

	// ------------------------------------------------------------------ the present (jack-in-the-box)

	private static final int WRAP = 0xFFD12C3C, WRAP_DARK = 0xFFB01E30, INSIDE = 0xFF3A0D16, BAND = 0xFFF2C14E, BAND_DARK = 0xFFC99A30;

	/** A tall wrapped present, open at the top: big enough for a player to hide in. */
	static final Prop PRESENT = EmoteExtras.prop(v -> {
		Voxels.Paint paper = (x, y, z) -> {
			float a = px(v, x), b = px(v, y), c = px(v, z);
			// a ribbon band down the middle of each side
			if (Math.abs(a) < 1.6f && Math.abs(c) > 9 || Math.abs(c) < 1.6f && Math.abs(a) > 9) {
				return Math.abs(a) < 0.5f || Math.abs(c) < 0.5f ? BAND_DARK : BAND;
			}
			if (Math.abs(a) < 9.2f && Math.abs(c) < 9.2f) return INSIDE;
			// diagonal stripes in the paper, and little gold dots
			int s = (int) Math.floor((b + a + c) / 2.5f);
			if (Math.floorMod((int) Math.floor(b), 6) == 3 && Math.floorMod((int) Math.floor(a + c), 6) == 3) return BAND;
			return (s & 1) == 0 ? WRAP : WRAP_DARK;
		};
		box(v, -10, 0, -10, 10, 36, 10, paper);
		for (int x = Math.round(-9 / v.res); x < Math.round(9 / v.res); x++)
			for (int y = Math.round(1 / v.res); y < Math.round(36 / v.res); y++)
				for (int z = Math.round(-9 / v.res); z < Math.round(9 / v.res); z++) v.clear(x, y, z);
		box(v, -9, 0, -9, 9, 1, 9, INSIDE);
	}, 0.5f);

	/** The present's lid, with the ribbon crossing over it and a big bow. Origin at the middle of its underside. */
	static final Prop LID = EmoteExtras.prop(v -> {
		box(v, -11, 0, -11, 11, 4, 11, (x, y, z) -> {
			float a = px(v, x), c = px(v, z);
			if (Math.abs(a) < 1.6f || Math.abs(c) < 1.6f) return Math.abs(a) < 0.5f || Math.abs(c) < 0.5f ? BAND_DARK : BAND;
			return px(v, y) < 0.8f ? WRAP_DARK : WRAP;
		});
		// the bow: two loops standing up, a knot and two tails
		for (int side = -1; side <= 1; side += 2) {
			int s = side;
			sweep(v, t -> {
				double a = t * Math.PI * 2;
				return new double[] {s * (3.4 - 2.6 * Math.cos(a)), 7.2 + 2.6 * Math.sin(a) * 0.9 + 0.8 * (1 - Math.cos(a)) * 0.5, s * 0.5 * Math.sin(a)};
			}, 0.85f, 60, (x, y, z) -> Math.abs(px(v, x)) < 1.6f ? BAND_DARK : BAND);
			tube(v, s * 1, 4.5f, 0, s * 4.5f, 4.2f, s * 4.5f, 0.75f, Voxels.solid(BAND_DARK));
		}
		sphere(v, 0, 5.6f, 0, 1.7f, Voxels.solid(BAND_DARK));
	}, 0.5f);

	// ------------------------------------------------------------------ paddleball

	private static final int WOOD = 0xFFC98B4F, WOOD_DARK = 0xFF8E5A2E, WOOD_LIGHT = 0xFFE2AE73;

	/** A wooden paddle held in the right hand, its face looking along the arm's +z, a painted star in the middle. */
	static final Prop PADDLE = EmoteExtras.prop(v -> {
		// the handle, through the fist and out along the arm
		box(v, -1.75f, -14, -0.75f, -0.25f, -8.5f, 0.75f, WOOD_DARK);
		float cx = -1, cy = -19.5f;
		box(v, cx - 5, cy - 6, -0.5f, cx + 5, cy + 6, 0.5f, (x, y, z) -> {
			float a = px(v, x) - cx, b = px(v, y) - cy;
			double d = Math.pow(Math.abs(a) / 4.2, 2.4) + Math.pow(Math.abs(b) / 5.4, 2.4);
			if (d > 1) return 0;
			if (d > 0.72) return WOOD_DARK;
			// a five-pointed star painted on the face
			double ang = Math.atan2(b, a) + Math.PI / 2, r = Math.hypot(a, b);
			double star = 1.15 + 0.9 * Math.pow(Math.abs(Math.cos(ang * 2.5)), 3);
			if (r < star * 1.25 && px(v, z) > 0) return 0xFFFFD35C;
			return Voxels.speckle(WOOD, 0.07f, 11).at(x, y, z);
		});
	}, 0.5f);

	static final Prop BALL = EmoteExtras.prop(v -> sphere(v, 0, 0, 0, 1.25f, (x, y, z) -> px(v, y) > 0.3f && px(v, x) < 0 ? 0xFFFF6B6B : 0xFFE0283A), 0.25f);

	// ------------------------------------------------------------------ touching grass

	/** A tuft of grass blades (and two tiny flowers), its origin on the ground at the middle. */
	static final Prop GRASS = EmoteExtras.prop(v -> {
		int[] greens = {0xFF4C9A2A, 0xFF5DB234, 0xFF3F8A24, 0xFF6CC03E, 0xFF83CF52};
		for (int i = 0; i < 34; i++) {
			float a = EmoteExtras.rand(i, 7) * 6.283f, r = (float) Math.sqrt(EmoteExtras.rand(i, 8)) * 4.2f;
			float x = (float) Math.cos(a) * r, z = (float) Math.sin(a) * r;
			float h = 2.5f + EmoteExtras.rand(i, 9) * 4.5f * (1 - r / 7);
			float lean = (EmoteExtras.rand(i, 10) - 0.5f) * 1.6f;
			int g = greens[i % greens.length];
			float bx = Math.round(x * 2) / 2f, bz = Math.round(z * 2) / 2f;
			for (float y = 0; y < h; y += 0.5f) {
				float f = y / h, ox = lean * f * f;
				box(v, bx + ox, y, bz, bx + ox + 0.5f, y + 0.5f, bz + 0.5f, Voxels.shade(g, 0.8f + 0.35f * f));
			}
		}
		// two little flowers
		box(v, 2, 0, -1, 2.5f, 4, -0.5f, 0xFF3F8A24);
		box(v, 1.5f, 4, -1.5f, 3, 4.5f, 0, 0xFFF8F4E8);
		box(v, 2, 4, -1, 2.5f, 4.6f, -0.5f, 0xFFFFD33D);
		box(v, -3, 0, 1.5f, -2.5f, 3, 2, 0xFF3F8A24);
		box(v, -3.5f, 3, 1, -2, 3.5f, 2.5f, 0xFFFFB3D1);
		box(v, -3, 3, 1.5f, -2.5f, 3.6f, 2, 0xFFFFE36B);
		// a patch of soil and short grass under it
		box(v, -5, -0.01f, -5, 5, 0.5f, 5, (x, y, z) -> {
			float a = px(v, x), c = px(v, z);
			if (a * a + c * c > 22) return 0;
			return Voxels.hash(x, 0, z, 4) < 0.5f ? 0xFF4C9A2A : 0xFF5DB234;
		});
	}, 0.5f);

	// ------------------------------------------------------------------ rock paper scissors

	private static final int GLOVE = 0xFFF6F4EE, GLOVE_SHADE = 0xFFD8D3C8, CUFF = 0xFFE9B949, CUFF_DARK = 0xFFC08F2C;

	/** A white cartoon glove's cuff around the wrist (right arm frame). */
	private static void cuff(Voxels v) {
		box(v, -3.5f, -9.5f, -2.5f, 1.5f, -7.5f, 2.5f, (x, y, z) -> px(v, y) < -8.75f ? CUFF_DARK : CUFF);
	}

	/** Rock: a fist. */
	static final Prop GLOVE_ROCK = EmoteExtras.prop(v -> {
		cuff(v);
		box(v, -3.5f, -13.5f, -2.5f, 1.5f, -9.5f, 2.5f, (x, y, z) -> {
			float a = px(v, x), b = px(v, y), c = px(v, z);
			// knuckle lines across the front of the fist
			if (c < -1.9f && (Math.abs(a + 2.05f) < 0.2f || Math.abs(a - 0.05f) < 0.2f || Math.abs(a + 1) < 0.2f && b < -11)) return GLOVE_SHADE;
			return GLOVE;
		});
		box(v, -4, -12.5f, -1.5f, -3.5f, -10, 1.5f, GLOVE_SHADE); // thumb
	}, 0.25f);

	/** Paper: a flat open hand. */
	static final Prop GLOVE_PAPER = EmoteExtras.prop(v -> {
		cuff(v);
		box(v, -3.5f, -13, -1.25f, 1.5f, -9.5f, 1.25f, GLOVE);
		for (int i = 0; i < 4; i++) {
			float x0 = -3.5f + i * 1.25f;
			box(v, x0 + 0.1f, -17.5f + (i == 0 || i == 3 ? 1 : 0), -1, x0 + 1.15f, -13, 1, i % 2 == 0 ? GLOVE : 0xFFEFECE4);
		}
		box(v, -5.5f, -12, -1, -3.5f, -10.5f, 1, GLOVE_SHADE); // thumb out to the side
	}, 0.25f);

	/** Scissors: a fist with two fingers out in a V. */
	static final Prop GLOVE_SCISSORS = EmoteExtras.prop(v -> {
		cuff(v);
		box(v, -3.5f, -13, -2.5f, 1.5f, -9.5f, 2.5f, GLOVE);
		tube(v, -2.2f, -13, 0, -3.6f, -18.5f, 0, 0.85f, Voxels.solid(GLOVE));
		tube(v, 0.2f, -13, 0, 1.6f, -18.5f, 0, 0.85f, Voxels.solid(0xFFEFECE4));
		box(v, -4, -12.5f, -1.5f, -3.5f, -10, 1.5f, GLOVE_SHADE);
	}, 0.25f);

	/** The throw shown big above the head: a stone, a sheet of paper, a pair of scissors (origin at the middle). */
	static final Prop BADGE_ROCK = EmoteExtras.prop(v -> {
		Voxels.Paint stone = Voxels.speckle(0xFF8C8F96, 0.14f, 21);
		sphere(v, 0, 0, 0, 3.3f, (x, y, z) -> px(v, y) > 1.8f ? Voxels.shade(stone.at(x, y, z), 1.12f) : stone.at(x, y, z));
		sphere(v, 1.6f, 1, 1.2f, 2.1f, stone);
		sphere(v, -1.8f, -0.8f, 0.6f, 2.2f, (x, y, z) -> Voxels.shade(stone.at(x, y, z), 0.9f));
	}, 0.5f);

	static final Prop BADGE_PAPER = EmoteExtras.prop(v -> {
		box(v, -3, -4, -0.25f, 3, 4, 0.25f, (x, y, z) -> {
			float b = px(v, y), a = px(v, x);
			if (a > 1.6f && b > 2.6f && a - 1.6f > 4 - b - 0.2f) return 0; // a folded-down corner
			if (Math.floorMod((int) Math.floor((b + 4) * 2), 3) == 0 && b < 3 && a < 2.2f && a > -2.2f) return 0xFF9EB7E0;
			return 0xFFFBFAF6;
		});
		box(v, 1.6f, 2.6f, 0.25f, 3, 4, 0.5f, 0xFFDCD8CE);
	}, 0.25f);

	static final Prop BADGE_SCISSORS = EmoteExtras.prop(v -> {
		tube(v, -1.6f, -1.4f, 0, 2.6f, 4.8f, 0, 0.5f, Voxels.solid(0xFFD5DAE2));
		tube(v, 1.6f, -1.4f, 0.45f, -2.6f, 4.8f, 0.45f, 0.5f, Voxels.solid(0xFFB9C0CB));
		for (int side = -1; side <= 1; side += 2) {
			float s = side;
			sweep(v, t -> {
				double a = t * Math.PI * 2;
				return new double[] {s * 2.1 + Math.cos(a) * 1.4, -2.7 + Math.sin(a) * 1.4, s > 0 ? 0.45 : 0};
			}, 0.45f, 40, Voxels.solid(0xFFE0303F));
		}
		sphere(v, 0, 1.0f, 0.25f, 0.6f, Voxels.solid(0xFF6B7280));
	}, 0.25f);

	// ------------------------------------------------------------------ light

	/** A glowing ring (a halo), lying in the x-y plane around the origin. */
	static Prop ring(float radius, float thick, int inner, int outer) {
		return EmoteExtras.prop(v -> {
			float k = 1 / v.res;
			for (int x = Math.round(-(radius + thick) * k); x <= Math.round((radius + thick) * k); x++)
				for (int y = Math.round(-(radius + thick) * k); y <= Math.round((radius + thick) * k); y++) {
					double d = Math.hypot((x + 0.5) * v.res, (y + 0.5) * v.res);
					if (Math.abs(d - radius) <= thick / 2) v.set(x, y, 0, Voxels.glow(Voxels.mix(inner, outer, (float) ((d - radius + thick / 2) / thick))));
				}
		}, 0.5f);
	}

	static final Prop HALO = ring(6.8f, 1.9f, 0xFFFFFFFF, 0xFF2F7DFF);
}
