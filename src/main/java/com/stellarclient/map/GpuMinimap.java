package com.stellarclient.map;

//? if >=26.2 {
import com.stellarclient.ui.render.UiPipelines;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import org.joml.Matrix3x2f;

/**
 * The minimap's terrain on the graphics card: the map's finished region pictures (the ones the world map shows) are
 * moved, turned and scaled as quads. Walking and turning costs a few corners per frame, where painting the map
 * pixel by pixel ({@link MinimapModule}, still used where the shape shader isn't there) took longer the bigger the map.
 */
final class GpuMinimap {
	/** The minimap's Slime chunk tint: the painted map mixes 60% of the terrain with this. */
	private static final int SLIME = 0x6650F050;
	private static final int GRID = 0x1AFFFFFF;

	/** What lies over the mapped chunks (slime tint, grid), as world rectangles x0, z0, x1, z1, kept while it can't have changed. */
	private static int[] slimes = new int[0];
	private static int[] lines = new int[0];
	private static String overKey = "";
	private static long overAt;

	private final GuiGraphicsExtractor g;
	private final Matrix3x2f pose;
	private final double[] axes;
	private final double zoom;
	private final double px;
	private final double pz;
	private final float half;
	private final float radius;
	private final double reach;
	private final ScreenRectangle bounds;
	private final ScreenRectangle scissor;

	/** cx, cy: the middle of the map; size: its side; zoom: GUI pixels per block. */
	private GpuMinimap(GuiGraphicsExtractor g, float cx, float cy, int size, boolean round, double[] axes, double zoom, double px, double pz) {
		this.g = g;
		this.axes = axes;
		this.zoom = zoom;
		this.px = px;
		this.pz = pz;
		half = size / 2f;
		radius = round ? half : 0;
		// The corners of a turned square reach further than its sides.
		reach = half / zoom * (round ? 1 : Math.abs(axes[0]) + Math.abs(axes[1])) + 1;
		ScreenRectangle box = new ScreenRectangle(Math.round(cx - half), Math.round(cy - half), size, size).transformMaxBounds(new Matrix3x2f(g.pose()));
		pose = new Matrix3x2f(g.pose()).translate(cx, cy);
		ScreenRectangle clip = g.scissorStack.peek();
		bounds = clip == null ? box : clip.intersection(box);
		scissor = bounds;
	}

	/** Draws the terrain, chunk grid, slime chunks and marked areas. seed: null without slime chunks. */
	static void draw(GuiGraphicsExtractor g, MapStore store, float cx, float cy, int size, boolean round, double[] axes, double zoom, double pixelsPerBlock,
		double px, double pz, int tint, boolean grid, Long seed, List<Waypoints.Waypoint> areas) {
		GpuMinimap map = new GpuMinimap(g, cx, cy, size, round, axes, zoom, px, pz);
		if (map.bounds == null) return;
		map.terrain(store, pixelsPerBlock, tint);
		Quads over = new Quads();
		if (grid || seed != null) {
			map.findOverlays(store, grid, seed);
			map.overlays(over, pixelsPerBlock);
		}
		for (Waypoints.Waypoint w : areas) map.area(over, w);
		map.submit(UiPipelines.FILL, TextureSetup.noTexture(), over);
	}

	private void terrain(MapStore store, double pixelsPerBlock, int tint) {
		MapStore.newFrame();
		int level = 0;
		for (double s = pixelsPerBlock; s <= 0.5 && level < MapStore.LEVELS - 1; s *= 2) level++;
		int size = MapStore.REGION;
		//? if >=1.21.11
		var sampler = com.mojang.blaze3d.systems.RenderSystem.getSamplerCache().getClampToEdge(com.mojang.renderpearl.api.textures.FilterMode.NEAREST);
		for (int rz = region(pz - reach); rz <= region(pz + reach); rz++) {
			for (int rx = region(px - reach); rx <= region(px + reach); rx++) {
				MapStore.Region r = store.want(rx, rz, level);
				int have = r == null ? -1 : MapStore.bestLevel(r, level);
				var view = have < 0 ? null : store.view(r, have);
				if (view == null) continue;
				// Only the part of the region the map can show.
				double x0 = Math.max(rx * (double) size, px - reach), x1 = Math.min((rx + 1.0) * size, px + reach);
				double z0 = Math.max(rz * (double) size, pz - reach), z1 = Math.min((rz + 1.0) * size, pz + reach);
				Quads q = new Quads();
				quad(q, x0, z0, x1, z1, (float) (x0 / size - rx), (float) (z0 / size - rz), (float) (x1 / size - rx), (float) (z1 / size - rz), tint);
				submit(UiPipelines.TEXTURED, TextureSetup.singleTexture(view, sampler), q);
			}
		}
	}

	private static int region(double block) {
		return Math.floorDiv((int) Math.floor(block), MapStore.REGION);
	}

