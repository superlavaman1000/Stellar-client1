package com.stellarclient.map;

import com.mojang.blaze3d.platform.NativeImage;
//? if >=1.21.6 || <=1.21.2 {
import com.mojang.renderpearl.api.textures.GpuTextureView;
//?} else if =1.21.5 {
/*import net.minecraft.resources.ResourceLocation;
*///?}
import com.stellarclient.StellarClient;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.Deflater;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The explored map of one world and dimension, kept in 512 x 512 block regions.
 *
 * Each region remembers, for every column, what the scanner saw: the block's colour, the height, how deep
 * the water is and what kind of thing is on top. A background worker turns that into the shaded picture
 * ({@link MapShader}) and its smaller copies for zoomed-out views; the game thread only copies finished
 * pictures to the GPU. Regions load from disk on the worker too, so opening the map or flying never waits
 * for a file.
 *
 * On disk, under config/stellar/maps/&lt;world&gt;/&lt;dimension&gt;/: r.X.Z.png is the shaded picture (the
 * same file older versions wrote and can still read) and r.X.Z.dat holds the scanned data. A region with only
 * a .png, from an older version, shows as it was saved and is redrawn in the new style as you revisit it.
 */
public final class MapStore {
	public static final int REGION = 512;
	/** Picture sizes kept per region: 512, 256, 128, 64 and 32 pixels across. */
	public static final int LEVELS = 5;
	/** A column whose height isn't known (mapped by an older version). */
	static final short NO_HEIGHT = Short.MIN_VALUE;

	static final byte LAND = 0, WATER = 1, LAVA = 2, ICE = 3, SNOW = 4, LEAVES = 5, PLANT = 6, ROCK = 7;

