package com.stellarclient.cosmetics.voxel;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A model's faces as textured slices. A fine hat has up to 20,000 little faces, but they lie in
 * a few hundred flat layers: here each layer becomes one or a few rectangles, with the faces' colours painted in a
 * picture and gaps left see-through. Drawn without smoothing that gives the same picture as the separate faces,
 * for a small part of the corners.
 *
 * <p>Glass is cut into small tiles instead, and the glass of all models shares one picture: Minecraft draws see-through
 * faces from back to front by their middles, which only works out when they are small and all in one batch.
 *
 * <p>Built once per model on the thread that builds the models; {@code MeshEmitter} draws it.
 */
public final class Sheet {
	/** Picture pixels per voxel edge: 2, so the soft shading in the corners of a face (ambient occlusion) is kept. */
	private static final int PER_VOXEL = 2;
	/**
	 * Rectangles emptier than this (and bigger than SMALL voxels) are cut up further. Over all models these values give
	 * 12 times fewer corners with 4 times the area; cutting nothing gives 23 times fewer but 13 times the area.
	 */
	private static final float FULL_ENOUGH = 0.2f;
	private static final int SMALL = 120;
	/** Glass tiles are this long and wide at most, in skin pixels. */
	private static final float TILE = 2f;

	/** One mesh's slices, for the groups SOLID and GLOW or for GLASS: the same layout as {@link Mesh}, plus picture coordinates. */
	public static final class Slices {
		/** Per group: 4 corners per rectangle, 3 floats each. */
		public final float[][] pos = new float[3][];
		/** Per group: 4 corners per rectangle, 2 floats each (0 to 1). */
		public final float[][] uv = new float[3][];
		/** Per group: where each direction's rectangles start (7 entries). */
		public final int[][] start = new int[3][7];
		/** The picture. */
		public Sheet sheet;

		public int count(int group) {
			return pos[group].length / 12;
		}
	}

	public final int width, height;
	/**
	 * The picture (ARGB), packed: most cosmetics are never seen in a session, and all of them unpacked are 40 MB.
	 * Given up once it is on the graphics card, see {@link #takePixels}.
	 */
	private byte[] packed;

	private Sheet(int width, int height, int[] pixels) {
		this.width = width;
		this.height = height;
		this.packed = pack(pixels);
	}

	/** The picture, once: it isn't needed here after it has been uploaded. */
	public int[] takePixels() {
		int[] p = unpack(packed, width * height);
		packed = null;
		return p;
	}