	/**
	 * Finds the slime chunks and grid lines over mapped ground (unexplored ground stays plain). Looked up again when
	 * another chunk comes into reach, and twice a second for terrain that has just been mapped.
	 */
	private void findOverlays(MapStore store, boolean grid, Long seed) {
		int x0 = Math.floorDiv((int) Math.floor(px - reach), 16), x1 = Math.floorDiv((int) Math.floor(px + reach), 16);
		int z0 = Math.floorDiv((int) Math.floor(pz - reach), 16), z1 = Math.floorDiv((int) Math.floor(pz + reach), 16);
		String key = x0 + " " + x1 + " " + z0 + " " + z1 + " " + grid + " " + seed + " " + System.identityHashCode(store);
		long now = System.nanoTime();
		if (key.equals(overKey) && now - overAt < 500_000_000L) return;
		overKey = key;
		overAt = now;
		int w = x1 - x0 + 1, h = z1 - z0 + 1;
		boolean[] mapped = new boolean[w * h];
		for (int z = 0; z < h; z++) for (int x = 0; x < w; x++) mapped[z * w + x] = mapped(store, x0 + x, z0 + z);

		List<Integer> found = new ArrayList<>();
		if (seed != null) {
			for (int z = 0; z < h; z++) {
				for (int x = 0; x < w; x++) {
					if (mapped[z * w + x] && SlimeChunks.isSlime(seed, x0 + x, z0 + z)) add(found, x0 + x, z0 + z, x0 + x + 1, z0 + z + 1);
				}
			}
		}
		slimes = ints(found);
		found.clear();
		if (grid) {
			// The first column and row of blocks of each chunk, joined up over neighbouring chunks.
			for (int x = 0; x < w; x++) {
				for (int z = 0; z < h; z++) {
					int from = z;
					while (z < h && mapped[z * w + x]) z++;
					if (z > from) add(found, x0 + x, z0 + from, x0 + x, z0 + z);
				}
			}
			for (int z = 0; z < h; z++) {
				for (int x = 0; x < w; x++) {
					int from = x;
					while (x < w && mapped[z * w + x]) x++;
					if (x > from) add(found, x0 + from, z0 + z, x0 + x, z0 + z);
				}
			}
		}
		lines = ints(found);
	}

	private static boolean mapped(MapStore store, int chunkX, int chunkZ) {
		int x = chunkX * 16 + 8, z = chunkZ * 16 + 8, size = MapStore.REGION;
		MapStore.Region r = store.region(Math.floorDiv(x, size), Math.floorDiv(z, size), false);
		int level = r == null ? -1 : MapStore.bestLevel(r, 2);
		if (level < 0) return false;
		int[] picture = r.shaded[level];
		return picture != null && picture[(Math.floorMod(z, size) >> level) * (size >> level) + (Math.floorMod(x, size) >> level)] >>> 24 != 0;
	}

	private static void add(List<Integer> out, int x0, int z0, int x1, int z1) {
		out.add(x0 * 16);
		out.add(z0 * 16);
		out.add(x1 * 16);
		out.add(z1 * 16);
	}

	private static int[] ints(List<Integer> list) {
		return list.stream().mapToInt(Integer::intValue).toArray();
	}

	private void overlays(Quads out, double pixelsPerBlock) {
		for (int i = 0; i < slimes.length; i += 4) quad(out, slimes[i], slimes[i + 1], slimes[i + 2], slimes[i + 3], 0, 0, 0, 0, SLIME);
		// Never thinner than a screen pixel.
		double thick = Math.max(1, 1 / pixelsPerBlock);
		for (int i = 0; i < lines.length; i += 4) {
			boolean column = lines[i] == lines[i + 2];
			quad(out, lines[i], lines[i + 1], column ? lines[i] + thick : lines[i + 2], column ? lines[i + 3] : lines[i + 1] + thick, 0, 0, 0, 0, GRID);
		}
	}

	/** A marked area in its waypoint's colour, stronger along its edge blocks. */
	private void area(Quads out, Waypoints.Waypoint w) {
		int x0 = w.x, z0 = w.z, x1 = x0 + Waypoints.width(w), z1 = z0 + Waypoints.length(w);
		if (x1 < px - reach || x0 > px + reach || z1 < pz - reach || z0 > pz + reach) return;
		int edge = 0xBF000000 | w.color & 0xFFFFFF, inside = 0x80000000 | w.color & 0xFFFFFF;
		if (x1 - x0 <= 2 || z1 - z0 <= 2) {
			quad(out, x0, z0, x1, z1, 0, 0, 0, 0, edge);
			return;
		}
		quad(out, x0 + 1, z0 + 1, x1 - 1, z1 - 1, 0, 0, 0, 0, inside);
		quad(out, x0, z0, x1, z0 + 1, 0, 0, 0, 0, edge);
		quad(out, x0, z1 - 1, x1, z1, 0, 0, 0, 0, edge);
		quad(out, x0, z0 + 1, x0 + 1, z1 - 1, 0, 0, 0, 0, edge);
		quad(out, x1 - 1, z0 + 1, x1, z1 - 1, 0, 0, 0, 0, edge);
	}

	/** A rectangle of the world (blocks), turned and scaled onto the map. Its corners go round like Minecraft's own quads. */
	private void quad(Quads out, double x0, double z0, double x1, double z1, float u0, float v0, float u1, float v1, int color) {
		out.colors.add(color);
		corner(out, x0, z0, u0, v0);
		corner(out, x0, z1, u0, v1);
		corner(out, x1, z1, u1, v1);
		corner(out, x1, z0, u1, v0);
	}

	private void corner(Quads out, double wx, double wz, float u, float v) {
		double dx = wx - px, dz = wz - pz;
		out.add((float) ((dx * axes[0] + dz * axes[1]) * zoom), (float) (-(dx * axes[2] + dz * axes[3]) * zoom), u, v);
	}

	private void submit(com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline, TextureSetup texture, Quads q) {
		if (q.colors.isEmpty()) return;
		int[] colors = q.colors.stream().mapToInt(Integer::intValue).toArray();
		g.guiRenderState.addGuiElement(new MapQuads(pipeline, texture, pose, java.util.Arrays.copyOf(q.data, q.size), colors, half, radius, scissor, bounds));
	}

	/** Quads being collected: four corners of x, y, u, v each. */
	private static final class Quads {
		private float[] data = new float[MapQuads.QUAD];
		private int size;
		private final List<Integer> colors = new ArrayList<>();

		private void add(float x, float y, float u, float v) {
			if (size + 4 > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
			data[size++] = x;
			data[size++] = y;
			data[size++] = u;
			data[size++] = v;
		}
	}
}
//?}
