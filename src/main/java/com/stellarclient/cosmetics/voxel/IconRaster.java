package com.stellarclient.cosmetics.voxel;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a voxel model into a small picture for shop cards (and the launcher's shop) without the game's
 * renderer: a three-quarter view, lit from the upper left, drawn 4x larger and scaled down for smooth edges,
 * with a soft dark outline so it reads on any card colour.
 */
public final class IconRaster {
	private static final int SS = 4;
	private static final Vector3f LIGHT = new Vector3f(-0.45f, 0.75f, 0.55f).normalize();

	private IconRaster() {
	}

	private record Tri(float[] x, float[] y, float[] z, int[] c, float depth) {
	}

	/** An ARGB picture size x size of the model. */
	public static int[] render(Model model, int size) {
		return render(model, size, model.iconYaw, model.iconPitch, new Model.Pose().idle(model.iconTime, 0));
	}

	/** The same from any side (degrees), at any moment (ticks) of its motion, walking at move (0 to 1). */
	public static int[] render(Model model, int size, float yaw, float pitch, float time, float move) {
		return render(model, size, yaw, pitch, new Model.Pose().idle(time, move));
	}

	/** The same from any side (degrees: turned around y, then tilted), with the wearer in the given pose. */
	public static int[] render(Model model, int size, float yaw, float pitch, Model.Pose pose) {
		Matrix4f view = new Matrix4f()
			.rotateX((float) Math.toRadians(pitch))
			.rotateY((float) Math.toRadians(yaw));
		List<Tri> solid = new ArrayList<>(), glass = new ArrayList<>();
		Matrix4f m = new Matrix4f();
		Vector3f v = new Vector3f(), n = new Vector3f();
		float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
		for (Model.Part part : model.parts) {
			part.transform(pose, 0, m);
			// Body parts hang from the neck; the head sits on it. Shift so all anchors share one frame.
			Matrix4f full = new Matrix4f(view).mul(m);
			Mesh mesh = part.mesh;
			for (int g = 0; g < 3; g++) {
				float[] pos = mesh.pos[g];
				int[] col = mesh.color[g];
				byte[] dir = mesh.dir[g];
				if (dir == null) continue;
				for (int f = 0; f < dir.length; f++) {
					int[] d = Mesh.DIRS[dir[f]];
					full.transformDirection(n.set(d[0], d[1], d[2])).normalize();
					if (n.z < -0.0001f && g != Mesh.GLASS) continue; // facing away
					float shade = g == Mesh.GLOW ? 1.0f : 0.52f + 0.48f * Math.max(0, n.dot(LIGHT)) + 0.08f * Math.max(0, n.y);
					float[] xs = new float[4], ys = new float[4], zs = new float[4];
					int[] cs = new int[4];
					for (int k = 0; k < 4; k++) {
						int i = (f * 4 + k) * 3;
						full.transformPosition(v.set(pos[i], pos[i + 1], pos[i + 2]));
						xs[k] = v.x;
						ys[k] = -v.y;
						zs[k] = v.z;
						cs[k] = Voxels.shade(col[f * 4 + k], Math.min(1.25f, shade));
						minX = Math.min(minX, xs[k]);
						maxX = Math.max(maxX, xs[k]);
						minY = Math.min(minY, ys[k]);
						maxY = Math.max(maxY, ys[k]);
					}
					List<Tri> into = g == Mesh.GLASS ? glass : solid;
					into.add(new Tri(new float[] {xs[0], xs[1], xs[2]}, new float[] {ys[0], ys[1], ys[2]}, new float[] {zs[0], zs[1], zs[2]},
						new int[] {cs[0], cs[1], cs[2]}, (zs[0] + zs[1] + zs[2]) / 3));
					into.add(new Tri(new float[] {xs[0], xs[2], xs[3]}, new float[] {ys[0], ys[2], ys[3]}, new float[] {zs[0], zs[2], zs[3]},
						new int[] {cs[0], cs[2], cs[3]}, (zs[0] + zs[2] + zs[3]) / 3));
				}
			}
		}
		int big = size * SS;
		int[] px = new int[big * big];
		float[] zb = new float[big * big];
		java.util.Arrays.fill(zb, -Float.MAX_VALUE);
		if (minX > maxX) return new int[size * size];
		float pad = size * 0.09f * SS;
		float scale = Math.min((big - 2 * pad) / (maxX - minX), (big - 2 * pad) / (maxY - minY));
		float ox = (big - (maxX - minX) * scale) / 2 - minX * scale;
		float oy = (big - (maxY - minY) * scale) / 2 - minY * scale;
		for (Tri t : solid) fill(t, px, zb, big, scale, ox, oy, false);
		glass.sort((a, b) -> Float.compare(a.depth, b.depth)); // far first
		for (Tri t : glass) fill(t, px, zb, big, scale, ox, oy, true);
		return outline(downsample(px, big, size), size);
	}

	private static void fill(Tri t, int[] px, float[] zb, int big, float s, float ox, float oy, boolean blend) {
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
				if (z < zb[i] - 1e-4f) continue;
				int c = lerp3(t.c, w0, w1, w2);
				if (blend) {
					float a = (c >>> 24) / 255f;
					px[i] = over(px[i], c | 0xFF000000, a);
				} else {
					zb[i] = z;
					px[i] = c | 0xFF000000;
				}
			}
		}
	}

	private static int lerp3(int[] c, float w0, float w1, float w2) {
		int a = (int) ((c[0] >>> 24) * w0 + (c[1] >>> 24) * w1 + (c[2] >>> 24) * w2);
		int r = (int) (((c[0] >> 16) & 255) * w0 + ((c[1] >> 16) & 255) * w1 + ((c[2] >> 16) & 255) * w2);
		int g = (int) (((c[0] >> 8) & 255) * w0 + ((c[1] >> 8) & 255) * w1 + ((c[2] >> 8) & 255) * w2);
		int b = (int) ((c[0] & 255) * w0 + (c[1] & 255) * w1 + (c[2] & 255) * w2);
		return clamp(a) << 24 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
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
				// Put the existing (partly transparent) pixel over the dark rim.
				int rimColor = 0x0A0A14;
				out[i] = over(clamp((int) (rim * 255)) << 24 | rimColor, px[i] | 0xFF000000, self);
			}
		}
		return out;
	}
}
