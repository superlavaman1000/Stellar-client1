package com.stellarclient.cosmetics.shield;

/**
 * A shield skin painted from its {@link ShieldLook}: one texture atlas (front, back, glow and grip side by
 * side) and a grid of cells that says where there is shield, where it is glass and how far each bit stands
 * out. {@link ShieldMesh} builds the 3D shape from the cells. Plain Java, no game classes.
 */
public final class ShieldDesign {
	/** The canvas in shield-model pixels: wider and taller than the vanilla 12 x 22 plate, for other outlines. */
	public static final int UNITS_W = 16, UNITS_H = 24;
	/** Texture pixels per model pixel. */
	public static final int T = 8;
	public static final int TW = UNITS_W * T, TH = UNITS_H * T;
	/** Shape cells per model pixel. */
	public static final int C = 4;
	public static final int CW = UNITS_W * C, CH = UNITS_H * C;
	/** Relief comes in steps of this many model pixels. */
	public static final float STEP = 0.25f;
	public static final int ATLAS_W = 512, ATLAS_H = 256;
	public static final int FRONT_U = 0, BACK_U = TW, GLOW_U = TW * 2, GRIP_U = TW * 3;
	public static final int GRIP_SIZE = 64;
	public static final byte EMPTY = 0, SOLID = 1, GLASS = 2;

	public final ShieldLook look;
	public final byte[] kind = new byte[CW * CH];
	public final float[] height = new float[CW * CH];
	/** Per texture pixel: how far inside the outline it is, in model pixels (0 outside). */
	public final float[] edge = new float[TW * TH];
	/** ARGB, ATLAS_W x ATLAS_H. */
	public final int[] atlas = new int[ATLAS_W * ATLAS_H];
	public final boolean hasGlow;
	public final boolean animated;

	private ShieldDesign(ShieldLook look) {
		this.look = look;
		this.hasGlow = look.hasGlow();
		this.animated = look.animated();
	}

	public static float x(int tx) {
		return (tx + 0.5f) / T - UNITS_W / 2f;
	}

	public static float y(int ty) {
		return (ty + 0.5f) / T - UNITS_H / 2f;
	}

	public static ShieldDesign build(ShieldLook look) {
		ShieldDesign d = new ShieldDesign(look);
		look.prepare();
		int per = T / C;
		// The outline, on the cell grid (leaving the outermost ring of cells empty so every edge gets a wall).
		for (int cy = 1; cy < CH - 1; cy++) {
			for (int cx = 1; cx < CW - 1; cx++) {
				float x = (cx + 0.5f) / C - UNITS_W / 2f, y = (cy + 0.5f) / C - UNITS_H / 2f;
				if (look.inside(x, y)) d.kind[cy * CW + cx] = SOLID;
			}
		}
		// A lone cell sticking out (or a lone hole) reads as noise: drop it.
		for (int cy = 1; cy < CH - 1; cy++) {
			for (int cx = 1; cx < CW - 1; cx++) {
				int i = cy * CW + cx;
				int n = (d.kind[i - 1] != EMPTY ? 1 : 0) + (d.kind[i + 1] != EMPTY ? 1 : 0) + (d.kind[i - CW] != EMPTY ? 1 : 0) + (d.kind[i + CW] != EMPTY ? 1 : 0);
				if (d.kind[i] != EMPTY && n == 0) d.kind[i] = EMPTY;
				else if (d.kind[i] == EMPTY && n == 4) d.kind[i] = SOLID;
			}
		}
		boolean[] mask = new boolean[TW * TH];
		for (int ty = 0; ty < TH; ty++) for (int tx = 0; tx < TW; tx++) mask[ty * TW + tx] = d.kind[(ty / per) * CW + tx / per] != EMPTY;
		distances(mask, d.edge);
		// Glass and relief per cell.
		for (int cy = 0; cy < CH; cy++) {
			for (int cx = 0; cx < CW; cx++) {
				int i = cy * CW + cx;
				if (d.kind[i] == EMPTY) continue;
				float x = (cx + 0.5f) / C - UNITS_W / 2f, y = (cy + 0.5f) / C - UNITS_H / 2f;
				float e = 0;
				for (int k = 0; k < per * per; k++) e += d.edge[(cy * per + k / per) * TW + cx * per + k % per];
				e /= per * per;
				if (look.glass(x, y, e)) {
					d.kind[i] = GLASS;
				} else {
					d.height[i] = Math.round(P.clamp(look.relief(x, y, e), 0, 3) / STEP) * STEP;
				}
			}
		}
		// The front: colours, with the relief shaded in as if lit from the upper left.
		float[] h = new float[TW * TH];
		for (int ty = 0; ty < TH; ty++) {
			for (int tx = 0; tx < TW; tx++) {
				int i = ty * TW + tx;
				byte k = d.kind[(ty / per) * CW + tx / per];
				h[i] = k == EMPTY ? -0.6f : k == GLASS ? -0.3f : look.relief(x(tx), y(ty), d.edge[i]);
			}
		}
		float strength = look.shading();
		final float lx = -0.42f, ly = -0.62f, lz = 0.66f;
		for (int ty = 0; ty < TH; ty++) {
			for (int tx = 0; tx < TW; tx++) {
				int i = ty * TW + tx;
				byte k = d.kind[(ty / per) * CW + tx / per];
				if (k == EMPTY) continue;
				int c = look.front(x(tx), y(ty), d.edge[i]);
				if (k == SOLID && strength > 0) {
					float gx = (h[ty * TW + Math.min(TW - 1, tx + 1)] - h[ty * TW + Math.max(0, tx - 1)]) * T / 2f * strength;
					float gy = (h[Math.min(TH - 1, ty + 1) * TW + tx] - h[Math.max(0, ty - 1) * TW + tx]) * T / 2f * strength;
					float lit = (-gx * lx - gy * ly + lz) / (float) Math.sqrt(gx * gx + gy * gy + 1) / lz;
					c = P.mul(c, P.clamp(0.62f + 0.38f * lit, 0.5f, 1.38f)) | 0xFF000000;
				}
				d.atlas[ty * ATLAS_W + FRONT_U + tx] = k == SOLID ? c | 0xFF000000 : c;
				d.atlas[ty * ATLAS_W + BACK_U + tx] = look.back(x(tx), y(ty), d.edge[i]) | 0xFF000000;
			}
		}
		pad(d.atlas, FRONT_U, mask);
		pad(d.atlas, BACK_U, mask);
		for (int v = 0; v < GRIP_SIZE; v++) {
			for (int u = 0; u < GRIP_SIZE; u++) d.atlas[v * ATLAS_W + GRIP_U + u] = look.grip((u + 0.5f) / GRIP_SIZE, (v + 0.5f) / GRIP_SIZE) | 0xFF000000;
		}
		d.animate(0);
		return d;
	}

