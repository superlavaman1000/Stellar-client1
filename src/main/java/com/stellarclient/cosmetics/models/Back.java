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
 * Things worn on the back: wings, a jetpack, a katana, a gift backpack, candy canes. The body fills voxels
 * x -8..7, y -24..-1, z -4..3 (back face at z = -4); the jacket layer covers z = -5, so items start at -6.
 */
public final class Back {
	private Back() {
	}

	/** Colours for a feathered wing: per row (primaries, secondaries, coverts), base and tip, plus extras. */
	record Plumage(int primaryBase, int primaryTip, int secondaryBase, int secondaryTip, int covertBase, int covertTip, int arm,
		boolean glowTips, boolean glassy) {
	}

	/** Distance from p to the segment a-b, and how far along it (0..1) p's nearest point lies. */
	static double[] seg(double px, double py, double ax, double ay, double bx, double by) {
		double dx = bx - ax, dy = by - ay;
		double t = ((px - ax) * dx + (py - ay) * dy) / (dx * dx + dy * dy);
		t = Math.max(0, Math.min(1, t));
		double cx = ax + dx * t - px, cy = ay + dy * t - py;
		return new double[] {Math.sqrt(cx * cx + cy * cy), t};
	}

	/**
	 * One feathered wing for the +x side (side = -1 mirrors it), voxels in a plane: u (x) outward from the
	 * spine, v (y) up. Feathers are laid in three overlapping rows so the wing has relief.
	 */
	static Voxels featherWing(int side, Plumage p, double span) {
		Voxels v = new Voxels();
		double w = span;
		// Leading edge (the "arm"): shoulder -> wrist -> tip.
		double[] shoulder = {1, 2}, wrist = {w * 0.36, 15}, tip = {w * 0.98, 19};
		// Rows: {count, start u fraction, end u fraction, length start, length end, width, layer z}
		double[][] rows = {
			{10, 0.36, 1.00, 22, 30, 2.4, 0}, // primaries: long, at the tip
			{8, 0.02, 0.42, 16, 21, 2.5, -1}, // secondaries
			{12, 0.02, 0.96, 7, 10, 2.1, -2}, // coverts: short, over the top
		};
		int[][] colours = {{p.primaryBase, p.primaryTip}, {p.secondaryBase, p.secondaryTip}, {p.covertBase, p.covertTip}};
		for (int r = 0; r < rows.length; r++) {
			double[] row = rows[r];
			int n = (int) row[0];
			for (int i = n - 1; i >= 0; i--) {
				double f = n == 1 ? 0 : i / (double) (n - 1);
				double u = w * (row[1] + (row[2] - row[1]) * f);
				// Where this feather leaves the leading edge.
				double v0 = u < wrist[0] ? shoulder[1] + (wrist[1] - shoulder[1]) * (u - shoulder[0]) / (wrist[0] - shoulder[0])
					: wrist[1] + (tip[1] - wrist[1]) * (u - wrist[0]) / (tip[0] - wrist[0]);
				v0 -= r == 2 ? 0.5 : 1.0;
				double len = row[3] + (row[4] - row[3]) * f;
				// Feathers point down and fan outward toward the tip.
				double ang = Math.toRadians(-90 + (r == 0 ? 4 + 30 * f : r == 1 ? 0 + 4 * f : 4 + 16 * f));
				double ex = u + Math.cos(ang) * len, ey = v0 + Math.sin(ang) * len;
				double width = row[5];
				int base = colours[r][0], tipc = colours[r][1];
				int z = (int) row[6];
				int x0 = (int) Math.floor(Math.min(u, ex) - width - 1), x1 = (int) Math.ceil(Math.max(u, ex) + width + 1);
				int y0 = (int) Math.floor(Math.min(v0, ey) - width - 1), y1 = (int) Math.ceil(Math.max(v0, ey) + width + 1);
				for (int x = x0; x <= x1; x++) {
					for (int y = y0; y <= y1; y++) {
						double[] d = seg(x, y, u, v0, ex, ey);
						double rad = width * (d[1] < 0.8 ? 1 : 1 - (d[1] - 0.8) / 0.2 * 0.7);
						if (d[0] > rad) continue;
						float t = (float) d[1];
						int c = mix(base, tipc, t);
						boolean edge = d[0] > rad - 0.8;
						boolean shaft = d[0] < 0.45 && t < 0.85;
						c = shade(c, (edge ? 0.86f : 1f) * (shaft ? 1.08f : 1f) * (0.95f + hash(x, y, i + r * 31, 3) * 0.08f));
						if (p.glassy) c = glass(c, edge ? 0xE8 : 0xB0);
						else if (p.glowTips && t > 0.55) c = glow(c);
						int px = side > 0 ? x : -1 - x;
						v.set(px, y, z, c);
					}
				}
			}
		}
		// The arm itself: a rounded ridge along the leading edge.
		Voxels.Paint arm = (x, y, z) -> {
			int c = shade(p.arm, 0.92f + hash(x, y, z, 8) * 0.1f);
			return p.glassy ? glow(c) : c;
		};
		double s = side;
		v.tube(s * shoulder[0], shoulder[1], -1, s * wrist[0], wrist[1], -1.5, 1.6, 1.4, arm);
		v.tube(s * wrist[0], wrist[1], -1.5, s * tip[0], tip[1], -1, 1.4, 0.7, arm);
		return v;
	}

