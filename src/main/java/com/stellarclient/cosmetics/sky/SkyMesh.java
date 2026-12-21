package com.stellarclient.cosmetics.sky;

import java.util.ArrayList;
import java.util.List;

/**
 * A sky's geometry: sections of textured quads round the camera (position, atlas uv, colour), each drawn by itself
 * with its own placement and tint every frame (see {@link SkyFrame}), so animation never rebuilds a mesh. Section 0
 * and up are the panorama layers (one cube each, like vanilla's End sky); the sky adds the rest (stars, curtains,
 * cloud bands, petals, bolts). Every quad is wound to face the camera, as the sky pipeline culls back faces.
 */
public final class SkyMesh {
	/** Half the panorama cube's size, as vanilla's End sky. */
	public static final float CUBE = 100;

	public static final class Section {
		final List<float[]> verts = new ArrayList<>();
		final List<Integer> cols = new ArrayList<>();
		/** x, y, z, u, v per vertex. */
		float[] data;
		int[] colors;
		int quads;
		/** The uploaded vertex buffer, on versions that keep one (see SkyGpu). */
		Object gpu;

		void bake() {
			data = new float[verts.size() * 5];
			colors = new int[verts.size()];
			for (int i = 0; i < verts.size(); i++) {
				float[] v = verts.get(i);
				System.arraycopy(v, 0, data, i * 5, 5);
				colors[i] = cols.get(i);
			}
			quads = verts.size() / 4;
			verts.clear();
			cols.clear();
		}
	}

	final List<Section> sections = new ArrayList<>();
	final SkyAtlas atlas;

	SkyMesh(SkyAtlas atlas) {
		this.atlas = atlas;
	}

	/** Starts a new section; returns its index. */
	public int begin() {
		sections.add(new Section());
		return sections.size() - 1;
	}

	private Section last() {
		return sections.get(sections.size() - 1);
	}

	/** Adds a quad to the section being built, turned to face the camera. Corners in order round the quad. */
	public void quad(float[] p0, float[] p1, float[] p2, float[] p3, float u0, float v0, float u1, float v1, int c0, int c1, int c2, int c3) {
		float[][] p = {p0, p1, p2, p3};
		float[][] uv = {{u0, v0}, {u0, v1}, {u1, v1}, {u1, v0}};
		int[] c = {c0, c1, c2, c3};
		// normal by the right-hand rule; it must point at the camera (the origin)
		float ax = p1[0] - p0[0], ay = p1[1] - p0[1], az = p1[2] - p0[2];
		float bx = p2[0] - p0[0], by = p2[1] - p0[1], bz = p2[2] - p0[2];
		float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
		float cx = (p0[0] + p2[0]) / 2, cy = (p0[1] + p2[1]) / 2, cz = (p0[2] + p2[2]) / 2;
		boolean flip = nx * cx + ny * cy + nz * cz > 0;
		Section s = last();
		for (int k = 0; k < 4; k++) {
			int i = flip ? 3 - k : k;
			s.verts.add(new float[] {p[i][0], p[i][1], p[i][2], uv[i][0], uv[i][1]});
			s.cols.add(c[i]);
		}
	}

	public void quad(float[] p0, float[] p1, float[] p2, float[] p3, float[] uvRect, int color) {
		quad(p0, p1, p2, p3, uvRect[0], uvRect[1], uvRect[2], uvRect[3], color, color, color, color);
	}

	/** The panorama cube of a layer: six faces, as vanilla's End sky lays them out. Returns the section. */
	int cube(int layer) {
		int s = begin();
		for (int face = 0; face < 6; face++) {
			float[][] corners = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
			float[][] p = new float[4][];
			float[][] uv = new float[4][];
			for (int k = 0; k < 4; k++) {
				float[] d = SkyAtlas.faceDir(face, corners[k][0], corners[k][1]);
				p[k] = new float[] {d[0] * CUBE, d[1] * CUBE, d[2] * CUBE};
				uv[k] = atlas.faceUv(layer, face, (corners[k][0] + 1) / 2, (corners[k][1] + 1) / 2);
			}
			Section sec = last();
			// added straight (the End sky's winding already faces in)
			for (int k = 0; k < 4; k++) {
				sec.verts.add(new float[] {p[k][0], p[k][1], p[k][2], uv[k][0], uv[k][1]});
				sec.cols.add(0xFFFFFFFF);
			}
		}
		return s;
	}

