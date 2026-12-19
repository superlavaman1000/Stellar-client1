package com.stellarclient.cosmetics.models;

import static com.stellarclient.cosmetics.voxel.Voxels.glow;
import static com.stellarclient.cosmetics.voxel.Voxels.hash;
import static com.stellarclient.cosmetics.voxel.Voxels.mix;
import static com.stellarclient.cosmetics.voxel.Voxels.shade;

import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Voxels;

/**
 * Shared tools for the hats, which are built from quarter-pixel voxels: the head fills x -16..15, y 0..31,
 * z -16..15 (centre -0.5, -0.5), its outer skin layer reaches two voxels further, so hats start at y = 32 and
 * hug radius 18. Four voxels make a skin pixel.
 */
final class HatKit {
	static final double C = -0.5;
	static final float RES = 0.25f;
	/** The head under the hat (its inner layer): counts as filled for light and hides the faces against it. */
	static final Voxels.Solid HEAD = (x, y, z) -> x >= -16 && x <= 15 && y >= 0 && y <= 31 && z >= -16 && z <= 15;

	private HatKit() {
	}

	static Voxels q() {
		return new Voxels(RES);
	}

	/** Finishes a part that sits on the head: hollows it out, seals the hollows against the head and bakes in its light. */
	static Voxels finish(Voxels v) {
		return v.hollow(3, HEAD).seal(HEAD).light(5, 1f, HEAD);
	}

	/** Finishes a part that is placed away from the head (its own frame): hollows and light only. */
	static Voxels finishFree(Voxels v) {
		return v.hollow(3, null).seal(null).light(4, 1f, null);
	}

	private static double fade(double t) {
		return t * t * (3 - 2 * t);
	}

	/** Smooth value noise in [0, 1) with features about size voxels across. */
	static float noise(double x, double y, double z, double size, int salt) {
		double fx = x / size, fy = y / size, fz = z / size;
		int ix = (int) Math.floor(fx), iy = (int) Math.floor(fy), iz = (int) Math.floor(fz);
		double tx = fade(fx - ix), ty = fade(fy - iy), tz = fade(fz - iz);
		double r = 0;
		for (int i = 0; i < 2; i++)
			for (int j = 0; j < 2; j++)
				for (int k = 0; k < 2; k++) {
					double w = (i == 0 ? 1 - tx : tx) * (j == 0 ? 1 - ty : ty) * (k == 0 ? 1 - tz : tz);
					r += w * hash(ix + i, iy + j, iz + k, salt);
				}
		return (float) r;
	}

	/** A material: the colour with soft blotches (soft) about size voxels across and a fine grain on top. */
	static Voxels.Paint cloth(int argb, double size, float soft, float grain, int salt) {
		return (x, y, z) -> shade(argb, 1 + (noise(x, y, z, size, salt) - 0.5f) * 2 * soft + (hash(x, y, z, salt + 1) - 0.5f) * 2 * grain);
	}

	/** The same colour, as a material, from a colour worked out per voxel. */
	static int cloth(int argb, int x, int y, int z, double size, float soft, float grain, int salt) {
		return shade(argb, 1 + (noise(x, y, z, size, salt) - 0.5f) * 2 * soft + (hash(x, y, z, salt + 1) - 0.5f) * 2 * grain);
	}

	/** Repaints the front-most voxel at x, y. */
	static void front(Voxels v, int x, int y, int argb) {
		for (int z = 160; z >= -160; z--) {
			if (v.has(x, y, z)) {
				v.set(x, y, z, argb);
				return;
			}
		}
	}

	/** Repaints the outermost voxel at y, z on one side (side 1 the wearer's left, +x). */
	static void side(Voxels v, int side, int y, int z, int argb) {
		for (int i = 160; i >= -160; i--) {
			int x = side > 0 ? i : -1 - i;
			if (v.has(x, y, z)) {
				v.set(x, y, z, argb);
				return;
			}
		}
	}

	/** Inside a five-pointed star of outer radius r centred on the origin, point up (inner radius 0.42 r). */
	static boolean star(double x, double y, double r) {
		double d = Math.hypot(x, y);
		if (d > r) return false;
		if (d < r * 0.42 * 0.8) return true;
		double a = Math.atan2(x, y);
		double arm = Math.PI * 2 / 5;
		double k = Math.abs(((a % arm) + arm) % arm - arm / 2);
		// k is 0 at a valley and arm/2 at a point: the edge runs from the valley (0.42 r) to the point (r)
		double ang = arm / 2 - k;
		double vx = 0.42 * r * Math.cos(arm / 2), vy = 0.42 * r * Math.sin(arm / 2);
		double px = d * Math.cos(ang), py = d * Math.sin(ang);
		// inside if on the origin's side of the line from the point (r, 0) to the valley (vx, vy)
		double cross = (vx - r) * (py - 0) - (vy - 0) * (px - r);
		return cross >= 0;
	}

