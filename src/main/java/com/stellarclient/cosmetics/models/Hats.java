package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;
import static com.stellarclient.cosmetics.voxel.Voxels.speckle;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * Hats, built from half-pixel voxels on the head. The head fills voxels x -8..7, y 0..15, z -8..7 (centre
 * -0.5, -0.5); the skin's outer layer reaches one voxel further, so hats start at y = 16 and hug radius 9.
 */
public final class Hats {
	static final double C = -0.5;

	private Hats() {
	}

	/** A fluffy white fur band that hugs the head (Santa hat, winter hats). */
	static void furBand(Voxels v, int y0, int y1, double rIn, double rOut) {
		v.squareRing(C, C, y0, y1, rIn, rOut, 4, (x, y, z) -> {
			float n = hash(x, y, z, 7);
			return shade(0xFFF4F4F6, 0.9f + n * 0.14f);
		});
		// Tufts poking out of the band.
		for (int i = 0; i < 70; i++) {
			double a = hash(i, 0, 0, 11) * Math.PI * 2;
			int y = y0 + (int) (hash(i, 1, 0, 11) * (y1 - y0 + 1));
			double r = rOut + 0.6;
			int x = (int) Math.round(C + Math.cos(a) * r), z = (int) Math.round(C + Math.sin(a) * r);
			v.set(x, y, z, shade(0xFFFFFFFF, 0.92f + hash(i, 2, 0, 11) * 0.08f));
		}
	}

	/** Repaints the front-most voxel at x, y (a detail on the front of a hat). */
	static void frontPaint(Voxels v, int x, int y, int argb) {
		for (int z = 40; z >= -40; z--) {
			if (v.has(x, y, z)) {
				v.set(x, y, z, argb);
				return;
			}
		}
	}

