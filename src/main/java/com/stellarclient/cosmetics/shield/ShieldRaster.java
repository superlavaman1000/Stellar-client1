package com.stellarclient.cosmetics.shield;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws a shield skin into a picture without the game's renderer, for wardrobe and shop cards and the
 * launcher's store: turned a little to show its depth, lit from the upper left, drawn larger and scaled down
 * for smooth edges, with a soft dark outline. Plain Java, no game classes.
 */
public final class ShieldRaster {
	private static final int SS = 3;

	private ShieldRaster() {
	}

	private record Tri(float[] x, float[] y, float[] z, float[] u, float[] v, float[] shade, float depth) {
	}

	/** An ARGB picture size x size of the shield's front, turned yaw degrees to the side and pitch degrees up. */
	public static int[] render(ShieldDesign d, ShieldMesh mesh, int size, float yaw, float pitch) {
		double cy = Math.cos(Math.toRadians(yaw)), sy = Math.sin(Math.toRadians(yaw));
		double cp = Math.cos(Math.toRadians(pitch)), sp = Math.sin(Math.toRadians(pitch));
		float[] light = {-0.42f, -0.62f, -0.66f};
		List<List<Tri>> tris = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
		float minX = 1e9f, minY = 1e9f, maxX = -1e9f, maxY = -1e9f;
		float[] xs = new float[4], ys = new float[4], zs = new float[4], us = new float[4], vs = new float[4], sh = new float[4];
		for (int g = 0; g < 3; g++) {
			float[] data = mesh.data[g];
			for (int f = 0; f < mesh.faces(g); f++) {
				float[] n = ShieldMesh.NORMALS[mesh.normal[g][f]];
				double nx = n[0] * cy + n[2] * sy, nz0 = -n[0] * sy + n[2] * cy;
				double ny = n[1] * cp - nz0 * sp, nz = n[1] * sp + nz0 * cp;
				float lit = g == ShieldMesh.GLOW ? 1 : (float) (0.6 + 0.5 * Math.max(0, nx * light[0] + ny * light[1] + nz * light[2]));
				for (int k = 0; k < 4; k++) {
					int i = f * 24 + k * 6;
					double x = data[i], y = data[i + 1], z = data[i + 2];
					double x1 = x * cy + z * sy, z1 = -x * sy + z * cy;
					xs[k] = (float) x1;
					ys[k] = (float) (y * cp - z1 * sp);
					zs[k] = (float) (y * sp + z1 * cp);
					us[k] = data[i + 3];
					vs[k] = data[i + 4];
					sh[k] = data[i + 5] * lit;
					minX = Math.min(minX, xs[k]);
					maxX = Math.max(maxX, xs[k]);
					minY = Math.min(minY, ys[k]);
					maxY = Math.max(maxY, ys[k]);
				}
				for (int t = 0; t < 2; t++) {
					int a = 0, b = t == 0 ? 1 : 2, c = t == 0 ? 2 : 3;
					tris.get(g).add(new Tri(new float[] {xs[a], xs[b], xs[c]}, new float[] {ys[a], ys[b], ys[c]}, new float[] {zs[a], zs[b], zs[c]},
						new float[] {us[a], us[b], us[c]}, new float[] {vs[a], vs[b], vs[c]}, new float[] {sh[a], sh[b], sh[c]}, (zs[a] + zs[b] + zs[c]) / 3));
				}
			}
		}
		int big = size * SS;
		int[] px = new int[big * big];
		float[] zb = new float[big * big];
		java.util.Arrays.fill(zb, Float.MAX_VALUE);
		float pad = size * 0.07f * SS;
		float scale = Math.min((big - 2 * pad) / (maxX - minX), (big - 2 * pad) / (maxY - minY));
		float ox = (big - (maxX - minX) * scale) / 2 - minX * scale;
		float oy = (big - (maxY - minY) * scale) / 2 - minY * scale;
		for (Tri t : tris.get(ShieldMesh.SOLID)) fill(d, t, px, zb, big, scale, ox, oy, ShieldMesh.SOLID);
		List<Tri> glass = tris.get(ShieldMesh.GLASS);
		glass.sort((a, b) -> Float.compare(b.depth, a.depth)); // far first
		for (Tri t : glass) fill(d, t, px, zb, big, scale, ox, oy, ShieldMesh.GLASS);
		for (Tri t : tris.get(ShieldMesh.GLOW)) fill(d, t, px, zb, big, scale, ox, oy, ShieldMesh.GLOW);
		return outline(downsample(px, big, size), size);
	}

