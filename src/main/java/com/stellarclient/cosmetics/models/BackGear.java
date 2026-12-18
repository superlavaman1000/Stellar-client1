package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * More things worn on the back (see {@link Back} for the frame: the body fills voxels x -8..7, y -24..-1,
 * z -4..3, the jacket layer covers z = -5, so items start at z = -6).
 */
public final class BackGear {
	static final double C = -0.5;

	private BackGear() {
	}

	/** Leather straps over both shoulders and down the chest, for packs. */
	static void straps(Voxels v, int color) {
		Voxels.Paint p = (x, y, z) -> shade(color, 0.88f + hash(x, y, z, 31) * 0.16f);
		for (int s = -1; s <= 1; s += 2) {
			int x0 = s < 0 ? -7 : 4;
			v.box(x0, 0, -6, x0 + 2, 0, 4, p);
			v.box(x0, -10, 4, x0 + 2, 0, 4, p);
			v.box(x0, -10, -5, x0 + 2, -10, 4, p);
			v.set(x0 + 1, -5, 5, 0xFFD9B44A); // a brass slider
		}
	}

	/** An explorer's pack: stitched leather, a buckled flap, a bedroll on top, a rolled map, a coil of rope and a tin cup. */
	public static Model explorerPack() {
		Model m = new Model();
		Voxels v = new Voxels();
		int leather = 0xFF8A5A33, dark = 0xFF5B3A22, brass = 0xFFD9B44A;
		Voxels.Paint hide = (x, y, z) -> shade(leather, 0.86f + hash(x, y, z, 1) * 0.2f);
		// the bag, rounded at the corners
		ShoulderPets.blob(v, C, -12, -10.5, 8.2, 8.8, 4.9, 5, hide);
		// the flap over the top third, with a darker stitched edge
		v.recolor((x, y, z, c) -> y >= -9 && z <= -11, (x, y, z) -> y == -9 ? (Math.floorMod(x, 2) == 0 ? 0xFFE9D7B0 : shade(dark, 0.9f)) : shade(dark, 0.9f + hash(x, y, z, 2) * 0.18f));
		// two straps down the flap with brass buckles
		for (int s = -1; s <= 1; s += 2) {
			int x = s < 0 ? -5 : 3;
			for (int y = -13; y <= -4; y++) for (int i = 0; i <= 1; i++) v.set(x + i, y, -16, shade(0xFF3A2416, 0.9f + hash(x + i, y, 0, 3) * 0.2f));
			v.box(x, -8, -17, x + 1, -7, -17, (xx, y, z) -> shade(brass, 0.9f + hash(xx, y, z, 4) * 0.14f));
		}
		// a front pocket with its own little flap and stud
		v.box(-3, -19, -17, 2, -16, -16, (x, y, z) -> y == -16 ? shade(dark, 0.95f) : shade(leather, 1.0f + hash(x, y, z, 5) * 0.14f));
		v.set(-1, -16, -18, brass);
		v.set(0, -16, -18, brass);
		// bedroll: green wool rolled up, tied with two tan straps, a spiral on each end
		for (int x = -10; x <= 9; x++)
			for (int y = -5; y <= 2; y++)
				for (int z = -15; z <= -8; z++) {
					double d = Math.hypot(y + 1.5, z + 11.5);
					if (d > 3.6) continue;
					boolean end = x == -10 || x == 9;
					boolean tie = x == -6 || x == -5 || x == 4 || x == 5;
					int c = tie ? shade(0xFFD8C39A, 0.95f) : end ? (Math.floorMod((int) Math.round(d * 1.3 + Math.atan2(y + 1.5, z + 11.5) * 0.6), 2) == 0 ? 0xFF2F5A3A : 0xFF6FA06A)
						: shade(0xFF4C8052, 0.86f + hash(x, y, z, 6) * 0.2f);
					v.set(x, y, z, c);
				}
		// a rolled map poking out of the wearer's left side
		v.tube(9, -18, -10, 10.5, -5, -11, 1.3, 1.3, (x, y, z) -> y > -7 ? shade(0xFFF2E6C4, 0.92f + hash(x, y, z, 7) * 0.1f) : shade(0xFFE2D2A8, 0.9f));
		v.tube(9.4, -14, -10, 9.6, -13, -10, 1.6, 1.6, (x, y, z) -> 0xFFB3122A);
		// a coil of rope hanging on the right
		v.torus(-9.5, -13, -10.5, 2.6, 1.0, (x, y, z) -> 0);
		for (int i = 0; i < 80; i++) {
			double a = i / 80.0 * Math.PI * 2;
			for (int k = 0; k < 2; k++) {
				int x = -10 - k, y = (int) Math.round(-13 + Math.sin(a) * 3.2), z = (int) Math.round(-10.5 + Math.cos(a) * 3.2);
				v.set(x, y, z, shade(0xFFCDB27A, (Math.floorMod(i, 4) < 2 ? 0.82f : 1.02f)));
			}
		}
		straps(v, dark);
		m.part(v, Anchor.BODY);
		// a tin cup that swings from the bottom corner
		Voxels cup = new Voxels();
		cup.column(C, C, -5, -1, 1.9, 2.1, (x, y, z) -> shade(0xFFB8BFCA, 0.86f + hash(x, y, z, 8) * 0.2f));
		cup.carve((x, y, z, c) -> y > -5 && Math.hypot(x - C, z - C) < 1.1);
		cup.set(-1, 0, -1, 0xFF8E97A6);
		cup.set(-1, 1, -1, 0xFF8E97A6);
		m.part(cup, Anchor.BODY).at(3.4f, -9.6f, -7.6f).sway((mm, pose) -> {
			mm.translate(0, 0.75f, 0).rotateX((float) Math.toRadians(pose.drag * 0.3 + Math.sin(pose.phase * 1.3) * (3 + 14 * pose.move)))
				.rotateZ((float) Math.toRadians(pose.dragSide * 1.2 + Math.sin(pose.phase * 0.9) * 4)).translate(0, -0.75f, 0);
		});
		return m.icon(150, 14);
	}

