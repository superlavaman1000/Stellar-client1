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
 * More hats, built like {@link Hats} from quarter-pixel voxels (see {@link HatKit} for the frame: the head fills
 * x -16..15, y 0..31, z -16..15, its outer skin layer two voxels more, so hats start at y = 32 and hug radius 18).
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
		Model m = new Model();
		Voxels v = HatKit.q();
		int felt = 0xFF24222C, gold = 0xFFE9BB42;
		// The brim is a triangle: a flat side across the front, a point at the back. Each side is turned up
		// against the crown, most in its middle; the three points stay flat. Its top edge is bound in twisted
		// gold braid.
		double[][] tri = {{0, -39}, {-38, 20.4}, {38, 20.4}};
		for (int x = -42; x <= 41; x++)
			for (int z = -42; z <= 24; z++) {
				double px = x - C, pz = z - C;
				double e0 = edge(px, pz, tri[0][0], tri[0][1], tri[1][0], tri[1][1]);
				double e1 = edge(px, pz, tri[1][0], tri[1][1], tri[2][0], tri[2][1]);
				double e2 = edge(px, pz, tri[2][0], tri[2][1], tri[0][0], tri[0][1]);
				double lo = Math.min(e0, Math.min(e1, e2));
				if (lo < 0) continue;
				double hi = Math.max(e0, Math.max(e1, e2));
				double mid = e0 + e1 + e2 - lo - hi;
				if (Math.hypot(px, pz) > 35.2) continue;
				double side = Math.max(0, Math.min(1, (mid - lo) / 14.0));
				boolean front = lo == e1;
				double arch = front ? 1 - 0.22 * Math.pow(Math.abs(px) / 24.0, 2) : 1;
				double up = (front ? 23 * arch : 15) * Math.pow(Math.max(0, 1 - lo / 10.4), 1.25) * side;
				int top = 32 + (int) Math.round(up);
				int bottom = Math.max(32, top - 2 - (int) Math.round(up * 0.5));
				for (int y = bottom; y <= top; y++) {
					boolean braid = lo < 2.6 && y >= top - 2;
					int c;
					if (braid) c = shade(gold, (Math.floorMod(x + z + 2 * y, 6) < 3 ? 1.08f : 0.8f) + hash(x, y, z, 4) * 0.06f);
					else if (lo < 3.4 && y >= top - 3) c = 0xFF14131A;
					else c = HatKit.cloth(felt, x, y, z, 6, 0.07f, 0.05f, 1);
					v.set(x, y, z, c);
				}
			}
		// A low rounded crown with a dark red band.
		v.ellipsoid(C, 32, C, 17.8, 16.4, 17.8, (x, y, z) -> {
			if (y < 32) return 0;
			if (y <= 37) return HatKit.cloth(0xFF7A1422, x, y, z, 3, 0.05f, 0.04f, 2);
			double a = Math.atan2(z - C, x - C);
			return shade(HatKit.cloth(felt, x, y, z, 6, 0.07f, 0.05f, 3), (float) (1 + Math.pow(Math.max(0, Math.cos(a - 2.0)), 6) * 0.3));
		});
		// Skull and crossbones on the turned-up front: the bones crossed behind, the skull with dark eyes,
		// nose and teeth.
		for (int x = -12; x <= 11; x++)
			for (int y = 37; y <= 54; y++) {
				double sx = x - C, sy = y - 46;
				boolean skull = Math.hypot(sx / 5.4, (sy - 1.6) / 4.8) <= 1 || Math.abs(sx) <= 3.2 && sy >= -5 && sy < -1;
				boolean eye = Math.hypot(Math.abs(sx) - 2.3, sy - 1.0) < 1.45;
				boolean nose = sy <= -0.6 && sy >= -2.0 && Math.abs(sx) <= (sy + 2.4) * 0.6;
				boolean teeth = sy <= -3.2 && sy >= -4.6 && Math.floorMod(x, 2) == 0;
				boolean bone = (Math.abs(sx - sy * 1.05) < 1.1 || Math.abs(sx + sy * 1.05) < 1.1) && Math.abs(sx) < 8.5;
				boolean knob = Math.hypot(Math.abs(sx) - 8.6, Math.abs(sy) - 7.6) < 1.5 || Math.hypot(Math.abs(sx) - 9.6, Math.abs(sy) - 6.2) < 1.3;
				int c = 0;
				if (skull) c = eye || nose || teeth ? 0xFF14131A : mix(0xFFF8F4EA, 0xFFD9D2C2, (float) Math.max(0, -sy / 6.0));
				else if (bone || knob) c = 0xFFE3DAC6;
				if (c != 0) HatKit.front(v, x, y, c);
			}
		// A gold rosette of pleated ribbon on the right side, where the plume is tucked in.
		for (int y = 34; y <= 48; y++)
			for (int z = -2; z <= 12; z++) {
				double dy = y - 41, dz = z - 5;
				double d = Math.hypot(dy, dz);
				if (d > 6.4) continue;
				double a = Math.atan2(dy, dz);
				int c = d < 2.2 ? shade(0xFFFFE08A, dy > 0 ? 1.15f : 0.9f) : shade(Math.floorMod((int) Math.round(a * 16 / Math.PI), 2) == 0 ? 0xFFE9BB42 : 0xFFB98322, d > 5.6 ? 0.85f : 1f);
				int bx = (int) Math.round(C - 19 - (d < 2.2 ? 1 : 0));
				v.set(bx, y, z, c);
				v.set(bx + 1, y, z, shade(c, 0.8f));
			}
		m.part(HatKit.finish(v), Anchor.HEAD);
		// The plume: a long feather sweeping up and back from the rosette, curling over at its tip. Its vane is
		// made of fine barbs angled towards the tip, splitting here and there, crimson deepening to the quill
		// and warming to flame at the edges. It sways, and blows back as you run.
		Voxels plume = HatKit.q();
		HatKit.Path quill = t -> new double[] {-7 * Math.sin(t * 1.5), 34 * Math.sin(t * 1.6) * 0.9 - 6 * t * t * t, -5 * t - 24 * t * t};
		HatKit.loft(plume, quill, (t, a) -> 0.95 - 0.45 * t, 60, (t, a, x, y, z) -> mix(0xFFF6EBD6, 0xFFD9B98E, (float) t));
		for (int i = 6; i <= 160; i++) {
			double t = i / 160.0;
			double[] p = quill.at(t), q2 = quill.at(Math.min(1, t + 0.01));
			double[] tan = HatKit.norm(new double[] {q2[0] - p[0], q2[1] - p[1], q2[2] - p[2]});
			// the vane lies across the diagonal, so it shows broad from the front and from the side
			double[] side = HatKit.norm(HatKit.cross(tan, new double[] {0.75, 0, 0.66}));
			double width = 6.4 * Math.pow(Math.sin(Math.PI * Math.min(1, Math.pow(t, 0.8) * 1.02)), 0.7) + 0.6;
			boolean split = hash(i / 3, 0, 0, 9) > 0.86;
			for (int k = -1; k <= 1; k += 2) {
				if (split && k == (hash(i / 3, 1, 0, 9) > 0.5 ? 1 : -1)) continue;
				double w = width * (k > 0 ? 1 : 0.82);
				for (double s = 0.5; s <= w; s += 0.45) {
					double f = s / w;
					// barbs sweep towards the tip and droop a little at their ends
					double bx = p[0] + side[0] * s * k + tan[0] * s * 0.55, by = p[1] + side[1] * s * k + tan[1] * s * 0.55 - 1.2 * f * f;
					double bz = p[2] + side[2] * s * k + tan[2] * s * 0.55;
					int c = mix(0xFF8E0B22, 0xFFFF5A36, (float) (f * 0.7 + t * 0.35));
					c = shade(c, Math.floorMod(i, 3) == 0 ? 0.84f : 1.0f + hash(i, k, (int) (s * 2), 8) * 0.08f);
					plume.set((int) Math.round(bx), (int) Math.round(by), (int) Math.round(bz), c);
				}
			}
		}
		m.part(HatKit.finishFree(plume), Anchor.HEAD).at((float) (C - 20) * HatKit.RES, 41 * HatKit.RES, 4 * HatKit.RES)
			.sway((mm, pose) -> {
				mm.rotateZ((float) Math.toRadians(Math.sin(pose.t * 0.08) * 3 - pose.dragSide * 0.4f));
				mm.rotateX((float) Math.toRadians(-Math.min(30, pose.drag * 0.18f) + Math.sin(pose.t * 0.06 + 1) * 2.5));
			});
		return m.icon(-24, 14);
	}

	/** A tan cowboy hat: a creased crown, a brim that curls up at the sides, a tooled band with silver conchos. */
	public static Model cowboyHat() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int tan = 0xFFBC8C53, dark = 0xFF5B3A22;
		Voxels.Paint suede = (x, y, z) -> HatKit.cloth(tan, x, y, z, 5, 0.07f, 0.06f, 1);
		// The brim: a wide oval, curled up at the sides, dipping front and back, with a rolled, bound edge and
		// two rows of stitching.
		for (int x = -40; x <= 39; x++)
			for (int z = -34; z <= 33; z++) {
				double sx = (x - C) / 37.2, sz = (z - C) / 31.2;
				double d = Math.hypot(sx, sz);
				if (d > 1) continue;
				double curl = 11.2 * Math.pow(Math.abs(sx), 2.8) - 2.4 * sz * sz * (1 - Math.abs(sx));
				int y = 32 + (int) Math.round(curl);
				int thick = Math.abs(sx) > 0.75 ? 3 : 2;
				double ang = Math.atan2(sz, sx);
				boolean rim = d > 0.955;
				boolean stitch = (Math.abs(d - 0.86) < 0.012 || Math.abs(d - 0.9) < 0.012) && Math.floorMod((int) Math.round(ang * 48), 2) == 0;
				for (int k = 0; k < thick; k++) {
					int c = rim ? HatKit.cloth(0xFF6E4A2A, x, y, z, 3, 0.05f, 0.06f, 2) : stitch && k == 0 ? 0xFFE9D3A8 : shade(suede.at(x, y, z), k == 0 ? 1f : 0.8f);
					v.set(x, y - k, z, c);
				}
				if (rim) v.set(x, y + 1, z, HatKit.cloth(0xFF7A5230, x, y, z, 3, 0.05f, 0.06f, 2));
			}
		// The crown: tall, narrowing a little, rounded at the shoulders, a long crease along the top and a
		// pinch either side of the front.
		for (int y = 34; y <= 60; y++) {
			double f = (y - 34) / 26.0;
			for (int x = -22; x <= 21; x++)
				for (int z = -22; z <= 21; z++) {
					double px = x - C, pz = z - C;
					double r = 18.2 - 2.0 * f;
					double d = Math.hypot(px, pz * 0.94);
					double dent = 3.0 * f * f * Math.exp(-(Math.pow(Math.abs(px) - 9.2, 2) + Math.pow(pz - 13, 2)) / 36.0);
					if (d > r - dent) continue;
					double edge = d / r;
					double top = 58.8 - 3.8 * Math.exp(-(px * px) / 48.0) * (0.55 + 0.45 * Math.min(1, (pz + 18) / 36.0)) - 6.4 * Math.pow(edge, 3.2);
					if (y > top) continue;
					v.set(x, y, z, shade(suede.at(x, y, z), y > top - 1.5 ? 1.08f : 1f));
				}
		}
		// The hatband: tooled leather with a zigzag, silver conchos round it and a turquoise one in front.
		v.recolor((x, y, z, c) -> y >= 35 && y <= 40 && Math.hypot(x - C, (z - C) * 0.94) > 15.2,
			(x, y, z) -> {
				int a = (int) Math.round(Math.atan2(z - C, x - C) * 18);
				boolean zig = Math.abs(y - 37.5) < 0.6 + Math.abs(Math.floorMod(a, 4) - 2) * 0.6 && Math.abs(y - 37.5) > Math.abs(Math.floorMod(a, 4) - 2) * 0.6 - 0.6;
				if (y == 35 || y == 40) return shade(dark, 0.75f);
				return HatKit.cloth(zig ? 0xFF9A6638 : dark, x, y, z, 3, 0.05f, 0.06f, 3);
			});
		for (int i = 0; i < 8; i++) {
			double a = i / 8.0 * Math.PI * 2 + Math.PI / 2;
			double cx = C + Math.cos(a) * 18.2, cz = C + Math.sin(a) * 17.2;
			boolean front = i == 0;
			v.ellipsoid(cx, 37.5, cz, 2.3, 2.3, 2.3, (x, y, z) -> {
				double up = (y - 37.5) / 2.3;
				return shade(0xFFDCE2EA, (float) (1.0 + up * 0.25));
			});
			if (front) HatKit.gem(v, cx, 37.5, cz + 1.2, 1.4, 1.4, 1.2, 0xFF2EC4B6, 0, 0, 1);
			else HatKit.rivet(v, cx + Math.cos(a) * 1.4, 37.5, cz + Math.sin(a) * 1.4, 0.9, 0xFFF4F7FA);
		}
		// A hawk feather tucked into the band on the left, barred brown and cream.
		HatKit.Path rib = HatKit.spline(new double[] {C + 18.4, 37, -4}, new double[] {C + 19.6, 45, -9}, new double[] {C + 19.4, 52, -15});
		for (int i = 0; i <= 60; i++) {
			double t = i / 60.0;
			double[] p = rib.at(t);
			double w = 2.6 * Math.sin(Math.PI * Math.min(1, t * 1.1 + 0.05));
			for (double s = -w; s <= w; s += 0.5) {
				int x = (int) Math.round(p[0] + 0.3 * Math.abs(s)), y = (int) Math.round(p[1] - s * 0.35), z = (int) Math.round(p[2] + s * 0.9);
				boolean bar = Math.floorMod((int) Math.round(t * 14 + Math.abs(s) * 0.4), 2) == 0;
				v.set(x, y, z, Math.abs(s) < 0.4 ? 0xFFF1E4CC : bar ? 0xFF6B4226 : 0xFFE3CBA0);
			}
		}
		m.part(HatKit.finish(v), Anchor.HEAD);
		// The turquoise catches the light now and then.
		m.part(HatKit.sparkle(3, 0xFFFFFFFF, 0xFFBFF7EE), Anchor.HEAD).at(-0.3f, 9.6f, 4.9f).motion(HatKit.twinkle(130, 20, 14));
		return m.icon(-30, 16);
	}

	/** A chef's toque: a pleated band and a tall puffed top that flops to one side. */
	public static Model chefHat() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int white = 0xFFF7F6F2, fold = 0xFFC9D0DE;
		// The puff: eight soft pleats rising straight from the band, billowing out, then gathered into a
		// rounded top that slumps to the wearer's right.
		for (int y = 42; y <= 80; y++) {
			double f = (y - 42) / 38.0;
			double belly = 18.8 + 8.8 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.1 + f * 0.75)), 0.8);
			double lean = -5.2 * f * f, back = -2.0 * f * f;
			double cap = f > 0.7 ? Math.sqrt(Math.max(0, 1 - Math.pow((f - 0.7) / 0.3, 2.0))) : 1;
			for (int x = -36; x <= 32; x++)
				for (int z = -36; z <= 32; z++) {
					double px = x - C - lean, pz = z - C - back;
					double a = Math.atan2(pz, px);
					double pleat = Math.cos(a * 8 + f * 0.6);
					double depth = 0.085 * Math.min(1, f * 4) * (0.5 + 0.5 * cap);
					double d = Math.hypot(px, pz) / (1 + depth * pleat);
					double top = belly * (0.25 + 0.75 * cap);
					if (d > top) continue;
					float valley = (float) Math.max(0, -pleat - 0.3) * 1.2f * (float) Math.min(1, f * 4);
					int c = mix(white, fold, valley * 0.35f);
					v.set(x, y, z, shade(c, 0.98f + hash(x, y, z, 1) * 0.03f));
				}
		}
		// The band: stiff, with fine vertical pleats, a stitched seam along its top and bottom.
		v.squareRing(C, C, 32, 44, 0, 19.2, 3.2, (x, y, z) -> {
			double d = Voxels.squircle(x - C, z - C, 3.2);
			if (d < 16) return y >= 42 ? shade(white, 0.92f) : 0;
			int a = (int) Math.floor((Math.atan2(z - C, x - C) + Math.PI) * 22);
			boolean pleat = Math.floorMod(a, 3) == 0;
			if ((y == 34 || y == 42) && Math.floorMod(a, 2) == 0) return 0xFFB9C0CE;
			return shade(pleat ? mix(white, fold, 0.6f) : white, 0.97f + hash(x, y, z, 2) * 0.04f);
		});
		// A gold star pin on the front.
		for (int x = -6; x <= 5; x++)
			for (int y = 32; y <= 44; y++) {
				double sx = x - C, sy = y - 38;
				if (!HatKit.star(sx, sy, 5.2)) continue;
				int c = sy > 1 && sx < 0 ? 0xFFFFEBA0 : sy < -1.5 ? 0xFFC9900F : 0xFFF2B935;
				HatKit.front(v, x, y, c);
				for (int z = 18; z <= 22; z++) if (v.has(x, y, z) && !v.has(x, y, z + 1)) {
					v.set(x, y, z + 1, c);
					break;
				}
			}
		m.part(HatKit.finish(v), Anchor.HEAD);
		m.part(HatKit.sparkle(3, 0xFFFFFFFF, 0xFFFFE08A), Anchor.HEAD).at(-0.6f, 10.2f, 5.4f).motion(HatKit.twinkle(110, 12, 14));
		return m.icon(-28, 14);
	}

	/** A traffic cone worn as a hat, a little askew: reflective bands, a square foot, scuffs from the road. */
	public static Model trafficCone() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int orange = 0xFFF36A1D;
		// Worn askew: everything is built tipped a little to the right and back, about the top of the head.
		double tz = Math.toRadians(-6), tx = Math.toRadians(-4);
		for (int x = -30; x <= 29; x++)
			for (int y = 24; y <= 100; y++)
				for (int z = -30; z <= 29; z++) {
					// into the cone's own upright frame
					double px = x - C, py = y - 32, pz = z - C;
					double qx = px * Math.cos(tz) + py * Math.sin(tz), qy = -px * Math.sin(tz) + py * Math.cos(tz);
					double ry = qy * Math.cos(tx) - pz * Math.sin(tx), rz = qy * Math.sin(tx) + pz * Math.cos(tx);
					double lx = qx, ly = ry + 32, lz = rz;
					int c = coneAt(lx, ly, lz, x, y, z, orange);
					if (c != 0) v.set(x, y, z, c);
				}
		m.part(HatKit.finish(v), Anchor.HEAD);
		// A glint slides over the reflective band now and then.
		m.part(HatKit.sparkle(4, 0xFFFFFFFF, 0xFFE8F0FF), Anchor.HEAD).at(1.2f, 14.6f, 3.6f).motion(HatKit.twinkle(90, 10, 14));
		return m.icon(-28, 14);
	}

	/** The colour of the upright cone at (lx, ly, lz) (quarter voxels about the head's middle), or 0 for none. */
	private static int coneAt(double lx, double ly, double lz, int x, int y, int z, int orange) {
		if (ly < 32 || ly >= 98) return 0;
		double d = Math.hypot(lx, lz);
		if (ly < 36) {
			// the square rubber foot, rounded at the corners, its top recessed in orange
			double s = Voxels.squircle(lx, lz, 6);
			if (s > 25.2) return 0;
			if (ly >= 35 && s < 23.4) return d > 19 ? shade(0xFFD65A16, 0.9f + hash(x, y, z, 1) * 0.1f) : 0;
			return shade(0xFF2A2A30, 0.85f + hash(x, y, z, 1) * 0.15f + (ly >= 35 ? 0.1f : 0));
		}
		double f = (ly - 36) / 60.0;
		double r = 18.6 - 13.8 * f;
		boolean band = (f > 0.36 && f < 0.52) || (f > 0.66 && f < 0.76);
		boolean ridge = Math.abs(f - 0.36) < 0.012 || Math.abs(f - 0.52) < 0.012 || Math.abs(f - 0.66) < 0.012 || Math.abs(f - 0.76) < 0.012;
		if (ridge) r += 0.6;
		if (d > r) return 0;
		if (f > 0.95 && d < r - 2.0) return f > 0.97 ? 0 : 0xFF3A1606; // the open top, dark inside
		double a = Math.atan2(lz, lx);
		if (band) {
			// reflective tape: a fine prism weave that catches the light
			int c = Math.floorMod(x + 2 * y + z, 3) == 0 ? 0xFFDCE2EA : 0xFFF6F8FA;
			return shade(c, 0.95f + hash(x, y, z, 3) * 0.06f);
		}
		int c = shade(orange, (ridge ? 1.08f : 1f) + (float) ((HatKit.noise(x, y, z, 5, 2) - 0.5) * 0.08));
		// scuffs and road dirt, mostly near the bottom, and a chip out of the rim
		if (HatKit.noise(x, y, z, 2.5, 5) > 0.74 - 0.12 * (1 - f)) c = mix(c, 0xFF6B3A1E, 0.42f);
		if (f < 0.12) c = mix(c, 0xFF4A3020, (float) (0.12 - f) * 2.2f);
		if (Math.abs(a - 2.2) < 0.15 && f > 0.9) c = mix(c, 0xFFFFC9A0, 0.5f);
		return c;
	}

	/** A panelled beanie in four colours with a propeller on top that spins, faster as you run. */
	public static Model propellerCap() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int[] panel = {0xFFE5383B, 0xFFFFC53D, 0xFF2D7DD2, 0xFF3FB950};
		// A dome of six panels, the seams between them stitched in white.
		for (int x = -26; x <= 25; x++)
			for (int y = 28; y <= 50; y++)
				for (int z = -26; z <= 25; z++) {
					double d = Voxels.squircle(x - C, z - C, 4), dy = y - 29;
					if (Math.pow(d / 22.2, 2) + Math.pow(dy / 21.0, 2) <= 1) v.set(x, y, z, 0xFFFFFFFF);
				}
		v.recolor((x, y, z, c) -> true, (x, y, z) -> {
			double a = Math.atan2(z - C, x - C) + Math.PI + Math.PI / 6;
			double seg = a / (Math.PI / 3);
			int i = (int) Math.floor(seg);
			double edge = Math.abs(seg - i - 0.5) * Math.hypot(x - C, z - C) * Math.PI / 3;
			int c = HatKit.cloth(panel[Math.floorMod(i, 4)], x, y, z, 4, 0.05f, 0.05f, 1);
			if (edge > Math.hypot(x - C, z - C) * Math.PI / 6 - 1.2 && y < 47) return Math.floorMod(y, 3) == 0 ? 0xFFFFFFFF : shade(c, 0.7f);
			return c;
		});
		// A rolled navy rim, and a stiff red peak in front with two rows of stitching and a green underside.
		v.squareRing(C, C, 26, 30, 18.4, 23.2, 4, (x, y, z) -> HatKit.cloth(0xFF1F4E8C, x, y, z, 3, 0.05f, 0.06f, 2));
		for (int x = -19; x <= 18; x++)
			for (int z = 17; z <= 37; z++) {
				double d = Math.hypot((x - C) / 17.6, (z - 19) / 17.0);
				if (d > 1) continue;
				int y = 27 - (int) Math.round(d * d * 2.0);
				boolean stitch = (Math.abs(d - 0.78) < 0.03 || Math.abs(d - 0.88) < 0.03) && Math.floorMod(x, 2) == 0;
				v.set(x, y, z, stitch ? 0xFFFFE9E0 : HatKit.cloth(0xFFE5383B, x, y, z, 4, 0.05f, 0.04f, 3));
				v.set(x, y - 1, z, d > 0.94 ? shade(0xFFB42A2D, 0.9f) : shade(0xFF2F8F47, 0.9f));
			}
		// A covered button on top, and the shiny stalk the propeller turns on.
		v.ellipsoid(C, 50, C, 4.2, 2.4, 4.2, (x, y, z) -> shade(0xFFFFC53D, y > 50 ? 1.1f : 0.92f));
		v.box(-1, 51, -1, 0, 57, 0, (x, y, z) -> shade(0xFFC9CED6, x == -1 ? 1.15f : 0.88f));
		m.part(HatKit.finish(v), Anchor.HEAD);
		// The propeller: two twisted blades with white tips and a red hub with a silver bolt, spinning about the stalk.
		Voxels p = HatKit.q();
		for (int x = -26; x <= 25; x++) {
			double px = x + 0.5;
			double along = Math.abs(px) / 26.0;
			double w = 5.4 * Math.sqrt(Math.max(0, 1 - Math.pow(along, 2.4))) + 0.8;
			double pitch = Math.toRadians(28 - 18 * along);
			for (int z = -7; z <= 6; z++) {
				double pz = z + 0.5;
				if (Math.abs(pz) > w) continue;
				int y = (int) Math.round((px > 0 ? pz : -pz) * Math.tan(pitch));
				int c = px > 0 ? 0xFFFFC53D : 0xFF2D7DD2;
				if (along > 0.78) c = 0xFFF4F1E8;
				p.set(x, y, z, shade(c, (Math.abs(pz) > w - 1 ? 0.85f : 1f) + hash(x, y, z, 5) * 0.06f));
				p.set(x, y - 1, z, shade(c, 0.75f));
			}
		}
		p.ellipsoid(C, 0.5, C, 3.4, 2.6, 3.4, (x, y, z) -> shade(0xFFE5383B, 1.0f + (y > 0 ? 0.15f : 0)));
		p.box(-1, 2, -1, 0, 3, 0, (x, y, z) -> shade(0xFFE0E4EA, y == 3 ? 1.15f : 0.9f));
		m.part(HatKit.finishFree(p), Anchor.HEAD).at(0, 14.5f, 0).sway((mm, pose) -> mm.rotateY(pose.phase * 1.5f));
		return m.icon(-28, 18).iconTime(3);
	}

	/** A red toadstool cap pulled down over the head: white warts, cream gills underneath, two little mushrooms sprouting from it. */
	public static Model mushroomCap() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int red = 0xFFD2342A, cream = 0xFFF3E6C8;
		double rx = 31, ry = 23;
		// The cap: a glossy dome that curls in at the rim, with fine gills fanning out underneath.
		for (int x = -34; x <= 33; x++)
			for (int z = -34; z <= 33; z++)
				for (int y = 24; y <= 54; y++) {
					double d = Math.hypot(x - C, z - C);
					double dy = (y - 30.0) / ry;
					double shellOut = Math.hypot(d / rx, dy);
					if (shellOut > 1 || y < 26) continue;
					double inner = Math.hypot(d / (rx - 4.4), (y - 30.0) / (ry - 5.2));
					boolean overHead = Voxels.squircle(x - C, z - C, 5) < 18.6 && y < 34;
					if (overHead) continue;
					if (inner < 1 && y < 34) {
						if (y != 32 && y != 31) continue;
						if (y == 31 && d < rx - 8) continue;
						int a = (int) Math.floor((Math.atan2(z - C, x - C) + Math.PI) * 28);
						v.set(x, y, z, shade(Math.floorMod(a, 2) == 0 ? cream : 0xFFD4BC92, 0.92f + hash(x, y, z, 2) * 0.08f));
						continue;
					}
					if (inner < 1) continue;
					double a = Math.atan2(z - C, x - C);
					int c = HatKit.cloth(mix(red, 0xFF9A1C1C, (float) Math.pow(1 - Math.max(0, dy), 2.5)), x, y, z, 6, 0.05f, 0.03f, 1);
					// a glossy highlight up on the front-left
					double gloss = Math.pow(Math.max(0, Math.cos(a - 1.2)), 8) * Math.max(0, 1 - Math.abs(dy - 0.55) * 3);
					c = mix(c, 0xFFFF9A86, (float) gloss * 0.55f);
					if (y <= 27) c = shade(cream, 0.96f);
					v.set(x, y, z, c);
				}
		// Warts: raised, uneven white patches scattered over the top.
		double[][] warts = {{0.2, 1.0, 5.2}, {1.6, 0.62, 4.4}, {2.9, 0.86, 3.2}, {4.1, 0.55, 5.2}, {5.3, 0.9, 3.8}, {0.9, 0.36, 3.8}, {2.3, 0.3, 3.0},
			{3.4, 0.33, 4.0}, {4.8, 0.22, 3.4}, {5.9, 0.42, 4.6}, {1.2, 0.16, 2.8}, {3.9, 0.12, 2.6}, {0.1, 0.6, 2.8}, {5.6, 0.68, 2.6}, {2.2, 0.95, 2.6}};
		int wi = 0;
		for (double[] w : warts) {
			double h = w[1], ang = w[0];
			double r = rx * Math.sqrt(Math.max(0, 1 - h * h)) * 0.98;
			double wx = C + Math.cos(ang) * r, wz = C + Math.sin(ang) * r, wy = 30 + ry * h * 0.98;
			int salt = wi++;
			v.ellipsoid(wx, wy, wz, w[2], w[2] * 0.7, w[2], (x, y, z) -> {
				if (HatKit.noise(x, y, z, 1.6, salt + 50) < 0.32) return 0;
				return shade(0xFFFBF7EE, 0.9f + hash(x, y, z, 3) * 0.1f + (y > wy ? 0.06f : 0));
			});
		}
		// Two baby mushrooms on the wearer's left, with a tuft of moss and grass at their feet.
		for (double[] b : new double[][] {{19, 49, -6, 5.8, 10}, {25, 43, 3, 4.2, 7}}) {
			double tilt = 0.35;
			v.tube(b[0] - 3, b[1] - 6, b[2], b[0] + b[4] * tilt, b[1] + b[4], b[2], 2.0, 1.6, (x, y, z) -> shade(cream, 0.9f + hash(x, y, z, 6) * 0.1f));
			double cx = b[0] + b[4] * tilt + 0.6, cy = b[1] + b[4] + 0.8;
			v.ellipsoid(cx, cy, b[2], b[3], b[3] * 0.72, b[3], (x, y, z) -> {
				if (y < cy - 0.8) return 0;
				if (y < cy) return Math.floorMod(x + z, 2) == 0 ? cream : 0xFFD4BC92;
				return hash(x, y, z, 7) > 0.84 ? 0xFFFBF7EE : shade(0xFFE0483A, 0.92f + hash(x, y, z, 8) * 0.1f);
			});
		}
		for (int i = 0; i < 24; i++) {
			double a = 0.2 + hash(i, 0, 0, 30) * 1.3, h = 0.72 + hash(i, 1, 0, 30) * 0.12;
			double r = rx * Math.sqrt(1 - h * h);
			double gx = C + Math.cos(a) * r, gz = C + Math.sin(a) * r * -0.3, gy = 30 + ry * h;
			if (i < 14) v.sphere(gx, gy, gz, 1.4, (x, y, z) -> shade(0xFF4E8A2E, 0.85f + hash(x, y, z, 31) * 0.3f));
			else v.tube(gx, gy, gz, gx + (hash(i, 2, 0, 30) - 0.5) * 3, gy + 4 + hash(i, 3, 0, 30) * 3, gz, 0.5, 0.4, (x, y, z) -> 0xFF6DB33F);
		}
		// Dewdrops.
		for (double[] d : new double[][] {{0.6, 0.75}, {3.7, 0.6}, {5.0, 0.4}}) {
			double r = rx * Math.sqrt(1 - d[1] * d[1]);
			double dx = C + Math.cos(d[0]) * (r + 0.6), dz = C + Math.sin(d[0]) * (r + 0.6), dyy = 30 + ry * d[1] + 0.6;
			v.sphere(dx, dyy, dz, 1.3, (x, y, z) -> Voxels.glass(0xFFDDF4FF, 0x90));
			v.set((int) Math.round(dx), (int) Math.round(dyy + 1), (int) Math.round(dz), glow(0xFFFFFFFF));
		}
		m.part(HatKit.finish(v), Anchor.HEAD);
		// Spores drifting up from the cap now and then, glowing faintly.
		for (int i = 0; i < 5; i++) {
			Voxels spore = HatKit.q();
			spore.set(0, 0, 0, glow(0xFFFFF4C8));
			spore.set(1, 0, 0, glow(0xFFFFE9A0));
			float ox = (float) (Math.cos(i * 1.3) * 4.5), oz = (float) (Math.sin(i * 1.3) * 4.5);
			float off = i * 37;
			m.part(spore, Anchor.HEAD).at(ox, 12.5f, oz).motion((mm, t, move) -> {
				float c = (t + off) % 180 / 180f;
				mm.translate((float) Math.sin(c * 9 + off) * 0.6f, c * 6, 0);
				mm.scale(Math.max(0.001f, (float) Math.sin(c * Math.PI)));
			});
		}
		return m.icon(-30, 10);
	}

	/**
	 * A space helmet: a white shell with a wide tinted visor you can see through, a gasket round it, side
	 * lamps, a Stellar stripe over the top, a ribbed neck ring and an antenna with a blinking light.
	 */
	public static Model astronautHelmet() {
		Model m = new Model();
		Voxels v = HatKit.q();
		int white = 0xFFEDEFF3;
		double R = 23.2;
		for (int x = -26; x <= 25; x++)
			for (int y = -2; y <= 40; y++)
				for (int z = -26; z <= 25; z++) {
					double px = x - C, py = y - 16.0, pz = z - C;
					double d = Math.pow(Math.pow(Math.abs(px) / R, 3.4) + Math.pow(Math.abs(py) / 23.2, 3.4) + Math.pow(Math.abs(pz) / R, 3.4), 1 / 3.4);
					if (d > 1) continue;
					double in = Math.pow(Math.pow(Math.abs(px) / (R - 3.4), 3.4) + Math.pow(Math.abs(py) / 19.8, 3.4) + Math.pow(Math.abs(pz) / (R - 3.4), 3.4), 1 / 3.4);
					if (in < 1 || y < 0) continue;
					double vy = (y - 16.0) / 11.2;
					boolean window = pz > 5 && Math.abs(vy) < 1 && Math.pow(Math.abs(px) / 21.2, 4) + Math.pow(Math.abs(vy), 4) < 1.25 && pz > 18.8 - 18.0 * (1 - Math.pow(Math.abs(vy), 3));
					if (window && pz > 14.4) {
						// tinted glass, darker at the top, with two pale glare streaks
						float fy = (float) ((vy + 1) / 2);
						int tint = mix(0xFF2E4580, 0xFF110E2C, fy);
						double g = (px + 11) + (y - 16) * 0.9;
						boolean glare = (Math.abs(g) < 2.2 || Math.abs(g - 6) < 0.9) && vy > -0.6 && vy < 0.8;
						v.set(x, y, z, glare ? Voxels.glass(0xFFE9F1FF, 0x9A) : Voxels.glass(mix(tint, 0xFFE6B24A, (float) Math.max(0, -vy - 0.6) * 0.5f), 0x86));
						continue;
					}
					double a = Math.atan2(pz, px);
					int c = shade(white, 0.95f + hash(x, y, z, 1) * 0.04f);
					// panel lines: one round the helmet, one over the top
					if (Math.abs(y - 31) < 0.6 && pz < 8 || Math.abs(px) < 0.6 && py > 6 && pz < -4) c = shade(white, 0.72f);
					// the Stellar stripe: purple to cyan, over the top from front to back
					if (Math.abs(px - 0.0) < 4.8 && py > 10.4) c = shade(mix(0xFF8B5CF6, 0xFF22D3EE, (float) ((pz + R) / (2 * R))), 0.97f + hash(x, y, z, 2) * 0.05f);
					// the neck ring: ribbed metal
					if (y <= 3) c = shade(0xFF8E97A6, (y % 2 == 0 ? 0.82f : 1.04f) + hash(x, y, z, 3) * 0.08f);
					v.set(x, y, z, c);
				}
		// A dark gasket round the visor, so the glass reads as set into the shell.
		v.recolor((x, y, z, c) -> {
			if ((c >>> 24) != 0xFF || y <= 3) return false;
			for (int[] d : new int[][] {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {2, 0, 0}, {-2, 0, 0}, {0, 2, 0}, {0, -2, 0}}) {
				int n = v.get(x + d[0], y + d[1], z + d[2]);
				if (n != 0 && (n >>> 24) < Voxels.GLOW) return true;
			}
			return false;
		}, (x, y, z) -> shade(0xFF3A4150, 0.9f + hash(x, y, z, 4) * 0.12f));
		// Side lamps and round, knurled ear caps; latches on the neck ring.
		for (int s = -1; s <= 1; s += 2) {
			double ex = C + s * 23.6;
			v.ellipsoid(ex, 13, C - 2, 3.0, 6.8, 6.8, (x, y, z) -> {
				double a = Math.atan2(y - 13, z - C + 2);
				return shade(0xFFB8BFCA, Math.floorMod((int) Math.round(a * 8), 2) == 0 ? 0.82f : 1.0f);
			});
			v.ellipsoid(ex + s * 1.6, 13, C - 2, 2.4, 3.2, 3.2, (x, y, z) -> shade(0xFF5B6475, 0.95f));
			int lx = (int) Math.round(C + s * 19);
			v.box(lx - 2, 30, 14, lx + 2, 34, 20, (x, y, z) -> shade(0xFF8E97A6, 0.9f + hash(x, y, z, 6) * 0.1f));
			v.box(lx - 1, 31, 21, lx + 1, 33, 21, (x, y, z) -> glow(0xFFFFF6D0));
			v.box((int) Math.round(C + s * 21), 0, -3, (int) Math.round(C + s * 23), 3, 2, (x, y, z) -> shade(0xFFC4CAD6, y == 3 ? 1.15f : 0.9f));
		}
		// A mission patch on the left: a round badge with a star.
		for (int y = 18; y <= 30; y++)
			for (int z = -14; z <= -2; z++) {
				double dy = y - 24, dz = z + 8;
				double d = Math.hypot(dy, dz);
				if (d > 6) continue;
				int c = d > 5 ? 0xFFE9D9A8 : HatKit.star(dz, dy, 4.2) ? 0xFFFFE27A : mix(0xFF22307A, 0xFF8B5CF6, (float) (dy + 6) / 12f);
				HatKit.side(v, 1, y, z, c);
			}
		// A vent on the back plate: dark slats in a grey frame.
		for (int y = 8; y <= 20; y++)
			for (int x = -8; x <= 7; x++)
				for (int z = -26; z <= -20; z++) {
					if (!v.has(x, y, z) || v.has(x, y, z - 1)) continue;
					boolean frame = y == 8 || y == 20 || x == -8 || x == 7;
					v.set(x, y, z, frame ? shade(0xFF8E97A6, 0.95f) : Math.floorMod(y, 3) == 0 ? 0xFF2A2F3A : shade(0xFFB8BFCA, 0.95f));
				}
		// The antenna on the right, on a little base.
		v.tube(C - 17, 36, C - 12, C - 19, 54, C - 14, 0.9, 0.7, (x, y, z) -> shade(0xFF8E97A6, x < -18 ? 1.1f : 0.92f));
		v.box((int) Math.round(C - 20), 34, (int) Math.round(C - 15), (int) Math.round(C - 15), 36, (int) Math.round(C - 10), (x, y, z) -> shade(0xFF5B6475, y == 36 ? 1.1f : 0.9f));
		m.part(HatKit.finish(v), Anchor.HEAD);
		// The antenna's light: a slow blink.
		Voxels lamp = HatKit.q();
		lamp.sphere(-0.5, -0.5, -0.5, 2.2, (x, y, z) -> glow(y > 0 ? 0xFFFFA0AA : 0xFFFF4D5E));
		m.part(lamp, Anchor.HEAD).at(-4.85f, 13.9f, -3.6f).motion((mm, t, move) -> mm.scale((t % 40) < 20 ? 1f : 0.45f));
		// The visor flashes as it catches the light.
		m.part(HatKit.sparkle(5, 0xFFFFFFFF, 0xFFCFE0FF), Anchor.HEAD).at(-2.6f, 5.6f, 6.1f).motion(HatKit.twinkle(120, 10, 16));
		return m.icon(-30, 10);
	}

	/** A crown of wild flowers and leaves woven on a vine, with a butterfly resting on it. */
	public static Model flowerCrown() {
		Model m = new Model();
		Voxels v = HatKit.q();
		// The vine: two strands twisted round each other.
		for (int i = 0; i < 1800; i++) {
			double a = i / 1800.0 * Math.PI * 2;
			double k = 19.8 / Voxels.squircle(Math.cos(a), Math.sin(a), 3.2);
			for (int s = 0; s < 2; s++) {
				double w = a * 14 + s * Math.PI;
				double r = k + 1.4 * Math.cos(w);
				double y = 26.8 + 1.8 * Math.sin(w) + 2.4 * Math.sin(a);
				int strand = s == 0 ? 0xFF4E8A3A : 0xFF6B5433;
				v.sphere(C + Math.cos(a) * r, y, C + Math.sin(a) * r, 1.0, (x, yy, z) -> shade(strand, 0.88f + hash(x, yy, z, 1) * 0.2f));
			}
		}
		// Flowers round the ring, bigger ones in front: daisies, roses, cosmos and sprays of forget-me-nots,
		// each with a pair of leaves.
		int n = 13;
		for (int i = 0; i < n; i++) {
			double a = i / (double) n * Math.PI * 2 + Math.PI / 2;
			double k = 21.2 / Voxels.squircle(Math.cos(a), Math.sin(a), 3.2);
			double fx = C + Math.cos(a) * k, fz = C + Math.sin(a) * k;
			double fy = 27.2 + 2.4 * Math.sin(a) + (i % 2) * 2.0;
			double[] out = {Math.cos(a), 0.25, Math.sin(a)};
			double[] tng = {-Math.sin(a), 0, Math.cos(a)};
			for (int s = -1; s <= 1; s += 2) {
				HatKit.leaf(v, fx, fy - 1, fz, new double[] {tng[0] * s, -0.2, tng[2] * s}, out, 8, 2.4, 0, 1.0, s > 0 ? 0xFF3F9B4B : 0xFF2E7A3C);
			}
			int kind = i % 4;
			double big = Math.max(0, Math.sin(a)) * 1.0 + 1.0;
			double cx = fx + out[0] * 1.6, cy = fy + 0.6, cz = fz + out[2] * 1.6;
			if (kind == 0) {
				// a daisy: white petals round a gold middle
				for (int p = 0; p < 12; p++) {
					double pa = p / 12.0 * Math.PI * 2;
					double ux = tng[0] * Math.cos(pa), uy = Math.sin(pa), uz = tng[2] * Math.cos(pa);
					double len = 3.6 * big;
					v.tube(cx, cy, cz, cx + ux * len, cy + uy * len, cz + uz * len, 0.75, 0.6, (x, y, z) -> shade(0xFFFFFFFF, 0.9f + hash(x, y, z, 3) * 0.1f));
				}
				v.sphere(cx + out[0] * 0.7, cy, cz + out[2] * 0.7, 1.6 * big, (x, y, z) -> shade(0xFFF5B82A, 0.85f + hash(x, y, z, 4) * 0.3f));
			} else if (kind == 1) {
				// a rose: a spiral of petals, deep pink
				for (int p = 0; p < 9; p++) {
					double pa = p * 2.4, pr = 0.6 + p * 0.28 * big;
					v.sphere(cx + tng[0] * Math.cos(pa) * pr, cy + Math.sin(pa) * pr, cz + tng[2] * Math.cos(pa) * pr, 1.3 + p * 0.1, (x, y, z) -> shade(0xFFE0457A, 0.8f + hash(x, y, z, 5) * 0.12f + (float) (y - cy) * 0.04f));
				}
				v.sphere(cx + out[0] * 1.2, cy, cz + out[2] * 1.2, 1.2, (x, y, z) -> 0xFF9E1F4E);
			} else if (kind == 2) {
				// a cosmos: eight broad petals, lilac with a darker heart
				for (int p = 0; p < 8; p++) {
					double pa = p / 8.0 * Math.PI * 2 + i;
					double ox = tng[0] * Math.cos(pa) * 2.6 * big, oy = Math.sin(pa) * 2.6 * big, oz = tng[2] * Math.cos(pa) * 2.6 * big;
					v.sphere(cx + ox, cy + oy, cz + oz, 1.5 * big, (x, y, z) -> shade(0xFFB69CFF, 0.9f + hash(x, y, z, 6) * 0.12f));
				}
				v.sphere(cx + out[0] * 1.0, cy, cz + out[2] * 1.0, 1.3, (x, y, z) -> shade(0xFFFFE08A, 0.9f));
			} else {
				// forget-me-nots: a spray of tiny sky-blue flowers with yellow eyes
				for (int p = 0; p < 6; p++) {
					double pa = p * 1.05 + i, pr = 2.6;
					double qx = cx + tng[0] * Math.cos(pa) * pr, qy = cy + Math.sin(pa) * pr, qz = cz + tng[2] * Math.cos(pa) * pr;
					v.sphere(qx, qy, qz, 1.2, (x, y, z) -> shade(0xFF7EC8FF, 0.9f + hash(x, y, z, 7) * 0.12f));
					v.set((int) Math.round(qx + out[0] * 1.2), (int) Math.round(qy), (int) Math.round(qz + out[2] * 1.2), 0xFFFFE08A);
				}
			}
		}
		// Nothing of it goes inside the head.
		v.carve((x, y, z, c) -> Voxels.squircle(x - C, z - C, 6) < 17.8 && y <= 32);
		m.part(HatKit.finish(v), Anchor.HEAD).rotate(-5, 0, 0);
		// A butterfly resting on the front, slowly opening and closing its wings.
		for (int s = -1; s <= 1; s += 2) {
			int sd = s;
			Voxels wing = HatKit.q();
			for (int x = 0; x <= 9; x++)
				for (int z = -6; z <= 7; z++) {
					double fx = x / 9.0;
					boolean upper = z >= 0 && Math.hypot(fx * 1.0, z / 7.5) < 1;
					boolean lower = z < 0 && Math.hypot(fx / 0.75, z / 6.0) < 1;
					if (!upper && !lower) continue;
					double e = upper ? Math.hypot(fx, z / 7.5) : Math.hypot(fx / 0.75, z / 6.0);
					int c = e > 0.82 ? 0xFF1A1414 : (e > 0.74 && Math.floorMod(x + z, 3) == 0) ? 0xFFFFFFFF : mix(0xFFFF9A2E, 0xFFE0661A, (float) fx);
					if (Math.abs(fx * 7.5 - Math.abs(z) * 0.8) < 0.6 && e < 0.74) c = 0xFF2A1A10;
					wing.set(sd > 0 ? x : -1 - x, 0, z, c);
				}
			if (s > 0) wing.box(-1, 0, -5, 0, 1, 6, 0xFF201810);
			m.part(wing, Anchor.HEAD).rotate(-5, 0, 0).at(-1.6f, 9.0f, 5.9f).rotate(-18, 0, 0).motion((mm, t, move) -> {
				float open = (float) (0.5 + 0.5 * Math.sin(t * 0.09));
				mm.rotateZ((float) Math.toRadians(sd * (8 + 62 * open * open)));
			});
		}
		return m.icon(-26, 20);
	}
}