	public static Model santaHat() {
		Voxels v = new Voxels();
		// The red cone, bending back and to the side, its tip flopping down.
		v.sweep(t -> new double[] {
			C + 10 * t * t,
			17 + 25 * t - 14 * Math.max(0, t - 0.62) * Math.max(0, t - 0.62) * 4,
			C - 6 * t * t},
			t -> 9.4 * Math.pow(1 - t, 1.5) + 1.2, 120,
			(t, x, y, z) -> {
				if (y < 18) return 0;
				int base = mix(0xFFD42A2A, 0xFF9E1616, (float) t);
				return shade(base, 0.94f + hash(x, y, z, 3) * 0.1f);
			});
		// The fur band goes on after the cone, so the cone can't show through it.
		furBand(v, 14, 19, 7.5, 10.6);
		// Pompom.
		double[] tip = {C + 10, 17 + 25 - 14 * 0.38 * 0.38 * 4, C - 6};
		v.sphere(tip[0] + 0.5, tip[1] - 2.5, tip[2], 3.4, (x, y, z) -> shade(0xFFFFFFFF, 0.88f + hash(x, y, z, 5) * 0.12f));
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-32, 14);
	}

	public static Model reindeerAntlers() {
		Voxels v = new Voxels();
		// Velvet headband over the top of the head.
		for (int x = -10; x <= 9; x++) {
			for (int y = 8; y <= 20; y++) {
				double d = Voxels.squircle(x - C, (y - 8) * 0.95, 3);
				if (d >= 9.0 && d <= 10.4 && y >= 8) for (int z = -1; z <= 0; z++) v.set(x, y, z, speckle(0xFF8E1B2B, 0.06f, 2).at(x, y, z));
			}
		}
		int antler = 0xFF8A5A33;
		for (int side = -1; side <= 1; side += 2) {
			double bx = C + side * 6.5;
			Voxels.Paint wood = (x, y, z) -> shade(mix(antler, 0xFFC79A6B, (y - 18) / 22f), 0.9f + hash(x, y, z, 9) * 0.16f);
			// Main beam: up, out and slightly back.
			v.tube(bx, 18, C, bx + side * 4, 27, C - 1.5, 1.7, 1.4, wood);
			v.tube(bx + side * 4, 27, C - 1.5, bx + side * 8, 33, C - 3.5, 1.4, 1.1, wood);
			v.tube(bx + side * 8, 33, C - 3.5, bx + side * 9.5, 39, C - 3, 1.1, 0.8, wood);
			// Tines.
			v.tube(bx + side * 3, 25, C - 1, bx + side * 1.5, 32, C + 2.5, 1.1, 0.7, wood);
			v.tube(bx + side * 6.5, 31, C - 3, bx + side * 5, 37, C - 0.5, 1.0, 0.7, wood);
			v.tube(bx + side * 8.5, 34, C - 3.5, bx + side * 12.5, 37, C - 5, 0.9, 0.6, wood);
			// Holly at the base: two leaves and berries.
			int leaf = 0xFF1F7A35;
			v.ellipsoid(bx - side * 1.5, 18.5, C + 2.5, 2.4, 0.9, 1.2, (x, y, z) -> shade(leaf, 0.9f + hash(x, y, z, 4) * 0.2f));
			v.ellipsoid(bx + side * 1.5, 19, C + 2.6, 2.2, 0.9, 1.1, (x, y, z) -> shade(0xFF2A9444, 0.9f + hash(x, y, z, 6) * 0.2f));
			v.sphere(bx, 19.5, C + 3.6, 1.0, 0xFFE0283A);
			v.set((int) Math.round(bx - side), 20, (int) Math.round(C + 3.5), 0xFFFF4A5A);
		}
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-24, 12);
	}

	public static Model frostCrown() {
		Voxels v = new Voxels();
		// Band of clear ice with a glowing inner line.
		v.squareRing(C, C, 15, 19, 8.6, 10.2, 4, (x, y, z) -> glass(mix(0xFFBFF4FF, 0xFF7FD8F2, (y - 15) / 4f), 0xC8));
		v.squareRing(C, C, 17, 17, 9.3, 9.6, 4, (x, y, z) -> glow(0xFFE9FCFF));
		// Crystals of different heights, tallest in front.
		int n = 10;
		for (int i = 0; i < n; i++) {
			double a = i / (double) n * Math.PI * 2 + Math.PI / 2;
			double front = Math.max(0, Math.cos(a - Math.PI / 2)); // 1 at the front (+z)
			double h = 5 + 9 * front * front + (i % 2) * 3;
			double rx = C + Math.cos(a) * 9.4, rz = C + Math.sin(a) * 9.4;
			// Squircle position so crystals sit on the band.
			double k = 9.4 / Voxels.squircle(Math.cos(a) * 9.4, Math.sin(a) * 9.4, 4);
			rx = C + Math.cos(a) * 9.4 * k;
			rz = C + Math.sin(a) * 9.4 * k;
			double lean = 0.15;
			double tx = rx + Math.cos(a) * h * lean, tz = rz + Math.sin(a) * h * lean;
			double base = 1.9 - 0.3 * (i % 2);
			v.tube(rx, 18, rz, tx, 18 + h, tz, base, 0.35, (x, y, z) -> glass(mix(0xFFD9FBFF, 0xFF8FE3FF, hash(x, y, z, 2) * 0.5f), 0xB4));
			v.tube(rx, 19, rz, tx, 18 + h * 0.85, tz, 0.5, 0.2, (x, y, z) -> glow(0xFFF2FEFF));
		}
		// A snowflake gem on the front.
		v.box(-1, 16, 9, 0, 18, 10, glow(0xFF8FF0FF));
		v.set(-2, 17, 10, glow(0xFFD8FCFF));
		v.set(1, 17, 10, glow(0xFFD8FCFF));
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-26, 14);
	}

	public static Model royalCrown() {
		Voxels v = new Voxels();
		Voxels.Paint gold = (x, y, z) -> shade(mix(0xFFFFD45A, 0xFFE0A21A, (y - 15) / 12f), 0.92f + hash(x, y, z, 1) * 0.12f);
		// Velvet cap.
		v.ellipsoid(C, 17, C, 8.4, 6.5, 8.4, (x, y, z) -> y < 17 ? 0 : shade(0xFF8C1430, 0.85f + hash(x, y, z, 2) * 0.15f));
		// Gold band with a raised trim top and bottom.
		v.squareRing(C, C, 15, 20, 8.8, 10.2, 4, gold);
		v.squareRing(C, C, 15, 15, 8.8, 10.8, 4, gold);
		v.squareRing(C, C, 20, 20, 8.8, 10.8, 4, gold);
		// Points with pearls.
		for (int i = 0; i < 8; i++) {
			double a = i / 8.0 * Math.PI * 2;
			double k = 10 / Voxels.squircle(Math.cos(a) * 10, Math.sin(a) * 10, 4);
			double px = C + Math.cos(a) * 9.6 * k, pz = C + Math.sin(a) * 9.6 * k;
			v.tube(px, 20, pz, px, 26 + (i % 2) * 2, pz, 1.8, 0.6, gold);
			v.sphere(px, 27 + (i % 2) * 2, pz, 1.1, (x, y, z) -> shade(0xFFFFF6E8, 0.95f + hash(x, y, z, 3) * 0.05f));
		}
		// Gems on the band: ruby front, sapphires on the sides, emeralds behind.
		int[][] gems = {{0, 1, 0xFFE0283A}, {1, 0, 0xFF2F6BFF}, {-1, 0, 0xFF2F6BFF}, {0, -1, 0xFF25C45A}};
		for (int[] g : gems) {
			double gx = C + g[0] * 10.6, gz = C + g[1] * 10.6;
			v.ellipsoid(gx, 17.5, gz, g[0] == 0 ? 1.6 : 0.8, 1.6, g[1] == 0 ? 1.6 : 0.8, (x, y, z) -> glow(shade(g[2], 0.9f + hash(x, y, z, 5) * 0.2f)));
		}
		// Orb and cross on top.
		v.sphere(C, 25, C, 2.2, gold);
		v.box(-1, 27, -1, 0, 31, 0, gold);
		v.box(-2, 29, -1, 1, 29, 0, gold);
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-26, 16);
	}

	public static Model seraphHalo() {
		Voxels v = new Voxels();
		v.torus(C, 0, C, 8.2, 1.35, (x, y, z) -> glow(mix(0xFFFFF3B0, 0xFFFFC43D, (float) (0.5 + 0.5 * Math.sin(Math.atan2(z - C, x - C) * 3)))));
		// Four little sparkles riding the ring.
		for (int i = 0; i < 4; i++) {
			double a = i * Math.PI / 2 + Math.PI / 4;
			int x = (int) Math.round(C + Math.cos(a) * 8.2), z = (int) Math.round(C + Math.sin(a) * 8.2);
			v.set(x, 2, z, glow(0xFFFFFFFF));
			v.set(x, -2, z, glow(0xFFFFFFFF));
		}
		Model m = new Model();
		m.part(v, Anchor.HEAD).at(0, 12.5f, 0).rotate(-8, 0, 0).motion(Model.both(Model.bob(0.6f, 0.08f, 0), Model.spin(1.2f)));
		return m.icon(-20, 34);
	}

	public static Model wizardHat() {
		Voxels v = new Voxels();
		int indigo = 0xFF2F2585, violet = 0xFF6247D6;
		// Wide brim, gently drooping at the edge.
		for (int x = -18; x <= 17; x++)
			for (int z = -18; z <= 17; z++) {
				double d = Math.hypot(x - C, z - C);
				if (d > 17.2 || d < 7) continue;
				int y = 16 - (d > 14 ? 1 : 0);
				v.set(x, y, z, shade(indigo, (d > 16 ? 0.8f : 0.95f) + hash(x, y, z, 1) * 0.1f));
			}
		// Tall cone that leans back and flops over at the tip.
		v.sweep(t -> {
				double bend = Math.max(0, t - 0.55);
				return new double[] {C - 2 * t * t, 17 + 30 * t - 26 * bend * bend, C - 3 * t * t - 22 * bend * bend};
			},
			t -> 9.6 * Math.pow(1 - t, 1.05) + 0.7, 140,
			(t, x, y, z) -> {
				double a = Math.atan2(z - C, x - C);
				double sheen = Math.pow(Math.max(0, Math.cos(a - 1.9)), 4) * 0.22;
				return shade(mix(indigo, violet, (float) Math.min(1, t * 1.3)), (float) (0.9 + sheen + hash(x, y, z, 3) * 0.1));
			});
		// Gold band.
		v.ring(C, C, 17, 19, 8.5, 10.4, (x, y, z) -> shade(y == 19 ? 0xFFFFD86B : 0xFFE9B43C, 0.95f + hash(x, y, z, 2) * 0.08f));
		// Glowing specks, plus a crescent moon and two stars on the front.
		v.recolor((x, y, z, c) -> y > 21 && (c >>> 24) == 0xFF && hash(x, y, z, 21) > 0.975f, (x, y, z) -> glow(0xFFFFE9A0));
		int gold = glow(0xFFFFDD6E);
		for (int dy = -3; dy <= 3; dy++)
			for (int dx = -3; dx <= 3; dx++) {
				boolean in = dx * dx + dy * dy <= 9, bite = (dx - 1.4) * (dx - 1.4) + (dy - 0.8) * (dy - 0.8) <= 6.5;
				if (in && !bite) frontPaint(v, -1 + dx, 25 + dy, gold);
			}
		for (int[] s : new int[][] {{3, 30}, {-4, 21}, {1, 36}}) {
			for (int d = -1; d <= 1; d++) {
				frontPaint(v, s[0] + d, s[1], gold);
				frontPaint(v, s[0], s[1] + d, gold);
			}
		}
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-28, 18);
	}

	public static Model topHat() {
		Voxels v = new Voxels();
		int charcoal = 0xFF25242D;
		// Satin felt: a soft highlight runs down the front-left, like light on silk.
		Voxels.Paint felt = (x, y, z) -> {
			double a = Math.atan2(z - C, x - C);
			double sheen = Math.pow(Math.max(0, Math.cos(a - 2.0)), 5) * 0.55 + Math.pow(Math.max(0, Math.cos(a - 1.2)), 12) * 0.25;
			return shade(charcoal, (float) (0.92 + sheen + hash(x, y, z, 1) * 0.07));
		};
		// Brim: an oval that curls up at the sides.
		for (int x = -16; x <= 15; x++)
			for (int z = -14; z <= 13; z++) {
				double d = Voxels.squircle((x - C) / 14.6, (z - C) / 12.8, 2.2);
				if (d > 1) continue;
				double side = Math.abs(x - C) / 14.6;
				int curl = side > 0.86 ? 2 : side > 0.72 ? 1 : 0;
				for (int y = 16; y <= 16 + curl; y++) v.set(x, y, z, shade(felt.at(x, y, z), y > 16 ? 1.05f : 0.9f));
			}
		// Crown: round, flaring a little towards the top.
		for (int y = 17; y <= 35; y++) {
			double f = (y - 17) / 18.0;
			double r = 8.7 + 0.9 * f * f;
			for (int x = -12; x <= 11; x++)
				for (int z = -12; z <= 11; z++) {
					double d = Voxels.squircle(x - C, z - C, 2.6);
					if (d <= r) v.set(x, y, z, y == 35 ? shade(charcoal, 1.18f + hash(x, y, z, 4) * 0.05f) : felt.at(x, y, z));
				}
		}
		// Crimson band with a silver buckle in front.
		v.recolor((x, y, z, c) -> y >= 18 && y <= 21 && Voxels.squircle(x - C, z - C, 2.6) <= 9.6, (x, y, z) -> shade(y == 21 ? 0xFF6E1020 : 0xFFA81E33, 0.88f + hash(x, y, z, 2) * 0.1f));
		v.box(-3, 17, 9, 2, 22, 9, 0xFFD9DEE6);
		v.box(-2, 18, 9, 1, 21, 9, 0xFF2A0F14);
		v.box(-1, 19, 9, 0, 20, 10, 0xFFF5F7FA);
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-28, 16);
	}

	public static Model catEars() {
		Model m = new Model();
		// Headband.
		Voxels band = new Voxels();
		for (int x = -11; x <= 10; x++)
			for (int y = 6; y <= 20; y++) {
				double d = Voxels.squircle(x - C, (y - 6) * 1.0, 3);
				if (d >= 9.0 && d <= 10.2) for (int z = 0; z <= 1; z++) band.set(x, y, z, shade(0xFFF2A7C3, 0.9f + hash(x, y, z, 1) * 0.12f));
			}
		m.part(band, Anchor.HEAD);
		for (int side = -1; side <= 1; side += 2) {
			Voxels ear = new Voxels();
			// A triangle, thick at the base, with a pink inner face.
			// A rounded triangle, thick at the base: charcoal fur with a soft lighter rim, a pink inner face
			// and white tufts.
			for (int y = 0; y <= 12; y++) {
				double half = 6.0 * Math.pow(1 - y / 13.0, 0.85);
				for (int x = (int) Math.floor(-half); x <= (int) Math.ceil(half); x++) {
					if (Math.abs(x) > half) continue;
					for (int z = -1; z <= 1; z++) {
						boolean inner = z == 1 && Math.abs(x) < half - 1.5 && y < 10 && y > 0;
						boolean rim = Math.abs(x) > half - 1 || y >= 11;
						int fur = rim ? 0xFF4A4A5A : 0xFF2C2C38;
						ear.set(x, y, z, inner ? shade(mix(0xFFF9B4CF, 0xFFE87FA8, y / 10f), 0.94f + hash(x, y, z, 3) * 0.08f) : shade(fur, 0.9f + hash(x, y, z, 2) * 0.18f));
					}
				}
			}
			// Fluffy tufts inside.
			for (int[] p : new int[][] {{0, 1}, {0, 2}, {-1, 1}, {1, 1}}) ear.set(p[0], p[1], 2, 0xFFFBF4F8);
			int s = side;
			m.part(ear, Anchor.HEAD).at(s * 5.0f, 8.0f, 0.2f).rotate(-8, 0, -s * 14)
				.motion((mm, t, move) -> {
					// An occasional quick twitch.
					float cycle = (t + (s > 0 ? 0 : 23)) % 70;
					float tw = cycle < 6 ? (float) Math.sin(cycle / 6 * Math.PI) * 14 : 0;
					mm.rotateZ((float) Math.toRadians(-s * tw));
				});
		}
		return m.icon(-22, 12);
	}

	public static Model vikingHelm() {
		Voxels v = new Voxels();
		Voxels.Paint iron = (x, y, z) -> shade(mix(0xFF9AA3AE, 0xFF6C7581, (y - 12) / 12f), 0.88f + hash(x, y, z, 1) * 0.18f);
		v.shell(C, 12, C, 10.2, 11.5, 10.2, 1.8, (x, y, z) -> y < 12 ? 0 : iron.at(x, y, z));
		// Bronze rim and crest.
		v.squareRing(C, C, 11, 13, 9.0, 10.8, 3, (x, y, z) -> shade(0xFFB57A35, 0.9f + hash(x, y, z, 2) * 0.14f));
		v.recolor((x, y, z, c) -> (x == -1 || x == 0) && y >= 13, (x, y, z) -> shade(0xFFB57A35, 0.9f + hash(x, y, z, 6) * 0.12f));
		// Nose guard.
		v.box(-1, 5, 10, 0, 12, 10, (x, y, z) -> shade(0xFF9AA3AE, 0.9f + hash(x, y, z, 3) * 0.1f));
		// Rivets.
		for (int i = 0; i < 8; i++) {
			double a = i / 8.0 * Math.PI * 2;
			int x = (int) Math.round(C + Math.cos(a) * 10.7), z = (int) Math.round(C + Math.sin(a) * 10.7);
			v.set(x, 12, z, 0xFFE6C38A);
		}
		// Horns curving out and up.
		for (int side = -1; side <= 1; side += 2) {
			int s = side;
			v.sweep(t -> new double[] {C + s * (9 + 9 * t), 15 + 4 * t + 9 * t * t, C + 2 - 3 * t},
				t -> 2.6 * (1 - t) + 0.5, 50,
				(t, x, y, z) -> shade(mix(0xFFF2E6CC, 0xFF8B7356, (float) Math.pow(t, 1.4)), 0.92f + hash(x, y, z, 4) * 0.1f));
		}
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-26, 12);
	}

	public static Model stellarHeadset() {
		Voxels v = new Voxels();
		Voxels.Paint shell = (x, y, z) -> shade(0xFF423B70, 0.9f + hash(x, y, z, 1) * 0.12f);
		// Band over the head.
		for (int x = -11; x <= 10; x++)
			for (int y = 6; y <= 20; y++) {
				double d = Voxels.squircle(x - C, (y - 6), 3);
				if (d >= 9.1 && d <= 10.6) for (int z = -2; z <= 1; z++) v.set(x, y, z, shell.at(x, y, z));
			}
		// Padded cushion under the band's top.
		v.box(-4, 16, -2, 3, 16, 1, 0xFF1C1B2A);
		// Ear cups with a glowing ring in the Stellar colours.
		for (int side = -1; side <= 1; side += 2) {
			double cx = C + side * 10.5;
			for (int x = -13; x <= 12; x++) {
				double dxs = (x - cx) * side;
				if (dxs < -0.5 || dxs > 2.5) continue;
				for (int y = 2; y <= 13; y++)
					for (int z = -7; z <= 6; z++) {
						double d = Math.hypot(y - 7.5, z - C);
						if (d > 4.8) continue;
						boolean ring = dxs >= 1.5 && d > 2.6 && d < 3.8;
						boolean center = dxs >= 1.5 && d <= 1.6;
						int c;
						if (ring) {
							float t = (float) ((Math.atan2(y - 7.5, z - C) / Math.PI + 1) / 2);
							c = glow(mix(0xFF8B5CF6, 0xFF22D3EE, t));
						} else if (center) {
							c = 0xFFE9E5FF;
						} else if (dxs < 0.5) {
							c = shade(0xFF1C1B2A, 0.95f + hash(x, y, z, 4) * 0.1f); // cushion against the head
						} else {
							c = shell.at(x, y, z);
						}
						v.set(x, y, z, c);
					}
			}
		}
		// Microphone boom on the left.
		v.tube(C + 11.5, 5.5, C + 2, C + 7.5, 1, C + 10, 0.8, 0.8, shell);
		v.sphere(C + 7, 1, C + 10.5, 1.6, 0xFF1C1B2A);
		// The mic's live light, on the tip facing forward.
		v.recolor((x, y, z, c) -> z >= 11 && Math.hypot(x - (C + 7), y - 1) < 1.3, (x, y, z) -> glow(0xFFF87171));
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-40, 10);
	}
}