	/** A hunter's quiver slung across the back: tooled leather with a fur collar, full of fletched arrows, on a chest strap. */
	public static Model quiver() {
		Voxels v = new Voxels();
		double ax = 8, ay = -23, bx = -9, by = 1;
		double len = Math.hypot(bx - ax, by - ay), ux = (bx - ax) / len, uy = (by - ay) / len;
		v.sweep(t -> new double[] {ax + (bx - ax) * t, ay + (by - ay) * t, -8.2}, t -> 2.5 + 0.7 * t, 140, (t, x, y, z) -> {
			if (t < 0.04) return shade(0xFF3A2416, 0.95f);
			if (t > 0.9) return shade(hash(x, y, z, 2) > 0.5 ? 0xFFEDE3CF : 0xFFCDBFA4, 0.92f + hash(x, y, z, 3) * 0.1f); // fur collar
			if (Math.abs(t - 0.2) < 0.02 || Math.abs(t - 0.78) < 0.02) return shade(0xFFD9B44A, 0.95f);
			// tooled diamonds
			double k = t * len;
			boolean tool = Math.floorMod((int) Math.floor(k * 0.6 + (x - y) * 0.25), 3) == 0 && t > 0.26 && t < 0.72;
			return shade(tool ? 0xFF6B4226 : 0xFF8A5A33, 0.86f + hash(x, y, z, 1) * 0.2f);
		});
		// arrows: shafts fanning out of the mouth, each with three coloured vanes and a nock
		int[] feathers = {0xFFD42A2A, 0xFFF4F1E8, 0xFF2FA37A, 0xFF2D7DD2, 0xFFE9B91E};
		for (int i = 0; i < 5; i++) {
			double off = (i - 2) * 1.25, dz = (i % 2) * 1.6 - 0.8;
			double sx = bx + ux * 1 - uy * off * 0.6, sy = by + uy * 1 + ux * off * 0.6;
			double h = 9 + (i * 37 % 5) * 0.9;
			double ex = sx + ux * h - uy * off * 0.5, ey = sy + uy * h + ux * off * 0.5;
			int col = feathers[i];
			v.tube(sx, sy, -8.2 + dz, ex, ey, -8.2 + dz * 1.6, 0.55, 0.55, (x, y, z) -> shade(0xFFC9A46A, 0.9f + hash(x, y, z, 4) * 0.14f));
			for (double f = 0.45; f <= 0.9; f += 0.05) {
				double fx = sx + (ex - sx) * f, fy = sy + (ey - sy) * f, fz = -8.2 + dz * (1 + 0.6 * f);
				double w = 1.5 * Math.sin((f - 0.4) / 0.55 * Math.PI) + 0.4;
				for (double s = -w; s <= w; s += 0.5) v.set((int) Math.round(fx - uy * s), (int) Math.round(fy + ux * s), (int) Math.round(fz), shade(col, 0.86f + (float) Math.abs(s / w) * 0.18f));
				v.set((int) Math.round(fx), (int) Math.round(fy), (int) Math.round(fz - w * 0.7), shade(col, 0.8f));
			}
			v.set((int) Math.round(ex), (int) Math.round(ey), (int) Math.round(-8.2 + dz * 1.6), 0xFF2A2420);
		}
		// the strap: over the right shoulder, across the chest to the left hip, with a buckle
		Voxels.Paint strap = (x, y, z) -> shade(0xFF5B3A22, 0.88f + hash(x, y, z, 5) * 0.18f);
		for (int y = -22; y <= 0; y++) {
			int x = (int) Math.round(-7 + (0 - y) * 15.0 / 22);
			for (int i = -1; i <= 1; i++) if (x + i >= -9 && x + i <= 8) v.set(x + i, y, 5, strap.at(x + i, y, 5));
		}
		v.box(-8, 0, -6, -6, 0, 5, strap);
		v.box(7, -23, -6, 9, -22, 5, strap);
		v.box(-2, -8, 6, 0, -6, 6, (x, y, z) -> (x == -1 && y == -7) ? 0xFF3A2416 : shade(0xFFD9B44A, 0.95f));
		Model m = new Model();
		m.part(v, Anchor.BODY);
		return m.icon(155, 10);
	}

