package com.stellarclient.cosmetics.voxel;

import java.util.Map;

/**
 * A voxel model baked into faces: only the outside faces of each voxel, each corner darkened by ambient
 * occlusion (how many neighbours crowd it), so creases and joins read like Minecraft's smooth lighting.
 *
 * <p>Positions are in skin pixels in the author frame (+x left, +y up, +z forward). Faces come in three
 * groups by material: solid, glowing (lit at full brightness) and glass (see-through).
 */
public final class Mesh {
	public static final int SOLID = 0, GLOW = 1, GLASS = 2;

	/** Per group: 4 corners per face, 3 floats each. */
	public final float[][] pos = new float[3][];
	/** Per group: 4 corner colours per face (ARGB, ambient occlusion applied). */
	public final int[][] color = new int[3][];
	/** Per group: the face direction (0..5, see DIRS). */
	public final byte[][] dir = new byte[3][];
	public final float minX, minY, minZ, maxX, maxY, maxZ;

	/** Unit normals for +x, -x, +y, -y, +z, -z. */
	public static final int[][] DIRS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
	private static final float[] AO = {0.58f, 0.72f, 0.86f, 1.0f};

	private Mesh(float res, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
		this.minX = minX * res;
		this.minY = minY * res;
		this.minZ = minZ * res;
		this.maxX = (maxX + 1) * res;
		this.maxY = (maxY + 1) * res;
		this.maxZ = (maxZ + 1) * res;
	}

	/** Faces in all groups. */
	public int faces() {
		return faces(SOLID) + faces(GLOW) + faces(GLASS);
	}

	public int faces(int group) {
		return dir[group] == null ? 0 : dir[group].length;
	}

	static int group(int argb) {
		int a = argb >>> 24;
		return a == 0xFF ? SOLID : a == Voxels.GLOW ? GLOW : GLASS;
	}

	static Mesh bake(Voxels v) {
		Mesh m = new Mesh(v.res, v.minX, v.minY, v.minZ, v.maxX, v.maxY, v.maxZ);
		FloatList[] pos = {new FloatList(), new FloatList(), new FloatList()};
		IntList[] col = {new IntList(), new IntList(), new IntList()};
		ByteList[] dirs = {new ByteList(), new ByteList(), new ByteList()};
		float r = v.res;
		for (Map.Entry<Long, Integer> e : v.cells.entrySet()) {
			long k = e.getKey();
			int x = (int) ((k >>> 42) & 0x1FFFFF) - 4096, y = (int) ((k >>> 21) & 0x1FFFFF) - 4096, z = (int) (k & 0x1FFFFF) - 4096;
			int c = e.getValue();
			int g = group(c);
			for (int d = 0; d < 6; d++) {
				int[] n = DIRS[d];
				Integer other = v.cells.get(Voxels.key(x + n[0], y + n[1], z + n[2]));
				// Hidden behind a neighbour, unless that neighbour is glass and this voxel isn't.
				if (other != null && (group(other) != GLASS || g == GLASS)) continue;
				// Turned into a sealed hollow or the head: never seen.
				if (other == null && v.hidden != null && v.hidden.at(x + n[0], y + n[1], z + n[2])) continue;
				int[][] corners = corners(d);
				for (int[] q : corners) {
					pos[g].add((x + q[0]) * r);
					pos[g].add((y + q[1]) * r);
					pos[g].add((z + q[2]) * r);
					float ao = g == GLOW ? 1f : AO[occlusion(v, x, y, z, d, q)];
					col[g].add(Voxels.shade(c, ao));
				}
				dirs[g].add((byte) d);
			}
		}
		for (int g = 0; g < 3; g++) {
			m.pos[g] = pos[g].toArray();
			m.color[g] = col[g].toArray();
			m.dir[g] = dirs[g].toArray();
		}
		return m;
	}

	/**
	 * The four corners (0 or 1 offsets from the voxel's low corner) of a face, wound counter-clockwise seen
	 * from outside.
	 */
	static int[][] corners(int d) {
		return switch (d) {
			case 0 -> new int[][] {{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}};
			case 1 -> new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}};
			case 2 -> new int[][] {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}};
			case 3 -> new int[][] {{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}};
			case 4 -> new int[][] {{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}};
			default -> new int[][] {{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}};
		};
	}

	/** 0 (most occluded) to 3 (open) for one corner of a face, from the voxels in the layer in front of it. */
	private static int occlusion(Voxels v, int x, int y, int z, int d, int[] q) {
		int[] n = DIRS[d];
		// The two axes along the face.
		int a1, a2;
		if (n[0] != 0) {
			a1 = 1;
			a2 = 2;
		} else if (n[1] != 0) {
			a1 = 0;
			a2 = 2;
		} else {
			a1 = 0;
			a2 = 1;
		}
		int[] base = {x + n[0], y + n[1], z + n[2]};
		int[] s1 = base.clone(), s2 = base.clone(), cr = base.clone();
		int o1 = q[a1] == 0 ? -1 : 1, o2 = q[a2] == 0 ? -1 : 1;
		s1[a1] += o1;
		s2[a2] += o2;
		cr[a1] += o1;
		cr[a2] += o2;
		boolean b1 = solidAt(v, s1), b2 = solidAt(v, s2), bc = solidAt(v, cr);
		if (b1 && b2) return 0;
		return 3 - ((b1 ? 1 : 0) + (b2 ? 1 : 0) + (bc ? 1 : 0));
	}

	private static boolean solidAt(Voxels v, int[] p) {
		Integer c = v.cells.get(Voxels.key(p[0], p[1], p[2]));
		return c != null && group(c) != GLASS;
	}

	private static final class FloatList {
		float[] a = new float[256];
		int n;

		void add(float f) {
			if (n == a.length) a = java.util.Arrays.copyOf(a, n * 2);
			a[n++] = f;
		}

		float[] toArray() {
			return java.util.Arrays.copyOf(a, n);
		}
	}

	private static final class IntList {
		int[] a = new int[256];
		int n;

		void add(int i) {
			if (n == a.length) a = java.util.Arrays.copyOf(a, n * 2);
			a[n++] = i;
		}

		int[] toArray() {
			return java.util.Arrays.copyOf(a, n);
		}
	}

	private static final class ByteList {
		byte[] a = new byte[64];
		int n;

		void add(byte b) {
			if (n == a.length) a = java.util.Arrays.copyOf(a, n * 2);
			a[n++] = b;
		}

		byte[] toArray() {
			return java.util.Arrays.copyOf(a, n);
		}
	}
}