	static Model wings(Plumage p, double span, float rest, float amount, float speed) {
		Model m = new Model();
		for (int side = -1; side <= 1; side += 2) {
			m.part(featherWing(side, p, span), Anchor.BODY).at(side * 1.2f, -3.5f, -2.8f).overCape(side * 1.8f)
				.motion(Model.flap(rest, amount, speed, side));
		}
		return m.icon(150, 12);
	}

	public static Model angelWings() {
		return wings(new Plumage(0xFFF7F8FC, 0xFFDDE3EF, 0xFFFFFFFF, 0xFFE6EAF3, 0xFFFFFFFF, 0xFFF1F3F9, 0xFFF4F1EA, false, false),
			34, 30, 9, 0.11f);
	}

	public static Model phoenixWings() {
		return wings(new Plumage(0xFFFF8A1F, 0xFFFFE15A, 0xFFE8361E, 0xFFFF9A2E, 0xFFB81D1D, 0xFFFF5A1F, 0xFFFFC23D, true, false),
			34, 26, 11, 0.13f);
	}

	public static Model frostWings() {
		return wings(new Plumage(0xFFBFF4FF, 0xFFFFFFFF, 0xFF8FE3FF, 0xFFD8FBFF, 0xFF6FCFF0, 0xFFBFF4FF, 0xFFE9FCFF, false, true),
			32, 28, 7, 0.09f);
	}

	/** A bat-like wing: finger bones from the wrist with a scalloped membrane between them. */
	static Voxels batWing(int side, int membraneIn, int membraneOut, int bone, boolean spikes, double w) {
		Voxels v = new Voxels();
		double[] root = {1, 1}, wrist = {w * 0.4, 16};
		double[][] tips = {{w, 15}, {w * 1.0, 0}, {w * 0.82, -11}, {w * 0.5, -16}};
		double[] rootLow = {1, -12};
		// Outline: root, wrist, then each fingertip with a scallop (pulled toward the wrist) between them.
		java.util.List<double[]> poly = new java.util.ArrayList<>();
		poly.add(root);
		poly.add(wrist);
		poly.add(tips[0]);
		for (int i = 1; i < tips.length; i++) {
			double mx = (tips[i - 1][0] + tips[i][0]) / 2, my = (tips[i - 1][1] + tips[i][1]) / 2;
			poly.add(new double[] {mx + (wrist[0] - mx) * 0.22, my + (wrist[1] - my) * 0.22});
			poly.add(tips[i]);
		}
		poly.add(new double[] {(tips[3][0] + rootLow[0]) / 2 + 2, (tips[3][1] + rootLow[1]) / 2 + 3});
		poly.add(rootLow);
		for (int x = -1; x <= (int) w + 2; x++) {
			for (int y = -20; y <= 20; y++) {
				if (!inside(poly, x + 0.5, y + 0.5)) continue;
				double dist = Math.hypot(x - wrist[0], y - wrist[1]) / w;
				int c = mix(membraneIn, membraneOut, (float) Math.min(1, dist * 1.3));
				c = shade(c, 0.93f + hash(x, y, 0, 4) * 0.1f);
				v.set(side > 0 ? x : -1 - x, y, 0, c);
			}
		}
		Voxels.Paint bonePaint = (x, y, z) -> shade(bone, 0.9f + hash(x, y, z, 5) * 0.15f);
		double s = side;
		v.tube(s * root[0], root[1], -1, s * wrist[0], wrist[1], -1, 1.5, 1.3, bonePaint);
		for (double[] t : tips) v.tube(s * wrist[0], wrist[1], -1, s * t[0], t[1], -0.5, 1.1, 0.5, bonePaint);
		// Claw at the wrist.
		v.tube(s * wrist[0], wrist[1], -1, s * (wrist[0] - 1), wrist[1] + 3.5, -1, 0.9, 0.4, (x, y, z) -> 0xFFE8E0D0);
		if (spikes) {
			for (int i = 1; i <= 4; i++) {
				double f = i / 5.0;
				double bx = root[0] + (wrist[0] - root[0]) * f, by = root[1] + (wrist[1] - root[1]) * f;
				v.tube(s * bx, by + 1, -1.5, s * (bx - 1), by + 3.5, -2, 0.8, 0.3, (x, y, z) -> 0xFFDCD3B5);
			}
		}
		return v;
	}