	/** Paints a flat shape lying across the back: for each voxel, u runs along the item's axis and w across it. */
	@FunctionalInterface
	interface Flat {
		/** Colour at (u, w) in voxels for the given layer (0 nearest the back), or 0 for nothing. */
		int at(double u, double w, int layer, int x, int y);
	}

	static Voxels flat(double ox, double oy, double angleDeg, int layers, int z0, Flat f) {
		Voxels v = new Voxels();
		double a = Math.toRadians(angleDeg), ux = Math.sin(a), uy = Math.cos(a);
		for (int x = -30; x <= 30; x++)
			for (int y = -40; y <= 24; y++) {
				double dx = x - ox, dy = y - oy;
				double u = dx * ux + dy * uy, w = dx * uy - dy * ux;
				for (int l = 0; l < layers; l++) {
					int c = f.at(u, w, l, x, y);
					if (c != 0) v.set(x, y, z0 - l, c);
				}
			}
		return v;
	}

	/** A greatsword slung across the back: a broad steel blade with glowing runes down the fuller, a winged gold guard and a gem in the pommel. */
	public static Model greatsword() {
		// u = 0 at the guard; the blade runs down to u = -40, the grip up to u = 12
		Voxels v = flat(-7, 2, -32, 3, -6, (u, w, l, x, y) -> {
			double aw = Math.abs(w);
			if (u <= 0 && u >= -40) {
				double half = u < -33 ? 3.6 * (u + 40) / 7.0 : 3.6;
				if (aw > half) return 0;
				if (l != 1 && aw > half - 1.0) return 0; // bevelled edges: thinner at the sides
				if (aw < 0.9 && u > -31 && u < -2) {
					// the fuller, with a rune every few voxels
					int k = (int) Math.floor(-u);
					boolean rune = l == 2 && (k % 5 == 1 || k % 5 == 2 && Math.floorMod(k / 5, 2) == 0);
					return rune ? glow(0xFF6FF3FF) : l == 2 ? 0 : shade(0xFF6C7581, 0.9f);
				}
				float edge = aw > half - 1.2 ? 1.2f : 1.0f;
				return shade(mix(0xFFC9D2DC, 0xFF8F9AA8, (float) (aw / 3.6)), edge * (0.92f + hash(x, y, l, 1) * 0.1f));
			}
			if (u > 0 && u <= 2.4) {
				// the guard: wide, wings curving towards the blade
				double droop = aw * aw * 0.035;
				if (aw > 8.5) return 0;
				if (u - 1.2 + droop > 1.3 || u - 1.2 + droop < -1.3 - (aw > 6.5 ? 1 : 0)) return 0;
				return aw < 1.2 && l == 2 ? glow(0xFF22D3EE) : shade(0xFFE3B341, 0.86f + hash(x, y, l, 2) * 0.2f);
			}
			if (u > 2.4 && u <= 10.5) {
				if (aw > 1.25) return 0;
				// leather wrap with a wire spiral
				return Math.floorMod((int) Math.floor(u * 1.4 + w), 3) == 0 ? 0xFFB9963F : shade(0xFF3A2030, 0.9f + hash(x, y, l, 3) * 0.2f);
			}
			if (u > 10.5 && u <= 13.6) {
				double d = Math.hypot(u - 12, w);
				if (d > 1.9) return 0;
				return d < 0.9 && l != 1 ? glow(0xFF8B5CF6) : shade(0xFFE3B341, 0.9f + hash(x, y, l, 4) * 0.16f);
			}
			return 0;
		});
		// a baldric across the back holding it
		for (int y = -20; y <= -1; y++) {
			int x = (int) Math.round(7 - (0 - y) * 15.0 / 20);
			for (int i = -1; i <= 1; i++) if (!v.has(x + i, y, -6) && Math.abs(x + i + 0.5) < 8.5) v.set(x + i, y, -6, shade(0xFF5B3A22, 0.88f + hash(x + i, y, 0, 5) * 0.18f));
		}
		Model m = new Model();
		m.part(v, Anchor.BODY);
		return m.icon(160, 8);
	}