	/** Inside a four-pointed sparkle of radius r (thin arms, a round middle). */
	static boolean sparkle4(double x, double y, double r) {
		double ax = Math.abs(x), ay = Math.abs(y);
		return Math.pow(ax / r, 0.5) + Math.pow(ay / r, 0.5) <= 1.0;
	}

	/**
	 * A cut gem: an ellipsoid whose surface is broken into flat facets, each one shade, a pale table on the
	 * side facing out (fx, fy, fz) and a bright glint at its upper edge.
	 */
	static void gem(Voxels v, double cx, double cy, double cz, double rx, double ry, double rz, int base, double fx, double fy, double fz) {
		double fl = Math.sqrt(fx * fx + fy * fy + fz * fz);
		double ox = fx / fl, oy = fy / fl, oz = fz / fl;
		v.ellipsoid(cx, cy, cz, rx, ry, rz, (x, y, z) -> {
			double nx = (x - cx) / (rx * rx), ny = (y - cy) / (ry * ry), nz = (z - cz) / (rz * rz);
			double nl = Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-9;
			nx /= nl;
			ny /= nl;
			nz /= nl;
			double out = nx * ox + ny * oy + nz * oz;
			if (out > 0.82) return mix(shade(base, 1.25f), 0xFFFFFFFF, 0.18f); // the table
			// facets: the direction rounded to one of eight around the table, two rings deep
			double a = Math.atan2(ny, nx * oz - nz * ox + nx * Math.abs(oy));
			int facet = (int) Math.floor((a + Math.PI) / (Math.PI / 4)) + (out > 0.45 ? 8 : 0);
			float k = 0.72f + 0.5f * hash(facet, 3, 7, 41);
			if (ny > 0.35) k += 0.12f;
			if (ny < -0.4) k -= 0.15f;
			return shade(base, k);
		});
		// the glint: the surface voxel turned most towards the light, above the table
		double hx = ox * 0.8 - 0.25, hy = oy * 0.8 + 0.7, hz = oz * 0.8 + 0.3;
		double best = -9;
		int[] at = null;
		for (int x = (int) Math.floor(cx - rx); x <= (int) Math.ceil(cx + rx); x++)
			for (int y = (int) Math.floor(cy - ry); y <= (int) Math.ceil(cy + ry); y++)
				for (int z = (int) Math.floor(cz - rz); z <= (int) Math.ceil(cz + rz); z++) {
					double dx = (x - cx) / rx, dy = (y - cy) / ry, dz = (z - cz) / rz;
					if (dx * dx + dy * dy + dz * dz > 1) continue;
					double d = (dx * hx + dy * hy + dz * hz) / (Math.sqrt(dx * dx + dy * dy + dz * dz) + 0.3);
					if (d > best) {
						best = d;
						at = new int[] {x, y, z};
					}
				}
		if (at != null) v.set(at[0], at[1], at[2], glow(0xFFFFFFFF));
	}

	/** A pearl: a soft white ball with a faint pink sheen and a bright spot. */
	static void pearl(Voxels v, double cx, double cy, double cz, double r) {
		v.sphere(cx, cy, cz, r, (x, y, z) -> {
			double up = ((y - cy) * 0.8 + (z - cz) * 0.4 - (x - cx) * 0.2) / r;
			int c = mix(0xFFE9DFE6, 0xFFFFFDF6, (float) (0.5 + up * 0.5));
			return up > 0.75 ? 0xFFFFFFFF : c;
		});
	}

	/** A domed rivet or stud on a surface facing (nx, ny, nz): a small ball, bright on top. */
	static void rivet(Voxels v, double cx, double cy, double cz, double r, int metal) {
		v.sphere(cx, cy, cz, r, (x, y, z) -> {
			double up = (y - cy) / r;
			return up > 0.3 ? shade(metal, 1.3f) : up < -0.3 ? shade(metal, 0.72f) : metal;
		});
	}

