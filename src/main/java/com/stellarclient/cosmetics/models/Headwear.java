package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.models.Hats.C;
import static com.stellarclient.cosmetics.voxel.Voxels.glass;
import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Model.Anchor;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * More hats (see {@link Hats} for the frame: half-pixel voxels, the head fills x -8..7, y 0..15, z -8..7, its
 * outer skin layer one voxel more, so hats start at y = 16 and hug radius 9).
 */
public final class Headwear {
	private Headwear() {
	}

	/** Distance from (px, pz) to the line through a and b, positive on the inside of a triangle wound a-b-c. */
	private static double edge(double px, double pz, double ax, double az, double bx, double bz) {
		double dx = bx - ax, dz = bz - az;
		return ((px - ax) * dz - (pz - az) * dx) / Math.hypot(dx, dz);
	}

	/** A captain's tricorn: black felt, the brim turned up on three sides with gold braid, a skull on the front and a red plume. */
	public static Model pirateTricorn() {
		Voxels v = new Voxels();
		int felt = 0xFF23212B, gold = 0xFFE7B93F;
		// The brim is a triangle: a flat side across the front, a point at the back. Each side is turned up
		// against the crown, most in its middle; the three points stay flat.
		double[][] tri = {{0, -19.5}, {-19, 10.2}, {19, 10.2}};
		for (int x = -21; x <= 20; x++)
			for (int z = -21; z <= 12; z++) {
				double px = x - C, pz = z - C;
				double e0 = edge(px, pz, tri[0][0], tri[0][1], tri[1][0], tri[1][1]);
				double e1 = edge(px, pz, tri[1][0], tri[1][1], tri[2][0], tri[2][1]);
				double e2 = edge(px, pz, tri[2][0], tri[2][1], tri[0][0], tri[0][1]);
				double lo = Math.min(e0, Math.min(e1, e2));
				if (lo < 0) continue;
				double hi = Math.max(e0, Math.max(e1, e2));
				double mid = e0 + e1 + e2 - lo - hi;
				// round the points off
				if (Math.hypot(px, pz) > 17.6) continue;
				double side = Math.max(0, Math.min(1, (mid - lo) / 7.0));
				boolean front = lo == e1;
				double arch = front ? 1 - 0.22 * Math.pow(Math.abs(px) / 12.0, 2) : 1;
				double up = (front ? 11.5 * arch : 7.5) * Math.pow(Math.max(0, 1 - lo / 5.2), 1.25) * side;
				int top = 16 + (int) Math.round(up);
				int bottom = Math.max(16, top - 1 - (int) Math.round(up * 0.5));
				for (int y = bottom; y <= top; y++) {
					boolean braid = lo < 1.3 && y >= top - 1;
					int c = braid ? shade(gold, (Math.floorMod(x + z + y, 3) == 0 ? 0.82f : 1.0f) + hash(x, y, z, 4) * 0.08f)
						: shade(felt, 0.9f + hash(x, y, z, 1) * 0.16f + (y == top ? 0.1f : 0));
					v.set(x, y, z, c);
				}
			}
		// Low rounded crown with a dark red band.
		v.ellipsoid(C, 16, C, 8.9, 8.2, 8.9, (x, y, z) -> {
			if (y < 16) return 0;
			if (y <= 18) return shade(0xFF7A1422, 0.9f + hash(x, y, z, 2) * 0.14f);
			double a = Math.atan2(z - C, x - C);
			return shade(felt, (float) (0.95 + Math.pow(Math.max(0, Math.cos(a - 2.0)), 6) * 0.35 + hash(x, y, z, 3) * 0.12));
		});
		// Skull and crossbones on the turned-up front.
		String[] skull = {
			"B.......B",
			".B.WWW.B.",
			"..WWWWW..",
			"..WKWKW..",
			"..WWKWW..",
			".B.WWW.B.",
			"B..W.W..B",
		};
		for (int r = 0; r < skull.length; r++)
			for (int c = 0; c < skull[r].length(); c++) {
				char ch = skull[r].charAt(c);
				if (ch == '.') continue;
				Hats.frontPaint(v, c - 5, 23 - r, ch == 'K' ? 0xFF14131A : ch == 'B' ? 0xFFD9D4C6 : 0xFFF6F3EA);
			}
		// A red plume tucked into the band on the right, sweeping up and back.
		v.sweep(t -> new double[] {-8.5 - 5.5 * Math.sin(t * 1.5), 18 + 16 * Math.sin(t * 1.9) * 0.82, 1.5 - 15 * t * t - 3 * t},
			t -> 0.9 + 2.5 * Math.sin(Math.PI * Math.pow(t, 0.75)), 90,
			(t, x, y, z) -> {
				if (t < 0.12) return shade(0xFFF1E6D0, 0.95f); // the quill
				// ragged barbs: skip a few voxels at the edge
				if (hash(x, y, z, 9) > 0.86) return 0;
				return shade(mix(0xFFB3122A, 0xFFFF5A4A, (float) Math.pow(t, 1.5)), 0.84f + hash(x, y, z, 8) * 0.3f);
			});
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-24, 14);
	}

	/** A tan cowboy hat: a creased crown, a brim that curls up at the sides, a tooled band with silver conchos. */
	public static Model cowboyHat() {
		Voxels v = new Voxels();
		int tan = 0xFFB98A52, dark = 0xFF5B3A22;
		Voxels.Paint suede = (x, y, z) -> {
			double a = Math.atan2(z - C, x - C);
			double sheen = Math.pow(Math.max(0, Math.cos(a - 2.0)), 4) * 0.16;
			return shade(tan, (float) (0.9 + sheen + hash(x, y, z, 1) * 0.12));
		};
		// Brim: a wide oval, curled up at the sides, dipping a little front and back.
		for (int x = -20; x <= 19; x++)
			for (int z = -17; z <= 16; z++) {
				double sx = (x - C) / 18.6, sz = (z - C) / 15.6;
				double d = Math.hypot(sx, sz);
				if (d > 1) continue;
				double curl = 5.6 * Math.pow(Math.abs(sx), 2.8) - 1.2 * sz * sz * (1 - Math.abs(sx));
				int y = 16 + (int) Math.round(curl);
				int thick = Math.abs(sx) > 0.75 ? 2 : 1;
				for (int k = 0; k < thick; k++) {
					boolean rim = d > 0.93;
					boolean stitch = d > 0.8 && d < 0.86 && Math.floorMod((int) Math.round(Math.atan2(sz, sx) * 16), 2) == 0;
					v.set(x, y - k, z, rim ? shade(dark, 0.95f + hash(x, y, z, 2) * 0.12f) : stitch ? shade(tan, 1.22f) : shade(suede.at(x, y, z), k == 0 ? 1f : 0.82f));
				}
			}
		// Crown: tall, narrowing a little, rounded at the shoulders, with a soft crease along the top and a
		// dent each side of the front.
		for (int y = 17; y <= 30; y++) {
			double f = (y - 17) / 13.0;
			for (int x = -11; x <= 10; x++)
				for (int z = -11; z <= 10; z++) {
					double px = x - C, pz = z - C;
					double r = 9.1 - 1.0 * f;
					double d = Math.hypot(px, pz * 0.94);
					// the dents: two shallow scoops in the upper front
					double dent = 1.5 * f * f * Math.exp(-(Math.pow(Math.abs(px) - 4.6, 2) + Math.pow(pz - 6.5, 2)) / 9.0);
					if (d > r - dent) continue;
					double edge = d / r;
					double top = 29.4 - 1.9 * Math.exp(-(px * px) / 12.0) * (0.55 + 0.45 * Math.min(1, (pz + 9) / 18.0)) - 3.2 * Math.pow(edge, 3.2);
					if (y > top) continue;
					v.set(x, y, z, shade(suede.at(x, y, z), y > top - 1 ? 1.08f : 1f));
				}
		}
		// Leather band, tooled with a zigzag, and silver conchos round it with a turquoise one in front.
		v.recolor((x, y, z, c) -> y >= 18 && y <= 20 && Math.hypot(x - C, z - C) > 7.2 && Math.hypot(x - C, z - C) < 10 && (c >>> 24) == 0xFF && y < 21,
			(x, y, z) -> {
				int a = (int) Math.round(Math.atan2(z - C, x - C) * 9);
				boolean zig = y == 19 && Math.floorMod(a, 2) == 0;
				return shade(zig ? 0xFF8A5A30 : dark, 0.9f + hash(x, y, z, 3) * 0.14f);
			});
		for (int i = 0; i < 8; i++) {
			double a = i / 8.0 * Math.PI * 2 + Math.PI / 2;
			int x = (int) Math.round(C + Math.cos(a) * 9.0), z = (int) Math.round(C + Math.sin(a) * 8.9);
			boolean front = i == 0;
			v.set(x, 19, z, front ? 0xFF2EC4B6 : 0xFFE3E8EE);
			if (front) {
				for (int[] d : new int[][] {{-1, 0}, {1, 0}, {0, 1}, {0, -1}}) v.set(x + d[0], 19 + d[1], z + 1, 0xFFE3E8EE);
				v.set(x, 19, z + 1, 0xFF2EC4B6);
			}
		}
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-30, 16);
	}

	/** A chef's toque: a pleated band and a tall puffed top that flops to one side. */
	public static Model chefHat() {
		Voxels v = new Voxels();
		int white = 0xFFF7F6F2, fold = 0xFFCDD3E0;
		// The puff: eight soft pleats rising straight from the band, billowing out, then gathered into a
		// rounded top that slumps to the wearer's right.
		for (int y = 21; y <= 40; y++) {
			double f = (y - 21) / 19.0;
			double belly = 9.4 + 4.4 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.1 + f * 0.75)), 0.8);
			double lean = -2.6 * f * f, back = -1.0 * f * f;
			double cap = f > 0.7 ? Math.sqrt(Math.max(0, 1 - Math.pow((f - 0.7) / 0.3, 2.0))) : 1;
			for (int x = -18; x <= 16; x++)
				for (int z = -18; z <= 16; z++) {
					double px = x - C - lean, pz = z - C - back;
					double a = Math.atan2(pz, px);
					double pleat = Math.cos(a * 8);
					double depth = 0.085 * Math.min(1, f * 4) * (0.5 + 0.5 * cap);
					double d = Math.hypot(px, pz) / (1 + depth * pleat);
					double top = belly * (0.25 + 0.75 * cap);
					if (d > top) continue;
					// the valleys between pleats fall into a cool shadow
					float valley = (float) Math.max(0, -pleat - 0.35) * 1.1f * (float) Math.min(1, f * 4);
					int c = mix(white, fold, d > top - 2.2 ? valley : 0);
					v.set(x, y, z, shade(c, 0.97f + hash(x, y, z, 1) * 0.04f));
				}
		}
		// The band: stiff, with fine vertical pleats and a stitched top edge.
		v.squareRing(C, C, 16, 22, 0, 9.6, 3.2, (x, y, z) -> {
			double d = Voxels.squircle(x - C, z - C, 3.2);
			if (d < 8) return y >= 21 ? shade(white, 0.92f) : 0;
			int a = (int) Math.floor((Math.atan2(z - C, x - C) + Math.PI) * 11);
			boolean pleat = Math.floorMod(a, 2) == 0;
			if (y == 22) return shade(fold, 0.96f);
			return shade(pleat ? white : mix(white, fold, 0.55f), 0.96f + hash(x, y, z, 2) * 0.05f);
		});
		// A little embroidered whisk-and-spoon badge would be too small to read: a gold star pin instead.
		for (int[] p : new int[][] {{0, 0}, {-1, 0}, {1, 0}, {0, 1}, {0, -1}}) Hats.frontPaint(v, -1 + p[0], 19 + p[1], 0xFFF0B429);
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-28, 14);
	}

	/** A traffic cone worn as a hat, a little askew: reflective bands, a square foot, scuffs from the road. */
	public static Model trafficCone() {
		Voxels v = new Voxels();
		int orange = 0xFFF2681C;
		// The square rubber foot with rounded corners.
		for (int x = -13; x <= 12; x++)
			for (int z = -13; z <= 12; z++) {
				double d = Voxels.squircle(x - C, z - C, 6);
				if (d > 12.6) continue;
				for (int y = 16; y <= 17; y++) v.set(x, y, z, shade(y == 17 && d < 11.6 ? 0xFFD9591A : 0xFF2B2B30, 0.9f + hash(x, y, z, 1) * 0.14f));
			}
		// The cone, hollow at the tip.
		int tall = 30;
		for (int y = 18; y <= 18 + tall; y++) {
			double f = (y - 18) / (double) tall;
			double r = 9.3 - 6.9 * f;
			for (int x = -11; x <= 10; x++)
				for (int z = -11; z <= 10; z++) {
					double d = Math.hypot(x - C, z - C);
					if (d > r) continue;
					if (f > 0.93 && d < r - 1.1) continue; // the open top
					boolean band = (f > 0.36 && f < 0.52) || (f > 0.66 && f < 0.76);
					double a = Math.atan2(z - C, x - C);
					double light = 0.9 + 0.16 * Math.pow(Math.max(0, Math.cos(a - 2.1)), 3);
					int c;
					if (band) {
						// reflective tape: silver-white with a faint glittering weave
						c = shade(0xFFF4F6F8, (float) (light * (Math.floorMod(x + y + z, 2) == 0 ? 0.93 : 1.02)));
					} else {
						c = shade(orange, (float) (light + hash(x, y, z, 2) * 0.08));
						// scuffs and road dirt near the bottom
						if (hash(x / 2, y / 3, z / 2, 5) > 0.95 - 0.12 * (1 - f)) c = mix(c, 0xFF6B3A1E, 0.38f);
					}
					v.set(x, y, z, c);
				}
		}
		// the dark inside of the open top
		v.recolor((x, y, z, c) -> y >= 18 + tall - 2 && Math.hypot(x - C, z - C) < 1.3, (x, y, z) -> 0xFF4A1C08);
		Model m = new Model();
		m.part(v, Anchor.HEAD).at(0, 8, 0).rotate(-4, 0, -6).at(0, -8, 0);
		return m.icon(-28, 14);
	}

	/** A panelled beanie in four colours with a propeller on top that spins, faster as you run. */
	public static Model propellerCap() {
		Model m = new Model();
		Voxels v = new Voxels();
		int[] panel = {0xFFE5383B, 0xFFFFC53D, 0xFF2D7DD2, 0xFF3FB950};
		// Dome of six panels with stitched seams.
		v.ellipsoid(C, 13, C, 10.4, 11.0, 10.4, (x, y, z) -> {
			if (y < 14 || y < 17 && Voxels.squircle(x - C, z - C, 5) < 9.2) return 0;
			double a = Math.atan2(z - C, x - C) + Math.PI + Math.PI / 6;
			double seg = a / (Math.PI / 3);
			int i = (int) Math.floor(seg);
			double edge = Math.abs(seg - i - 0.5);
			if (edge > 0.45 && y < 23) return shade(0xFFF4F1E8, 0.95f);
			return shade(panel[Math.floorMod(i, 4)], 0.9f + hash(x, y, z, 1) * 0.12f + (y > 21 ? 0.06f : 0));
		});
		// A rolled rim and a short red peak in front.
		v.squareRing(C, C, 13, 14, 9.2, 10.9, 3.4, (x, y, z) -> shade(0xFF1F4E8C, 0.9f + hash(x, y, z, 2) * 0.14f));
		for (int x = -9; x <= 8; x++)
			for (int z = 9; z <= 17; z++) {
				double d = Math.hypot((x - C) / 8.8, (z - 8.5) / 8.0);
				if (d > 1) continue;
				v.set(x, 13, z, shade(0xFFE5383B, (d > 0.86 ? 0.8f : 0.95f) + hash(x, 13, z, 3) * 0.1f));
				if (d < 0.86) v.set(x, 12, z, shade(0xFF2F8F47, 0.9f));
			}
		// Button, and the stalk the propeller turns on.
		v.ellipsoid(C, 24, C, 2.2, 1.2, 2.2, (x, y, z) -> shade(0xFFFFC53D, 0.95f + hash(x, y, z, 4) * 0.08f));
		v.box(-1, 25, -1, 0, 28, 0, (x, y, z) -> shade(0xFFC9CED6, y == 28 ? 1.1f : 0.92f));
		m.part(v, Anchor.HEAD);
		// The propeller: two twisted blades and a red hub, in its own frame so it spins about the stalk.
		Voxels p = new Voxels();
		for (int x = -12; x <= 11; x++) {
			double px = x + 0.5;
			double w = 2.6 * Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(px) / 12.0, 2.4))) + 0.4;
			for (int z = -3; z <= 2; z++) {
				double pz = z + 0.5;
				if (Math.abs(pz) > w) continue;
				// each blade is pitched: its leading edge sits a voxel higher
				int y = (px > 0 ? pz > 0.6 : pz < -0.6) ? 1 : 0;
				int c = px > 0 ? 0xFFFFC53D : 0xFF2D7DD2;
				if (Math.abs(px) > 9.5) c = 0xFFF4F1E8;
				p.set(x, y, z, shade(c, 0.92f + hash(x, y, z, 5) * 0.1f));
			}
		}
		p.ellipsoid(C, 0.5, C, 1.7, 1.5, 1.7, (x, y, z) -> shade(0xFFE5383B, 1.0f + (y > 0 ? 0.12f : 0)));
		m.part(p, Anchor.HEAD).at(0, 14.5f, 0).sway((mm, pose) -> mm.rotateY(pose.phase * 1.5f));
		return m.icon(-28, 18).iconTime(3);
	}

	/** A red toadstool cap pulled down over the head: white warts, cream gills underneath, two little mushrooms sprouting from it. */
	public static Model mushroomCap() {
		Voxels v = new Voxels();
		int red = 0xFFD2342A, cream = 0xFFF3E6C8;
		double rx = 15.5, ry = 11.5;
		// The cap: a dome that curls in at the rim, hollow where the head goes.
		for (int x = -17; x <= 16; x++)
			for (int z = -17; z <= 16; z++)
				for (int y = 12; y <= 27; y++) {
					double d = Math.hypot(x - C, z - C);
					double dy = (y - 15.0) / ry;
					double shellOut = Math.hypot(d / rx, dy);
					if (shellOut > 1 || y < 13) continue;
					double inner = Math.hypot(d / (rx - 2.2), (y - 15.0) / (ry - 2.6));
					boolean overHead = Voxels.squircle(x - C, z - C, 5) < 9.3 && y < 17;
					if (overHead) continue;
					if (inner < 1 && y < 17) {
						// under the cap: gills fanning out from the head
						if (y != 16 && y != 15) continue;
						if (y == 15 && d < rx - 4) continue;
						int a = (int) Math.floor((Math.atan2(z - C, x - C) + Math.PI) * 14);
						v.set(x, y, z, shade(Math.floorMod(a, 2) == 0 ? cream : 0xFFD9C39A, 0.92f + hash(x, y, z, 2) * 0.08f));
						continue;
					}
					if (inner < 1) continue;
					double a = Math.atan2(z - C, x - C);
					double sheen = Math.pow(Math.max(0, Math.cos(a - 2.0)), 3) * Math.max(0, dy) * 0.22;
					int c = shade(mix(red, 0xFF9E1F1F, (float) Math.pow(1 - Math.max(0, dy), 2.5)), (float) (0.94 + sheen + hash(x, y, z, 1) * 0.08));
					if (y == 13) c = shade(cream, 0.96f); // the pale lip of the rim
					v.set(x, y, z, c);
				}
		// Warts: raised white patches of different sizes scattered over the top.
		double[][] warts = {{0.2, 1.0, 2.6}, {1.6, 0.62, 2.2}, {2.9, 0.86, 1.6}, {4.1, 0.55, 2.6}, {5.3, 0.9, 1.9}, {0.9, 0.36, 1.9}, {2.3, 0.3, 1.5},
			{3.4, 0.33, 2.0}, {4.8, 0.22, 1.7}, {5.9, 0.42, 2.3}, {1.2, 0.16, 1.4}, {3.9, 0.12, 1.3}, {0.1, 0.6, 1.4}, {5.6, 0.68, 1.3}, {2.2, 0.95, 1.3}};
		for (double[] w : warts) {
			// place by angle and height on the dome
			double h = w[1], ang = w[0];
			double r = rx * Math.sqrt(Math.max(0, 1 - h * h)) * 0.98;
			double wx = C + Math.cos(ang) * r, wz = C + Math.sin(ang) * r, wy = 15 + ry * h * 0.98;
			v.ellipsoid(wx, wy, wz, w[2], w[2] * 0.8, w[2], (x, y, z) -> shade(0xFFFBF7EE, 0.93f + hash(x, y, z, 3) * 0.08f));
		}
		// Two baby mushrooms on the wearer's left.
		for (double[] b : new double[][] {{9.5, 24.5, -3, 2.9, 5}, {12.5, 21.5, 1.5, 2.1, 3.5}}) {
			double tilt = 0.35;
			v.tube(b[0] - 1.5, b[1] - 3, b[2], b[0] + b[4] * tilt, b[1] + b[4], b[2], 1.0, 0.8, (x, y, z) -> shade(cream, 0.9f + hash(x, y, z, 6) * 0.1f));
			double cx = b[0] + b[4] * tilt + 0.3, cy = b[1] + b[4] + 0.4;
			v.ellipsoid(cx, cy, b[2], b[3], b[3] * 0.72, b[3], (x, y, z) -> {
				if (y < cy - 0.4) return 0;
				return hash(x, y, z, 7) > 0.8 ? 0xFFFBF7EE : shade(0xFFE0483A, 0.92f + hash(x, y, z, 8) * 0.1f);
			});
		}
		Model m = new Model();
		m.part(v, Anchor.HEAD);
		return m.icon(-30, 10);
	}

	/**
	 * A space helmet: a white shell with a wide tinted visor you can see through, a gold glare strip, side
	 * lamps, a Stellar stripe over the top and an antenna with a blinking light.
	 */
	public static Model astronautHelmet() {
		Model m = new Model();
		Voxels v = new Voxels();
		int white = 0xFFEDEFF3;
		double R = 11.6;
		for (int x = -13; x <= 12; x++)
			for (int y = -1; y <= 20; y++)
				for (int z = -13; z <= 12; z++) {
					double px = x - C, py = y - 8.0, pz = z - C;
					double d = Math.pow(Math.pow(Math.abs(px) / R, 3.4) + Math.pow(Math.abs(py) / 11.6, 3.4) + Math.pow(Math.abs(pz) / R, 3.4), 1 / 3.4);
					if (d > 1) continue;
					double in = Math.pow(Math.pow(Math.abs(px) / (R - 1.7), 3.4) + Math.pow(Math.abs(py) / 9.9, 3.4) + Math.pow(Math.abs(pz) / (R - 1.7), 3.4), 1 / 3.4);
					if (in < 1 || y < 0) continue;
					// the visor: a wide rounded window across the front and round onto the sides
					double vy = (y - 8.0) / 5.6;
					boolean window = pz > 2.5 && Math.abs(vy) < 1 && Math.pow(Math.abs(px) / 10.6, 4) + Math.pow(Math.abs(vy), 4) < 1.25 && pz > 9.4 - 9.0 * (1 - Math.pow(Math.abs(vy), 3));
					if (window && pz > 7.2) {
						boolean frame = false;
						// tinted glass, darker at the top, with a pale glare streak
						float fy = (float) ((vy + 1) / 2);
						int tint = mix(0xFF2B3F7A, 0xFF120F2E, fy);
						boolean glare = Math.abs((px + 5.5) + (y - 8) * 0.9) < 1.1 && vy > -0.6 && vy < 0.75;
						v.set(x, y, z, frame ? 0 : glare ? glass(0xFFE9F1FF, 0x9A) : glass(tint, 0x86));
						continue;
					}
					double a = Math.atan2(pz, px);
					double sheen = Math.pow(Math.max(0, Math.cos(a - 2.1)), 4) * 0.08 + (py > 6 ? 0.04 : 0);
					int c = shade(white, (float) (0.9 + sheen + hash(x, y, z, 1) * 0.06));
					// the Stellar stripe: purple to cyan, over the top from front to back
					if (Math.abs(px + 0.0) < 2.4 && py > 5.2) c = shade(mix(0xFF8B5CF6, 0xFF22D3EE, (float) ((pz + R) / (2 * R))), 0.95f + hash(x, y, z, 2) * 0.08f);
					// the neck ring
					if (y <= 1) c = shade(0xFF8E97A6, 0.86f + hash(x, y, z, 3) * 0.14f + (y == 1 ? 0.12f : 0));
					v.set(x, y, z, c);
				}
		// A dark gasket round the visor, so the glass reads as set into the shell.
		v.recolor((x, y, z, c) -> {
			if ((c >>> 24) != 0xFF || y <= 1) return false;
			for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}}) {
				int n = v.get(x + d[0], y + d[1], z + d[2]);
				if (n != 0 && (n >>> 24) < Voxels.GLOW) return true;
			}
			return false;
		}, (x, y, z) -> shade(0xFF3A4150, 0.9f + hash(x, y, z, 4) * 0.12f));
		// Side lamps and round ear caps.
		for (int s = -1; s <= 1; s += 2) {
			int sd = s;
			double ex = C + s * 11.8;
			v.ellipsoid(ex, 6.5, C - 1, 1.5, 3.4, 3.4, (x, y, z) -> shade(0xFFB8BFCA, 0.88f + hash(x, y, z, 5) * 0.12f));
			v.ellipsoid(ex + s * 0.8, 6.5, C - 1, 1.2, 1.6, 1.6, (x, y, z) -> shade(0xFF5B6475, 0.95f));
			// lamp housing above the visor's corner
			v.box((int) Math.round(C + s * 9.5 - 1), 15, 7, (int) Math.round(C + s * 9.5 + 1), 17, 10, (x, y, z) -> shade(0xFF8E97A6, 0.9f + hash(x, y, z, 6) * 0.1f));
			v.box((int) Math.round(C + s * 9.5 - 0.5), 15, 11, (int) Math.round(C + s * 9.5 + 0.5), 16, 11, (x, y, z) -> glow(0xFFFFF6D0));
			// a small mission flag patch on the left, a star on the right
			if (sd > 0) {
				for (int i = 0; i < 4; i++) for (int j = 0; j < 3; j++) {
					Integer sx = ShoulderPets.side(v, 1, 13 + j, -6 + i);
					if (sx != null) v.set(sx, 13 + j, -6 + i, j == 1 ? 0xFFF4F1E8 : 0xFF8B5CF6);
				}
			}
		}
		// A vent on the back plate: three dark slats in a grey frame.
		for (int y = 4; y <= 10; y++)
			for (int x = -4; x <= 3; x++)
				for (int z = -13; z <= -10; z++) {
					if (!v.has(x, y, z) || v.has(x, y, z - 1)) continue;
					boolean frame = y == 4 || y == 10 || x == -4 || x == 3;
					v.set(x, y, z, frame ? shade(0xFF8E97A6, 0.95f) : y % 2 == 1 ? 0xFF2A2F3A : shade(0xFFB8BFCA, 0.95f));
				}
		// Antenna on the right with a ball tip.
		v.tube(C - 8.5, 18, C - 6, C - 9.5, 27, C - 7, 0.6, 0.5, (x, y, z) -> shade(0xFF8E97A6, 0.95f));
		v.box((int) Math.round(C - 10), 17, (int) Math.round(C - 7.5), (int) Math.round(C - 7.5), 18, (int) Math.round(C - 5), (x, y, z) -> shade(0xFF5B6475, 0.95f));
		m.part(v, Anchor.HEAD);
		// The antenna's light: a slow blink.
		Voxels lamp = new Voxels();
		lamp.sphere(-0.5, -0.5, -0.5, 1.3, (x, y, z) -> glow(0xFFFF4D5E));
		m.part(lamp, Anchor.HEAD).at(-4.85f, 14.0f, -3.6f).motion((mm, t, move) -> {
			float k = (t % 40) < 20 ? 1f : 0.45f;
			mm.scale(k);
		});
		return m.icon(-30, 10);
	}

	/** A crown of wild flowers and leaves woven on a vine. */
	public static Model flowerCrown() {
		Voxels v = new Voxels();
		// The vine: two strands twisted round each other.
		for (int i = 0; i < 720; i++) {
			double a = i / 720.0 * Math.PI * 2;
			double k = 9.9 / Voxels.squircle(Math.cos(a) * 9.9, Math.sin(a) * 9.9, 3.2);
			for (int s = 0; s < 2; s++) {
				double w = a * 14 + s * Math.PI;
				double r = 9.9 * k + 0.7 * Math.cos(w);
				int x = (int) Math.round(C + Math.cos(a) * r), z = (int) Math.round(C + Math.sin(a) * r);
				int y = (int) Math.round(13.4 + 0.9 * Math.sin(w) + 1.2 * Math.sin(a));
				v.set(x, y, z, shade(s == 0 ? 0xFF4E8A3A : 0xFF6B5433, 0.88f + hash(x, y, z, 1) * 0.2f));
			}
		}
		// Leaves and blossoms round the ring: bigger ones in front.
		int[][] petals = {{0xFFFF8FB8, 0xFFFFD166}, {0xFFFFFFFF, 0xFFFFC53D}, {0xFFB69CFF, 0xFFFFF1A8}, {0xFFFF6B6B, 0xFFFFE08A}, {0xFF7EC8FF, 0xFFFFFFFF}, {0xFFFFC2E0, 0xFFE9A13B}};
		int n = 13;
		for (int i = 0; i < n; i++) {
			double a = i / (double) n * Math.PI * 2 + Math.PI / 2;
			double k = 10.6 / Voxels.squircle(Math.cos(a) * 10.6, Math.sin(a) * 10.6, 3.2);
			double fx = C + Math.cos(a) * 10.6 * k, fz = C + Math.sin(a) * 10.6 * k;
			double fy = 13.6 + 1.2 * Math.sin(a) + (i % 2) * 1.0;
			double nx = Math.cos(a), nz = Math.sin(a);
			double tx = -nz, tz = nx;
			// two leaves, pointing along the ring
			for (int s = -1; s <= 1; s += 2) {
				int sd = s;
				v.ellipsoid(fx + tx * 2.6 * s, fy - 0.8, fz + tz * 2.6 * s, 0.9 + Math.abs(tx) * 1.6, 0.9, 0.9 + Math.abs(tz) * 1.6,
					(x, y, z) -> shade(sd > 0 ? 0xFF3F9B4B : 0xFF2E7A3C, 0.88f + hash(x, y, z, 2) * 0.2f));
			}
			boolean big = i % 3 == 0;
			int[] col = petals[i % petals.length];
			double pr = big ? 2.5 : 1.7;
			// five petals round a centre, facing outward
			for (int p = 0; p < 5; p++) {
				double pa = p / 5.0 * Math.PI * 2 + i;
				double ox = tx * Math.cos(pa) * pr, oz = tz * Math.cos(pa) * pr, oy = Math.sin(pa) * pr;
				int pi = p;
				v.sphere(fx + nx * 0.6 + ox, fy + oy, fz + nz * 0.6 + oz, big ? 1.45 : 1.05, (x, y, z) -> shade(col[0], (pi % 2 == 0 ? 0.92f : 1.0f) + hash(x, y, z, 3) * 0.08f));
			}
			v.sphere(fx + nx * 1.4, fy, fz + nz * 1.4, big ? 1.2 : 0.8, (x, y, z) -> shade(col[1], 0.95f + hash(x, y, z, 4) * 0.08f));
		}
		// Nothing of it goes inside the head.
		v.carve((x, y, z, c) -> Voxels.squircle(x - C, z - C, 6) < 8.9 && y <= 16);
		Model m = new Model();
		m.part(v, Anchor.HEAD).at(0, 0, 0).rotate(-5, 0, 0);
		return m.icon(-26, 20);
	}
}
