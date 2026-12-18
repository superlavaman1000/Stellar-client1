package com.stellarclient.cosmetics.shield;

import static com.stellarclient.cosmetics.shield.ShieldDesign.ATLAS_H;
import static com.stellarclient.cosmetics.shield.ShieldDesign.ATLAS_W;
import static com.stellarclient.cosmetics.shield.ShieldDesign.C;
import static com.stellarclient.cosmetics.shield.ShieldDesign.CH;
import static com.stellarclient.cosmetics.shield.ShieldDesign.CW;
import static com.stellarclient.cosmetics.shield.ShieldDesign.T;

import java.util.Arrays;

/**
 * The 3D shape of a shield skin, in the vanilla shield model's space (model pixels, y down; the vanilla plate
 * spans z -2 to -1 with its front at -2 and the grip behind it): a front face per cell at its relief height,
 * walls wherever the height drops or the shield ends, a flat back, glass as a single pane, and the grip.
 * Faces come in three groups: solid, glass (see-through) and glow (the front again, lit by itself).
 * Plain Java, no game classes.
 */
public final class ShieldMesh {
	public static final int SOLID = 0, GLASS = 1, GLOW = 2;
	public static final float FRONT_Z = -2, BACK_Z = -1, GLASS_Z = -1.5f;
	/** Unit normals by index. */
	public static final float[][] NORMALS = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
	private static final int PX = 0, NX = 1, PY = 2, NY = 3, PZ = 4, NZ = 5;

	/** Per group: x, y, z, u, v, shade for each of a face's four corners (24 floats a face). */
	public final float[][] data = new float[3][];
	/** Per group: each face's normal index. */
	public final byte[][] normal = new byte[3][];
	public float minX = 99, minY = 99, maxX = -99, maxY = -99, minZ = 99, maxZ = -99;

	private final Buf[] bufs = {new Buf(), new Buf(), new Buf()};

	public int faces(int group) {
		return normal[group].length;
	}

	public static ShieldMesh build(ShieldDesign d) {
		ShieldMesh m = new ShieldMesh();
		int[] key = new int[CW * CH];
		// Fronts, merged into rectangles of one height.
		for (int i = 0; i < key.length; i++) key[i] = d.kind[i] == ShieldDesign.SOLID ? 1 + Math.round(d.height[i] / ShieldDesign.STEP) : 0;
		m.rects(key, (x0, y0, x1, y1, k) -> {
			float z = FRONT_Z - (k - 1) * ShieldDesign.STEP;
			m.flat(SOLID, x0, y0, x1, y1, z, ShieldDesign.FRONT_U, NZ, 1f);
			if (d.hasGlow) m.flat(GLOW, x0, y0, x1, y1, z, ShieldDesign.GLOW_U, NZ, 1f);
		});
		// Glass panes.
		for (int i = 0; i < key.length; i++) key[i] = d.kind[i] == ShieldDesign.GLASS ? 1 : 0;
		m.rects(key, (x0, y0, x1, y1, k) -> {
			m.flat(GLASS, x0, y0, x1, y1, GLASS_Z, ShieldDesign.FRONT_U, NZ, 1f);
			if (d.hasGlow) m.flat(GLOW, x0, y0, x1, y1, GLASS_Z, ShieldDesign.GLOW_U, NZ, 1f);
		});
		// The back.
		for (int i = 0; i < key.length; i++) key[i] = d.kind[i] == ShieldDesign.SOLID ? 1 : 0;
		m.rects(key, (x0, y0, x1, y1, k) -> m.flat(SOLID, x0, y0, x1, y1, BACK_Z, ShieldDesign.BACK_U, PZ, 1f));
		m.walls(d);
		m.grip();
		for (int g = 0; g < 3; g++) {
			m.data[g] = m.bufs[g].floats();
			m.normal[g] = m.bufs[g].normals();
		}
		return m;
	}

	private interface RectSink {
		void rect(int x0, int y0, int x1, int y1, int key);
	}

