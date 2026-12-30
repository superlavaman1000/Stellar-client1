package com.stellarclient.cosmetics.sky;

import static com.stellarclient.cosmetics.sky.SkyPaint.*;

import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Draws a sky's picture without the GPU, from the same texture and geometry the game draws: a camera on a hillside
 * looking up at it, the panorama layers sampled per pixel and the sprites (stars, curtains, petals, bolts) laid on
 * top in the same order and tints as one frame of the real thing, then far hills along the bottom. Drawn twice as
 * fine and shrunk, so edges are smooth.
 */
final class SkyPicture {
	private static final int SS = 2;

	private SkyPicture() {
	}

	/** A w x h picture (ARGB) looking at the sky with a vertical field of view of fovY degrees. */
	static int[] render(SkyArt art, SkyMesh mesh, SkyAtlas atlas, int[] tex, int w, int h, float fovY) {
		return render(art, mesh, atlas, tex, w, h, fovY, art.pictureTime(), art.pictureNight(), art.pictureAzimuth(), art.picturePitch());
	}

	/** The same at any moment, time of day and way of looking. */
	static int[] render(SkyArt art, SkyMesh mesh, SkyAtlas atlas, int[] tex, int w, int h, float fovY, float time, float night, float azimuth, float pitch) {
		int W = w * SS, H = h * SS;
		SkyFrame frame = new SkyFrame();
		frame.reset(time, night, 0, 0, true);
		art.frame(frame);
		int fogColor = art.pictureFog(night);
		frame.addHaze(mesh.horizon, (fogColor >> 16 & 255) / 255f, (fogColor >> 8 & 255) / 255f, (fogColor & 255) / 255f);

		// the camera
		float az = (float) (azimuth * Math.PI * 2);
		Vector3f fwd = new Vector3f((float) (Math.sin(az) * Math.cos(pitch)), (float) Math.sin(pitch), (float) (-Math.cos(az) * Math.cos(pitch)));
		Vector3f right = new Vector3f(fwd).cross(0, 1, 0).normalize();
		Vector3f up = new Vector3f(right).cross(fwd).normalize();
		float tanY = (float) Math.tan(Math.toRadians(fovY) / 2), tanX = tanY * W / H;

		float[] r = new float[W * H], g = new float[W * H], b = new float[W * H];
		int fog = art.pictureFog(night);
		java.util.Arrays.fill(r, (fog >> 16 & 255) / 255f);
		java.util.Arrays.fill(g, (fog >> 8 & 255) / 255f);
		java.util.Arrays.fill(b, (fog & 255) / 255f);
		float[][] rays = new float[W * H][];
		for (int py = 0; py < H; py++)
			for (int px = 0; px < W; px++) {
				float sx = ((px + 0.5f) / W * 2 - 1) * tanX, sy = (1 - (py + 0.5f) / H * 2) * tanY;
				Vector3f d = new Vector3f(fwd).add(new Vector3f(right).mul(sx)).add(new Vector3f(up).mul(sy)).normalize();
				rays[py * W + px] = new float[] {d.x, d.y, d.z};
			}

		for (SkyFrame.Draw d : frame.draws()) {
			if (d.section < atlas.layers) layer(atlas, tex, d, rays, r, g, b);
			else sprites(atlas, tex, mesh.sections.get(d.section), d, fwd, right, up, tanX, tanY, W, H, r, g, b);
		}

		// far hills, hazed towards the fog colour at their tops
		int ground = art.pictureGround(night);
		for (int px = 0; px < W; px++) {
			for (int py = 0; py < H; py++) {
				float[] d = rays[py * W + px];
				float e = (float) Math.asin(clamp(d[1], -1, 1));
				float hill = hill(azimuth(d[0], d[2]));
				if (e > hill + 0.004f) continue;
				float edge = sat((hill + 0.004f - e) / 0.008f);
				float haze = 1 - smooth(0, 0.09f, hill - e);
				int c = mix(ground, fog, haze * 0.55f);
				int i = py * W + px;
				r[i] = lerp(r[i], (c >> 16 & 255) / 255f, edge);
				g[i] = lerp(g[i], (c >> 8 & 255) / 255f, edge);
				b[i] = lerp(b[i], (c & 255) / 255f, edge);
			}
		}

		// shrink to size
		int[] out = new int[w * h];
		for (int y = 0; y < h; y++)
			for (int x = 0; x < w; x++) {
				float sr = 0, sg = 0, sb = 0;
				for (int j = 0; j < SS; j++)
					for (int i = 0; i < SS; i++) {
						int k = (y * SS + j) * W + x * SS + i;
						sr += r[k];
						sg += g[k];
						sb += b[k];
					}
				float n = SS * SS;
				out[y * w + x] = rgb(Math.round(sr / n * 255), Math.round(sg / n * 255), Math.round(sb / n * 255));
			}
		return out;
	}