	static boolean inside(java.util.List<double[]> poly, double x, double y) {
		boolean in = false;
		for (int i = 0, j = poly.size() - 1; i < poly.size(); j = i++) {
			double[] a = poly.get(i), b = poly.get(j);
			if ((a[1] > y) != (b[1] > y) && x < (b[0] - a[0]) * (y - a[1]) / (b[1] - a[1]) + a[0]) in = !in;
		}
		return in;
	}

	static Model batWings(int in, int out, int bone, boolean spikes, float rest) {
		Model m = new Model();
		for (int side = -1; side <= 1; side += 2) {
			m.part(batWing(side, in, out, bone, spikes, 32), Anchor.BODY).at(side * 1.2f, -3.5f, -2.8f).overCape(side * 1.8f)
				.motion(Model.flap(rest, 8, 0.1f, side));
		}
		return m.icon(150, 12);
	}

	public static Model demonWings() {
		return batWings(0xFF8E1022, 0xFF2A060C, 0xFF1A1416, false, 28);
	}

	public static Model dragonWings() {
		return batWings(0xFF2FA37A, 0xFF0F4F45, 0xFF173B2F, true, 26);
	}

	public static Model butterflyWings() {
		Model m = new Model();
		for (int side = -1; side <= 1; side += 2) {
			Voxels v = new Voxels();
			// Upper and lower lobes.
			for (int x = 0; x <= 30; x++) {
				for (int y = -18; y <= 18; y++) {
					double ux = (x - 13) * Math.cos(-0.35) - (y - 5) * Math.sin(-0.35), uy = (x - 13) * Math.sin(-0.35) + (y - 5) * Math.cos(-0.35);
					boolean upper = (ux * ux) / (15.0 * 15) + (uy * uy) / (9.0 * 9) <= 1;
					double lx = x - 9, ly = y + 7;
					boolean lower = (lx * lx) / (9.0 * 9) + (ly * ly) / (8.0 * 8) <= 1;
					if (!upper && !lower) continue;
					// Black borders with white dots, orange cells, black veins.
					double e = upper ? Math.sqrt((ux * ux) / (15.0 * 15) + (uy * uy) / (9.0 * 9)) : Math.sqrt((lx * lx) / 81 + (ly * ly) / 64);
					int c;
					if (e > 0.82) {
						c = (hash(x, y, 0, 6) > 0.72 && e < 0.95) ? 0xFFFFFFFF : 0xFF15121A;
					} else {
						double a = Math.atan2(y - 1, x);
						boolean vein = Math.abs(Math.sin(a * 6)) < 0.12 && Math.hypot(x, y) > 4;
						c = vein ? 0xFF1C1418 : mix(0xFFFFB13B, 0xFFF06A12, (float) e);
					}
					v.set(side > 0 ? x : -1 - x, y, 0, shade(c, 0.95f + hash(x, y, 1, 2) * 0.08f));
				}
			}
			int s = side;
			m.part(v, Anchor.BODY).at(s * 1.0f, -5f, -2.8f).overCape(s * 1.6f).motion((mm, t, move) -> {
				float beat = (float) Math.sin(t * 0.32) * 22;
				mm.rotateY((float) Math.toRadians(s * (32 + beat)));
			});
		}
		return m.icon(150, 10);
	}

