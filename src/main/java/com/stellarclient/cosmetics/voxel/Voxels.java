package com.stellarclient.cosmetics.voxel;

import java.util.HashMap;
import java.util.Map;

/**
 * A sparse grid of coloured voxels, plus the sculpting tools used to build cosmetics from it.
 *
 * <p>Coordinates are whole voxels in the "author" frame: +x is the wearer's left, +y is up, +z is forward
 * (the way the wearer faces). A voxel's size in skin pixels is set by {@link #res} (0.5 = half a pixel, so
 * curves come out smoother than the skin while still looking like Minecraft).
 *
 * <p>Colours are ARGB. The alpha byte also picks the material: 0xFF solid, {@link #GLOW} solid and lit at
 * full brightness, anything lower is see-through glass of that opacity.
 */
public final class Voxels {
	public static final int GLOW = 0xFE;

	public final float res;
	final Map<Long, Integer> cells = new HashMap<>();
	int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
	int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

	public Voxels(float res) {
		this.res = res;
	}

	public Voxels() {
		this(0.5f);
	}

	static long key(int x, int y, int z) {
		return ((long) (x + 4096) << 42) | ((long) (y + 4096) << 21) | (z + 4096);
	}

	/**
	 * Shapes paint through this: a colour of 0 leaves the voxel as it was, so a paint can leave gaps without
	 * cutting holes in what was built before it (the Santa hat's cone used to bite into its fur band).
	 */
	private void fill(int x, int y, int z, int argb) {
		if (argb != 0) set(x, y, z, argb);
	}

	/** Sets a voxel; a colour of 0 removes it instead (to carve on purpose). */
	public void set(int x, int y, int z, int argb) {
		if (argb == 0) {
			cells.remove(key(x, y, z));
			return;
		}
		cells.put(key(x, y, z), argb);
		minX = Math.min(minX, x);
		minY = Math.min(minY, y);
		minZ = Math.min(minZ, z);
		maxX = Math.max(maxX, x);
		maxY = Math.max(maxY, y);
		maxZ = Math.max(maxZ, z);
	}

	public int get(int x, int y, int z) {
		Integer c = cells.get(key(x, y, z));
		return c == null ? 0 : c;
	}

	public boolean has(int x, int y, int z) {
		return cells.containsKey(key(x, y, z));
	}

	public void clear(int x, int y, int z) {
		cells.remove(key(x, y, z));
	}

	public int size() {
		return cells.size();
	}

	// ---- colour helpers ----

	/** A colour function of a voxel's position, so shapes can be shaded, striped or speckled. */
	@FunctionalInterface
	public interface Paint {
		int at(int x, int y, int z);
	}

	public static Paint solid(int argb) {
		return (x, y, z) -> argb;
	}

	/** Stable pseudo-random number in [0, 1) for a voxel and a salt. */
	public static float hash(int x, int y, int z, int salt) {
		int h = x * 374761393 + y * 668265263 + z * 2147483647 + salt * 1274126177;
		h = (h ^ (h >>> 13)) * 1274126177;
		h ^= h >>> 16;
		return (h & 0xFFFFFF) / (float) 0x1000000;
	}

	/** The colour with a little random light/dark variation per voxel, like a Minecraft texture. */
	public static Paint speckle(int argb, float amount, int salt) {
		return (x, y, z) -> shade(argb, 1 + (hash(x, y, z, salt) - 0.5f) * 2 * amount);
	}

	/** Blends from a to b as t goes 0 to 1. Keeps a's alpha. */
	public static int mix(int a, int b, float t) {
		t = Math.max(0, Math.min(1, t));
		int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
		int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
		int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
		return (a & 0xFF000000) | r << 16 | g << 8 | bl;
	}

	/** Brightens (k &gt; 1) or darkens (k &lt; 1) a colour, keeping alpha. */
	public static int shade(int argb, float k) {
		int r = Math.min(255, Math.max(0, (int) (((argb >> 16) & 255) * k)));
		int g = Math.min(255, Math.max(0, (int) (((argb >> 8) & 255) * k)));
		int b = Math.min(255, Math.max(0, (int) ((argb & 255) * k)));
		return (argb & 0xFF000000) | r << 16 | g << 8 | b;
	}

	public static int glow(int rgb) {
		return GLOW << 24 | (rgb & 0xFFFFFF);
	}