	/** The hills' height (radians above the horizon) at an azimuth: two rolling ranges, the nearer darker. */
	private static float hill(float a) {
		double t = a * Math.PI * 2;
		float n = noise((float) Math.cos(t) * 2.2f, (float) Math.sin(t) * 2.2f, 0.5f, 77) * 0.5f
			+ noise((float) Math.cos(t) * 5.5f, (float) Math.sin(t) * 5.5f, 1.5f, 78) * 0.2f;
		return 0.035f + 0.05f * (n * 0.5f + 0.5f);
	}

	/** A panorama layer: each pixel's ray, turned into the layer's frame, looks up its cube face. */
	private static void layer(SkyAtlas atlas, int[] tex, SkyFrame.Draw d, float[][] rays, float[] r, float[] g, float[] b) {
		Matrix4f inv = new Matrix4f(d.placement).invert();
		Vector3f v = new Vector3f();
		int layer = d.section;
		for (int i = 0; i < rays.length; i++) {
			float[] ray = rays[i];
			inv.transformDirection(ray[0], ray[1], ray[2], v);
			float[] uv = cubeUv(atlas, layer, v.x, v.y, v.z);
			blend(sample(tex, atlas, uv[0], uv[1]), d, 0xFFFFFFFF, i, r, g, b);
		}
	}

	/** Where a direction meets a layer's cube, as atlas uv (the inverse of SkyAtlas.faceDir). */
	private static float[] cubeUv(SkyAtlas atlas, int layer, float x, float y, float z) {
		float ax = Math.abs(x), ay = Math.abs(y), az = Math.abs(z);
		int face;
		float a, bb;
		if (ay >= ax && ay >= az) {
			if (y < 0) {
				face = 0;
				a = x / ay;
				bb = z / ay;
			} else {
				face = 3;
				a = x / ay;
				bb = -z / ay;
			}
		} else if (az >= ax) {
			if (z < 0) {
				face = 1;
				a = x / az;
				bb = -y / az;
			} else {
				face = 2;
				a = x / az;
				bb = y / az;
			}
		} else if (x > 0) {
			face = 4;
			a = y / ax;
			bb = z / ax;
		} else {
			face = 5;
			a = -y / ax;
			bb = z / ax;
		}
		return atlas.faceUv(layer, face, (a + 1) / 2, (bb + 1) / 2);
	}

	/** The atlas's colour at uv, smoothly between texels (as the game's linear filtering). */
	private static int sample(int[] tex, SkyAtlas atlas, float u, float v) {
		float fx = u * SkyAtlas.WIDTH - 0.5f, fy = v * atlas.height - 0.5f;
		int x0 = (int) Math.floor(fx), y0 = (int) Math.floor(fy);
		float tx = fx - x0, ty = fy - y0;
		int x1 = Math.min(SkyAtlas.WIDTH - 1, Math.max(0, x0 + 1)), y1 = Math.min(atlas.height - 1, Math.max(0, y0 + 1));
		x0 = Math.min(SkyAtlas.WIDTH - 1, Math.max(0, x0));
		y0 = Math.min(atlas.height - 1, Math.max(0, y0));
		int c00 = tex[y0 * SkyAtlas.WIDTH + x0], c10 = tex[y0 * SkyAtlas.WIDTH + x1], c01 = tex[y1 * SkyAtlas.WIDTH + x0], c11 = tex[y1 * SkyAtlas.WIDTH + x1];
		return mix(mix(c00, c10, tx), mix(c01, c11, tx), ty);
	}

	/** Blends a texel (times vertex colour and the draw's tint) over pixel i, as the game blends (alpha over). */
	private static void blend(int texel, SkyFrame.Draw d, int vertex, int i, float[] r, float[] g, float[] b) {
		float a = (texel >>> 24) / 255f * (vertex >>> 24) / 255f * d.a;
		if (a <= 0.001f) return;
		a = Math.min(1, a);
		float sr = (texel >> 16 & 255) / 255f * (vertex >> 16 & 255) / 255f * d.r;
		float sg = (texel >> 8 & 255) / 255f * (vertex >> 8 & 255) / 255f * d.g;
		float sb = (texel & 255) / 255f * (vertex & 255) / 255f * d.b;
		r[i] = Math.min(1, sr * a + r[i] * (1 - a));
		g[i] = Math.min(1, sg * a + g[i] * (1 - a));
		b[i] = Math.min(1, sb * a + b[i] * (1 - a));
	}

