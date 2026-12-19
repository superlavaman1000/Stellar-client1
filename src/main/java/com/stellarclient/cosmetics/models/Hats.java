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

	/** Repaints the front-most voxel at x, y (a detail on the front of a hat). */
	static void frontPaint(Voxels v, int x, int y, int argb) {
		for (int z = 40; z >= -40; z--) {
			if (v.has(x, y, z)) {
				v.set(x, y, z, argb);
				return;
			}
		}
	}

	/** Soft white fur: creamy, with cool shade between the tufts. */
	static int fur(int x, int y, int z, int salt) {
		float n = HatKit.noise(x, y, z, 3.0, salt);
		return shade(mix(0xFFFBF8F2, 0xFFDCDDE8, Math.max(0, 0.55f - n) * 1.4f), 0.95f + hash(x, y, z, salt + 1) * 0.08f);
	}

	/**
	 * A thick roll of fur round the head from y0 to y1 (quarter-pixel voxels): rounded at the top and bottom,
	 * lumpy all round, with tufts standing out of it.
	 */
	static void furRoll(Voxels v, int y0, int y1, double mid, double half, int salt) {
		furRoll(v, y0, y1, mid, half, salt, 160);
	}

	/** The same with this many tufts. */
	static void furRoll(Voxels v, int y0, int y1, double mid, double half, int salt, int tufts) {
		double cy = (y0 + y1) / 2.0, hh = (y1 - y0) / 2.0;
		for (int y = y0; y <= y1; y++)
			for (int x = -26; x <= 25; x++)
				for (int z = -26; z <= 25; z++) {
					double d = Voxels.squircle(x - C, z - C, 3) - mid;
					double lump = (HatKit.noise(x, y, z, 4.5, salt) - 0.5) * 1.6;
					double rr = Math.abs(d) / (half + (d > 0 ? lump : 0)), vv = Math.abs(y - cy) / (hh + lump * 0.5);
					if (Math.pow(rr, 2.6) + Math.pow(vv, 2.6) > 1) continue;
					v.set(x, y, z, fur(x, y, z, salt));
				}
		for (int i = 0; i < tufts; i++) {
			double a = hash(i, 0, 0, salt) * Math.PI * 2;
			double y = cy + (hash(i, 1, 0, salt) - 0.5) * 2 * hh * 0.62;
			double k = (mid + half - 0.6) / Voxels.squircle(Math.cos(a), Math.sin(a), 3);
			double r = 1.0 + hash(i, 2, 0, salt) * 0.9;
			v.sphere(C + Math.cos(a) * k, y, C + Math.sin(a) * k, r, (x, yy, z) -> fur(x, yy, z, salt + 5));
		}
	}

	public static Model santaHat() {
		Model m = new Model();
		Voxels v = HatKit.q();
		// The cone: red velvet bending back and to the wearer's left, its tip flopping down. Soft folds ripple
		// round it, deepest where it bends, and a seam runs up the back.
		HatKit.Path path = t -> {
			double bend = Math.max(0, t - 0.62);
			return new double[] {C + 20 * t * t, 34 + 50 * t - 112 * bend * bend, C - 12 * t * t};
		};
		HatKit.Profile cone = (t, a) -> {
			double base = 18.8 * Math.pow(1 - t, 1.5) + 2.4;
			double fold = 0.35 + 0.65 * Math.exp(-Math.pow((t - 0.6) / 0.17, 2));
			double pinch = 1 - 0.07 * Math.exp(-Math.pow((t - 0.64) / 0.035, 2));
			return base * pinch * (1 + 0.09 * fold * Math.sin(5 * a + 9 * t + 0.6 * Math.sin(3 * a)));
		};
		HatKit.loft(v, path, cone, 140, 3.5, (t, a, x, y, z) -> {
			if (y < 38) return 0;
			double w = Math.sin(5 * a + 9 * t + 0.6 * Math.sin(3 * a));
			int c = HatKit.cloth(mix(0xFFD8262E, 0xFFA3141D, (float) (t * 0.85)), x, y, z, 7, 0.05f, 0.03f, 3);
			if (w < -0.35) c = shade(c, 0.86f + 0.14f * (float) (w + 1) / 0.65f);
			if (w > 0.8) c = shade(c, 1.06f);
			// the seam: a darker line with pale stitches across it
			double back = Math.PI - Math.abs(a);
			if (back < 0.1) c = Math.floorMod((int) (t * 110), 3) == 0 ? 0xFFF0D9D2 : shade(c, 0.74f);
			return c;
		});
		// The fur band goes on after the cone, so the cone can't show through it.
		furRoll(v, 27, 42, 19.8, 3.0, 7);
		// A sprig of holly on the front, a little to the left: two spiky leaves and three berries.
		HatKit.leaf(v, 6, 36, 21, new double[] {0.85, 0.45, 0.1}, new double[] {0, 0, 1}, 12, 3.6, 4, 1.4, 0xFF1E6B32);
		HatKit.leaf(v, 6, 36, 21, new double[] {-0.55, 0.75, 0.1}, new double[] {0, 0, 1}, 11, 3.3, 4, 1.4, 0xFF27803C);
		HatKit.leaf(v, 6, 35, 21, new double[] {0.2, -0.9, 0.2}, new double[] {0, 0, 1}, 8, 2.8, 3, 1.2, 0xFF1A5E2C);
		HatKit.berry(v, 5.5, 36.5, 23, 2.0, 0xFFD9202E);
		HatKit.berry(v, 8.2, 35, 23, 1.8, 0xFFC41A28);
		HatKit.berry(v, 6.8, 38.6, 22.6, 1.7, 0xFFE02A36);
		m.part(HatKit.finish(v), Anchor.HEAD);
		// The pompom swings from the tip on its own: a slow sway, pulled back as you run.
		double[] tip = path.at(1);
		Voxels pom = HatKit.q();
		pom.sphere(1, -5, 0, 6.0, (x, y, z) -> fur(x, y, z, 21));
		for (int i = 0; i < 46; i++) {
			double u = hash(i, 0, 0, 23) * 2 - 1, a = hash(i, 1, 0, 23) * Math.PI * 2, s = Math.sqrt(1 - u * u);
			double r = 1.4 + hash(i, 2, 0, 23) * 1.2;
			pom.sphere(1 + s * Math.cos(a) * 6.0, -5 + u * 6.0, s * Math.sin(a) * 6.0, r, (x, y, z) -> fur(x, y, z, 25));
		}
		m.part(HatKit.finishFree(pom), Anchor.HEAD).at((float) tip[0] * HatKit.RES, (float) tip[1] * HatKit.RES, (float) tip[2] * HatKit.RES)
			.sway((mm, pose) -> {
				float idle = (float) Math.sin(pose.t * 0.09) * 6;
				mm.rotateZ((float) Math.toRadians(idle + pose.dragSide * 0.6f));
				mm.rotateX((float) Math.toRadians(Math.min(35, pose.drag * 0.25f) + Math.sin(pose.t * 0.07 + 1) * 4));
			});
		return m.icon(-32, 14);
	}

	public static Model reindeerAntlers() {
		Model m = new Model();
		Voxels v = HatKit.q();
		// A padded velvet headband over the top of the head, piped in gold along both edges.
		for (int x = -24; x <= 23; x++)
			for (int y = 12; y <= 40; y++)
				for (int z = -8; z <= 5; z++) {
					double d = Voxels.squircle(x - C, (y - 14) * 0.96, 3) - 19.6;
					double dz = (z + 1.5) / 4.6;
					if (d * d / 2.0 + dz * dz > 1) continue;
					v.set(x, y, z, HatKit.cloth(0xFF9A1830, x, y, z, 3, 0.05f, 0.05f, 2));
				}
		for (int e = 0; e < 2; e++) {
			double ez = e == 0 ? -6.2 : 3.2;
			for (int i = 0; i <= 200; i++) {
				double a = Math.PI * i / 200;
				double k = 20.1 / Voxels.squircle(Math.cos(a), Math.sin(a) / 0.96, 3);
				double x = C + Math.cos(a) * k, y = 14 + Math.sin(a) * k / 0.96 * 0.96;
				if (y < 13) continue;
				int gx = (int) Math.round(x), gy = (int) Math.round(y), gz = (int) Math.round(ez);
				v.set(gx, gy, gz, Math.floorMod(i, 4) < 2 ? 0xFFF2C54E : 0xFFB98322);
			}
		}
		for (int side = -1; side <= 1; side += 2) {
			int s = side;
			double bx = C + s * 11;
			// Velvet over the antler: soft brown, finely fuzzed, with grooves running along it, the tips pale and smooth.
			HatKit.Skin velvet = (t, a, x, y, z) -> {
				float tip = (float) Math.max(0, (y - 52) / 30.0);
				int c = mix(0xFF7A4B2A, 0xFFE2C49A, Math.min(1, tip * tip * 1.6f));
				c = shade(c, 0.9f + hash(x, y, z, 9) * 0.16f);
				if (Math.sin(a * 5 + y * 0.15) > 0.75) c = shade(c, 0.84f);
				return c;
			};
			HatKit.Profile beam = (t, a) -> (3.6 - 2.0 * t) * (1 + 0.08 * Math.sin(t * 21 + s));
			HatKit.loft(v, HatKit.spline(new double[] {bx, 34, -1.5}, new double[] {bx + s * 7, 52, -3.5}, new double[] {bx + s * 15, 64, -7.5},
				new double[] {bx + s * 19, 79, -6.5}), beam, 90, velvet);
			HatKit.Profile tine = (t, a) -> 2.4 - 1.3 * t;
			HatKit.loft(v, HatKit.spline(new double[] {bx + s * 5.5, 48, -3}, new double[] {bx + s * 4, 56, 0}, new double[] {bx + s * 3, 64, 5}), tine, 40, velvet);
			HatKit.loft(v, HatKit.spline(new double[] {bx + s * 13, 61, -6.5}, new double[] {bx + s * 11.5, 68, -4}, new double[] {bx + s * 10.5, 75, -1}), tine, 40, velvet);
			HatKit.loft(v, HatKit.spline(new double[] {bx + s * 16.5, 67, -7.5}, new double[] {bx + s * 21, 71, -9}, new double[] {bx + s * 26, 74, -10.5}),
				(t, a) -> 2.1 - 1.1 * t, 40, velvet);
			// The burr: a knobbly ring where the antler meets the band.
			for (int i = 0; i < 12; i++) {
				double a = i * Math.PI / 6;
				v.sphere(bx + Math.cos(a) * 3.6, 36.5 + hash(i, s, 0, 5), -1.5 + Math.sin(a) * 3.6, 1.3, (x, y, z) -> shade(0xFF5E3A20, 0.9f + hash(x, y, z, 6) * 0.2f));
			}
			// Holly at the base: three spiky leaves and three berries, on the front of the band.
			double hx = C + s * 13, hy = 33, hz = 3.5;
			double[] out = HatKit.norm(new double[] {s * 0.45, 0.35, 0.85});
			HatKit.leaf(v, hx, hy, hz, new double[] {-s * 0.9, 0.35, 0.2}, out, 10, 3.2, 4, 1.2, 0xFF1E6B32);
			HatKit.leaf(v, hx, hy, hz, new double[] {s * 0.75, 0.6, -0.1}, out, 10, 3.0, 4, 1.2, 0xFF27803C);
			HatKit.leaf(v, hx, hy, hz, new double[] {s * 0.1, -0.95, 0.25}, out, 8, 2.6, 3, 1.0, 0xFF1A5E2C);
			HatKit.berry(v, hx - s * 0.5, hy + 1.5, hz + 2.4, 1.8, 0xFFD9202E);
			HatKit.berry(v, hx + s * 2, hy, hz + 2.2, 1.6, 0xFFC41A28);
			HatKit.berry(v, hx - s * 1.5, hy - 1.5, hz + 2.2, 1.6, 0xFFE02A36);
		}
		m.part(HatKit.finish(v), Anchor.HEAD);
		// A little jingle bell on a red ribbon hangs by each temple and swings as you move.
		for (int side = -1; side <= 1; side += 2) {
			Voxels b = HatKit.finishFree(HatKit.bell(0xFFB0142C, 2.6));
			m.part(b, Anchor.HEAD).at(side * 5.05f, 5.4f, -0.4f).sway(HatKit.pendulum(7, 0.11f, side));
		}
		return m.icon(-24, 12);
	}

	/** A six-sided ice crystal from (bx, by, bz) along axis, sharpened to a point over its last third, with a glowing core. */
	static void crystal(Voxels v, double bx, double by, double bz, double[] axis, double len, double r, int salt) {
		double[] a = HatKit.norm(axis);
		double[] u = HatKit.norm(HatKit.cross(a, Math.abs(a[1]) > 0.9 ? new double[] {1, 0, 0} : new double[] {0, 1, 0}));
		double[] w = HatKit.cross(a, u);
		double reach = len + r;
		for (int x = (int) Math.floor(bx - reach); x <= (int) Math.ceil(bx + reach); x++)
			for (int y = (int) Math.floor(by - reach); y <= (int) Math.ceil(by + reach); y++)
				for (int z = (int) Math.floor(bz - reach); z <= (int) Math.ceil(bz + reach); z++) {
					double px = x - bx, py = y - by, pz = z - bz;
					double s = px * a[0] + py * a[1] + pz * a[2];
					if (s < -1 || s > len) continue;
					double qx = px - s * a[0], qy = py - s * a[1], qz = pz - s * a[2];
					double hu = qx * u[0] + qy * u[1] + qz * u[2], hw = qx * w[0] + qy * w[1] + qz * w[2];
					double hex = 0;
					int facet = 0;
					for (int k = 0; k < 3; k++) {
						double ang = k * Math.PI / 3;
						double d = hu * Math.cos(ang) + hw * Math.sin(ang);
						if (Math.abs(d) > hex) {
							hex = Math.abs(d);
							facet = k * 2 + (d > 0 ? 0 : 1);
						}
					}
					double rr = s < len * 0.66 ? r : r * (len - s) / (len * 0.34);
					if (hex > rr) continue;
					float along = (float) (s / len);
					int c;
					if (hex < rr * 0.3 && s < len * 0.8) c = glow(mix(0xFFFFFFFF, 0xFFBDF2FF, along));
					else {
						float[] facetLight = {1.18f, 0.84f, 1.04f, 0.74f, 0.96f, 0.9f};
						int ice = mix(0xFFE9FDFF, 0xFF79D0EE, along * 0.7f + hash(x, y, z, salt) * 0.15f);
						boolean rim = hex > rr - 0.9 || s > len * 0.64 && s < len * 0.68;
						c = Voxels.glass(shade(rim ? mix(ice, 0xFFFFFFFF, 0.5f) : ice, facetLight[facet]), rim ? 0xE0 : 0xA8);
					}
					v.set(x, y, z, c);
				}
	}

	public static Model frostCrown() {
		Model m = new Model();
		Voxels v = HatKit.q();
		// A band of clear ice with frosted rims, a glowing vein through it and a diamond pattern cut in it.
		v.squareRing(C, C, 28, 42, 17.4, 20.6, 4, (x, y, z) -> {
			double a = Math.atan2(z - C, x - C);
			if (y <= 29 || y >= 41) return shade(0xFFEAF8FF, 0.92f + hash(x, y, z, 3) * 0.12f);
			double d = Voxels.squircle(x - C, z - C, 4);
			boolean cut = Math.abs(Math.floorMod((int) Math.round(a * 30 + y), 10) - 5) == Math.abs(y - 35) % 6 && d > 19.6;
			int ice = mix(0xFFD8F8FF, 0xFF8ED8F0, (y - 28) / 14f);
			return Voxels.glass(cut ? mix(ice, 0xFFFFFFFF, 0.6f) : ice, cut ? 0xE4 : 0xB4);
		});
		v.squareRing(C, C, 34, 35, 18.6, 19.2, 4, (x, y, z) -> glow(0xFFE9FCFF));
		// Crystals all round, tallest at the front, leaning out a little; smaller ones cluster at their feet.
		int n = 12;
		for (int i = 0; i < n; i++) {
			double a = i / (double) n * Math.PI * 2;
			double front = Math.max(0, Math.cos(a));
			double len = 14 + 24 * Math.pow(front, 2.2) + (i % 2) * 5;
			double sx = Math.sin(a), sz = Math.cos(a);
			double k = 19 / Voxels.squircle(sx, sz, 4);
			double bx = C + sx * k, bz = C + sz * k;
			double lean = 0.2;
			crystal(v, bx, 36, bz, new double[] {sx * lean, 1, sz * lean}, len, 3.4 - 0.5 * (i % 2) + front * 0.6, i);
			if (i % 3 == 0) {
				for (int t = -1; t <= 1; t += 2) {
					double tx = Math.cos(a) * t, tz = -Math.sin(a) * t;
					crystal(v, bx + tx * 3.5, 37, bz + tz * 3.5, new double[] {sx * 0.4 + tx * 0.55, 1, sz * 0.4 + tz * 0.55}, len * 0.42, 1.8, i * 5 + t);
				}
			}
		}
		// A big aquamarine on the front, held in silver claws.
		v.ellipsoid(C, 35, 21.2, 4.6, 5.2, 1.6, (x, y, z) -> shade(0xFFDDE6F0, 0.9f + hash(x, y, z, 8) * 0.15f));
		HatKit.gem(v, C, 35, 22.2, 3.4, 4.0, 1.8, 0xFF54CFF2, 0, 0, 1);
		for (int[] p : new int[][] {{-4, 39}, {3, 39}, {-4, 31}, {3, 31}}) v.box(p[0], p[1], 22, p[0], p[1], 23, 0xFFF2F6FA);
		m.part(HatKit.finish(v), Anchor.HEAD);
		// Glints that flash along the tallest crystals now and then.
		float[][] glints = {{0, 15.6f, 5.6f, 0}, {-3.1f, 13.2f, 5.0f, 37}, {3.0f, 13.6f, 4.9f, 71}, {-5.6f, 11.6f, 1.2f, 103}};
		for (float[] g : glints) {
			m.part(HatKit.sparkle(4, 0xFFFFFFFF, 0xFF9FE8FF), Anchor.HEAD).at(g[0], g[1], g[2]).motion(HatKit.twinkle(140, g[3] + 9, 18));
		}
		// Tiny flakes of frost drifting slowly round the crown.
		Voxels motes = HatKit.q();
		for (int i = 0; i < 9; i++) {
			double a = i / 9.0 * Math.PI * 2 + hash(i, 0, 0, 4);
			int x = (int) Math.round(C + Math.cos(a) * 27), z = (int) Math.round(C + Math.sin(a) * 27), y = 40 + (int) Math.round(Math.sin(i * 2.3) * 6);
			motes.set(x, y, z, glow(0xFFFFFFFF));
			for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}}) motes.set(x + d[0], y + d[1], z + d[2], glow(0xFFB9EEFF));
		}
		m.part(motes, Anchor.HEAD).motion(Model.both(Model.spin(0.7f), Model.bob(0.4f, 0.06f, 0)));
		return m.icon(-26, 14);
	}

	public static Model royalCrown() {
		Model m = new Model();
		Voxels v = HatKit.q();
		Voxels.Paint gold = (x, y, z) -> shade(mix(0xFFF0C24A, 0xFFB07A14, (float) Math.max(0, Math.min(1, (y - 34) / 40.0))), 0.95f + HatKit.noise(x, y, z, 3, 1) * 0.1f);
		// Ermine at the base: white fur with black tail tips.
		furRoll(v, 28, 37, 19.4, 2.6, 31, 60);
		for (int i = 0; i < 14; i++) {
			double a = i / 14.0 * Math.PI * 2 + 0.1;
			double k = 22.0 / Voxels.squircle(Math.cos(a), Math.sin(a), 3);
			double ex = C + Math.cos(a) * k, ez = C + Math.sin(a) * k;
			v.box((int) Math.round(ex), 31, (int) Math.round(ez), (int) Math.round(ex), 33, (int) Math.round(ez), (x, y, z) -> y == 33 ? 0xFF3A3434 : 0xFF141212);
			v.set((int) Math.round(ex), 34, (int) Math.round(ez), 0xFF2A2626);
		}
		// The gold band: beaded edges top and bottom, a lattice cut between them.
		v.squareRing(C, C, 37, 50, 17.6, 20.4, 4, (x, y, z) -> {
			double a = Math.atan2(z - C, x - C);
			int u = (int) Math.round(a * 20.4);
			boolean line = Math.floorMod(u + y, 7) == 0 || Math.floorMod(u - y, 7) == 0;
			int c = gold.at(x, y, z);
			return line && y > 39 && y < 48 ? shade(c, 0.72f) : c;
		});
		for (int row = 0; row < 2; row++) {
			int y = row == 0 ? 38 : 49;
			for (int i = 0; i < 34; i++) {
				double a = i / 34.0 * Math.PI * 2;
				double k = 20.6 / Voxels.squircle(Math.cos(a), Math.sin(a), 4);
				HatKit.rivet(v, C + Math.cos(a) * k, y, C + Math.sin(a) * k, 1.15, 0xFFF4C548);
			}
		}
		// Crosses at the front, back and sides; fleurs-de-lis between them. Each a little gold plate with a
		// bevelled edge; a gem at the heart of each cross, a pearl on each fleur.
		String[] cross = {
			"...#######...",
			"....#####....",
			".....###.....",
			"#.....#.....#",
			"##...###...##",
			"###.#####.###",
			"#############",
			"###.#####.###",
			"##...###...##",
			"#.....#.....#",
			".....###.....",
			"....#####....",
			"...#######...",
			".....###.....",
			".....###.....",
		};
		String[] fleur = {
			"......#......",
			".....###.....",
			"....#####....",
			"....#####....",
			"##..#####..##",
			"###.#####.###",
			".##..###..##.",
			"..##.###.##..",
			"...#######...",
			"#############",
			"#############",
			"...#######...",
			"....#####....",
			"....#####....",
		};
		HatKit.ArtPaint plate = (ch, edge, x, y, z) -> shade(gold.at(x, y, z), edge == 0 ? 1.22f : edge == 9 ? 1.0f : 0.82f);
		int[] crossGems = {0xFFD81E3A, 0xFF2F6BFF, 0xFF1FA85A, 0xFF2F6BFF};
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			boolean isCross = i % 2 == 0;
			HatKit.emboss(v, isCross ? cross : fleur, a, 19.4, 50, 3, plate);
			double k = 21.2 / Voxels.squircle(Math.sin(a), Math.cos(a), 4);
			double px = C + Math.sin(a) * k, pz = C + Math.cos(a) * k;
			if (isCross) HatKit.gem(v, px, 58.5, pz, 1.6, 1.6, 1.6, crossGems[i / 2], Math.sin(a), 0, Math.cos(a));
			else HatKit.pearl(v, C + Math.sin(a) * (k - 1.5), 64.5, C + Math.cos(a) * (k - 1.5), 1.6);
		}
		// Crimson velvet puffing up between two arches, quilted where they cross it.
		v.ellipsoid(C, 42, C, 18.2, 22, 18.2, (x, y, z) -> {
			if (y < 46) return 0;
			boolean seam = Math.abs(x - C) < 1.6 || Math.abs(z - C) < 1.6;
			int c = HatKit.cloth(0xFF8E1230, x, y, z, 3, 0.05f, 0.06f, 2);
			return seam ? shade(c, 0.62f) : c;
		});
		for (int arch = 0; arch < 2; arch++) {
			boolean fb = arch == 0;
			HatKit.Path p = t -> {
				double s = 2 * t - 1;
				double y = 50 + 16 * (1 - Math.pow(Math.abs(s), 3.2)) - 3.0 * Math.exp(-Math.pow(s / 0.22, 2));
				double off = s * 19.6;
				return fb ? new double[] {C, y, C + off} : new double[] {C + off, y, C};
			};
			HatKit.loft(v, p, (t, a) -> 1.7, 80, (t, a, x, y, z) -> gold.at(x, y, z));
			for (int i = 1; i < 14; i++) {
				if (i == 7) continue;
				double[] q = p.at(i / 14.0);
				HatKit.pearl(v, q[0], q[1] + 1.9, q[2], 1.1);
			}
		}
		// The orb and cross on top.
		v.sphere(C, 65, C, 4.2, gold);
		v.torus(C, 65, C, 4.2, 0.8, (x, y, z) -> shade(0xFFFFE08A, 1.05f));
		v.box(-1, 69, -1, 0, 78, 0, gold);
		v.box(-3, 74, -1, 2, 75, 0, gold);
		// Gems on the band: a ruby at the front, sapphires at the sides, an emerald behind, amethysts between.
		double[][] gems = {{0, 1, 0xFFD81E3A, 3.4}, {1, 0, 0xFF2F6BFF, 2.8}, {-1, 0, 0xFF2F6BFF, 2.8}, {0, -1, 0xFF1FA85A, 2.8},
			{0.7, 0.7, 0xFF9B4BE0, 1.6}, {-0.7, 0.7, 0xFF9B4BE0, 1.6}, {0.7, -0.7, 0xFF9B4BE0, 1.6}, {-0.7, -0.7, 0xFF9B4BE0, 1.6}};
		for (double[] g : gems) {
			double k = 20.8 / Voxels.squircle(g[0], g[1], 4);
			double gx = C + g[0] * k, gz = C + g[1] * k;
			v.ellipsoid(gx, 43.5, gz, g[3] + 1.2, g[3] + 1.0, g[3] + 1.2, (x, y, z) -> shade(0xFFF7CF5A, 1.12f));
			HatKit.gem(v, gx + g[0] * 0.9, 43.5, gz + g[1] * 0.9, g[3], g[3] * 0.9, g[3], (int) (long) g[2], g[0], 0, g[1]);
		}
		m.part(HatKit.finish(v), Anchor.HEAD);
		// A glint that runs over the ruby and the orb now and then.
		m.part(HatKit.sparkle(4, 0xFFFFFFFF, 0xFFFFD0D8), Anchor.HEAD).at(-0.6f, 11.5f, 6.0f).motion(HatKit.twinkle(120, 9, 16));
		m.part(HatKit.sparkle(3, 0xFFFFFFFF, 0xFFFFE9A0), Anchor.HEAD).at(-0.8f, 17.0f, 0.6f).motion(HatKit.twinkle(120, 70, 14));
		return m.icon(-26, 16);
	}

	public static Model seraphHalo() {
		Model m = new Model();
		// A ring of light: white-hot along its inner core, warming to gold at its edges.
		Voxels ring = HatKit.q();
		double big = 16.4, small = 2.7;
		ring.torus(C, 0, C, big, small, (x, y, z) -> {
			double q = Math.hypot(x - C, z - C) - big;
			double d = Math.hypot(q, y) / small;
			double ang = Math.atan2(z - C, x - C);
			int warm = mix(0xFFFFE9A6, 0xFFFFB52E, (float) (0.5 + 0.5 * Math.sin(ang * 3)) * 0.6f + (float) d * 0.4f);
			return glow(mix(0xFFFFFFF4, warm, (float) Math.min(1, d * 1.25)));
		});
		// Eight faceted beads of light set into the ring.
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			int bx = (int) Math.round(C + Math.cos(a) * big), bz = (int) Math.round(C + Math.sin(a) * big);
			for (int dx = -5; dx <= 5; dx++)
				for (int dy = -5; dy <= 5; dy++)
					for (int dz = -5; dz <= 5; dz++) {
						int d = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
						if (d > 4) continue;
						ring.set(bx + dx, dy, bz + dz, glow(d <= 1 ? 0xFFFFFFFF : mix(0xFFFFF6D0, 0xFFFFC23A, (d - 1) / 3f)));
					}
		}
		Model.Motion halo = Model.both(Model.bob(0.6f, 0.08f, 0), Model.spin(1.2f));
		m.part(ring, Anchor.HEAD).at(0, 12.5f, 0).rotate(-12, 0, 0).motion(halo);
		// A fine thread of light inside it, turning the other way.
		Voxels thread = HatKit.q();
		thread.torus(C, 0, C, 12.6, 0.75, (x, y, z) -> glow(mix(0xFFFFF8DC, 0xFFFFD36A, (float) (0.5 + 0.5 * Math.sin(Math.atan2(z - C, x - C) * 5)))));
		thread.carve((x, y, z, c) -> Math.floorMod((int) Math.round(Math.atan2(z - C, x - C) * 12), 6) == 0);
		m.part(thread, Anchor.HEAD).at(0, 12.5f, 0).rotate(-12, 0, 0).motion(Model.both(Model.bob(0.6f, 0.08f, 0), Model.spin(-2.1f)));
		// Sparks riding the ring, flaring one after another.
		for (int i = 0; i < 4; i++) {
			double a = i * Math.PI / 2 + 0.4;
			float px = (float) (Math.cos(a) * big * HatKit.RES), pz = (float) (Math.sin(a) * big * HatKit.RES);
			Model.Motion flare = HatKit.twinkle(80, i * 20 + 8, 16);
			m.part(HatKit.sparkle(5, 0xFFFFFFFF, 0xFFFFE08A), Anchor.HEAD).at(0, 12.5f, 0).rotate(-12, 0, 0)
				.motion((mm, t, move) -> {
					halo.apply(mm, t, move);
					mm.translate(px, 0, pz);
					flare.apply(mm, t, move);
				});
		}
		return m.icon(-20, 34);
	}

	public static Model wizardHat() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int indigo = 0xFF2B2280, violet = 0xFF5E44D0;
		// A wide brim that droops and ripples towards its edge, bound with a darker hem and a gold running stitch.
		for (int x = -38; x <= 37; x++)
			for (int z = -38; z <= 37; z++) {
				double d = Math.hypot(x - C, z - C);
				double th = Math.atan2(z - C, x - C);
				double edgeR = 34 + 1.4 * Math.sin(3 * th + 0.5);
				if (d > edgeR || d < 13) continue;
				double out = Math.max(0, (d - 18) / 16);
				int y = 33 - (int) Math.round(3.2 * out * out + 1.6 * Math.sin(2 * th + 1) * out);
				boolean hem = d > edgeR - 1.6;
				boolean stitch = d > edgeR - 3.6 && d < edgeR - 2.6 && Math.floorMod((int) Math.round(th * 60), 3) == 0;
				int c = hem ? shade(0xFF1C164F, 1.0f) : stitch ? 0xFFE9B94A : HatKit.cloth(indigo, x, y, z, 6, 0.06f, 0.04f, 1);
				v.set(x, y, z, c);
				v.set(x, y - 1, z, shade(hem ? 0xFF1C164F : indigo, 0.8f));
			}
		// The cone: tall and crooked, creased at its two kinks, flopping back at the tip.
		HatKit.Path path = t -> {
			double bend = Math.max(0, t - 0.55);
			return new double[] {C - 4 * t * t + 3 * Math.sin(Math.PI * t), 34 + 60 * t - 52 * bend * bend, C - 6 * t * t - 44 * bend * bend};
		};
		HatKit.Profile cone = (t, a) -> {
			double r = 19.2 * Math.pow(1 - t, 1.05) + 1.4;
			double crease = 1 - 0.08 * Math.exp(-Math.pow((t - 0.42) / 0.025, 2)) - 0.08 * Math.exp(-Math.pow((t - 0.63) / 0.025, 2));
			return r * crease * (1 + 0.04 * Math.sin(4 * a + 7 * t));
		};
		// Stars embroidered in glowing gold thread, a crescent moon on the front, and a patch sewn on one side.
		double[][] stars = {{0.9, 0.18, 4.5}, {-1.1, 0.33, 4}, {2.4, 0.5, 3.6}, {-2.3, 0.22, 3.4}, {0.5, 0.62, 3}, {-0.4, 0.78, 2.6}, {3.0, 0.3, 3.2}, {1.6, 0.74, 2.6}};
		HatKit.loft(v, path, cone, 150, 3.5, (t, a, x, y, z) -> {
			if (y < 34) return 0;
			double r = 19.2 * Math.pow(1 - t, 1.05) + 1.4;
			double len = 72;
			int c = HatKit.cloth(mix(indigo, violet, (float) Math.min(1, t * 1.3)), x, y, z, 6, 0.06f, 0.04f, 3);
			if (Math.sin(4 * a + 7 * t) < -0.6) c = shade(c, 0.88f);
			for (double[] s : stars) {
				double du = (a - s[0]) * r, dw = (t - s[1]) * len;
				if (Math.abs(du) < 8 && HatKit.star(du, dw, s[2])) return glow(mix(0xFFFFF0B0, 0xFFFFC94A, (float) Math.hypot(du, dw) / (float) s[2]));
			}
			// the crescent moon
			double mu = a * r, mw = (t - 0.3) * len;
			if (Math.hypot(mu, mw) < 6 && Math.hypot(mu - 2.6, mw + 1.4) > 4.6) return glow(0xFFFFE27A);
			// the patch, its edge stitched
			double pu = (a - 1.75) * r, pw = (t - 0.44) * len;
			if (Math.abs(pu) < 5.5 && Math.abs(pw) < 5) {
				boolean edge = Math.abs(pu) > 4.5 || Math.abs(pw) > 4;
				if (edge && Math.floorMod((int) Math.round(pu + pw), 2) == 0) return 0xFFE6D2A0;
				return HatKit.cloth(0xFF3E5AA8, x, y, z, 4, 0.05f, 0.05f, 9);
			}
			return c;
		});
		// The band: gold braid with a violet gem in front.
		v.ring(C, C, 34, 41, 17.5, 20.6, (x, y, z) -> {
			double a = Math.atan2(z - C, x - C);
			boolean twist = Math.floorMod((int) Math.round(a * 26) + y, 4) < 2;
			return shade(twist ? 0xFFF2C85A : 0xFFC9922A, 0.95f + hash(x, y, z, 2) * 0.08f);
		});
		HatKit.gem(v, C, 37.5, 21, 2.4, 2.6, 1.4, 0xFF9B4BE0, 0, 0, 1);
		m.part(HatKit.finish(v), Anchor.HEAD);
		// A little star charm hangs from the tip on a thread and swings.
		double[] tip = path.at(1);
		Voxels charm = HatKit.q();
		charm.box(-1, -4, 0, -1, 0, 0, 0xFFE9D9A8);
		for (int x = -6; x <= 5; x++)
			for (int y = -6; y <= 5; y++)
				if (HatKit.star(x + 0.5, y + 0.5, 5.6)) for (int z = -1; z <= 0; z++) charm.set(x - 1, y - 10, z, glow(z == 0 ? 0xFFFFE27A : 0xFFE9A92A));
		m.part(charm, Anchor.HEAD).at((float) tip[0] * HatKit.RES, (float) (tip[1] - 1.5) * HatKit.RES, (float) tip[2] * HatKit.RES).sway(HatKit.pendulum(8, 0.1f, 0));
		// Two of the stars twinkle.
		m.part(HatKit.sparkle(4, 0xFFFFFFFF, 0xFFFFE08A), Anchor.HEAD).at(1.4f, 12.4f, 3.8f).motion(HatKit.twinkle(100, 8, 16));
		m.part(HatKit.sparkle(3, 0xFFFFFFFF, 0xFFFFE08A), Anchor.HEAD).at(-3.2f, 15.6f, 0.6f).motion(HatKit.twinkle(100, 58, 14));
		return m.icon(-28, 18);
	}

	public static Model topHat() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int black = 0xFF1E1D27;
		// Silk: a long soft highlight down the front-left, a narrower one on the right, like light on a sheen.
		Voxels.Paint silk = (x, y, z) -> {
			double a = Math.atan2(x - C, z - C);
			double sheen = Math.pow(Math.max(0, Math.cos(a - 0.7)), 6) * 0.55 + Math.pow(Math.max(0, Math.cos(a + 1.1)), 24) * 0.35;
			return shade(mix(black, 0xFF5C5E74, (float) sheen * 0.7f), 0.97f + hash(x, y, z, 1) * 0.05f);
		};
		// The brim: an oval curled up at the sides, dipping a touch front and back, bound in satin at the edge.
		for (int x = -32; x <= 31; x++)
			for (int z = -28; z <= 27; z++) {
				double sx = (x - C) / 29.2, sz = (z - C) / 25.6;
				double d = Voxels.squircle(sx, sz, 2.2);
				if (d > 1) continue;
				double up = 6.5 * Math.pow(Math.max(0, (Math.abs(sx) - 0.58) / 0.42), 2) - 1.4 * sz * sz * (1 - Math.abs(sx));
				int y = 32 + (int) Math.round(up);
				boolean edge = d > 0.93;
				for (int k = 0; k < 2; k++) {
					int c = edge ? shade(0xFF34333F, k == 1 ? 1.1f : 0.85f) : k == 1 ? silk.at(x, y + k, z) : shade(0xFF2A1C22, 0.9f);
					v.set(x, y + k, z, c);
				}
				if (edge) v.set(x, y + 2, z, shade(0xFF34333F, 1.15f));
			}
		// The crown: nipped in a little, flaring towards the top, which is flat with a crisp edge.
		for (int y = 34; y <= 72; y++) {
			double f = (y - 34) / 38.0;
			double r = 17.4 + 0.9 * f * f;
			for (int x = -24; x <= 23; x++)
				for (int z = -24; z <= 23; z++) {
					double d = Voxels.squircle(x - C, z - C, 2.6);
					if (d > r) continue;
					int c = silk.at(x, y, z);
					if (y >= 71) c = shade(black, d > r - 1.5 ? 1.5f : 1.18f);
					v.set(x, y, z, c);
				}
		}
		// A crimson grosgrain band, its fine ribs running round.
		v.recolor((x, y, z, c) -> y >= 35 && y <= 45 && Voxels.squircle(x - C, z - C, 2.6) > 16, (x, y, z) -> 0);
		for (int y = 35; y <= 45; y++) {
			int yy = y;
			v.squareRing(C, C, y, y, 16.6, 18.3, 2.6, (x, y2, z) -> {
				int c = HatKit.cloth(0xFFA51C32, x, yy, z, 5, 0.04f, 0.03f, 4);
				if (yy == 35 || yy == 45) return shade(c, 0.7f);
				return shade(c, Math.floorMod(yy, 2) == 0 ? 0.88f : 1.04f);
			});
		}
		// A bow on the left side of the band: two loops, a knot and two short tails.
		double bx = C + 18.4;
		Voxels.Paint bow = (x, y, z) -> HatKit.cloth(0xFFB0213A, x, y, z, 3, 0.05f, 0.04f, 5);
		v.ellipsoid(bx, 40, -6.5, 1.6, 3.6, 4.4, bow);
		v.ellipsoid(bx, 40, 4.5, 1.6, 3.6, 4.4, bow);
		v.ellipsoid(bx + 0.8, 40, -1, 1.6, 2.6, 2.0, (x, y, z) -> shade(0xFF8C1528, 1.0f));
		v.tube(bx + 0.5, 39, -2, bx + 0.6, 32, -5, 1.1, 0.9, bow);
		v.tube(bx + 0.5, 39, 0, bx + 0.6, 33, 3, 1.1, 0.9, bow);
		// An ace of hearts tucked into the band on the right.
		for (int y = 40; y <= 57; y++)
			for (int z = -9; z <= 2; z++) {
				int cy = y - 40, cz = z + 9;
				double zz = z - (y - 40) * 0.22;
				int gz = (int) Math.round(zz);
				boolean corner = (cy == 17 || cy == 0) && (cz == 0 || cz == 11);
				if (corner) continue;
				boolean border = cz == 0 || cz == 11 || cy == 17;
				double hx = cz - 5.5, hy = cy - 9.5;
				boolean heart = Math.hypot(hx - 1.4, hy - 0.6) < 1.7 || Math.hypot(hx + 1.4, hy - 0.6) < 1.7 || hy < 0.5 && Math.abs(hx) < (hy + 3.6) * 0.95 && hy > -3.6;
				// a little A in the corner
				String[] ace = {".#.", "#.#", "###", "#.#"};
				boolean letter = cy >= 13 && cy <= 16 && cz >= 1 && cz <= 3 && ace[16 - cy].charAt(cz - 1) == '#';
				int c = heart || letter ? 0xFFD21F33 : border ? 0xFFE9E2D4 : 0xFFF8F5EE;
				// tucked behind the band: only what stands above it shows
				if (y <= 45) continue;
				v.set(-20, y, gz, c);
				v.set(-19, y, gz, 0xFFE4DDCF);
			}
		m.part(HatKit.finish(v), Anchor.HEAD);
		return m.icon(-28, 16);
	}

	public static Model catEars() {
		Model m = new Model();
		// A glossy pink headband with a pale shine running along its top.
		Voxels band = HatKit.q();
		for (int x = -23; x <= 22; x++)
			for (int y = 10; y <= 40; y++)
				for (int z = -3; z <= 2; z++) {
					double d = Voxels.squircle(x - C, y - 14, 3);
					if (d < 18.4 || d > 20.6) continue;
					boolean shine = d > 19.9 && (z == 0 || z == -1);
					band.set(x, y, z, shine ? 0xFFFFDCE8 : shade(0xFFF09ABB, 0.92f + hash(x, y, z, 1) * 0.06f));
				}
		m.part(HatKit.finish(band), Anchor.HEAD);
		for (int side = -1; side <= 1; side += 2) {
			int s = side;
			Voxels ear = HatKit.q();
			// A rounded triangle cupped towards the front: charcoal fur with a paler rim, a pink inside
			// shading darker into the cup, and white tufts fanning out of it.
			for (int y = 0; y <= 26; y++) {
				double half = 12.0 * Math.pow(Math.max(0, 1 - y / 27.5), 0.85);
				for (int x = (int) Math.floor(-half - 1); x <= (int) Math.ceil(half); x++) {
					double fx = (x + 0.5) / Math.max(0.5, half);
					if (Math.abs(fx) > 1) continue;
					double cup = y < 22 ? 2.2 * (1 - fx * fx) * Math.min(1, y / 4.0) : 0;
					int front = (int) Math.round(2 - cup);
					for (int z = -3; z <= front; z++) {
						boolean inner = z == front && Math.abs(fx) < 0.72 && y > 1 && y < 21;
						boolean rim = Math.abs(fx) > 0.86 || y >= 25;
						int c;
						if (inner) c = shade(mix(0xFFFBB8D0, 0xFFD9668F, (float) (1 - Math.abs(fx)) * 0.6f + y / 50f), 0.95f + hash(x, y, z, 3) * 0.06f);
						else c = HatKit.cloth(rim ? 0xFF55546A : 0xFF2E2D3A, x, y, z, 3, 0.06f, 0.08f, 2 + s);
						ear.set(x, y, z, c);
					}
				}
			}
			// tufts: short white strands leaning in from the inner edges
			for (int i = 0; i < 16; i++) {
				int y = 2 + i;
				double half = 12.0 * Math.pow(1 - y / 27.5, 0.85) * 0.72;
				for (int k = -1; k <= 1; k += 2) {
					if (hash(i, k, s, 5) < 0.35) continue;
					double x0 = k * half, z0 = 2.4;
					HatKit.loft(ear, HatKit.spline(new double[] {x0, y, z0}, new double[] {x0 * 0.6, y + 2.5, z0 + 0.6}), (t, a) -> 0.7 - 0.25 * t, 6,
						(t, a, x, yy, z) -> mix(0xFFFFFFFF, 0xFFE9E4F0, (float) t));
				}
			}
			if (s > 0) {
				// a little ribbon bow at the base of the left ear, with a gold bell
				Voxels.Paint ribbon = (x, y, z) -> HatKit.cloth(0xFFE0457A, x, y, z, 2, 0.05f, 0.04f, 8);
				ear.ellipsoid(6.5, 3.5, 3.6, 3.2, 2.2, 1.3, ribbon);
				ear.ellipsoid(12.5, 2.5, 3.2, 3.2, 2.2, 1.3, ribbon);
				ear.ellipsoid(9.5, 3, 4.2, 1.5, 1.6, 1.4, (x, y, z) -> 0xFFC22A60);
				ear.sphere(9.5, 0, 4.6, 1.5, (x, y, z) -> y >= 1 ? 0xFFFFE38A : 0xFFD6A12E);
			}
			m.part(HatKit.finishFree(ear), Anchor.HEAD).at(s * 5.0f, 8.0f, 0.2f).rotate(-8, 0, -s * 14)
				.motion((mm, t, move) -> {
					// an occasional quick twitch, and now and then a slow turn to listen
					float cycle = (t + (s > 0 ? 0 : 23)) % 70;
					float tw = cycle < 6 ? (float) Math.sin(cycle / 6 * Math.PI) * 14 : 0;
					float listen = (float) Math.max(0, Math.sin((t + s * 40) * Math.PI / 160)) * 10;
					mm.rotateY((float) Math.toRadians(s * listen));
					mm.rotateZ((float) Math.toRadians(-s * tw));
				});
		}
		return m.icon(-22, 12);
	}

	public static Model vikingHelm() {
		Model m = new Model();
		Voxels v = HatKit.q();
		// Hammered iron in four plates, dimpled and a little darker low down.
		Voxels.Paint iron = (x, y, z) -> {
			int c = mix(0xFF8A929E, 0xFF505862, (float) Math.max(0, Math.min(1, (y - 24) / -10.0 + 0.6 - (y - 24) / 40.0)));
			float dent = HatKit.noise(x, y, z, 4, 11);
			c = shade(c, 0.86f + dent * 0.26f + hash(x, y, z, 12) * 0.05f);
			return hash(x, y, z, 13) > 0.985 ? shade(c, 0.6f) : c;
		};
		int bronze = 0xFFC08A3C;
		Voxels.Paint bronzeP = (x, y, z) -> shade(bronze, 0.88f + HatKit.noise(x, y, z, 3, 14) * 0.24f);
		for (int x = -26; x <= 25; x++)
			for (int y = 26; y <= 48; y++)
				for (int z = -26; z <= 25; z++) {
					double d = Voxels.squircle(x - C, z - C, 3.4), dy = y - 24;
					if (Math.pow(d / 21.8, 2) + Math.pow(dy / 23.6, 2) > 1) continue;
					v.set(x, y, z, iron.at(x, y, z));
				}
		// Bronze straps over the top, front to back and side to side, riveted, with a boss at the crown.
		for (int x = -26; x <= 25; x++)
			for (int y = 26; y <= 49; y++)
				for (int z = -26; z <= 25; z++) {
					if (Math.abs(x - C) > 2.2 && Math.abs(z - C) > 2.2) continue;
					double d = Voxels.squircle(x - C, z - C, 3.4), dy = y - 24;
					if (Math.pow(d / 22.8, 2) + Math.pow(dy / 24.6, 2) > 1) continue;
					v.set(x, y, z, bronzeP.at(x, y, z));
				}
		for (int i = 0; i < 4; i++) {
			double a = i * Math.PI / 2;
			for (int j = 1; j <= 4; j++) {
				double el = j / 5.0 * Math.PI / 2;
				double rx = 23.0 * Math.cos(el), ry = 25.0 * Math.sin(el);
				HatKit.rivet(v, C + Math.sin(a) * rx, 24 + ry, C + Math.cos(a) * rx, 1.2, 0xFFE6C07A);
			}
		}
		v.ellipsoid(C, 48.5, C, 3.6, 2.2, 3.6, (x, y, z) -> shade(0xFFD9A555, y > 49 ? 1.2f : 0.95f));
		// The brow band: bronze, knotwork cut round it between rows of rivets.
		v.squareRing(C, C, 20, 31, 18.6, 22.6, 4, (x, y, z) -> {
			double a = Math.atan2(z - C, x - C);
			double w1 = 25 + 2.6 * Math.sin(a * 14), w2 = 25 - 2.6 * Math.sin(a * 14);
			boolean cut = Math.abs(y - w1) < 0.7 || Math.abs(y - w2) < 0.7;
			int c = bronzeP.at(x, y, z);
			if (y == 20 || y == 31) return shade(c, 1.12f);
			return cut ? shade(c, 0.62f) : c;
		});
		for (int i = 0; i < 20; i++) {
			double a = i / 20.0 * Math.PI * 2;
			double k = 22.8 / Voxels.squircle(Math.cos(a), Math.sin(a), 4);
			HatKit.rivet(v, C + Math.cos(a) * k, 21.6, C + Math.sin(a) * k, 1.0, 0xFFE6C07A);
		}
		// A leather lining showing under the band at the back and sides, its fur edge sticking out.
		v.squareRing(C, C, 16, 20, 17.4, 19.8, 3, (x, y, z) -> z > 6 ? 0 : y <= 17 ? shade(mix(0xFF8A6A4C, 0xFFC9B496, hash(x, y, z, 16)), 0.95f) : HatKit.cloth(0xFF5A3A22, x, y, z, 3, 0.06f, 0.06f, 15));
		// The nose guard, with a ridge down its middle.
		for (int y = 6; y <= 22; y++)
			for (int x = -3; x <= 2; x++) {
				double w = 2.8 - (22 - y) * 0.04;
				if (Math.abs(x - C) > w) continue;
				boolean ridge = Math.abs(x - C) < 0.6;
				for (int z = 19; z <= (ridge ? 22 : 21); z++) v.set(x, y, z, Math.abs(x - C) > w - 0.8 ? bronzeP.at(x, y, z) : iron.at(x, y + 20, z));
			}
		// Horns curving out, up and in: ivory ringed with growth lines, darkening to the tips, each set in a
		// bronze collar and bound with a leather strap.
		for (int side = -1; side <= 1; side += 2) {
			int s = side;
			HatKit.Path horn = t -> new double[] {C + s * (19 + 19 * t - 3.5 * t * t * t), 30 + 8 * t + 22 * t * t, C + 3 - 7 * t + 3 * t * t};
			HatKit.loft(v, horn, (t, a) -> (5.4 * (1 - t) + 0.9) * (1 + 0.06 * Math.sin(t * 46)), 120, (t, a, x, y, z) -> {
				if (t > 0.05 && t < 0.11) return shade(0xFFD9A555, 1.0f + (float) Math.sin(a) * 0.12f);
				if (t >= 0.13 && t < 0.22) return Math.floorMod((int) Math.round(a * 3 + t * 60), 4) < 2 ? 0xFF4A2E1A : 0xFF6E4728;
				int c = mix(0xFFF4EAD2, 0xFF5B4632, (float) Math.pow(t, 1.6));
				if (Math.sin(t * 46) < -0.7) c = shade(c, 0.86f);
				return shade(c, 0.95f + hash(x, y, z, 17) * 0.08f);
			});
		}
		m.part(HatKit.finish(v), Anchor.HEAD);
		return m.icon(-26, 12);
	}

	public static Model stellarHeadset() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int shellC = 0xFF3D3568, cushion = 0xFF1B1A28;
		Voxels.Paint shell = (x, y, z) -> shade(shellC, 0.94f + HatKit.noise(x, y, z, 6, 1) * 0.1f);
		// The band: a glossy shell over a stitched leather cushion.
		for (int x = -24; x <= 23; x++)
			for (int y = 14; y <= 44; y++)
				for (int z = -7; z <= 4; z++) {
					double d = Voxels.squircle(x - C, y - 12, 3);
					if (d < 18.6 || d > 21.6) continue;
					boolean pad = d < 19.8 && y > 28;
					int c;
					if (pad) c = z == -2 && Math.floorMod(x, 3) == 0 ? 0xFF4A4760 : HatKit.cloth(cushion, x, y, z, 2, 0.05f, 0.06f, 2);
					else c = d > 21 && (z == -2 || z == -1) ? shade(shellC, 1.45f) : shell.at(x, y, z);
					v.set(x, y, z, c);
				}
		for (int side = -1; side <= 1; side += 2) {
			int s = side;
			double cx = C + s * 21;
			// Silver sliders down to the cups, notched to show how far they're pulled out.
			for (int y = 14; y <= 26; y++)
				for (int z = -4; z <= 1; z++)
					for (int k = 0; k <= 1; k++) {
						int x = (int) Math.round(C + s * (21.4 + k));
						v.set(x, y, z, Math.floorMod(y, 3) == 0 && k == 1 ? 0xFF7D8494 : shade(0xFFC4CAD6, 0.92f + (z + 4) * 0.025f));
					}
			// The ear cup: a puffy leather cushion against the head, a rounded shell, a dark face plate.
			for (int x = -30; x <= 29; x++) {
				double dxs = (x - cx) * s;
				if (dxs < -1.5 || dxs > 6) continue;
				for (int y = 2; y <= 28; y++)
					for (int z = -14; z <= 13; z++) {
						double d = Math.hypot(y - 15, z - C);
						int c;
						if (dxs < 1.5) {
							double puff = 10 - Math.pow(Math.abs(dxs - 0.2) / 1.7, 2) * 2.2;
							if (d > puff || d < 4) continue;
							c = Math.abs(d - 7.8) < 0.5 ? 0xFF34324A : HatKit.cloth(cushion, x, y, z, 2, 0.05f, 0.07f, 3);
						} else {
							double r = 10.2 - Math.max(0, dxs - 3.6) * Math.max(0, dxs - 3.6) * 0.9;
							if (d > r) continue;
							c = dxs > 5 && d < 7.6 ? shade(0xFF15141F, 0.95f + hash(x, y, z, 4) * 0.08f) : shell.at(x, y, z);
							if (dxs > 5 && HatKit.sparkle4(y - 15, z - C, 4.2)) c = glow(0xFFF2EEFF);
						}
						v.set(x, y, z, c);
					}
			}
		}
		// The microphone: a bendy boom from the left cup, ridged along its length, with a foam tip.
		HatKit.loft(v, HatKit.spline(new double[] {C + 22, 9, 3}, new double[] {C + 21, 4, 11}, new double[] {C + 17, 2, 18}, new double[] {C + 12, 3, 22}),
			(t, a) -> 1.3 * (Math.sin(t * 70) > 0.3 ? 1.18 : 1), 90, (t, a, x, y, z) -> shade(0xFF2A2840, Math.sin(t * 70) > 0.3 ? 1.15f : 0.95f));
		v.sphere(C + 11, 3, 23, 3.2, (x, y, z) -> shade(0xFF34333E, 0.8f + hash(x, y, z, 5) * 0.4f));
		m.part(HatKit.finish(v), Anchor.HEAD);
		// The glowing rings turn slowly, running the Stellar colours round the cups.
		for (int side = -1; side <= 1; side += 2) {
			Voxels ring = HatKit.q();
			for (int y = -9; y <= 8; y++)
				for (int z = -9; z <= 8; z++) {
					double d = Math.hypot(y + 0.5, z + 0.5);
					if (d < 5.6 || d > 7.4) continue;
					float t = (float) ((Math.atan2(y + 0.5, z + 0.5) / Math.PI + 1) / 2);
					int c = glow(mix(0xFF8B5CF6, 0xFF22D3EE, (float) (0.5 - 0.5 * Math.cos(t * Math.PI * 2))));
					ring.set(0, y, z, c);
				}
			float px = side * (21 + 5.6f) * HatKit.RES + (side < 0 ? -0.25f : 0);
			m.part(ring, Anchor.HEAD).at(px, 15.5f * HatKit.RES, 0).motion((mm, t, move) -> mm.rotateX((float) Math.toRadians(t * 2.4f)));
		}
		// The mic's live light blinks.
		Voxels led = HatKit.q();
		led.box(0, 0, 0, 1, 1, 0, glow(0xFFFF5A6E));
		m.part(led, Anchor.HEAD).at(-0.15f + (float) (C + 10.5) * HatKit.RES, 3.6f * HatKit.RES, 26 * HatKit.RES).motion((mm, t, move) -> mm.scale((t % 30) < 18 ? 1f : 0.001f));
		return m.icon(-40, 10);
	}

	/** Lizard head poses, {tick, ease, yaw, pitch (nose down)}: quick jerks, then stillness. */
	private static final float[][] LIZARD_HEAD = {
		{0, 4, 0, 0},
		{28, 3, 20, -4},
		{62, 4, 20, 5},
		{82, 3, -12, -2},
		{118, 3, -26, 1},
		{140, 4, 0, -7},
		{176, 3, 9, 3},
		{204, 3, -8, 0},
		{226, 4, 0, 0},
	};
	/** Tongue flicks, {start, length}. */
	private static final float[][] LIZARD_TONGUE = {{48, 10}, {150, 8}, {160, 9}};

	/** Green scales: staggered light and dark rows, darker bands across the back, pale spots down the spine. */
	static int lizardScales(int x, int y, int z) {
		int green = 0xFF3FAE4A;
		float n = hash(x, y, z, 31);
		boolean dark = Math.floorMod(x + (Math.floorMod(z, 2) == 0 ? 0 : 1), 2) == 0;
		int c = green;
		if (y <= 16) c = mix(green, 0xFFB9DB6E, 0.6f); // the paler belly edge
		else if (y >= 18 && Math.floorMod(z, 5) == 0) c = shade(green, 0.74f);
		if (y >= 19 && (x == -1 || x == 0) && Math.floorMod(z, 3) == 0) c = 0xFFD5E65C;
		return shade(c, (dark ? 0.9f : 1.04f) + (n - 0.5f) * 0.08f);
	}

	public static Model lizard() {
		// Everything lies on the head (y 16 up); the lizard faces forward with its head over your brow.
		Voxels body = new Voxels();
		Voxels.Paint scales = Hats::lizardScales;
		Voxels.Paint onTop = (x, y, z) -> y < 16 ? 0 : lizardScales(x, y, z);
		body.ellipsoid(C, 17.6, -0.8, 3.0, 2.2, 5.6, onTop);
		body.ellipsoid(C, 18.0, 3.6, 2.3, 1.8, 2.0, onTop);
		// Legs splayed out to the sides, elbows up, toes spread on the head.
		int pad = 0xFF97D86E;
		for (int side = -1; side <= 1; side += 2) {
			for (int leg = 0; leg < 2; leg++) {
				double z0 = leg == 0 ? 2.4 : -4.6;
				double ex = C + side * 4.6, ey = 18.4, ez = z0 + (leg == 0 ? 1.0 : -1.0);
				double fx = C + side * 5.5, fy = 16.4, fz = z0 + (leg == 0 ? 2.4 : 1.4);
				body.tube(C + side * 1.9, 17.6, z0, ex, ey, ez, 1.0, 0.8, scales);
				body.tube(ex, ey, ez, fx, fy, fz, 0.8, 0.7, scales);
				// Five toes fanning forward and out.
				for (int k = 0; k < 5; k++) {
					double a = Math.toRadians(-45 + k * 30);
					double tx = fx + side * Math.sin(a) * 1.6;
					double tz = fz + Math.cos(a) * 1.6;
					body.tube(fx, 16.2, fz, tx, 16.0, tz, 0.5, 0.45, scales);
					body.set((int) Math.round(tx), 16, (int) Math.round(tz), pad);
				}
			}
		}
		// The tail: along the top, round the back edge of the head, then down the back, ending in a curl.
		// It's one curve; the part that hangs down the back is its own piece so it can sway.
		int samples = 200;
		double[][] curve = new double[samples + 1][];
		double[] radius = new double[samples + 1];
		double l1 = 3.6, l2 = Math.PI / 2 * 1.25, l3 = 9.5, l4 = 10.0, total = l1 + l2 + l3 + l4;
		for (int i = 0; i <= samples; i++) {
			double s = total * i / samples;
			double x, y, z;
			if (s < l1) {
				double u = s / l1;
				x = C;
				y = 16.9 - 0.15 * u;
				z = -5.2 - 3.3 * u;
			} else if (s < l1 + l2) {
				double a = (s - l1) / 1.25;
				x = C;
				y = 15.5 + 1.25 * Math.cos(a);
				z = -8.5 - 1.25 * Math.sin(a);
			} else if (s < l1 + l2 + l3) {
				double u = (s - l1 - l2) / l3;
				x = C + 0.8 * u * u;
				y = 15.5 - l3 * u;
				z = -9.75;
			} else {
				// A curl that winds up and inward, shrinking as it goes.
				double u = (s - l1 - l2 - l3) / l4;
				double r = 2.0 - 1.1 * u;
				double a = Math.PI + u * Math.PI * 2.1;
				x = C + 0.8 + 2.0 + r * Math.cos(a);
				y = 6.0 + r * Math.sin(a);
				z = -9.75;
			}
			curve[i] = new double[] {x, y, z};
			radius[i] = Math.max(0.42, 1.45 - 1.05 * (s / total));
		}
		int hang = (int) Math.round(samples * (l1 + l2) / total);
		Voxels tail = new Voxels();
		Voxels.SweepPaint tailPaint = (t, x, y, z) -> {
			int c = lizardScales(x, y, z);
			// Darker rings along the tail.
			return Math.floorMod((int) Math.floor(t * 40), 4) == 0 ? shade(c, 0.78f) : c;
		};
		body.sweep(t -> curve[(int) Math.round(t * hang)], t -> radius[(int) Math.round(t * hang)], hang, (t, x, y, z) -> tailPaint.at(t * hang / samples, x, y, z));
		tail.sweep(t -> curve[hang + (int) Math.round(t * (samples - hang))], t -> radius[hang + (int) Math.round(t * (samples - hang))], samples - hang,
			(t, x, y, z) -> tailPaint.at((hang + t * (samples - hang)) / samples, x, y, z));

		// Head: a blunt wedge with bulging golden eyes, a mouth line and nostrils.
		Voxels head = new Voxels();
		head.ellipsoid(C, 18.2, 6.6, 2.6, 1.85, 3.0, onTop);
		head.ellipsoid(C, 17.8, 9.3, 1.8, 1.3, 1.8, onTop);
		for (int s = -1; s <= 1; s += 2) {
			double ex = C + s * 2.2, ey = 19.0, ez = 7.0;
			int ss = s;
			head.sphere(ex, ey, ez, 1.5, (x, y, z) -> {
				boolean outer = (x - ex) * ss >= 0.1;
				if (outer && z == 8 && y == 19) return 0xFFFFFFFF; // a glint in the big dark pupil
				if (outer && z >= 7 && y <= 19 && y >= 18) return 0xFF0E0C08;
				return shade(0xFFE8B42E, 0.95f + hash(x, y, z, 32) * 0.1f);
			});
			for (int z = 7; z <= 10; z++) {
				Integer x = ShoulderPets.side(head, s, 17, z);
				if (x != null) head.set(x, 17, z, 0xFF1F5A2C);
			}
		}
		head.paint(-1, 18, 10, 0xFF2A6A34);
		head.paint(0, 18, 10, 0xFF2A6A34);

		// Tongue: forked and pink; tucked away (squashed flat in the mouth) between flicks.
		Voxels tongue = new Voxels();
		tongue.tube(C, 17.2, 10.2, C, 17.2, 13.2, 0.75, 0.75, (x, y, z) -> 0xFFE8507A);
		tongue.set(-2, 17, 14, 0xFFC9305C);
		tongue.set(1, 17, 14, 0xFFC9305C);

		Model m = new Model();
		Model.Motion look = (mm, t, move) -> ShoulderPets.turn(mm, 0, 9.0f, 1.85f, ShoulderPets.key(LIZARD_HEAD, t, 0), ShoulderPets.key(LIZARD_HEAD, t, 1), 0);
		m.part(body, Anchor.HEAD);
		m.part(tail, Anchor.HEAD).motion((mm, t, move) -> {
			float a = (float) (Math.sin(t * Math.PI * 2 / 80) * 7 + Math.sin(t * Math.PI * 2 / 48) * 3);
			ShoulderPets.turn(mm, 0, 8.0f, -4.6f, 0, 0, a);
		});
		m.part(head, Anchor.HEAD).motion(look);
		m.part(tongue, Anchor.HEAD).motion((mm, t, move) -> {
			look.apply(mm, t, move);
			float out = 0;
			for (float[] f : LIZARD_TONGUE) {
				float u = ShoulderPets.window(t, f[0], f[1]);
				if (u >= 0) out = (float) Math.pow(Math.sin(Math.PI * u), 0.6);
			}
			mm.translate(0, 8.85f, 5.3f).rotateY((float) Math.toRadians(Math.sin(t * 2.6) * 8 * out)).scale(out > 0 ? 1 : 0.001f, 1, Math.max(0.001f, out)).translate(0, -8.85f, -5.3f);
		});
		return m.icon(-145, 40);
	}
}