	/**
	 * A leaf: a thin blade from (ox, oy, oz) pointing along a, its face turned towards out; len and width in
	 * voxels. teeth > 0 cuts that many spiky points along each edge (holly). It curls towards out along its
	 * length (curl voxels at the tip), cups a little across, and has a paler midrib.
	 */
	static void leaf(Voxels v, double ox, double oy, double oz, double[] a, double[] out, double len, double width, int teeth, double curl, int color) {
		a = norm(a);
		double[] b = norm(cross(out, a));
		double[] n = norm(cross(a, b));
		int steps = (int) Math.ceil(len * 3), across = (int) Math.ceil(width * 6);
		for (int i = 0; i <= steps; i++) {
			double u = i / (double) steps;
			double half = width * Math.pow(Math.sin(Math.PI * Math.min(1, u * 1.08)), 0.75);
			if (teeth > 0) half *= 0.78 + 0.32 * Math.abs(Math.sin(u * Math.PI * teeth));
			for (int j = -across; j <= across; j++) {
				double w = j / (double) across;
				if (Math.abs(w) * width > half) continue;
				double bend = curl * u * u + 0.18 * width * w * w;
				double px = ox + a[0] * u * len + b[0] * w * width + n[0] * bend;
				double py = oy + a[1] * u * len + b[1] * w * width + n[1] * bend;
				double pz = oz + a[2] * u * len + b[2] * w * width + n[2] * bend;
				int x = (int) Math.round(px), y = (int) Math.round(py), z = (int) Math.round(pz);
				boolean rib = Math.abs(w) * width < 0.6 && u < 0.92;
				int c = rib ? mix(color, 0xFFD8F0A0, 0.35f) : shade(color, 0.92f + 0.16f * (float) (1 - Math.abs(w)) + hash(x, y, z, 77) * 0.06f);
				// a second, darker layer behind, so the blade has some body
				int bx = (int) Math.round(px - n[0] * 0.9), by = (int) Math.round(py - n[1] * 0.9), bz = (int) Math.round(pz - n[2] * 0.9);
				if (!v.has(bx, by, bz)) v.set(bx, by, bz, shade(color, 0.7f));
				v.set(x, y, z, c);
			}
		}
	}