	public static Model jetpack() {
		Model m = new Model();
		Voxels v = new Voxels();
		Voxels.Paint steel = (x, y, z) -> shade(mix(0xFFD3D9E2, 0xFF8C95A3, (float) Math.abs((x + 0.5) / 12.0)), 0.9f + hash(x, y, z, 1) * 0.12f);
		// Two tanks.
		for (int side = -1; side <= 1; side += 2) {
			double cx = side * 5.5 - 0.5;
			v.column(cx, -10, -20, -3, 4.2, 4.2, steel);
			v.sphere(cx, -3, -10, 4.2, steel);
			v.sphere(cx, -20, -10, 4.2, steel);
			// Red stripe and nozzle.
			v.recolor((x, y, z, c) -> y >= -8 && y <= -7 && Math.abs(x - cx) < 5, (x, y, z) -> shade(0xFFE0283A, 0.95f));
			v.column(cx, -10, -27, -23, 2.4, 3.2, (x, y, z) -> shade(0xFF3A3F4A, 0.9f + hash(x, y, z, 2) * 0.1f));
		}
		// Centre pack with a gauge.
		v.box(-4, -18, -8, 3, -4, -6, (x, y, z) -> shade(0xFF2A2F3A, 0.9f + hash(x, y, z, 3) * 0.1f));
		v.ellipsoid(-0.5, -8, -9, 2.2, 2.2, 0.6, (x, y, z) -> 0xFFF2F4F7);
		v.set(0, -7, -10, 0xFFE0283A);
		v.set(-1, -8, -10, glow(0xFF22D3EE));
		m.part(v, Anchor.BODY);
		// Flames that flicker.
		for (int side = -1; side <= 1; side += 2) {
			Voxels f = new Voxels();
			f.column(-0.5, -0.5, 0, -12, 2.6, 0.2, (x, y, z) -> glow(mix(0xFFFFF4B0, 0xFFFF5A1F, Math.min(1f, -y / 10f))));
			f.column(-0.5, -0.5, 0, -6, 1.2, 0.2, (x, y, z) -> glow(0xFFFFFFFF));
			float phase = side * 1.7f;
			m.part(f, Anchor.BODY).at(side * 2.75f, -13.6f, -5f)
				.motion((mm, t, move) -> {
					float k = 0.75f + 0.25f * (float) Math.sin(t * 1.9 + phase) + 0.1f * (float) Math.sin(t * 3.3 + phase * 2);
					mm.scale(1, k, 1);
				});
		}
		return m.icon(155, 8);
	}

	public static Model katana() {
		Voxels v = new Voxels();
		// From the lower left hip to over the right shoulder.
		double ax = 9, ay = -26, bx = -13, by = 8;
		double len = Math.hypot(bx - ax, by - ay);
		v.sweep(t -> new double[] {ax + (bx - ax) * t, ay + (by - ay) * t, -7 + 0.5 * Math.sin(t * Math.PI)}, t -> t < 0.68 ? 2.0 : 1.7, 160,
			(t, x, y, z) -> {
				if (t < 0.02) return 0xFFC9A13B; // end cap
				if (t < 0.66) {
					// Gold bands on a deep red lacquered sheath with a glossy streak.
					if (Math.abs(t - 0.16) < 0.012 || Math.abs(t - 0.5) < 0.012) return 0xFFD9B44A;
					int lacquer = mix(0xFF2A0C14, 0xFF6E1426, (float) (0.3 + 0.7 * t));
					return z <= -8 && hash(x, y, z, 6) > 0.35 ? shade(lacquer, 1.35f) : shade(lacquer, 0.9f + hash(x, y, z, 1) * 0.12f);
				}
				if (t < 0.70) return 0xFFD9B44A; // guard
				// Handle: wrapped diamonds.
				double k = (t - 0.70) / 0.30 * len * 0.30;
				boolean wrap = ((int) Math.floor(k * 1.3 + (x + y) * 0.3)) % 2 == 0;
				if (t > 0.985) return 0xFFC9A13B;
				return wrap ? 0xFF1C2E5C : 0xFFF2EEE4;
			});
		// Guard disc.
		double gt = 0.68;
		v.ellipsoid(ax + (bx - ax) * gt, ay + (by - ay) * gt, -7, 3.2, 3.2, 1.0, (x, y, z) -> shade(0xFFD9B44A, 0.9f + hash(x, y, z, 2) * 0.12f));
		// Sash cord around the sheath.
		// Silk cord (sageo) tied near the mouth of the sheath, hanging in a loop with a tassel.
		double cx = ax + (bx - ax) * 0.58, cy = ay + (by - ay) * 0.58;
		v.sweep(t -> new double[] {cx + 4 * Math.sin(t * Math.PI) - 1, cy - 9 * Math.sin(t * Math.PI * 0.5), -9.6 + t}, t -> 0.75, 40,
			(t, x, y, z) -> shade(0xFF7C3AED, 0.9f + hash(x, y, z, 7) * 0.15f));
		v.column(cx - 1, -8.6, (int) Math.round(cy - 9), (int) Math.round(cy - 14), 0.7, 1.4, (x, y, z) -> shade(0xFFFFD45A, 0.85f + hash(x, y, z, 8) * 0.2f));
		Model m = new Model();
		m.part(v, Anchor.BODY);
		return m.icon(160, 6);
	}