	/** An acoustic guitar on a woven strap: spruce top, dark binding, a rosette round the sound hole, six strings, tuning pegs. */
	public static Model guitar() {
		// u = 0 at the sound hole; the body runs down, the neck up
		Voxels v = flat(3, -13, 28, 4, -6, (u, w, l, x, y) -> {
			double aw = Math.abs(w);
			double lower = Math.hypot((u + 6.5) / 7.6, w / 8.4), upper = Math.hypot((u - 2.2) / 5.2, w / 6.2);
			boolean body = lower <= 1 || upper <= 1 || (u > -4 && u < 1 && aw < 5.6);
			if (body) {
				boolean rim = Math.min(lower, upper) > 0.86 && !(u > -4 && u < 1 && aw < 5.0);
				if (l < 3) return shade(l == 0 ? 0xFF5A3018 : 0xFF6B3A1E, 0.9f + hash(x, y, l, 1) * 0.14f); // back and sides
				if (rim) return 0xFF2A1810;
				double hole = Math.hypot(u, w);
				if (hole < 2.1) return 0xFF140C08;
				if (hole < 3.1) return Math.floorMod((int) Math.round(Math.atan2(w, u) * 5), 2) == 0 ? 0xFF2A1810 : 0xFFE9D7B0; // rosette
				if (u < -7.4 && u > -9.2 && aw < 3.6) return 0xFF2A1810; // bridge
				if (u < -1.5 && u > -6 && w > 2.2 && w < 5.5 && Math.hypot(u + 3.5, w - 2.5) < 3.6) return 0xFF3A1C12; // pick guard
				if (aw < 1.6 && u > -8 && Math.floorMod((int) Math.round(w * 2), 2) == 0) return 0xFFD9DEE6; // strings
				// spruce grain, running along the body, with a sunburst towards the edge
				float grain = Math.floorMod((int) Math.round(w * 1.5), 3) == 0 ? 0.93f : 1.0f;
				return shade(mix(0xFFE2A552, 0xFFB5672A, (float) Math.pow(Math.min(lower, upper), 3)), grain * (0.95f + hash(x, y, l, 2) * 0.06f));
			}
			if (u >= 5 && u <= 25) {
				if (aw > 1.6 || l < 2) return 0;
				if (l == 2) return shade(0xFF6B3A1E, 0.95f);
				if (Math.floorMod((int) Math.floor(u), 4) == 0) return 0xFFC9CED6; // frets
				if (Math.floorMod((int) Math.floor(u), 8) == 2 && aw < 0.6) return 0xFFF4EEDD; // inlay dots
				return shade(0xFF24160F, 0.95f + hash(x, y, l, 7) * 0.25f);
			}
			if (u > 25 && u <= 30.5) {
				// headstock with three pegs a side
				if (aw > 2.3 + (u > 29 ? -0.8 : 0)) {
					boolean peg = aw < 3.6 && l == 2 && Math.floorMod((int) Math.floor(u - 25.6), 2) == 0 && u < 30;
					return peg ? 0xFFE9E3D0 : 0;
				}
				if (l < 2) return 0;
				return l == 3 && aw < 0.8 && u < 28 ? 0xFFE9BE55 : shade(0xFF24160F, 0.95f + hash(x, y, l, 3) * 0.2f);
			}
			return 0;
		});
		// the strap: from the bottom of the body round the front to the headstock side, woven in two colours
		for (int y = -20; y <= 0; y++) {
			int x = (int) Math.round(7 - (0 - y) * 14.0 / 20);
			for (int i = -1; i <= 1; i++) if (Math.abs(x + i + 0.5) < 8.5) v.set(x + i, y, 5, Math.floorMod(y + i, 3) == 0 ? 0xFFE9B91E : shade(0xFF7C3AED, 0.9f + hash(x, y, i, 6) * 0.14f));
		}
		v.box(6, 0, -6, 8, 0, 5, (x, y, z) -> shade(0xFF7C3AED, 0.92f));
		v.box(-9, -21, -6, -7, -20, 5, (x, y, z) -> shade(0xFF7C3AED, 0.92f));
		Model m = new Model();
		m.part(v, Anchor.BODY);
		return m.icon(160, 8);
	}