	/** A section of sprites: each quad, placed, projected and filled (perspective-correct uv and colour). */
	private static void sprites(SkyAtlas atlas, int[] tex, SkyMesh.Section s, SkyFrame.Draw d, Vector3f fwd, Vector3f right, Vector3f up,
		float tanX, float tanY, int W, int H, float[] r, float[] g, float[] b) {
		Vector3f p = new Vector3f();
		float[] sx = new float[4], sy = new float[4], iz = new float[4];
		for (int q = 0; q < s.quads; q++) {
			boolean behind = false;
			for (int k = 0; k < 4; k++) {
				int v = (q * 4 + k) * 5;
				d.placement.transformPosition(s.data[v], s.data[v + 1], s.data[v + 2], p);
				float cz = p.dot(fwd);
				if (cz < 1) {
					behind = true;
					break;
				}
				sx[k] = (p.dot(right) / cz / tanX * 0.5f + 0.5f) * W;
				sy[k] = (0.5f - p.dot(up) / cz / tanY * 0.5f) * H;
				iz[k] = 1 / cz;
			}
			if (behind) continue;
			triangle(atlas, tex, s, d, q, 0, 1, 2, sx, sy, iz, W, H, r, g, b);
			triangle(atlas, tex, s, d, q, 0, 2, 3, sx, sy, iz, W, H, r, g, b);
		}
	}

	private static void triangle(SkyAtlas atlas, int[] tex, SkyMesh.Section s, SkyFrame.Draw d, int q, int i0, int i1, int i2,
		float[] sx, float[] sy, float[] iz, int W, int H, float[] r, float[] g, float[] b) {
		float x0 = sx[i0], y0 = sy[i0], x1 = sx[i1], y1 = sy[i1], x2 = sx[i2], y2 = sy[i2];
		float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
		if (area > -1e-6f) return; // turned away from the camera (or edge on): the game doesn't draw those either
		int minX = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2)))), maxX = Math.min(W - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
		int minY = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2)))), maxY = Math.min(H - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
		if (minX > maxX || minY > maxY) return;
		int v0 = (q * 4 + i0), v1 = (q * 4 + i1), v2 = (q * 4 + i2);
		float[] data = s.data;
		for (int py = minY; py <= maxY; py++)
			for (int px = minX; px <= maxX; px++) {
				float cx = px + 0.5f, cy = py + 0.5f;
				float w0 = ((x1 - cx) * (y2 - cy) - (x2 - cx) * (y1 - cy)) / area;
				float w1 = ((x2 - cx) * (y0 - cy) - (x0 - cx) * (y2 - cy)) / area;
				float w2 = 1 - w0 - w1;
				if (w0 < 0 || w1 < 0 || w2 < 0) continue;
				// perspective-correct weights
				float p0 = w0 * iz[i0], p1 = w1 * iz[i1], p2 = w2 * iz[i2], sum = p0 + p1 + p2;
				p0 /= sum;
				p1 /= sum;
				p2 /= sum;
				float u = data[v0 * 5 + 3] * p0 + data[v1 * 5 + 3] * p1 + data[v2 * 5 + 3] * p2;
				float v = data[v0 * 5 + 4] * p0 + data[v1 * 5 + 4] * p1 + data[v2 * 5 + 4] * p2;
				int col = mix(mix(s.colors[v0], s.colors[v1], p1 / Math.max(1e-6f, p0 + p1)), s.colors[v2], p2);
				blend(sample(tex, atlas, u, v), d, col, py * W + px, r, g, b);
			}
	}

	/** Rounds a picture's corners (radius in pixels) by fading them to clear. */
	static void roundCorners(int[] px, int w, int h, float radius) {
		for (int y = 0; y < h; y++)
			for (int x = 0; x < w; x++) {
				float dx = Math.max(0, Math.max(radius - x - 0.5f, x + 0.5f - (w - radius)));
				float dy = Math.max(0, Math.max(radius - y - 0.5f, y + 0.5f - (h - radius)));
				if (dx == 0 || dy == 0) continue;
				float a = sat(radius - (float) Math.hypot(dx, dy) + 0.5f);
				int i = y * w + x;
				px[i] = argb(Math.round((px[i] >>> 24) * a), px[i]);
			}
	}

}
