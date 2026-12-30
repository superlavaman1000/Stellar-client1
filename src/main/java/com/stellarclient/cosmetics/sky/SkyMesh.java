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

	/** A quad with its own uvs, wound to face the way of the normal n (for bodies built round their own centre). */
	void quadFacing(float[][] p, float[][] uv, int[] c, float nx, float ny, float nz) {
		float ax = p[1][0] - p[0][0], ay = p[1][1] - p[0][1], az = p[1][2] - p[0][2];
		float bx = p[2][0] - p[0][0], by = p[2][1] - p[0][1], bz = p[2][2] - p[0][2];
		boolean flip = (ay * bz - az * by) * nx + (az * bx - ax * bz) * ny + (ax * by - ay * bx) * nz < 0;
		Section s = last();
		for (int k = 0; k < 4; k++) {
			int i = flip ? 3 - k : k;
			s.verts.add(new float[] {p[i][0], p[i][1], p[i][2], uv[i][0], uv[i][1]});
			s.cols.add(c[i]);
		}
	}

	/** A ball of this radius round (0, 0, 0), its pole along y, wearing a strip (u round it, v from pole to pole). */
	void ball(int strip, float radius, int around, int down) {
		float[] rect = atlas.strip(strip);
		for (int j = 0; j < down; j++)
			for (int i = 0; i < around; i++) {
				float[][] p = new float[4][], uv = new float[4][];
				int[][] at = {{i, j}, {i, j + 1}, {i + 1, j + 1}, {i + 1, j}};
				for (int k = 0; k < 4; k++) {
					double a = at[k][0] * Math.PI * 2 / around, e = at[k][1] * Math.PI / down;
					p[k] = new float[] {(float) (Math.sin(e) * Math.sin(a)) * radius, (float) Math.cos(e) * radius, (float) (Math.sin(e) * Math.cos(a)) * radius};
					uv[k] = new float[] {rect[0] + (rect[2] - rect[0]) * at[k][0] / around, rect[1] + (rect[3] - rect[1]) * at[k][1] / down};
				}
				float mx = p[0][0] + p[2][0] + p[1][0] + p[3][0], my = p[0][1] + p[2][1] + p[1][1] + p[3][1], mz = p[0][2] + p[2][2] + p[1][2] + p[3][2];
				// at the poles two corners meet: start from another one, so the first three make a proper triangle
				if (j == 0) {
					p = new float[][] {p[1], p[2], p[3], p[0]};
					uv = new float[][] {uv[1], uv[2], uv[3], uv[0]};
				}
				quadFacing(p, uv, new int[] {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF}, mx, my, mz);
			}
	}

	/** Colours a disc or dome point by its place across it (x, y from -1 to 1). */
	interface Shade {
		int at(float x, float y);
	}

	/** The half of a ball that faces +z, plain white tinted by shade: light, shadow and haze laid over a ball. */
	void dome(float radius, int around, int rings, Shade shade) {
		float[] r = atlas.sprite(SkyAtlas.WHITE);
		float[] mid = {(r[0] + r[2]) / 2, (r[1] + r[3]) / 2};
		for (int j = 0; j < rings; j++)
			for (int i = 0; i < around; i++) {
				int[][] at = {{i, j + 1}, {i + 1, j + 1}, {i + 1, j}, {i, j}};
				float[][] p = new float[4][];
				int[] c = new int[4];
				for (int k = 0; k < 4; k++) {
					double a = at[k][0] * Math.PI * 2 / around;
					float rho = (float) Math.sin(at[k][1] * Math.PI / 2 / rings);
					float x = (float) Math.cos(a) * rho, y = (float) Math.sin(a) * rho;
					p[k] = new float[] {x * radius, y * radius, (float) Math.sqrt(Math.max(0, 1 - rho * rho)) * radius};
					c[k] = shade.at(x, y);
				}
				quadFacing(p, new float[][] {mid, mid, mid, mid}, c, 0, 0, 1);
			}
	}

	/** The section hiding what lies below the horizon behind haze the colour of the fog (see {@link SkyFrame#horizon}). */
	int horizon = -1;

	/** Builds the haze: solid below the horizon, gone a little above it. Added last. */
	void horizon() {
		horizon = begin();
		float[] r = atlas.sprite(SkyAtlas.WHITE);
		float[] mid = {(r[0] + r[2]) / 2, (r[1] + r[3]) / 2};
		float[] e = {-1.57f, -0.6f, -0.015f, 0.06f};
		int[] c = {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0x00FFFFFF};
		for (int i = 0; i < 48; i++)
			for (int k = 0; k < 3; k++) {
				float a0 = i / 48f, a1 = (i + 1) / 48f;
				float[][] p = {at(a0, e[k + 1], 75), at(a0, e[k], 75), at(a1, e[k], 75), at(a1, e[k + 1], 75)};
				// faces the camera
				quadFacing(p, new float[][] {mid, mid, mid, mid}, new int[] {c[k + 1], c[k], c[k], c[k + 1]},
					-p[0][0] - p[2][0], -p[0][1] - p[2][1], -p[0][2] - p[2][2]);
			}
	}

	/** Part of a flat ring in the xy plane facing +z, from angle a0 to a1, wearing a strip (v from its inner to its outer edge). */
	void ringPart(int strip, float inner, float outer, float a0, float a1, int segments, Shade shade) {
		float[] rect = atlas.strip(strip);
		for (int i = 0; i < segments; i++) {
			float b0 = a0 + (a1 - a0) * i / segments, b1 = a0 + (a1 - a0) * (i + 1) / segments;
			float[][] p = new float[4][], uv = new float[4][];
			int[] c = new int[4];
			float[][] at = {{b0, 0}, {b0, 1}, {b1, 1}, {b1, 0}};
			for (int k = 0; k < 4; k++) {
				float r = at[k][1] == 0 ? inner : outer, x = (float) Math.cos(at[k][0]) * r, y = (float) Math.sin(at[k][0]) * r;
				p[k] = new float[] {x, y, 0};
				float turn = (float) (at[k][0] / (Math.PI * 2));
				uv[k] = new float[] {rect[0] + (rect[2] - rect[0]) * SkyPaint.sat(turn), at[k][1] == 0 ? rect[1] : rect[3]};
				c[k] = shade.at(x, y);
			}
			quadFacing(p, uv, c, 0, 0, 1);
		}
	}

	/** A flat sprite in the xy plane facing +z. */
	void flat(int sprite, float x, float y, float size, int color) {
		float[] r = atlas.sprite(sprite);
		float h = size / 2;
		quadFacing(new float[][] {{x - h, y + h, 0}, {x - h, y - h, 0}, {x + h, y - h, 0}, {x + h, y + h, 0}},
			new float[][] {{r[0], r[1]}, {r[0], r[3]}, {r[2], r[3]}, {r[2], r[1]}}, new int[] {color, color, color, color}, 0, 0, 1);
	}

	/** An arch across the sky (a rainbow): round the direction c, between two angles from it, the strip's v from outside in. */
	void arch(int strip, float[] c, float inner, float outer, float from, float to, int segments, float r, int color, float endFade) {
		float[] rect = atlas.strip(strip);
		for (int i = 0; i < segments; i++) {
			float t0 = i / (float) segments, t1 = (i + 1) / (float) segments;
			float a0 = from + (to - from) * t0, a1 = from + (to - from) * t1;
			int c0 = SkyPaint.argb(Math.round((color >>> 24) * SkyPaint.smooth(0, endFade, Math.min(t0, 1 - t0))), color);
			int c1 = SkyPaint.argb(Math.round((color >>> 24) * SkyPaint.smooth(0, endFade, Math.min(t1, 1 - t1))), color);
			float u = (rect[0] + rect[2]) / 2;
			quadUv(around(c, a0, outer, r), around(c, a0, inner, r), around(c, a1, inner, r), around(c, a1, outer, r),
				u, rect[1], u, rect[3], u, rect[3], u, rect[1], c0, c0, c1, c1);
		}
	}

	/** The point at distance r in the direction off radians away from c, on the side of angle turn (0 up, growing clockwise as seen from inside). */
	static float[] around(float[] c, float turn, float off, float r) {
		float[][] b = across(c);
		float cs = (float) Math.cos(turn), sn = (float) Math.sin(turn), co = (float) Math.cos(off), so = (float) Math.sin(off);
		float[] p = new float[3];
		for (int k = 0; k < 3; k++) p[k] = (c[k] * co + (b[1][k] * cs + b[0][k] * sn) * so) * r;
		return p;
	}

	/** Right and up across the line of sight to c (unit vectors). Straight overhead, up is south. */
	static float[][] across(float[] c) {
		float rx = -c[2], rz = c[0], l = (float) Math.hypot(rx, rz);
		if (l < 1e-3f) return new float[][] {{1, 0, 0}, {0, 0, c[1] > 0 ? 1 : -1}};
		rx /= l;
		rz /= l;
		return new float[][] {{rx, 0, rz}, {-rz * c[1], rz * c[0] - rx * c[2], rx * c[1]}};
	}

	/** A ray of light leaving the direction c towards angle turn (0 up): from `from` radians out, this long and wide. */
	void ray(float[] c, float turn, float from, float r, float length, float width, int color) {
		float mid = from + (float) Math.atan(length / 2 / r);
		float[] d = around(c, turn, mid, 1), ahead = around(c, turn, mid + (float) Math.PI / 2, 1);
		longSprite(SkyAtlas.RAY, d[0], d[1], d[2], r, length, width, ahead[0], ahead[1], ahead[2], color);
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
		bandPart(strip, a0, a1, e0, e1, r, segments, repeat, fold, waveFreq, phase, color, endFade, 0, 1, false);
	}

	/** The stretch of a band from from to to (0 to 1 along it); soft: fading out towards both ends of the stretch, so neighbours that overlap by half add up. */
	void bandPart(int strip, float a0, float a1, float e0, float e1, float r, int segments, float repeat, float fold, float waveFreq, float phase, int color, float endFade, float from, float to, boolean soft) {
		bandPart(strip, a0, a1, e0, e1, r, segments, repeat, fold, waveFreq, phase, color, endFade, from, to, soft, 0.04f);
	}

	/** The same, its lower edge rising and dipping by ripple radians. */
	void bandPart(int strip, float a0, float a1, float e0, float e1, float r, int segments, float repeat, float fold, float waveFreq, float phase, int color, float endFade, float from, float to, boolean soft, float ripple) {
		float[] rect = atlas.strip(strip);
		float span = a1 - a0, w = (float) (waveFreq * Math.PI * 2);
		for (int i = 0; i < segments; i++) {
			float t0 = from + (to - from) * i / segments, t1 = from + (to - from) * (i + 1) / segments;
			if (t1 <= 0 || t0 >= 1) continue;
			float az0 = a0 + span * (t0 + fold * (float) Math.sin(t0 * w + phase) / w), az1 = a0 + span * (t1 + fold * (float) Math.sin(t1 * w + phase) / w);
			float lo0 = e0 + ripple * (float) Math.sin(t0 * w * 1.7f + phase), lo1 = e0 + ripple * (float) Math.sin(t1 * w * 1.7f + phase);
			float hi0 = e1 + 0.06f * (float) Math.sin(t0 * w * 0.8f + phase), hi1 = e1 + 0.06f * (float) Math.sin(t1 * w * 0.8f + phase);
			// the u of this piece within the strip (repeats wrap round the strip, which tiles)
			float uu0 = t0 * repeat, uu1 = t1 * repeat;
			float base = (float) Math.floor(uu0 + 1e-4f);
			uu0 -= base;
			uu1 -= base;
			float u0 = rect[0] + (rect[2] - rect[0]) * uu0, u1 = rect[0] + (rect[2] - rect[0]) * uu1;
			float f0 = endFade <= 0 ? 1 : SkyPaint.smooth(0, endFade, Math.min(t0, 1 - t0));
			float f1 = endFade <= 0 ? 1 : SkyPaint.smooth(0, endFade, Math.min(t1, 1 - t1));
			if (soft) {
				float mid = (from + to) / 2, half = (to - from) / 2;
				f0 *= SkyPaint.sat(1 - Math.abs(t0 - mid) / half);
				f1 *= SkyPaint.sat(1 - Math.abs(t1 - mid) / half);
			}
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