	/**
	 * A fairy lantern: a crooked wooden staff tied to the back, vines round it, and a brass-and-glass lantern
	 * hanging from the crook that swings as you move, a little fairy light drifting inside it.
	 */
	public static Model fairyLantern() {
		Model m = new Model();
		Voxels staff = new Voxels();
		Voxels.Paint wood = (x, y, z) -> shade(0xFF7A5230, (Math.floorMod(y + x, 5) == 0 ? 0.78f : 0.94f) + hash(x, y, z, 1) * 0.14f);
		// the staff rises behind the left shoulder and bends over into a crook above the head
		Voxels.Curve line = t -> {
			if (t < 0.7) return new double[] {7 - 1.5 * t, -22 + 52 * t / 0.7, -7.5};
			double a = (t - 0.7) / 0.3 * Math.PI * 1.05;
			return new double[] {5.95 - 0.3 * a, 30 + 4.2 * Math.sin(a), -7.5 - 4.2 * (1 - Math.cos(a))};
		};
		staff.sweep(line, t -> 1.25 - 0.4 * t, 200, (t, x, y, z) -> wood.at(x, y, z));
		// a vine winding up it, with leaves and three tiny glowing buds
		for (int i = 0; i < 240; i++) {
			double t = i / 240.0 * 0.68;
			double[] c = line.at(t);
			double a = t * 46;
			int x = (int) Math.round(c[0] + Math.cos(a) * 1.7), y = (int) Math.round(c[1]), z = (int) Math.round(c[2] + Math.sin(a) * 1.7);
			staff.set(x, y, z, shade(0xFF3F9B4B, 0.82f + hash(x, y, z, 2) * 0.3f));
			if (i % 26 == 9) staff.set(x + (Math.cos(a) > 0 ? 1 : -1), y, z, 0xFF5FBF5A);
			if (i % 80 == 40) staff.set(x, y + 1, z + (Math.sin(a) > 0 ? 1 : -1), glow(0xFFFFE9A0));
		}
		// leather bindings where it is tied to the back
		for (int y : new int[] {-16, -15, -5, -4}) staff.recolor((x, yy, z, c) -> yy == y && (c >>> 24) == 0xFF, (x, yy, z) -> shade(0xFF3A2416, 0.95f));
		for (int y : new int[] {-16, -4}) staff.box(-8, y, -6, 7, y + 1, -6, (x, yy, z) -> shade(0xFF3A2416, 0.9f + hash(x, yy, z, 3) * 0.2f));
		m.part(staff, Anchor.BODY);
		// The lantern, in its own frame: the origin is the hook it hangs from.
		double[] hook = line.at(1);
		float hx = (float) (hook[0] + 0.5) * 0.5f, hy = (float) (hook[1] + 0.5) * 0.5f - 0.4f, hz = (float) (hook[2] + 0.5) * 0.5f;
		Model.Sway swing = (mm, pose) -> mm.rotateX((float) Math.toRadians(pose.drag * 0.34 + Math.sin(pose.phase * 0.9) * (4 + 9 * pose.move)))
			.rotateZ((float) Math.toRadians(pose.dragSide * 1.4 + Math.sin(pose.phase * 0.63 + 1) * (3 + 5 * pose.move)));
		Voxels lamp = new Voxels();
		Voxels.Paint brass = (x, y, z) -> shade(0xFFC9963C, 0.84f + hash(x, y, z, 4) * 0.24f);
		// ring and chain
		for (int y = -4; y <= -1; y++) lamp.set(-1 + Math.floorMod(y, 2), y, -1, brass.at(0, y, 0));
		// roof: a stepped brass cap with a finial
		lamp.column(C, C, -7, -5, 4.4, 1.6, brass);
		lamp.column(C, C, -8, -8, 4.9, 4.9, (x, y, z) -> shade(0xFF8A6424, 0.95f));
		// glass body with brass corner posts and a base
		for (int y = -17; y <= -9; y++)
			for (int x = -4; x <= 3; x++)
				for (int z = -4; z <= 3; z++) {
					boolean wall = x == -4 || x == 3 || z == -4 || z == 3;
					if (!wall) continue;
					boolean post = (x == -4 || x == 3) && (z == -4 || z == 3);
					boolean bar = y == -13 && (x == -4 || x == 3 || z == -4 || z == 3);
					lamp.set(x, y, z, post || bar ? brass.at(x, y, z) : glass(mix(0xFFFFF1C2, 0xFFBFF4FF, (y + 17) / 8f), 0x58));
				}
		lamp.box(-5, -19, -5, 4, -18, 4, (x, y, z) -> (y == -19 && (Math.abs(x + 0.5) > 3.6 || Math.abs(z + 0.5) > 3.6)) ? 0 : brass.at(x, y, z));
		lamp.set(-1, -20, -1, shade(0xFF8A6424, 0.95f));
		m.part(lamp, Anchor.BODY).at(hx, hy, hz).sway(swing);
		// The fairy: a glowing mote with two tiny wings, drifting about inside the glass.
		Voxels fairy = new Voxels();
		fairy.sphere(C, C, C, 1.3, (x, y, z) -> glow(0xFFFFF6C8));
		fairy.set(-2, 0, -1, glow(0xFFBFF4FF));
		fairy.set(1, 0, -1, glow(0xFFBFF4FF));
		fairy.set(-2, 1, -1, glow(0xFFE9FCFF));
		fairy.set(1, 1, -1, glow(0xFFE9FCFF));
		m.part(fairy, Anchor.BODY).at(hx, hy, hz).sway((mm, pose) -> {
			swing.apply(mm, pose);
			float t = pose.t;
			mm.translate((float) Math.sin(t * 0.11) * 0.8f, -6.4f + (float) Math.sin(t * 0.17) * 0.9f, (float) Math.cos(t * 0.13) * 0.8f);
		});
		return m.icon(150, 8).iconTime(12);
	}
}