	/** A point at distance r in the direction of azimuth (0 to 1, from north towards east) and elevation (radians). */
	static float[] at(float azimuth, float elevation, float r) {
		double a = azimuth * Math.PI * 2;
		float h = (float) Math.cos(elevation) * r;
		return new float[] {(float) Math.sin(a) * h, (float) Math.sin(elevation) * r, (float) -Math.cos(a) * h};
	}

	/**
	 * A band round the sky (a curtain of light or a ring of cloud): from azimuth a0 to a1 (0 to 1, may wrap past 1),
	 * from elevation e0 to e1 (radians) at distance r, with the strip's texture stretched along it (u repeating
	 * `repeat` times). fold sways the band's path to and fro along the sky (above 1 it doubles back on itself, like a
	 * folding curtain), waveFreq times along it, and ripples its edges up and down a little. Its colour fades out over
	 * endFade at both ends.
	 */
	void band(int strip, float a0, float a1, float e0, float e1, float r, int segments, float repeat, float fold, float waveFreq, float phase, int color, float endFade) {
		float[] rect = atlas.strip(strip);
		float span = a1 - a0, w = (float) (waveFreq * Math.PI * 2);
		for (int i = 0; i < segments; i++) {
			float t0 = i / (float) segments, t1 = (i + 1) / (float) segments;
			float az0 = a0 + span * (t0 + fold * (float) Math.sin(t0 * w + phase) / w), az1 = a0 + span * (t1 + fold * (float) Math.sin(t1 * w + phase) / w);
			float lo0 = e0 + 0.04f * (float) Math.sin(t0 * w * 1.7f + phase * 1.3f), lo1 = e0 + 0.04f * (float) Math.sin(t1 * w * 1.7f + phase * 1.3f);
			float hi0 = e1 + 0.06f * (float) Math.sin(t0 * w * 0.8f + phase * 0.7f), hi1 = e1 + 0.06f * (float) Math.sin(t1 * w * 0.8f + phase * 0.7f);
			// the u of this piece within the strip (repeats wrap round the strip, which tiles)
			float uu0 = t0 * repeat, uu1 = t1 * repeat;
			float base = (float) Math.floor(uu0);
			uu0 -= base;
			uu1 -= base;
			float u0 = rect[0] + (rect[2] - rect[0]) * uu0, u1 = rect[0] + (rect[2] - rect[0]) * uu1;
			float f0 = endFade <= 0 ? 1 : SkyPaint.smooth(0, endFade, Math.min(t0, 1 - t0));
			float f1 = endFade <= 0 ? 1 : SkyPaint.smooth(0, endFade, Math.min(t1, 1 - t1));
			int c0 = SkyPaint.argb(Math.round((color >>> 24) * f0), color), c1 = SkyPaint.argb(Math.round((color >>> 24) * f1), color);
			float[] p00 = at(az0, lo0, r), p01 = at(az0, hi0, r), p11 = at(az1, hi1, r), p10 = at(az1, lo1, r);
			// v runs from the strip's bottom (rect[3]) at the low edge to its top (rect[1]) at the high one
			quadUv(p00, p01, p11, p10, u0, rect[3], u0, rect[1], u1, rect[1], u1, rect[3], c0, c0, c1, c1);
		}
	}

	private void quadUv(float[] p0, float[] p1, float[] p2, float[] p3, float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3,
		int c0, int c1, int c2, int c3) {
		float[][] p = {p0, p1, p2, p3};
		float[][] uv = {{u0, v0}, {u1, v1}, {u2, v2}, {u3, v3}};
		int[] c = {c0, c1, c2, c3};
		float ax = p1[0] - p0[0], ay = p1[1] - p0[1], az = p1[2] - p0[2];
		float bx = p2[0] - p0[0], by = p2[1] - p0[1], bz = p2[2] - p0[2];
		float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
		float cx = (p0[0] + p2[0]) / 2, cy = (p0[1] + p2[1]) / 2, cz = (p0[2] + p2[2]) / 2;
		boolean flip = nx * cx + ny * cy + nz * cz > 0;
		Section s = last();
		for (int k = 0; k < 4; k++) {
			int i = flip ? 3 - k : k;
			s.verts.add(new float[] {p[i][0], p[i][1], p[i][2], uv[i][0], uv[i][1]});
			s.cols.add(c[i]);
		}
	}