	public static Model giftPack() {
		Voxels v = new Voxels();
		int red = 0xFFC81E32, gold = 0xFFFFD45A;
		v.box(-9, -21, -16, 8, -4, -6, (x, y, z) -> {
			boolean ribbonV = x >= -2 && x <= 1;
			boolean ribbonH = y >= -14 && y <= -11;
			if (ribbonV || ribbonH) return shade(gold, 0.92f + hash(x, y, z, 1) * 0.1f);
			// Wrapping paper: little white stars.
			boolean dot = (Math.floorMod(x + y * 3 + z * 5, 7) == 0) && hash(x, y, z, 2) > 0.5;
			return dot ? 0xFFFFF4F4 : shade(red, 0.92f + hash(x, y, z, 3) * 0.1f);
		});
		// Ribbon over the top too.
		v.recolor((x, y, z, c) -> y == -4 && (z >= -12 && z <= -10), (x, y, z) -> shade(gold, 0.95f));
		// Bow: two loops and tails.
		for (int s = -1; s <= 1; s += 2) {
			int sd = s;
			v.sweep(t -> {
				double a = t * Math.PI * 2;
				return new double[] {-0.5 + sd * (3 + 3 * Math.sin(a / 2)), -1 + 3.2 * Math.sin(a), -11 + 1.5 * Math.cos(a)};
			}, t -> 1.0, 60, (t, x, y, z) -> shade(gold, 0.88f + hash(x, y, z, 4) * 0.14f));
		}
		v.sphere(-0.5, -2.5, -11, 1.6, (x, y, z) -> shade(gold, 1.05f));
		// Shoulder straps (seen over the shoulders).
		for (int s = -1; s <= 1; s += 2) {
			int x0 = s < 0 ? -7 : 4;
			v.box(x0, 0, -6, x0 + 2, 0, 4, (x, y, z) -> shade(0xFF6B4A2E, 0.9f + hash(x, y, z, 5) * 0.1f));
			v.box(x0, -8, 4, x0 + 2, 0, 4, (x, y, z) -> shade(0xFF6B4A2E, 0.9f + hash(x, y, z, 5) * 0.1f));
		}
		Model m = new Model();
		m.part(v, Anchor.BODY);
		return m.icon(150, 16);
	}

	public static Model candyCanes() {
		Voxels v = new Voxels();
		for (int side = -1; side <= 1; side += 2) {
			int s = side;
			// A cane: straight shaft then a hook at the top, crossed in an X.
			v.sweep(t -> {
				double shaft = 0.78;
				if (t < shaft) {
					double k = t / shaft;
					return new double[] {s * (8 - 18 * k), -24 + 30 * k, -7.5 - (s > 0 ? 0 : 2)};
				}
				double a = (t - shaft) / (1 - shaft) * Math.PI;
				double hx = s * (8 - 18) , hy = 6;
				return new double[] {hx - s * 3.2 * (1 - Math.cos(a)), hy + 3.2 * Math.sin(a), -7.5 - (s > 0 ? 0 : 2)};
			}, t -> 1.7, 160, (t, x, y, z) -> {
				double band = t * 22 + (x * s + y) * 0.06;
				boolean red = Math.floorMod((int) Math.floor(band), 2) == 0;
				return red ? shade(0xFFD9152B, 0.92f + hash(x, y, z, 1) * 0.1f) : shade(0xFFFFFFFF, 0.92f + hash(x, y, z, 2) * 0.08f);
			});
		}
		// A green ribbon where they cross.
		v.ellipsoid(-0.5, -9, -10, 2.6, 2.0, 1.2, (x, y, z) -> shade(0xFF1F8A3E, 0.9f + hash(x, y, z, 3) * 0.12f));
		Model m = new Model();
		m.part(v, Anchor.BODY);
		return m.icon(160, 8);
	}
}