	/** Covers every non-zero cell with rectangles of equal key, as few as a simple greedy pass finds. */
	private void rects(int[] key, RectSink sink) {
		boolean[] done = new boolean[key.length];
		for (int y = 0; y < CH; y++) {
			for (int x = 0; x < CW; x++) {
				int k = key[y * CW + x];
				if (k == 0 || done[y * CW + x]) continue;
				int x1 = x + 1;
				while (x1 < CW && key[y * CW + x1] == k && !done[y * CW + x1]) x1++;
				int y1 = y + 1;
				grow:
				while (y1 < CH) {
					for (int i = x; i < x1; i++) if (key[y1 * CW + i] != k || done[y1 * CW + i]) break grow;
					y1++;
				}
				for (int j = y; j < y1; j++) for (int i = x; i < x1; i++) done[j * CW + i] = true;
				sink.rect(x, y, x1, y1, k);
			}
		}
	}

	private static float ux(int cell) {
		return cell / (float) C - ShieldDesign.UNITS_W / 2f;
	}

	private static float uy(int cell) {
		return cell / (float) C - ShieldDesign.UNITS_H / 2f;
	}

	/** A face in the x-y plane over cells x0..x1, y0..y1 at depth z, textured from the atlas region at u0. */
	private void flat(int group, int x0, int y0, int x1, int y1, float z, int u0, int n, float shade) {
		float ax = ux(x0), bx = ux(x1), ay = uy(y0), by = uy(y1);
		float per = T / (float) C;
		float au = (u0 + x0 * per) / ATLAS_W, bu = (u0 + x1 * per) / ATLAS_W, av = y0 * per / ATLAS_H, bv = y1 * per / ATLAS_H;
		bufs[group].quad(n, ax, ay, z, au, av, shade, bx, ay, z, bu, av, shade, bx, by, z, bu, bv, shade, ax, by, z, au, bv, shade);
		bounds(ax, ay, z);
		bounds(bx, by, z);
	}

	/** The level a wall beside this cell drops to: its own relief, or the back for empty cells and glass. */
	private static float level(ShieldDesign d, int cx, int cy) {
		if (cx < 0 || cy < 0 || cx >= CW || cy >= CH) return -1;
		int i = cy * CW + cx;
		return d.kind[i] == ShieldDesign.SOLID ? d.height[i] : -1;
	}

	private void walls(ShieldDesign d) {
		float per = T / (float) C;
		// Walls facing up (-y) and down (+y): runs along x.
		for (int side = 0; side < 2; side++) {
			int dy = side == 0 ? -1 : 1;
			for (int cy = 0; cy < CH; cy++) {
				int start = -1;
				float top = 0, low = 0;
				for (int cx = 0; cx <= CW; cx++) {
					float a = cx < CW ? level(d, cx, cy) : -1, b = cx < CW ? level(d, cx, cy + dy) : -1;
					boolean wall = a > b;
					if (start >= 0 && (!wall || a != top || b != low)) {
						float y = uy(side == 0 ? cy : cy + 1);
						float v = (cy * per + (side == 0 ? 0.5f : per - 0.5f)) / ATLAS_H;
						float u0 = (ShieldDesign.FRONT_U + start * per) / ATLAS_W, u1 = (ShieldDesign.FRONT_U + cx * per) / ATLAS_W;
						float zt = FRONT_Z - top, zl = FRONT_Z - low;
						float deep = low < 0 ? 0.74f : 0.6f;
						bufs[SOLID].quad(side == 0 ? NY : PY, ux(start), y, zt, u0, v, 0.92f, ux(cx), y, zt, u1, v, 0.92f, ux(cx), y, zl, u1, v, deep, ux(start), y, zl, u0, v, deep);
						start = -1;
					}
					if (wall && start < 0) {
						start = cx;
						top = a;
						low = b;
					}
				}
			}
		}
		// Walls facing left (-x) and right (+x): runs along y.
		for (int side = 0; side < 2; side++) {
			int dx = side == 0 ? -1 : 1;
			for (int cx = 0; cx < CW; cx++) {
				int start = -1;
				float top = 0, low = 0;
				for (int cy = 0; cy <= CH; cy++) {
					float a = cy < CH ? level(d, cx, cy) : -1, b = cy < CH ? level(d, cx + dx, cy) : -1;
					boolean wall = a > b;
					if (start >= 0 && (!wall || a != top || b != low)) {
						float x = ux(side == 0 ? cx : cx + 1);
						float u = (ShieldDesign.FRONT_U + cx * per + (side == 0 ? 0.5f : per - 0.5f)) / ATLAS_W;
						float v0 = start * per / ATLAS_H, v1 = cy * per / ATLAS_H;
						float zt = FRONT_Z - top, zl = FRONT_Z - low;
						float deep = low < 0 ? 0.74f : 0.6f;
						bufs[SOLID].quad(side == 0 ? NX : PX, x, uy(start), zt, u, v0, 0.92f, x, uy(cy), zt, u, v1, 0.92f, x, uy(cy), zl, u, v1, deep, x, uy(start), zl, u, v0, deep);
						start = -1;
					}
					if (wall && start < 0) {
						start = cy;
						top = a;
						low = b;
					}
				}
			}
		}
	}