	/**
	 * A sprite facing the camera at a direction (unit vector) and distance r, size wide and tall (world units),
	 * turned by spin radians round the line of sight.
	 */
	void sprite(int sprite, float dx, float dy, float dz, float r, float size, float spin, int color) {
		// two directions across the line of sight
		float ux, uy, uz;
		if (Math.abs(dy) < 0.95f) {
			ux = -dz;
			uy = 0;
			uz = dx;
		} else {
			ux = 1;
			uy = 0;
			uz = 0;
		}
		float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
		ux /= ul;
		uy /= ul;
		uz /= ul;
		float vx = dy * uz - dz * uy, vy = dz * ux - dx * uz, vz = dx * uy - dy * ux;
		float cs = (float) Math.cos(spin), sn = (float) Math.sin(spin);
		float rx = ux * cs + vx * sn, ry = uy * cs + vy * sn, rz = uz * cs + vz * sn;
		float tx = vx * cs - ux * sn, ty = vy * cs - uy * sn, tz = vz * cs - uz * sn;
		float h = size / 2;
		float cx = dx * r, cy = dy * r, cz = dz * r;
		float[] p0 = {cx - rx * h - tx * h, cy - ry * h - ty * h, cz - rz * h - tz * h};
		float[] p1 = {cx - rx * h + tx * h, cy - ry * h + ty * h, cz - rz * h + tz * h};
		float[] p2 = {cx + rx * h + tx * h, cy + ry * h + ty * h, cz + rz * h + tz * h};
		float[] p3 = {cx + rx * h - tx * h, cy + ry * h - ty * h, cz + rz * h - tz * h};
		float[] rect = atlas.sprite(sprite);
		quad(p0, p1, p2, p3, rect, color);
	}

	/** A long sprite (a streak, a bolt) at a direction, length along `along` (a unit vector across the line of sight). */
	void longSprite(int sprite, float dx, float dy, float dz, float r, float length, float width, float ax, float ay, float az, int color) {
		// across = the line of sight crossed with along
		float wx = dy * az - dz * ay, wy = dz * ax - dx * az, wz = dx * ay - dy * ax;
		float wl = (float) Math.sqrt(wx * wx + wy * wy + wz * wz);
		wx /= wl;
		wy /= wl;
		wz /= wl;
		float cx = dx * r, cy = dy * r, cz = dz * r;
		float hl = length / 2, hw = width / 2;
		float[] p0 = {cx - ax * hl - wx * hw, cy - ay * hl - wy * hw, cz - az * hl - wz * hw};
		float[] p1 = {cx - ax * hl + wx * hw, cy - ay * hl + wy * hw, cz - az * hl + wz * hw};
		float[] p2 = {cx + ax * hl + wx * hw, cy + ay * hl + wy * hw, cz + az * hl + wz * hw};
		float[] p3 = {cx + ax * hl - wx * hw, cy + ay * hl - wy * hw, cz + az * hl - wz * hw};
		float[] rect = atlas.sprite(sprite);
		// the sprite's length runs along its u: p0-p1 at u0, p2-p3 at u1
		quadUv(p0, p1, p2, p3, rect[0], rect[3], rect[0], rect[1], rect[2], rect[1], rect[2], rect[3], color, color, color, color);
	}

	/** A sprite standing upright at a direction (a lightning bolt): width across, height up, its texture's top at the top. */
	void upright(int sprite, float dx, float dy, float dz, float r, float width, float height, int color) {
		float rx = -dz, rz = dx, rl = (float) Math.sqrt(rx * rx + rz * rz);
		rx /= rl;
		rz /= rl;
		// up = the line of sight crossed with right, turned to point skywards
		float ux = dy * rz, uy = dz * rx - dx * rz, uz = -dy * rx;
		float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
		ux /= ul;
		uy /= ul;
		uz /= ul;
		if (uy < 0) {
			ux = -ux;
			uy = -uy;
			uz = -uz;
		}
		float cx = dx * r, cy = dy * r, cz = dz * r, hw = width / 2, hh = height / 2;
		float[] tl = {cx - rx * hw + ux * hh, cy + uy * hh, cz - rz * hw + uz * hh};
		float[] bl = {cx - rx * hw - ux * hh, cy - uy * hh, cz - rz * hw - uz * hh};
		float[] br = {cx + rx * hw - ux * hh, cy - uy * hh, cz + rz * hw - uz * hh};
		float[] tr = {cx + rx * hw + ux * hh, cy + uy * hh, cz + rz * hw + uz * hh};
		float[] rect = atlas.sprite(sprite);
		quadUv(tl, bl, br, tr, rect[0], rect[1], rect[0], rect[3], rect[2], rect[3], rect[2], rect[1], color, color, color, color);
	}

	void bake() {
		for (Section s : sections) if (s.data == null) s.bake();
	}
}