	/** Repaints the glow for time t (seconds). */
	public void animate(float t) {
		if (!hasGlow) return;
		int per = T / C;
		for (int ty = 0; ty < TH; ty++) {
			for (int tx = 0; tx < TW; tx++) {
				int i = ty * TW + tx;
				atlas[ty * ATLAS_W + GLOW_U + tx] = kind[(ty / per) * CW + tx / per] == EMPTY ? 0 : look.glow(x(tx), y(ty), edge[i], t);
			}
		}
	}

	/** Spreads the painted colours two pixels past the outline, so the mesh's edges never sample bare texture. */
	private static void pad(int[] atlas, int u0, boolean[] mask) {
		boolean[] have = mask.clone();
		for (int pass = 0; pass < 2; pass++) {
			boolean[] next = have.clone();
			for (int ty = 0; ty < TH; ty++) {
				for (int tx = 0; tx < TW; tx++) {
					if (have[ty * TW + tx]) continue;
					for (int k = 0; k < 4; k++) {
						int nx = tx + (k == 0 ? 1 : k == 1 ? -1 : 0), ny = ty + (k == 2 ? 1 : k == 3 ? -1 : 0);
						if (nx < 0 || ny < 0 || nx >= TW || ny >= TH || !have[ny * TW + nx]) continue;
						atlas[ty * ATLAS_W + u0 + tx] = atlas[ny * ATLAS_W + u0 + nx];
						next[ty * TW + tx] = true;
						break;
					}
				}
			}
			have = next;
		}
	}

	/** For every pixel inside the mask, the distance to the nearest pixel outside it, in model pixels. */
	private static void distances(boolean[] mask, float[] out) {
		final double inf = 1e12;
		double[] sq = new double[TW * TH];
		for (int i = 0; i < sq.length; i++) sq[i] = mask[i] ? inf : 0;
		int n = Math.max(TW, TH);
		double[] f = new double[n], dd = new double[n], z = new double[n + 1];
		int[] v = new int[n];
		for (int x = 0; x < TW; x++) {
			for (int y = 0; y < TH; y++) f[y] = sq[y * TW + x];
			pass(f, TH, dd, v, z);
			for (int y = 0; y < TH; y++) sq[y * TW + x] = dd[y];
		}
		for (int y = 0; y < TH; y++) {
			for (int x = 0; x < TW; x++) f[x] = sq[y * TW + x];
			pass(f, TW, dd, v, z);
			for (int x = 0; x < TW; x++) sq[y * TW + x] = dd[x];
		}
		for (int i = 0; i < sq.length; i++) out[i] = mask[i] ? (float) Math.max(0, (Math.sqrt(sq[i]) - 0.5) / T) : 0;
	}

	/** One line of the exact squared distance transform (lower envelope of parabolas). */
	private static void pass(double[] f, int n, double[] d, int[] v, double[] z) {
		int k = 0;
		v[0] = 0;
		z[0] = -1e30;
		z[1] = 1e30;
		for (int q = 1; q < n; q++) {
			double s;
			while (true) {
				int p = v[k];
				s = ((f[q] + (double) q * q) - (f[p] + (double) p * p)) / (2.0 * q - 2.0 * p);
				if (s <= z[k] && k > 0) k--;
				else break;
			}
			k++;
			v[k] = q;
			z[k] = s;
			z[k + 1] = 1e30;
		}
		k = 0;
		for (int q = 0; q < n; q++) {
			while (z[k + 1] < q) k++;
			int p = v[k];
			d[q] = (double) (q - p) * (q - p) + f[p];
		}
	}
}