	private static void fill(ShieldDesign d, Tri t, int[] px, float[] zb, int big, float s, float ox, float oy, int group) {
		float x0 = t.x[0] * s + ox, y0 = t.y[0] * s + oy;
		float x1 = t.x[1] * s + ox, y1 = t.y[1] * s + oy;
		float x2 = t.x[2] * s + ox, y2 = t.y[2] * s + oy;
		float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
		if (Math.abs(area) < 1e-6f) return;
		int minx = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2))));
		int maxx = Math.min(big - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
		int miny = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2))));
		int maxy = Math.min(big - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
		for (int y = miny; y <= maxy; y++) {
			float py = y + 0.5f;
			for (int x = minx; x <= maxx; x++) {
				float pxf = x + 0.5f;
				float w0 = ((x1 - pxf) * (y2 - py) - (x2 - pxf) * (y1 - py)) / area;
				float w1 = ((x2 - pxf) * (y0 - py) - (x0 - pxf) * (y2 - py)) / area;
				float w2 = 1 - w0 - w1;
				if (w0 < -1e-4f || w1 < -1e-4f || w2 < -1e-4f) continue;
				float z = w0 * t.z[0] + w1 * t.z[1] + w2 * t.z[2];
				int i = y * big + x;
				if (z > zb[i] + (group == ShieldMesh.SOLID ? 0 : 1e-3f)) continue;
				float u = w0 * t.u[0] + w1 * t.u[1] + w2 * t.u[2], v = w0 * t.v[0] + w1 * t.v[1] + w2 * t.v[2];
				int tu = Math.max(0, Math.min(ShieldDesign.ATLAS_W - 1, (int) (u * ShieldDesign.ATLAS_W)));
				int tv = Math.max(0, Math.min(ShieldDesign.ATLAS_H - 1, (int) (v * ShieldDesign.ATLAS_H)));
				int c = d.atlas[tv * ShieldDesign.ATLAS_W + tu];
				float a = (c >>> 24) / 255f;
				if (a < 0.02f) continue;
				float shade = w0 * t.shade[0] + w1 * t.shade[1] + w2 * t.shade[2];
				if (group == ShieldMesh.SOLID) {
					zb[i] = z;
					px[i] = P.mul(c, shade) | 0xFF000000;
				} else if (group == ShieldMesh.GLASS) {
					px[i] = over(px[i], P.mul(c, shade) | 0xFF000000, a);
				} else {
					int base = px[i];
					float ba = (base >>> 24) / 255f;
					if (ba < 0.02f) continue;
					px[i] = P.add(base, c, a);
				}
			}
		}
	}

	private static int clamp(int v) {
		return Math.max(0, Math.min(255, v));
	}

	/** Paints src (opaque colour) over dst with opacity a. */
	private static int over(int dst, int src, float a) {
		float da = (dst >>> 24) / 255f;
		float oa = a + da * (1 - a);
		if (oa <= 0) return 0;
		int r = (int) ((((src >> 16) & 255) * a + ((dst >> 16) & 255) * da * (1 - a)) / oa);
		int g = (int) ((((src >> 8) & 255) * a + ((dst >> 8) & 255) * da * (1 - a)) / oa);
		int b = (int) (((src & 255) * a + (dst & 255) * da * (1 - a)) / oa);
		return clamp((int) (oa * 255)) << 24 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
	}

	private static int[] downsample(int[] px, int big, int size) {
		int[] out = new int[size * size];
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				float a = 0, r = 0, g = 0, b = 0;
				for (int dy = 0; dy < SS; dy++) {
					for (int dx = 0; dx < SS; dx++) {
						int p = px[(y * SS + dy) * big + x * SS + dx];
						float pa = (p >>> 24) / 255f;
						a += pa;
						r += ((p >> 16) & 255) * pa;
						g += ((p >> 8) & 255) * pa;
						b += (p & 255) * pa;
					}
				}
				if (a <= 0) continue;
				out[y * size + x] = clamp(Math.round(a / (SS * SS) * 255)) << 24 | clamp(Math.round(r / a)) << 16
					| clamp(Math.round(g / a)) << 8 | clamp(Math.round(b / a));
			}
		}
		return out;
	}

	/** A soft dark rim one pixel wide around the shape. */
	private static int[] outline(int[] px, int size) {
		int[] out = px.clone();
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int i = y * size + x;
				float self = (px[i] >>> 24) / 255f;
				if (self >= 0.99f) continue;
				float near = 0;
				for (int dy = -1; dy <= 1; dy++) {
					for (int dx = -1; dx <= 1; dx++) {
						int nx = x + dx, ny = y + dy;
						if (nx < 0 || ny < 0 || nx >= size || ny >= size) continue;
						near = Math.max(near, (px[ny * size + nx] >>> 24) / 255f * (dx != 0 && dy != 0 ? 0.6f : 1f));
					}
				}
				float rim = near * 0.55f;
				if (rim <= self) continue;
				out[i] = over(clamp((int) (rim * 255)) << 24 | 0x0A0A14, px[i] | 0xFF000000, self);
			}
		}
		return out;
	}
}