	private static byte[] pack(int[] pixels) {
		java.nio.ByteBuffer raw = java.nio.ByteBuffer.allocate(pixels.length * 4);
		raw.asIntBuffer().put(pixels);
		java.util.zip.Deflater deflater = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_SPEED);
		deflater.setInput(raw.array());
		deflater.finish();
		java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		while (!deflater.finished()) out.write(buffer, 0, deflater.deflate(buffer));
		deflater.end();
		return out.toByteArray();
	}

	private static int[] unpack(byte[] packed, int count) {
		java.nio.ByteBuffer raw = java.nio.ByteBuffer.allocate(count * 4);
		java.util.zip.Inflater inflater = new java.util.zip.Inflater();
		inflater.setInput(packed);
		try {
			int at = 0;
			while (at < raw.capacity()) {
				int n = inflater.inflate(raw.array(), at, raw.capacity() - at);
				if (n == 0) break;
				at += n;
			}
		} catch (java.util.zip.DataFormatException e) {
			throw new IllegalStateException(e); // packed just above
		} finally {
			inflater.end();
		}
		int[] pixels = new int[count];
		raw.asIntBuffer().get(pixels);
		return pixels;
	}

	/** A rectangle of one layer: its faces' cells and where it sits in the picture. */
	private static final class Rect {
		Mesh mesh;
		int group, dir, a1, a2, x, y, w, h;
		float plane, unit;
		/** Per cell: the face there, or -1. */
		int[] face;
		/** Where its picture starts (without the border). */
		int px, py;

		int pw() {
			return w * PER_VOXEL + 2;
		}

		int ph() {
			return h * PER_VOXEL + 2;
		}
	}

	/** Slices every mesh of the model and gives them one picture. */
	public static void slice(Model model) {
		List<Mesh> meshes = new ArrayList<>();
		for (Model.Part part : model.parts) {
			meshes.add(part.mesh);
			if (part.far != null) meshes.add(part.far);
			if (part.farther != null) meshes.add(part.farther);
		}
		slice(meshes, Mesh.SOLID, Mesh.GLOW);
	}

	/** Cuts the glass of all these models into tiles with one shared picture. The models may be on screen already. */
	public static void glass(java.util.Collection<Model> models) {
		List<Mesh> meshes = new ArrayList<>();
		for (Model model : models) {
			for (Model.Part part : model.parts) {
				for (Mesh mesh : new Mesh[] {part.mesh, part.far, part.farther}) {
					// a model may use one mesh in several parts
					if (mesh != null && mesh.faces(Mesh.GLASS) > 0 && !meshes.contains(mesh)) meshes.add(mesh);
				}
			}
		}
		slice(meshes, Mesh.GLASS, Mesh.GLASS);
	}

	private static Sheet slice(List<Mesh> meshes, int first, int last) {
		List<Rect> rects = new ArrayList<>();
		for (Mesh mesh : meshes) for (int g = first; g <= last; g++) layers(mesh, g, rects);
		if (rects.isEmpty()) return null;

		// Tallest first, laid out in rows.
		List<Rect> packed = new ArrayList<>(rects);
		packed.sort((a, b) -> b.ph() != a.ph() ? b.ph() - a.ph() : b.pw() - a.pw());
		long area = 0;
		int widest = 0;
		for (Rect r : packed) {
			area += (long) r.pw() * r.ph();
			widest = Math.max(widest, r.pw());
		}
		int width = 64;
		while (width < widest || (long) width * width < area) width *= 2;
		int x = 0, y = 0, row = 0;
		for (Rect r : packed) {
			if (x + r.pw() > width) {
				x = 0;
				y += row;
				row = 0;
			}
			r.px = x + 1;
			r.py = y + 1;
			x += r.pw();
			row = Math.max(row, r.ph());
		}
		int height = y + row;
		int[] pixels = new int[width * height];
		for (Rect r : rects) paint(r, pixels, width);
		Sheet sheet = new Sheet(width, height, pixels);

		int at = 0;
		for (Mesh mesh : meshes) {
			Slices s = new Slices();
			s.sheet = sheet;
			for (int g = first; g <= last; g++) {
				int from = at;
				while (at < rects.size() && rects.get(at).mesh == mesh && rects.get(at).group == g) at++;
				write(rects.subList(from, at), s, g, sheet);
			}
			if (first == Mesh.GLASS) mesh.glass = s;
			else mesh.slices = s;
		}
		return sheet;
	}

	/** Cuts one group of a mesh into rectangles, direction by direction and layer by layer (Mesh keeps its faces in that order). */
	private static void layers(Mesh mesh, int g, List<Rect> out) {
		float[] pos = mesh.pos[g];
		for (int d = 0; d < 6; d++) {
			int axis = d >> 1, a1 = axis == 0 ? 1 : 0, a2 = axis == 2 ? 1 : 2;
			int end = mesh.start[g][d + 1];
			for (int from = mesh.start[g][d]; from < end; ) {
				float plane = pos[from * 12 + axis];
				int to = from + 1;
				while (to < end && pos[to * 12 + axis] == plane) to++;
				int[] cx = new int[to - from], cy = new int[to - from];
				int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
				for (int f = from; f < to; f++) {
					int i = f - from;
					cx[i] = Math.round(low(pos, f, a1) / mesh.res);
					cy[i] = Math.round(low(pos, f, a2) / mesh.res);
					minX = Math.min(minX, cx[i]);
					maxX = Math.max(maxX, cx[i]);
					minY = Math.min(minY, cy[i]);
					maxY = Math.max(maxY, cy[i]);
				}
				Rect r = new Rect();
				r.mesh = mesh;
				r.group = g;
				r.dir = d;
				r.a1 = a1;
				r.a2 = a2;
				r.plane = plane;
				r.unit = mesh.res;
				r.x = minX;
				r.y = minY;
				r.w = maxX - minX + 1;
				r.h = maxY - minY + 1;
				r.face = new int[r.w * r.h];
				Arrays.fill(r.face, -1);
				for (int f = from; f < to; f++) r.face[(cy[f - from] - minY) * r.w + cx[f - from] - minX] = f;
				if (g == Mesh.GLASS) tiles(r, out);
				else cut(r, out);
				from = to;
			}
		}
	}

	private static float low(float[] pos, int f, int axis) {
		int i = f * 12 + axis;
		return Math.min(Math.min(pos[i], pos[i + 3]), Math.min(pos[i + 6], pos[i + 9]));
	}

	/** Cuts the rectangle along a fixed grid, so tiles of layers behind each other have their middles behind each other too. */
	private static void tiles(Rect r, List<Rect> out) {
		int size = Math.max(1, Math.round(TILE / r.unit));
		for (int gy = Math.floorDiv(r.y, size); gy * size < r.y + r.h; gy++) {
			for (int gx = Math.floorDiv(r.x, size); gx * size < r.x + r.w; gx++) {
				int x0 = Math.max(r.x, gx * size), x1 = Math.min(r.x + r.w, (gx + 1) * size);
				int y0 = Math.max(r.y, gy * size), y1 = Math.min(r.y + r.h, (gy + 1) * size);
				Rect tile = part(r, x0 - r.x, y0 - r.y, x1 - x0, y1 - y0);
				for (int f : tile.face) {
					if (f < 0) continue;
					out.add(tile);
					break;
				}
			}
		}
	}

	/** Adds the rectangle, trimmed, or cut in two (again and again) while it is mostly empty. */
	private static void cut(Rect r, List<Rect> out) {
		int x0 = r.w, y0 = r.h, x1 = -1, y1 = -1, filled = 0;
		int[] columns = new int[r.w], rows = new int[r.h];
		for (int y = 0; y < r.h; y++) {
			for (int x = 0; x < r.w; x++) {
				if (r.face[y * r.w + x] < 0) continue;
				filled++;
				columns[x]++;
				rows[y]++;
				x0 = Math.min(x0, x);
				x1 = Math.max(x1, x);
				y0 = Math.min(y0, y);
				y1 = Math.max(y1, y);
			}
		}
		if (filled == 0) return;
		int w = x1 - x0 + 1, h = y1 - y0 + 1;
		if (w * h <= SMALL || filled >= FULL_ENOUGH * w * h) {
			out.add(part(r, x0, y0, w, h));
			return;
		}
		// Cut along the emptiest line nearest the middle.
		int bestX = -1, bestY = -1;
		float best = Float.MAX_VALUE;
		for (int x = x0 + 1; x <= x1; x++) {
			float cost = (float) Math.min(columns[x], columns[x - 1]) / h + Math.abs(x - (x0 + x1 + 1) / 2f) / w;
			if (cost < best) {
				best = cost;
				bestX = x;
			}
		}
		for (int y = y0 + 1; y <= y1; y++) {
			float cost = (float) Math.min(rows[y], rows[y - 1]) / w + Math.abs(y - (y0 + y1 + 1) / 2f) / h;
			if (cost < best) {
				best = cost;
				bestX = -1;
				bestY = y;
			}
		}
		if (bestX >= 0) {
			cut(part(r, x0, y0, bestX - x0, h), out);
			cut(part(r, bestX, y0, x1 - bestX + 1, h), out);
		} else {
			cut(part(r, x0, y0, w, bestY - y0), out);
			cut(part(r, x0, bestY, w, y1 - bestY + 1), out);
		}
	}

	private static Rect part(Rect r, int x, int y, int w, int h) {
		if (x == 0 && y == 0 && w == r.w && h == r.h) return r;
		Rect p = new Rect();
		p.mesh = r.mesh;
		p.group = r.group;
		p.dir = r.dir;
		p.a1 = r.a1;
		p.a2 = r.a2;
		p.plane = r.plane;
		p.unit = r.unit;
		p.x = r.x + x;
		p.y = r.y + y;
		p.w = w;
		p.h = h;
		p.face = new int[w * h];
		for (int j = 0; j < h; j++) System.arraycopy(r.face, (y + j) * r.w + x, p.face, j * w, w);
		return p;
	}

	/** Paints a rectangle's faces, and a one-pixel border that repeats its edge so rounding never picks up a neighbour. */
	private static void paint(Rect r, int[] pixels, int width) {
		int[] color = r.mesh.color[r.group];
		int[][] corners = Mesh.corners(r.dir);
		int w = r.w * PER_VOXEL, h = r.h * PER_VOXEL;
		int[] at = new int[4];
		for (int y = 0; y < r.h; y++) {
			for (int x = 0; x < r.w; x++) {
				int f = r.face[y * r.w + x];
				if (f < 0) continue;
				// the corners' colours by position: low-low, high-low, low-high, high-high
				for (int k = 0; k < 4; k++) at[corners[k][r.a1] + corners[k][r.a2] * 2] = color[f * 4 + k];
				for (int j = 0; j < PER_VOXEL; j++) {
					for (int i = 0; i < PER_VOXEL; i++) {
						float u = (i + 0.5f) / PER_VOXEL, v = (j + 0.5f) / PER_VOXEL;
						int c = Voxels.mix(Voxels.mix(at[0], at[1], u), Voxels.mix(at[2], at[3], u), v);
						if (r.group != Mesh.GLASS) c |= 0xFF000000;
						pixels[(r.py + y * PER_VOXEL + j) * width + r.px + x * PER_VOXEL + i] = c;
					}
				}
			}
		}
		for (int x = 0; x < w; x++) {
			pixels[(r.py - 1) * width + r.px + x] = pixels[r.py * width + r.px + x];
			pixels[(r.py + h) * width + r.px + x] = pixels[(r.py + h - 1) * width + r.px + x];
		}
		for (int y = -1; y <= h; y++) {
			pixels[(r.py + y) * width + r.px - 1] = pixels[(r.py + y) * width + r.px];
			pixels[(r.py + y) * width + r.px + w] = pixels[(r.py + y) * width + r.px + w - 1];
		}
	}

	private static void write(List<Rect> rects, Slices s, int g, Sheet sheet) {
		s.pos[g] = new float[rects.size() * 12];
		s.uv[g] = new float[rects.size() * 8];
		for (int i = 0; i < rects.size(); i++) {
			Rect r = rects.get(i);
			int[][] corners = Mesh.corners(r.dir);
			for (int k = 0; k < 4; k++) {
				int u = corners[k][r.a1], v = corners[k][r.a2];
				int p = i * 12 + k * 3;
				s.pos[g][p + (r.dir >> 1)] = r.plane;
				s.pos[g][p + r.a1] = (r.x + u * r.w) * r.unit;
				s.pos[g][p + r.a2] = (r.y + v * r.h) * r.unit;
				s.uv[g][i * 8 + k * 2] = (r.px + u * r.w * PER_VOXEL) / (float) sheet.width;
				s.uv[g][i * 8 + k * 2 + 1] = (r.py + v * r.h * PER_VOXEL) / (float) sheet.height;
			}
			s.start[g][r.dir + 1]++;
		}
		for (int d = 0; d < 6; d++) s.start[g][d + 1] += s.start[g][d];
	}
}