	/** The grip: the vanilla handle's box (2 x 6 x 6 behind the plate), textured from the atlas's grip square. */
	private void grip() {
		float x0 = -1, x1 = 1, y0 = -3, y1 = 3, z0 = BACK_Z, z1 = 5;
		Buf b = bufs[SOLID];
		float s = ShieldDesign.GRIP_SIZE;
		float gu = ShieldDesign.GRIP_U / (float) ATLAS_W, gw = s / ATLAS_W, gh = s / ATLAS_H;
		float e = 0.5f / s; // half a pixel in from the square's edge
		float ua = gu + gw * e, ub = gu + gw * (1 - e), va = gh * e, vb = gh * (1 - e);
		float um = gu + gw * 0.5f, uq = gu + gw * 0.36f, ur = gu + gw * 0.64f;
		b.quad(PX, x1, y0, z0, ua, va, 0.8f, x1, y0, z1, ub, va, 1, x1, y1, z1, ub, vb, 1, x1, y1, z0, ua, vb, 0.8f);
		b.quad(NX, x0, y0, z0, ua, va, 0.8f, x0, y0, z1, ub, va, 1, x0, y1, z1, ub, vb, 1, x0, y1, z0, ua, vb, 0.8f);
		b.quad(PZ, x0, y0, z1, uq, va, 1, x1, y0, z1, ur, va, 1, x1, y1, z1, ur, vb, 1, x0, y1, z1, uq, vb, 1);
		b.quad(NY, x0, y0, z0, um, va, 0.8f, x1, y0, z0, um, va, 0.8f, x1, y0, z1, um, va, 1, x0, y0, z1, um, va, 1);
		b.quad(PY, x0, y1, z0, um, vb, 0.7f, x1, y1, z0, um, vb, 0.7f, x1, y1, z1, um, vb, 0.85f, x0, y1, z1, um, vb, 0.85f);
		bounds(x0, y0, z0);
		bounds(x1, y1, z1);
	}

	private void bounds(float x, float y, float z) {
		minX = Math.min(minX, x);
		maxX = Math.max(maxX, x);
		minY = Math.min(minY, y);
		maxY = Math.max(maxY, y);
		minZ = Math.min(minZ, z);
		maxZ = Math.max(maxZ, z);
	}

	private static final class Buf {
		float[] f = new float[24 * 256];
		byte[] n = new byte[256];
		int count;

		void quad(int normal, float... v) {
			if (count == n.length) {
				n = Arrays.copyOf(n, count * 2);
				f = Arrays.copyOf(f, count * 2 * 24);
			}
			System.arraycopy(v, 0, f, count * 24, 24);
			n[count++] = (byte) normal;
		}

		float[] floats() {
			return Arrays.copyOf(f, count * 24);
		}

		byte[] normals() {
			return Arrays.copyOf(n, count);
		}
	}
}