	static double[] cross(double[] a, double[] b) {
		return new double[] {a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
	}

	static double[] norm(double[] a) {
		double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]) + 1e-9;
		return new double[] {a[0] / l, a[1] / l, a[2] / l};
	}

	/** A berry: a glossy ball with a dark spot where it hangs and a white glint. */
	static void berry(Voxels v, double cx, double cy, double cz, double r, int color) {
		v.sphere(cx, cy, cz, r, (x, y, z) -> shade(color, 0.85f + (float) ((y - cy) / r) * 0.2f));
		v.set((int) Math.round(cx - r * 0.35), (int) Math.round(cy + r * 0.55), (int) Math.round(cz + r * 0.55), 0xFFFFFFFF);
	}

	/** A small four-armed sparkle of glowing voxels around the origin, for {@link #twinkle}. */
	static Voxels sparkle(int arm, int core, int tip) {
		Voxels v = q();
		v.set(0, 0, 0, glow(core));
		for (int i = 1; i <= arm; i++) {
			int c = glow(mix(core, tip, i / (float) arm));
			v.set(i, 0, 0, c);
			v.set(-i, 0, 0, c);
			v.set(0, i, 0, c);
			v.set(0, -i, 0, c);
			if (i < arm) {
				v.set(0, 0, i, c);
				v.set(0, 0, -i, c);
			}
		}
		return v;
	}

	/** Grows a part out of nothing and back for length ticks once every period ticks (a glint, a twinkle). */
	static Model.Motion twinkle(float period, float offset, float length) {
		return (m, t, move) -> {
			float c = ((t + offset) % period + period) % period;
			float s = c < length ? (float) Math.sin(c / length * Math.PI) : 0;
			// a slight turn through the flash, upright (a plus, never an X) at its brightest
			m.rotateZ((float) Math.toRadians(c < length ? (c / length - 0.5f) * 30 : 0));
			m.scale(Math.max(0.001f, s));
		};
	}

	/** A smooth path through the given points (Catmull-Rom), t 0 to 1 spread evenly over the stretches between them. */
	static Path spline(double[]... p) {
		int n = p.length - 1;
		return t -> {
			double f = Math.max(0, Math.min(0.999999, t)) * n;
			int i = (int) f;
			double u = f - i;
			double[] a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(n, i + 2)];
			double[] r = new double[3];
			for (int k = 0; k < 3; k++) {
				r[k] = 0.5 * (2 * b[k] + (-a[k] + c[k]) * u + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * u * u + (-a[k] + 3 * b[k] - 3 * c[k] + d[k]) * u * u * u);
			}
			return r;
		};
	}

	/**
	 * A jingle bell hanging below the origin: a short ribbon loop, a gold ball with a slot round its lower half
	 * and a little ball showing in the slot, bright on top.
	 */
	static Voxels bell(int ribbon, double r) {
		Voxels v = q();
		v.box(-1, -2, -1, 0, 0, 0, (x, y, z) -> shade(ribbon, y == 0 ? 1.1f : 0.9f));
		double cy = -2 - r;
		v.sphere(-0.5, cy, -0.5, r, (x, y, z) -> {
			double up = (y - cy) / r;
			int gold = mix(0xFFB97A16, 0xFFFFE38A, (float) (0.5 + up * 0.5));
			// the slot across the bottom and its round ends
			if (up < -0.2 && Math.abs(x + 0.5) < 0.8 && z >= 0) return 0xFF3A2408;
			if (up > 0.55 && x < 0 && z >= 0) return 0xFFFFF6D0;
			return gold;
		});
		return v;
	}

	/** Swings a hanging part (a bell, a charm): an idle sway, and pulled back as the wearer moves. */
	static Model.Sway pendulum(float amount, float speed, float phase) {
		return (m, pose) -> {
			float idle = (float) Math.sin(pose.t * speed + phase) * amount;
			m.rotateZ((float) Math.toRadians(idle + pose.dragSide * 0.5f));
			m.rotateX((float) Math.toRadians(Math.min(40, pose.drag * 0.22f) + Math.sin(pose.t * speed * 0.8 + phase + 1) * amount * 0.6));
		};
	}

	/**
	 * Draws a flat picture (rows of characters, the first row on top) standing on the surface around the
	 * head: centred at angle a (radians, 0 at the front, towards +x), at distance r from the middle, its
	 * bottom row at y, depth voxels thick. paint gets the character and how far in from the picture's edge
	 * the cell is (0 on the edge), and returns the colour (0 to leave it out).
	 */
	static void emboss(Voxels v, String[] art, double a, double r, double y, int depth, ArtPaint paint) {
		int h = art.length, w = art[0].length();
		double sx = Math.sin(a), sz = Math.cos(a), ux = Math.cos(a), uz = -Math.sin(a);
		double k = r / Voxels.squircle(sx, sz, 4);
		double bx = C + sx * k, bz = C + sz * k;
		for (int row = 0; row < h; row++)
			for (int col = 0; col < w; col++) {
				char ch = art[row].charAt(col);
				if (ch == '.') continue;
				int edge = 9;
				for (int dr = -1; dr <= 1; dr++)
					for (int dc = -1; dc <= 1; dc++) {
						int rr = row + dr, cc = col + dc;
						if (rr < 0 || cc < 0 || rr >= h || cc >= w || art[rr].charAt(cc) == '.') edge = 0;
					}
				for (double su = 0; su < 1; su += 0.5)
					for (double sv = 0; sv < 1; sv += 0.5)
						for (int d = 0; d < depth; d++) {
							double u = col + su - w / 2.0, hy = h - 1 - row + sv;
							double px = bx + ux * u + sx * (d - depth / 2.0), pz = bz + uz * u + sz * (d - depth / 2.0);
							int x = (int) Math.floor(px + 0.5), yy = (int) Math.floor(y + hy), z = (int) Math.floor(pz + 0.5);
							int c = paint.at(ch, d == depth - 1 ? edge : Math.min(edge, 1), x, yy, z);
							if (c != 0) v.set(x, yy, z, c);
						}
			}
	}

	@FunctionalInterface
	interface ArtPaint {
		int at(char ch, int edge, int x, int y, int z);
	}

	/** A point on a lofted tube's centre line, and its radius, for {@link #loft}. */
	@FunctionalInterface
	interface Path {
		double[] at(double t);
	}

	/** The radius of a lofted tube at t along it and angle a around it. */
	@FunctionalInterface
	interface Profile {
		double r(double t, double a);
	}

	/** The colour of a lofted tube at t along it and angle a around it (0 facing +z, then towards +x). */
	@FunctionalInterface
	interface Skin {
		int at(double t, double a, int x, int y, int z);
	}

	/**
	 * A tube along a path whose radius can change with the angle around it as well as along it: folds,
	 * ridges, flattened horns, a bent hat. Every voxel within the radius of its nearest point on the path is
	 * filled; the ends are rounded off.
	 */
	static void loft(Voxels v, Path path, Profile profile, int samples, Skin skin) {
		loft(v, path, profile, samples, 0, skin);
	}

	/** The same, hollow: only the outer shell voxels thick (the hollow is sealed away; see Voxels.seal). */
	static void loft(Voxels v, Path path, Profile profile, int samples, double shell, Skin skin) {
		double[][] c = new double[samples + 1][];
		double[][] tan = new double[samples + 1][];
		double maxR = 0;
		double x0 = 1e9, y0 = 1e9, z0 = 1e9, x1 = -1e9, y1 = -1e9, z1 = -1e9;
		for (int i = 0; i <= samples; i++) {
			c[i] = path.at(i / (double) samples);
			for (int k = 0; k < 16; k++) maxR = Math.max(maxR, profile.r(i / (double) samples, k * Math.PI / 8));
		}
		for (int i = 0; i <= samples; i++) {
			double[] a = c[Math.max(0, i - 1)], b = c[Math.min(samples, i + 1)];
			double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
			double l = Math.sqrt(dx * dx + dy * dy + dz * dz) + 1e-9;
			tan[i] = new double[] {dx / l, dy / l, dz / l};
			x0 = Math.min(x0, c[i][0]);
			y0 = Math.min(y0, c[i][1]);
			z0 = Math.min(z0, c[i][2]);
			x1 = Math.max(x1, c[i][0]);
			y1 = Math.max(y1, c[i][1]);
			z1 = Math.max(z1, c[i][2]);
		}
		for (int x = (int) Math.floor(x0 - maxR); x <= (int) Math.ceil(x1 + maxR); x++)
			for (int y = (int) Math.floor(y0 - maxR); y <= (int) Math.ceil(y1 + maxR); y++)
				for (int z = (int) Math.floor(z0 - maxR); z <= (int) Math.ceil(z1 + maxR); z++) {
					int best = -1;
					double bd = Double.MAX_VALUE;
					for (int i = 0; i <= samples; i++) {
						double dx = x - c[i][0], dy = y - c[i][1], dz = z - c[i][2];
						double d = dx * dx + dy * dy + dz * dz;
						if (d < bd) {
							bd = d;
							best = i;
						}
					}
					if (bd > maxR * maxR) continue;
					double[] p = c[best], tn = tan[best];
					double dx = x - p[0], dy = y - p[1], dz = z - p[2];
					double along = dx * tn[0] + dy * tn[1] + dz * tn[2];
					// beyond the ends: only a rounded cap
					if ((best == 0 && along < -0.5) || (best == samples && along > 0.5)) {
						double t = best / (double) samples;
						if (bd > Math.pow(profile.r(t, 0), 2)) continue;
					}
					double px = dx - along * tn[0], py = dy - along * tn[1], pz = dz - along * tn[2];
					// the frame around the path: u leans towards +z (front), w = tangent x u
					double[] ref = Math.abs(tn[2]) > 0.9 ? new double[] {0, 1, 0} : new double[] {0, 0, 1};
					double rd = ref[0] * tn[0] + ref[1] * tn[1] + ref[2] * tn[2];
					double ux = ref[0] - rd * tn[0], uy = ref[1] - rd * tn[1], uz = ref[2] - rd * tn[2];
					double ul = Math.sqrt(ux * ux + uy * uy + uz * uz) + 1e-9;
					ux /= ul;
					uy /= ul;
					uz /= ul;
					double wx = tn[1] * uz - tn[2] * uy, wy = tn[2] * ux - tn[0] * uz, wz = tn[0] * uy - tn[1] * ux;
					double a = Math.atan2(px * wx + py * wy + pz * wz, px * ux + py * uy + pz * uz);
					double t = best / (double) samples;
					double r = profile.r(t, a);
					double d2 = px * px + py * py + pz * pz;
					if (d2 > r * r) continue;
					if (shell > 0 && d2 < (r - shell) * (r - shell) && bd < (r - shell) * (r - shell)) continue;
					int col = skin.at(t, a, x, y, z);
					if (col != 0) v.set(x, y, z, col);
				}
	}
}