	public static int glass(int rgb, int alpha) {
		return Math.min(0xFD, alpha) << 24 | (rgb & 0xFFFFFF);
	}

	// ---- shapes ----

	/** Every voxel from (x0, y0, z0) to (x1, y1, z1), inclusive. */
	public Voxels box(int x0, int y0, int z0, int x1, int y1, int z1, Paint p) {
		for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++)
			for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
				for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) fill(x, y, z, p.at(x, y, z));
		return this;
	}

	public Voxels box(int x0, int y0, int z0, int x1, int y1, int z1, int argb) {
		return box(x0, y0, z0, x1, y1, z1, solid(argb));
	}

	/** An ellipsoid centred on (cx, cy, cz) (voxel centres) with radii rx, ry, rz. */
	public Voxels ellipsoid(double cx, double cy, double cz, double rx, double ry, double rz, Paint p) {
		for (int x = (int) Math.floor(cx - rx); x <= (int) Math.ceil(cx + rx); x++)
			for (int y = (int) Math.floor(cy - ry); y <= (int) Math.ceil(cy + ry); y++)
				for (int z = (int) Math.floor(cz - rz); z <= (int) Math.ceil(cz + rz); z++) {
					double dx = (x - cx) / rx, dy = (y - cy) / ry, dz = (z - cz) / rz;
					if (dx * dx + dy * dy + dz * dz <= 1.0) fill(x, y, z, p.at(x, y, z));
				}
		return this;
	}

	public Voxels sphere(double cx, double cy, double cz, double r, Paint p) {
		return ellipsoid(cx, cy, cz, r, r, r, p);
	}

	public Voxels sphere(double cx, double cy, double cz, double r, int argb) {
		return sphere(cx, cy, cz, r, solid(argb));
	}

	/** A shell: the ellipsoid minus a smaller one inside it (thickness in voxels). */
	public Voxels shell(double cx, double cy, double cz, double rx, double ry, double rz, double thick, Paint p) {
		for (int x = (int) Math.floor(cx - rx); x <= (int) Math.ceil(cx + rx); x++)
			for (int y = (int) Math.floor(cy - ry); y <= (int) Math.ceil(cy + ry); y++)
				for (int z = (int) Math.floor(cz - rz); z <= (int) Math.ceil(cz + rz); z++) {
					double dx = (x - cx) / rx, dy = (y - cy) / ry, dz = (z - cz) / rz;
					double ix = (x - cx) / (rx - thick), iy = (y - cy) / (ry - thick), iz = (z - cz) / (rz - thick);
					if (dx * dx + dy * dy + dz * dz <= 1.0 && ix * ix + iy * iy + iz * iz > 1.0) fill(x, y, z, p.at(x, y, z));
				}
		return this;
	}

	/** A vertical (y) cylinder or cone frustum: radius r0 at y0 to r1 at y1, centred on (cx, cz). */
	public Voxels column(double cx, double cz, int y0, int y1, double r0, double r1, Paint p) {
		int lo = Math.min(y0, y1), hi = Math.max(y0, y1);
		double rmax = Math.max(r0, r1);
		for (int y = lo; y <= hi; y++) {
			double t = hi == lo ? 0 : (y - y0) / (double) (y1 - y0);
			double r = r0 + (r1 - r0) * t;
			for (int x = (int) Math.floor(cx - rmax); x <= (int) Math.ceil(cx + rmax); x++)
				for (int z = (int) Math.floor(cz - rmax); z <= (int) Math.ceil(cz + rmax); z++) {
					double dx = x - cx, dz = z - cz;
					if (dx * dx + dz * dz <= r * r) fill(x, y, z, p.at(x, y, z));
				}
		}
		return this;
	}

	/** A flat ring around the y axis (a halo, a brim): radius rIn to rOut, from y0 to y1. */
	public Voxels ring(double cx, double cz, int y0, int y1, double rIn, double rOut, Paint p) {
		for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
			for (int x = (int) Math.floor(cx - rOut); x <= (int) Math.ceil(cx + rOut); x++)
				for (int z = (int) Math.floor(cz - rOut); z <= (int) Math.ceil(cz + rOut); z++) {
					double d = Math.hypot(x - cx, z - cz);
					if (d <= rOut && d >= rIn) fill(x, y, z, p.at(x, y, z));
				}
		return this;
	}

	/** A torus around the y axis: ring radius R, tube radius r. */
	public Voxels torus(double cx, double cy, double cz, double big, double small, Paint p) {
		for (int x = (int) Math.floor(cx - big - small); x <= (int) Math.ceil(cx + big + small); x++)
			for (int y = (int) Math.floor(cy - small); y <= (int) Math.ceil(cy + small); y++)
				for (int z = (int) Math.floor(cz - big - small); z <= (int) Math.ceil(cz + big + small); z++) {
					double q = Math.hypot(x - cx, z - cz) - big;
					double dy = y - cy;
					if (q * q + dy * dy <= small * small) fill(x, y, z, p.at(x, y, z));
				}
		return this;
	}

	/** A round tube from a to b with radius r0 at a and r1 at b (branches, horns, antlers, handles). */
	public Voxels tube(double ax, double ay, double az, double bx, double by, double bz, double r0, double r1, Paint p) {
		double r = Math.max(r0, r1);
		int x0 = (int) Math.floor(Math.min(ax, bx) - r), x1 = (int) Math.ceil(Math.max(ax, bx) + r);
		int y0 = (int) Math.floor(Math.min(ay, by) - r), y1 = (int) Math.ceil(Math.max(ay, by) + r);
		int z0 = (int) Math.floor(Math.min(az, bz) - r), z1 = (int) Math.ceil(Math.max(az, bz) + r);
		double dx = bx - ax, dy = by - ay, dz = bz - az;
		double len2 = dx * dx + dy * dy + dz * dz;
		for (int x = x0; x <= x1; x++)
			for (int y = y0; y <= y1; y++)
				for (int z = z0; z <= z1; z++) {
					double t = len2 == 0 ? 0 : ((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / len2;
					t = Math.max(0, Math.min(1, t));
					double px = ax + dx * t - x, py = ay + dy * t - y, pz = az + dz * t - z;
					double rr = r0 + (r1 - r0) * t;
					if (px * px + py * py + pz * pz <= rr * rr) fill(x, y, z, p.at(x, y, z));
				}
		return this;
	}

	/** A flat shape in the x-y plane at depth z0..z1: every (x, y) for which inside(x, y) is true. */
	public Voxels slab(int x0, int y0, int x1, int y1, int z0, int z1, Mask inside, Paint p) {
		for (int x = x0; x <= x1; x++)
			for (int y = y0; y <= y1; y++)
				if (inside.test(x, y)) for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) fill(x, y, z, p.at(x, y, z));
		return this;
	}

	@FunctionalInterface
	public interface Mask {
		boolean test(int x, int y);
	}

	/** Paints a single voxel only where one already exists (for details on a surface). */
	public Voxels paint(int x, int y, int z, int argb) {
		if (has(x, y, z)) set(x, y, z, argb);
		return this;
	}

	/** Repaints every voxel for which the predicate holds. */
	public Voxels recolor(Where where, Paint p) {
		for (Map.Entry<Long, Integer> e : cells.entrySet()) {
			long k = e.getKey();
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			if (where.test(x, y, z, e.getValue())) e.setValue(p.at(x, y, z));
		}
		return this;
	}

	/** Removes every voxel for which the predicate holds. */
	public Voxels carve(Where where) {
		cells.entrySet().removeIf(e -> {
			long k = e.getKey();
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			return where.test(x, y, z, e.getValue());
		});
		return this;
	}

	@FunctionalInterface
	public interface Where {
		boolean test(int x, int y, int z, int color);
	}

	/** Copies every voxel mirrored across x = 0 (x becomes -1 - x), for symmetric halves. */
	public Voxels mirrorX() {
		Map<Long, Integer> copy = new HashMap<>(cells);
		for (Map.Entry<Long, Integer> e : copy.entrySet()) {
			long k = e.getKey();
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			set(-1 - x, y, z, e.getValue());
		}
		return this;
	}


	/** A point on a curve, for sweep: t goes 0 to 1. */
	@FunctionalInterface
	public interface Curve {
		double[] at(double t);
	}

	/** Radius along a sweep. */
	@FunctionalInterface
	public interface Radius {
		double at(double t);
	}

	/** Paint along a sweep: t along the curve plus the voxel. */
	@FunctionalInterface
	public interface SweepPaint {
		int at(double t, int x, int y, int z);
	}

	/**
	 * A smooth tapered tube along a curve (a bent Santa hat, a horn, a tail): spheres of radius r(t) placed
	 * densely along curve(t). Later voxels keep the colour of the earliest sphere that reached them.
	 */
	public Voxels sweep(Curve curve, Radius radius, int steps, SweepPaint paint) {
		java.util.Set<Long> done = new java.util.HashSet<>();
		for (int i = 0; i <= steps; i++) {
			double t = i / (double) steps;
			double[] c = curve.at(t);
			double r = radius.at(t);
			for (int x = (int) Math.floor(c[0] - r); x <= (int) Math.ceil(c[0] + r); x++)
				for (int y = (int) Math.floor(c[1] - r); y <= (int) Math.ceil(c[1] + r); y++)
					for (int z = (int) Math.floor(c[2] - r); z <= (int) Math.ceil(c[2] + r); z++) {
						double dx = x - c[0], dy = y - c[1], dz = z - c[2];
						if (dx * dx + dy * dy + dz * dz > r * r) continue;
						if (!done.add(key(x, y, z))) continue;
						fill(x, y, z, paint.at(t, x, y, z));
					}
		}
		return this;
	}

	/** Distance in the rounded-square (superellipse) sense: p = 2 is a circle, higher is squarer. */
	public static double squircle(double dx, double dz, double p) {
		return Math.pow(Math.pow(Math.abs(dx), p) + Math.pow(Math.abs(dz), p), 1 / p);
	}

	/** A ring with rounded-square edges around the y axis, to fit snugly round the blocky head. */
	public Voxels squareRing(double cx, double cz, int y0, int y1, double rIn, double rOut, double p, Paint paint) {
		for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++)
			for (int x = (int) Math.floor(cx - rOut); x <= (int) Math.ceil(cx + rOut); x++)
				for (int z = (int) Math.floor(cz - rOut); z <= (int) Math.ceil(cz + rOut); z++) {
					double d = squircle(x - cx, z - cz, p);
					if (d <= rOut && d >= rIn) fill(x, y, z, paint.at(x, y, z));
				}
		return this;
	}

	/** Space inside the shape's closed hollows, and the head under a hat (see seal): faces turned to it are never drawn. */
	Solid hidden;

	/**
	 * Marks the hollows: empty space the outside can't reach without passing through the shape or through
	 * around (the head under a hat). Faces turned into a hollow or into around are left out of the mesh, so a
	 * hat built as a thin shell draws no more than its outside does. Call it when the shape is finished.
	 */
	public Voxels seal(Solid around) {
		if (cells.isEmpty()) return this;
		int x0 = minX - 1, y0 = minY - 1, z0 = minZ - 1;
		int nx = maxX - minX + 3, ny = maxY - minY + 3, nz = maxZ - minZ + 3;
		boolean[] wall = new boolean[nx * ny * nz];
		for (long k : cells.keySet()) {
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			wall[((x - x0) * ny + (y - y0)) * nz + (z - z0)] = true;
		}
		if (around != null) {
			for (int x = 0; x < nx; x++)
				for (int y = 0; y < ny; y++)
					for (int z = 0; z < nz; z++) if (around.at(x + x0, y + y0, z + z0)) wall[(x * ny + y) * nz + z] = true;
		}
		// flood the empty space in from the edges of the box; whatever it can't reach is a hollow
		boolean[] outside = new boolean[wall.length];
		int[] queue = new int[wall.length];
		int head = 0, tail = 0;
		for (int x = 0; x < nx; x++)
			for (int y = 0; y < ny; y++)
				for (int z = 0; z < nz; z++) {
					if (x != 0 && y != 0 && z != 0 && x != nx - 1 && y != ny - 1 && z != nz - 1) continue;
					int i = (x * ny + y) * nz + z;
					if (wall[i] || outside[i]) continue;
					outside[i] = true;
					queue[tail++] = i;
				}
		int[] step = {ny * nz, -ny * nz, nz, -nz, 1, -1};
		while (head < tail) {
			int i = queue[head++];
			int x = i / (ny * nz), y = (i / nz) % ny, z = i % nz;
			for (int d = 0; d < 6; d++) {
				if (d == 0 && x == nx - 1 || d == 1 && x == 0 || d == 2 && y == ny - 1 || d == 3 && y == 0 || d == 4 && z == nz - 1 || d == 5 && z == 0) continue;
				int j = i + step[d];
				if (wall[j] || outside[j]) continue;
				outside[j] = true;
				queue[tail++] = j;
			}
		}
		Solid prev = hidden;
		hidden = (x, y, z) -> {
			if (around != null && around.at(x, y, z)) return true;
			if (prev != null && prev.at(x, y, z)) return true;
			int gx = x - x0, gy = y - y0, gz = z - z0;
			if (gx < 0 || gy < 0 || gz < 0 || gx >= nx || gy >= ny || gz >= nz) return false;
			int i = (gx * ny + gy) * nz + gz;
			return !wall[i] && !outside[i];
		};
		return this;
	}

	/**
	 * Hollows the shape out, keeping a skin depth voxels thick (counted in steps to the empty space outside
	 * it; around counts as filled, so the skin against the head goes too). Use with {@link #seal} so the
	 * hollow costs nothing to draw: a big hat stays light to store and send.
	 */
	public Voxels hollow(int depth, Solid around) {
		if (cells.isEmpty()) return this;
		int x0 = minX - 1, y0 = minY - 1, z0 = minZ - 1;
		int nx = maxX - minX + 3, ny = maxY - minY + 3, nz = maxZ - minZ + 3;
		int[] dist = new int[nx * ny * nz];
		java.util.Arrays.fill(dist, Integer.MAX_VALUE);
		boolean[] full = new boolean[dist.length];
		for (long k : cells.keySet()) {
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			full[((x - x0) * ny + (y - y0)) * nz + (z - z0)] = true;
		}
		int[] queue = new int[dist.length];
		int head = 0, tail = 0;
		for (int x = 0; x < nx; x++)
			for (int y = 0; y < ny; y++)
				for (int z = 0; z < nz; z++) {
					int i = (x * ny + y) * nz + z;
					if (full[i] || around != null && around.at(x + x0, y + y0, z + z0)) continue;
					dist[i] = 0;
					queue[tail++] = i;
				}
		int[] step = {ny * nz, -ny * nz, nz, -nz, 1, -1};
		while (head < tail) {
			int i = queue[head++];
			int x = i / (ny * nz), y = (i / nz) % ny, z = i % nz;
			for (int d = 0; d < 6; d++) {
				if (d == 0 && x == nx - 1 || d == 1 && x == 0 || d == 2 && y == ny - 1 || d == 3 && y == 0 || d == 4 && z == nz - 1 || d == 5 && z == 0) continue;
				int j = i + step[d];
				if (!full[j] || dist[j] != Integer.MAX_VALUE) continue;
				dist[j] = dist[i] + 1;
				queue[tail++] = j;
			}
		}
		cells.keySet().removeIf(k -> {
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			return dist[((x - x0) * ny + (y - y0)) * nz + (z - z0)] > depth;
		});
		return this;
	}

	/** Space that isn't part of a shape but counts as filled when lighting it (the head under a hat). */
	@FunctionalInterface
	public interface Solid {
		boolean at(int x, int y, int z);
	}

	/**
	 * Bakes soft light into the colours, so a shape reads as rounded even before the game lights it: each
	 * voxel's surface direction is worked out from the empty space within radius voxels of it, then the voxel
	 * is brightened where it faces up towards the light (above and a little in front), darkened where it
	 * faces down, and darkened in creases and folds where the shape crowds round it (edges catch a little
	 * extra light). Glowing voxels are left alone and glass gets half. around marks extra space that counts as
	 * filled (the head, so a hat is shaded where it meets it), as do the hollows marked by seal; around may be null. strength 1 is the usual amount.
	 */
	public Voxels light(int radius, float strength, Solid around) {
		if (cells.isEmpty()) return this;
		int pad = radius + 1;
		int x0 = minX - pad, y0 = minY - pad, z0 = minZ - pad;
		int nx = maxX - minX + 1 + 2 * pad, ny = maxY - minY + 1 + 2 * pad, nz = maxZ - minZ + 1 + 2 * pad;
		boolean[] full = new boolean[nx * ny * nz];
		for (long k : cells.keySet()) {
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			full[((x - x0) * ny + (y - y0)) * nz + (z - z0)] = true;
		}
		if (around != null || hidden != null) {
			for (int x = 0; x < nx; x++)
				for (int y = 0; y < ny; y++)
					for (int z = 0; z < nz; z++) {
						int wx = x + x0, wy = y + y0, wz = z + z0;
						if (around != null && around.at(wx, wy, wz) || hidden != null && hidden.at(wx, wy, wz)) full[(x * ny + y) * nz + z] = true;
					}
		}
		java.util.List<int[]> offsets = new java.util.ArrayList<>();
		// how open a voxel on a flat surface is: the half of its neighbourhood above it
		int above = 0;
		for (int dx = -radius; dx <= radius; dx++)
			for (int dy = -radius; dy <= radius; dy++)
				for (int dz = -radius; dz <= radius; dz++) {
					int d2 = dx * dx + dy * dy + dz * dz;
					if (d2 > 0 && d2 <= radius * radius) offsets.add(new int[] {dx, dy, dz});
					if (d2 > 0 && d2 <= radius * radius && dy > 0) above++;
				}
		float flat = above / (float) offsets.size();
		float lx = 0.28f, ly = 1f, lz = 0.42f;
		float ll = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
		lx /= ll;
		ly /= ll;
		lz /= ll;
		Map<Long, Integer> lit = new HashMap<>();
		for (Map.Entry<Long, Integer> e : cells.entrySet()) {
			int c = e.getValue();
			int a = c >>> 24;
			if (a == GLOW) continue;
			long k = e.getKey();
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			int gx = x - x0, gy = y - y0, gz = z - z0;
			float sx = 0, sy = 0, sz = 0;
			int empty = 0;
			for (int[] o : offsets) {
				if (full[((gx + o[0]) * ny + (gy + o[1])) * nz + (gz + o[2])]) continue;
				sx += o[0];
				sy += o[1];
				sz += o[2];
				empty++;
			}
			if (empty == 0) continue; // inside: never seen
			float len = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
			// a thin sheet has empty space on both sides: its direction is unclear, so it gets no slope light
			float sure = Math.min(1, len / (empty * 0.35f + 1e-3f));
			float facing = len < 1e-3f ? 0 : (sx * lx + sy * ly + sz * lz) / len * sure;
			float open = empty / (float) offsets.size();
			float crease = Math.max(-0.32f, Math.min(0.08f, (open - flat) * 0.7f));
			float f = 1 + strength * (0.22f * facing - 0.04f + crease);
			if (a != 0xFF) f = 1 + (f - 1) * 0.5f;
			lit.put(k, shade(c, f));
		}
		cells.putAll(lit);
		return this;
	}

	/**
	 * The same shape with voxels twice the size, for drawing it far away where the fine detail can't be seen
	 * anyway: a big voxel is filled where at least two of its eight small ones are, in their average colour.
	 */
	public Voxels coarse() {
		Voxels c = new Voxels(res * 2);
		Map<Long, int[]> sum = new HashMap<>();
		for (Map.Entry<Long, Integer> e : cells.entrySet()) {
			long k = e.getKey();
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			int col = e.getValue();
			int[] a = sum.computeIfAbsent(key(Math.floorDiv(x, 2), Math.floorDiv(y, 2), Math.floorDiv(z, 2)), q -> new int[8]);
			a[0]++;
			a[1] += (col >> 16) & 255;
			a[2] += (col >> 8) & 255;
			a[3] += col & 255;
			a[4 + Mesh.group(col)]++;
			a[7] = Math.max(a[7], col >>> 24 == 0xFF || col >>> 24 == GLOW ? 0 : col >>> 24);
		}
		for (Map.Entry<Long, int[]> e : sum.entrySet()) {
			int[] a = e.getValue();
			if (a[0] < 2) continue;
			long k = e.getKey();
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			int g = a[4] >= a[5] && a[4] >= a[6] ? Mesh.SOLID : a[5] >= a[6] ? Mesh.GLOW : Mesh.GLASS;
			int alpha = g == Mesh.SOLID ? 0xFF : g == Mesh.GLOW ? GLOW : Math.max(0x40, a[7]);
			c.set(x, y, z, alpha << 24 | (a[1] / a[0]) << 16 | (a[2] / a[0]) << 8 | a[3] / a[0]);
		}
		Solid fine = hidden;
		if (fine != null) c.hidden = (x, y, z) -> fine.at(2 * x, 2 * y, 2 * z) && fine.at(2 * x + 1, 2 * y + 1, 2 * z + 1);
		return c;
	}

	public Mesh bake() {
		return Mesh.bake(this);
	}
}