	private static final int MAGIC = 0x53544D31; // "STM1"
	private static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("maps");
	private static final ExecutorService SAVER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Stellar map saver");
		t.setDaemon(true);
		return t;
	});
	/** Loads regions and shades them. One thread, so pictures are only ever written from one place. */
	static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Stellar map worker");
		t.setDaemon(true);
		t.setPriority(Thread.NORM_PRIORITY - 1);
		return t;
	});

	private static MapStore current;
	/** Counts up whenever any picture changes, so the minimap knows to redraw. */
	static volatile int pictureVersion;

	/** What the scanner saw in one region. */
	static final class Raw {
		final int[] colors = new int[REGION * REGION];
		final short[] heights = new short[REGION * REGION];
		final byte[] depth = new byte[REGION * REGION];
		final byte[] kinds = new byte[REGION * REGION];
	}

	/** One region: the scanned data and the pictures made from it. */
	public static final class Region {
		final int rx, rz;
		/** The scanned data; null while it loads, or after it was let go for a far-away region. */
		volatile Raw raw;
		volatile boolean loading;
		/** Pictures per level in ABGR (the order the GPU wants); a level is null until shaded or once let go. */
		final int[][] shaded = new int[LEVELS][];
		volatile int shadedVersion;
		/** Chunks (32 x 32 of them) whose picture is out of date. */
		private final long[] stale = new long[16];
		private boolean anyStale;
		volatile boolean busy;
		boolean dirty;
		long lastUsed = System.currentTimeMillis();
		long lastWrite;
		/** The most detailed level anything asked for lately. */
		int wantLevel = LEVELS - 1;
		long wantAt;

		final DynamicTexture[] textures = new DynamicTexture[LEVELS];
		//? if >=1.21.6 || <=1.21.2 {
		final GpuTextureView[] views = new GpuTextureView[LEVELS];
		//?} else if =1.21.5 {
		/*final ResourceLocation[] views = new ResourceLocation[LEVELS]; // 1.21.5 draws textures by id
		*///?} else {
		/*final net.minecraft.resources.Identifier[] views = new net.minecraft.resources.Identifier[LEVELS]; // 1.21.4: drawn by texture id
		*///?}
		final int[] uploaded = new int[LEVELS];
		final long[] drawnAt = new long[LEVELS];
		final long[] uploadedAt = new long[LEVELS];

		Region(int rx, int rz) {
			this.rx = rx;
			this.rz = rz;
		}

		/** The scanned colour of a block inside this region, 0 when it hasn't been mapped (or isn't in memory). */
		public int color(int x, int z) {
			Raw r = raw;
			return r == null ? 0 : r.colors[Math.floorMod(z, REGION) * REGION + Math.floorMod(x, REGION)];
		}

		synchronized void markStale(int chunkX, int chunkZ) {
			stale[chunkZ >> 1] |= 1L << ((chunkZ & 1) * 32 + chunkX);
			anyStale = true;
		}

		synchronized void markAllStale() {
			Arrays.fill(stale, -1L);
			anyStale = true;
		}

		synchronized boolean anyStale() {
			return anyStale;
		}

		/** Takes the stale chunks (32 ints of 32 bits, one per row of chunks) and clears them. */
		synchronized int[] takeStale() {
			int[] rows = new int[32];
			for (int z = 0; z < 32; z++) rows[z] = (int) (stale[z >> 1] >>> ((z & 1) * 32));
			Arrays.fill(stale, 0);
			anyStale = false;
			return rows;
		}
	}

	private final String key;
	/** Where it is saved; null for a map kept in memory only (the cave layer). */
	private final Path dir;
	/** Caves and roofed dimensions are shaded by layer, not as open land. */
	final boolean cave;
	/** For caves: the height the layer is drawn around. */
	volatile int layerY = 64;
	private final Map<Long, Region> regions = new ConcurrentHashMap<>();
	/** Regions known to have no saved file (looked up once, not every frame). */
	private final Set<Long> missing = ConcurrentHashMap.newKeySet();
	private long lastSave = System.currentTimeMillis();
	private long lastSweep;

	private MapStore(String key, Path dir, boolean cave) {
		this.key = key;
		this.dir = dir;
		this.cave = cave;
	}

	/** A map that lives in memory only. */
	static MapStore memory(String name, boolean cave) {
		return new MapStore(name, null, cave);
	}

	/** A folder-safe name for the world (singleplayer save or server address) and dimension. */
	static String keyFor(Minecraft mc) {
		String world = worldKey(mc);
		return world == null ? null : world + "/" + safe(mc.level.dimension().identifier().toString());
	}

	/** The folder-safe name of the world alone (singleplayer save or server address). */
	static String worldKey(Minecraft mc) {
		if (mc.level == null) return null;
		String world;
		if (mc.getSingleplayerServer() != null) {
			Path root = mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
			world = "sp-" + root.getFileName();
		} else if (mc.getCurrentServer() != null) {
			world = "mp-" + mc.getCurrentServer().ip.toLowerCase(Locale.ROOT).trim();
		} else {
			return null;
		}
		return safe(world);
	}

	/** A second, read-only store for looking at another dimension's map on the world map. */
	private static MapStore other;

	/** The map of a dimension in this world: the live one for where you are, else the saved one. */
	public static MapStore viewing(Minecraft mc, String dimension) {
		String world = worldKey(mc);
		if (world == null) return null;
		String key = world + "/" + safe(dimension);
		MapStore live = get(mc);
		if (live != null && live.key.equals(key)) return live;
		if (other == null || !other.key.equals(key)) {
			if (other != null) other.close();
			other = new MapStore(key, ROOT.resolve(key), dimension.equals("minecraft:the_nether"));
		}
		return other;
	}

	/** Lets go of the other dimension's map (when the world map closes). */
	public static void closeViewing() {
		if (other != null) other.close();
		other = null;
	}

	/** Whether this world has a saved map for a dimension. */
	public static boolean explored(Minecraft mc, String dimension) {
		String world = worldKey(mc);
		return world != null && Files.isDirectory(ROOT.resolve(world).resolve(safe(dimension)));
	}

	private static String safe(String s) {
		return s.replaceAll("[^A-Za-z0-9._-]", "_");
	}

	/** The store for where you are now, switching (and saving the old one) when that changes. */
	public static MapStore get(Minecraft mc) {
		String key = keyFor(mc);
		if (key == null) return null;
		if (current == null || !current.key.equals(key)) {
			if (current != null) current.close();
			current = new MapStore(key, ROOT.resolve(key), mc.level.dimensionType().hasCeiling());
		}
		return current;
	}

	/** Saves everything and lets go of textures (on leaving a world). */
	public static void closeCurrent() {
		if (current != null) current.close();
		current = null;
	}

	/** Every loaded map is shaded again (after a shading setting changed). */
	static void restyleAll() {
		for (MapStore s : new MapStore[] {current, other, CaveMap.store()}) {
			if (s == null) continue;
			for (Region r : s.regions.values()) if (r.raw != null) r.markAllStale();
		}
	}

	private void close() {
		saveDirty();
		for (Region r : regions.values()) releaseTextures(r);
		regions.clear();
	}

	/** Forgets everything (the cave layer, when you leave). */
	void clear() {
		for (Region r : regions.values()) releaseTextures(r);
		regions.clear();
		missing.clear();
	}

	private static long pack(int rx, int rz) {
		return ((long) rx << 32) ^ (rz & 0xFFFFFFFFL);
	}

	private Path file(int rx, int rz, String ext) {
		return dir.resolve("r." + rx + "." + rz + "." + ext);
	}

	/**
	 * The region at (rx, rz). With create it always returns one (its saved data may still be loading);
	 * without, null when that region was never explored.
	 */
	public Region region(int rx, int rz, boolean create) {
		long k = pack(rx, rz);
		Region r = regions.get(k);
		if (r != null) return r;
		// The minimap and world map ask for unexplored regions every frame: remember which have no file,
		// instead of asking the disk each time.
		if (!create && missing.contains(k)) return null;
		boolean saved = dir != null && (Files.isRegularFile(file(rx, rz, "dat")) || Files.isRegularFile(file(rx, rz, "png")));
		if (!saved && !create) {
			missing.add(k);
			return null;
		}
		missing.remove(k);
		r = new Region(rx, rz);
		if (saved) load(r);
		else r.raw = new Raw();
		regions.put(k, r);
		return r;
	}

	private void load(Region r) {
		if (r.loading) return;
		r.loading = true;
		WORKER.execute(() -> {
			try {
				r.raw = read(r.rx, r.rz);
				r.markAllStale();
				restaleNeighbours(r);
			} catch (Throwable t) {
				StellarClient.LOGGER.warn("Couldn't read map region {} {}", r.rx, r.rz, t);
				r.raw = new Raw();
			} finally {
				r.loading = false;
			}
		});
	}

	private Raw read(int rx, int rz) {
		Raw raw = new Raw();
		Path dat = file(rx, rz, "dat");
		if (Files.isRegularFile(dat)) {
			try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(dat), 1 << 16), 1 << 16))) {
				if (in.readInt() != MAGIC) throw new IOException("not a Stellar map region");
				int n = REGION * REGION;
				byte[] bytes = new byte[n * 4];
				in.readFully(bytes);
				ByteBuffer.wrap(bytes).asIntBuffer().get(raw.colors);
				in.readFully(bytes, 0, n * 2);
				ByteBuffer.wrap(bytes, 0, n * 2).asShortBuffer().get(raw.heights);
				in.readFully(raw.depth);
				in.readFully(raw.kinds);
				return raw;
			} catch (IOException | RuntimeException e) {
				StellarClient.LOGGER.warn("Couldn't read map region {}, trying its picture", dat, e);
				raw = new Raw();
			}
		}
		// A region from an older version (or one whose data is gone): the picture as it was saved.
		Arrays.fill(raw.heights, NO_HEIGHT);
		Path png = file(rx, rz, "png");
		if (Files.isRegularFile(png)) {
			try (InputStream in = Files.newInputStream(png); NativeImage img = NativeImage.read(in)) {
				if (img.getWidth() == REGION && img.getHeight() == REGION) {
					for (int z = 0; z < REGION; z++) for (int x = 0; x < REGION; x++) raw.colors[z * REGION + x] = img.getPixel(x, z);
				}
			} catch (IOException | RuntimeException e) {
				StellarClient.LOGGER.warn("Couldn't read map region {}", png, e);
			}
		}
		return raw;
	}

	/** Scanned colour at a block, or 0 if never seen. */
	public int color(int x, int z) {
		Region r = region(Math.floorDiv(x, REGION), Math.floorDiv(z, REGION), false);
		return r == null ? 0 : r.color(x, z);
	}

	/** Scanned height at a block, or NO_HEIGHT. */
	int height(int x, int z) {
		Region r = regions.get(pack(Math.floorDiv(x, REGION), Math.floorDiv(z, REGION)));
		Raw raw = r == null ? null : r.raw;
		return raw == null ? NO_HEIGHT : raw.heights[Math.floorMod(z, REGION) * REGION + Math.floorMod(x, REGION)];
	}

	/** Whether a region was never explored (no data in memory or on disk). Doesn't load anything. */
	boolean unexplored(int rx, int rz) {
		long k = pack(rx, rz);
		if (regions.containsKey(k)) return false;
		if (missing.contains(k)) return true;
		if (dir != null && (Files.isRegularFile(file(rx, rz, "dat")) || Files.isRegularFile(file(rx, rz, "png")))) return false;
		missing.add(k);
		return true;
	}

	/** After a region's data arrived: the chunks along the edges of its neighbours are shaded again to match. */
	private void restaleNeighbours(Region r) {
		for (int dz = -1; dz <= 1; dz++) {
			for (int dx = -1; dx <= 1; dx++) {
				Region n = dx == 0 && dz == 0 ? null : regions.get(pack(r.rx + dx, r.rz + dz));
				if (n == null || n.raw == null) continue;
				for (int c = 0; c < 32; c++) {
					if (dx != 0 && dz != 0) n.markStale(dx < 0 ? 31 : 0, dz < 0 ? 31 : 0);
					else if (dx != 0) n.markStale(dx < 0 ? 31 : 0, c);
					else n.markStale(c, dz < 0 ? 31 : 0);
				}
			}
		}
	}

	/** The loaded region at (rx, rz), or null; for the shader, which must not touch the disk. */
	Region loaded(int rx, int rz) {
		return regions.get(pack(rx, rz));
	}

	/**
	 * Stores a scanned 16 x 16 chunk (z-major arrays). Returns false when the region's saved data is still
	 * loading, so the scanner tries again in a moment.
	 */
	public boolean putChunk(int cx, int cz, int[] colors, short[] heights, byte[] depth, byte[] kinds) {
		int bx = cx << 4, bz = cz << 4;
		Region r = region(Math.floorDiv(bx, REGION), Math.floorDiv(bz, REGION), true);
		Raw raw = r.raw;
		r.lastUsed = r.lastWrite = System.currentTimeMillis();
		if (raw == null) {
			if (!r.loading) load(r);
			return false;
		}
		int ox = Math.floorMod(bx, REGION), oz = Math.floorMod(bz, REGION);
		boolean changed = false;
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int i = (oz + z) * REGION + ox + x, j = z * 16 + x;
				int c = colors[j];
				if (c == 0) continue;
				if (raw.colors[i] != c || raw.heights[i] != heights[j] || raw.depth[i] != depth[j] || raw.kinds[i] != kinds[j]) {
					raw.colors[i] = c;
					raw.heights[i] = heights[j];
					raw.depth[i] = depth[j];
					raw.kinds[i] = kinds[j];
					changed = true;
				}
			}
		}
		if (changed) {
			r.dirty = true;
			// Shading looks at neighbours, so the chunks around this one are redrawn too.
			for (int dz = -1; dz <= 1; dz++) {
				for (int dx = -1; dx <= 1; dx++) {
					int ncx = cx + dx, ncz = cz + dz;
					Region n = dx == 0 && dz == 0 ? r : regions.get(pack(ncx >> 5, ncz >> 5));
					if (n != null && n.raw != null) n.markStale(ncx & 31, ncz & 31);
				}
			}
		}
		return true;
	}

	/** Saves changed regions every 30 seconds, starts shading work and lets go of regions nobody looks at. */
	public void tick() {
		long now = System.currentTimeMillis();
		if (dir != null && now - lastSave > 30_000) saveDirty();
		pump();
		if (now - lastSweep > 2000) {
			lastSweep = now;
			sweep(now);
		}
	}

	/** Hands stale regions to the worker (one job per region at a time). */
	void pump() {
		for (Region r : regions.values()) {
			if (r.busy || r.raw == null || !r.anyStale()) continue;
			r.busy = true;
			WORKER.execute(() -> {
				long t0 = System.nanoTime();
				try {
					MapShader.shade(this, r);
				} catch (Throwable t) {
					StellarClient.LOGGER.warn("Map shading failed for region {} {}", r.rx, r.rz, t);
				} finally {
					r.shadedVersion++;
					pictureVersion++;
					r.busy = false;
					MapPerf.TILE.add(System.nanoTime() - t0);
				}
			});
		}
	}

	private void sweep(long now) {
		for (Region r : regions.values()) {
			for (int l = 0; l < LEVELS; l++) {
				if (r.textures[l] != null && now - r.drawnAt[l] > 3000) releaseTexture(r, l);
			}
			if (dir == null || r.busy || r.loading || r.anyStale()) continue;
			long idle = now - r.lastUsed;
			if (idle > 30_000) {
				if (r.dirty) save(r);
				releaseTextures(r);
				regions.remove(pack(r.rx, r.rz));
			} else if (now - r.lastWrite > 10_000 && !r.dirty && r.raw != null && now - r.wantAt < 3000 && r.wantLevel >= 2 && r.shaded[2] != null) {
				// Only seen from far away (a zoomed-out world map): the small pictures are enough.
				r.raw = null;
				r.shaded[0] = null;
				r.shaded[1] = null;
				releaseTexture(r, 0);
				releaseTexture(r, 1);
			}
		}
	}

	public void saveDirty() {
		lastSave = System.currentTimeMillis();
		if (dir == null) return;
		for (Region r : regions.values()) if (r.dirty) save(r);
	}

	private void save(Region r) {
		Raw raw = r.raw;
		if (raw == null) return;
		r.dirty = false;
		int n = REGION * REGION;
		ByteBuffer buf = ByteBuffer.allocate(n * 8);
		buf.asIntBuffer().put(raw.colors);
		buf.position(n * 4);
		buf.asShortBuffer().put(raw.heights);
		buf.position(n * 6);
		buf.put(raw.depth).put(raw.kinds);
		int[] picture = r.shaded[0] == null ? null : r.shaded[0].clone();
		Path dat = file(r.rx, r.rz, "dat"), png = file(r.rx, r.rz, "png");
		SAVER.execute(() -> {
			try {
				Files.createDirectories(dat.getParent());
				Path tmp = dat.resolveSibling(dat.getFileName() + ".tmp");
				try (OutputStream out = new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp), 1 << 16) {
					{
						def.setLevel(Deflater.BEST_SPEED);
					}
				}, 1 << 16)) {
					out.write(new byte[] {(byte) (MAGIC >>> 24), (byte) (MAGIC >>> 16), (byte) (MAGIC >>> 8), (byte) MAGIC});
					out.write(buf.array());
				}
				Files.move(tmp, dat, StandardCopyOption.REPLACE_EXISTING);
				if (picture != null) {
					try (NativeImage img = new NativeImage(REGION, REGION, false)) {
						//? if !=26.1 {
						img.getPixelBytes().order(java.nio.ByteOrder.nativeOrder()).asIntBuffer().put(picture);
						//?} else
						/*org.lwjgl.system.MemoryUtil.memIntBuffer(img.getPointer(), REGION * REGION).put(picture);*/
						img.writeToFile(png);
					}
				}
			} catch (IOException | RuntimeException e) {
				StellarClient.LOGGER.warn("Couldn't save map region {}", dat, e);
			}
		});
	}

	// ---------- pictures for drawing ----------

	/**
	 * Says a view needs this region at a level (0 = full size). Returns the region when it exists; its picture
	 * may still be on the way.
	 */
	public Region want(int rx, int rz, int level) {
		Region r = region(rx, rz, false);
		if (r == null) return null;
		long now = System.currentTimeMillis();
		r.lastUsed = now;
		if (level < r.wantLevel || now - r.wantAt > 3000) r.wantLevel = level;
		r.wantAt = now;
		if (r.shaded[level] == null && r.raw == null && !r.loading) load(r);
		return r;
	}

	/** The most detailed level at or after {@code level} that has a picture, or -1. */
	static int bestLevel(Region r, int level) {
		for (int l = level; l < LEVELS; l++) if (r.shaded[l] != null) return l;
		for (int l = level - 1; l >= 0; l--) if (r.shaded[l] != null) return l;
		return -1;
	}

	/** Uploads at most this many big pictures per frame, so a burst of new tiles never stalls a frame. */
	private static int uploadBudget;
	//? if =1.21.5
	/*private static int textureIds;*/

	static void newFrame() {
		uploadBudget = 3;
	}

	/** The GPU copy of a region's picture at a level, refreshed when the picture changed. Game thread. */
	//? if >=1.21.6 || <=1.21.2 {
	GpuTextureView view(Region r, int level) {
	//?} else if =1.21.5 {
	/*ResourceLocation view(Region r, int level) {
	*///?} else {
	/*net.minecraft.resources.Identifier view(Region r, int level) {
	*///?}
		int[] pixels = r.shaded[level];
		if (pixels == null) return null;
		int size = REGION >> level;
		long now = System.currentTimeMillis();
		r.drawnAt[level] = now;
		if (r.textures[level] == null) {
			if (uploadBudget <= 0) return null;
			r.textures[level] = new DynamicTexture(() -> "Stellar map " + r.rx + "," + r.rz, size, size, false);
			//? if >=1.21.6 || <=1.21.2 {
			r.views[level] = r.textures[level].getTextureView();
			//?} else if =1.21.5 {
			/*r.views[level] = ResourceLocation.fromNamespaceAndPath(StellarClient.MOD_ID, "map/" + (textureIds++) + "_" + level);
			Minecraft.getInstance().getTextureManager().register(r.views[level], r.textures[level]);
			*///?} else {
			/*r.views[level] = net.minecraft.resources.Identifier.fromNamespaceAndPath("stellar", "map/" + r.rx + "_" + r.rz + "_" + level);
			Minecraft.getInstance().getTextureManager().register(r.views[level], r.textures[level]);
			*///?}
			r.uploaded[level] = -1;
		}
		int version = r.shadedVersion;
		// While terrain streams in, a picture changes many times a second: a few uploads a second are enough.
		if (r.uploaded[level] != version && uploadBudget > 0 && (r.uploaded[level] == -1 || now - r.uploadedAt[level] > 150)) {
			if (size >= 256) uploadBudget--;
			NativeImage img = r.textures[level].getPixels();
			//? if !=26.1 {
			img.getPixelBytes().order(java.nio.ByteOrder.nativeOrder()).asIntBuffer().put(pixels, 0, size * size);
			//?} else
			/*org.lwjgl.system.MemoryUtil.memIntBuffer(img.getPointer(), img.getWidth() * img.getHeight()).put(pixels, 0, size * size);*/
			r.textures[level].upload();
			r.uploaded[level] = version;
			r.uploadedAt[level] = now;
		}
		return r.uploaded[level] == -1 ? null : r.views[level];
	}

	private static void releaseTexture(Region r, int level) {
		//? if !=1.21.4 {
		//? if =1.21.2
		/*if (r.views[level] != null) r.views[level].release();*/
		//? if =1.21.5 {
		/*if (r.views[level] != null) Minecraft.getInstance().getTextureManager().release(r.views[level]); // closes it
		*///?} else
		if (r.textures[level] != null) r.textures[level].close();
		//?} else {
		/*if (r.views[level] != null) Minecraft.getInstance().getTextureManager().release(r.views[level]);
		*///?}
		r.textures[level] = null;
		r.views[level] = null;
	}

	private static void releaseTextures(Region r) {
		for (int l = 0; l < LEVELS; l++) releaseTexture(r, l);
	}

	/** For tests and the saver: every region in memory. */
	List<Region> loadedRegions() {
		return new ArrayList<>(regions.values());
	}
}
