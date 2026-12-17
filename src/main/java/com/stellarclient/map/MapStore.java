package com.stellarclient.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.stellarclient.StellarClient;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;

/**
 * The explored map of one world and dimension, kept in 512 x 512 block regions.
 *
 * Each region is an array of ARGB colors (0 = not explored), saved as a PNG under
 * config/stellar/maps/&lt;world&gt;/&lt;dimension&gt;/, so the world map remembers where you've been.
 */
public final class MapStore {
	public static final int REGION = 512;
	private static final Path ROOT = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("maps");
	private static final ExecutorService SAVER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Stellar map saver");
		t.setDaemon(true);
		return t;
	});

	private static MapStore current;

	/** One region: colors plus heights (for waypoint Y and shading across region edges). */
	public static final class Region {
		final int rx, rz;
		final int[] colors = new int[REGION * REGION];

		/** The color of a block inside this region, 0 when it hasn't been mapped. */
		public int color(int x, int z) {
			return colors[Math.floorMod(z, REGION) * REGION + Math.floorMod(x, REGION)];
		}
		boolean dirty;
		/** A GPU copy for the world map, made on demand. */
		DynamicTexture texture;
		Identifier textureId;
		boolean textureStale = true;

		Region(int rx, int rz) {
			this.rx = rx;
			this.rz = rz;
		}
	}

	private final String key;
	private final Path dir;
	private final Map<Long, Region> regions = new HashMap<>();
	/** Regions known to have no saved file (looked up once, not every frame). */
	private final java.util.Set<Long> missing = new java.util.HashSet<>();
	private long lastSave = System.currentTimeMillis();

	private MapStore(String key, Path dir) {
		this.key = key;
		this.dir = dir;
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
			other = new MapStore(key, ROOT.resolve(key));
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
			current = new MapStore(key, ROOT.resolve(key));
		}
		return current;
	}

	/** Saves everything and lets go of textures (on leaving a world). */
	public static void closeCurrent() {
		if (current != null) current.close();
		current = null;
	}

	private void close() {
		saveDirty();
		Minecraft mc = Minecraft.getInstance();
		for (Region r : regions.values()) releaseTexture(mc, r);
		regions.clear();
	}

	private static long pack(int rx, int rz) {
		return ((long) rx << 32) ^ (rz & 0xFFFFFFFFL);
	}

	/** The region holding block (x, z), loading it from disk when first needed. */
	public Region region(int rx, int rz, boolean create) {
		long k = pack(rx, rz);
		Region r = regions.get(k);
		if (r != null) return r;
		// The minimap and world map ask for unexplored regions every frame: remember which have no file,
		// instead of asking the disk each time.
		if (!create && missing.contains(k)) return null;
		Path file = dir.resolve("r." + rx + "." + rz + ".png");
		if (Files.isRegularFile(file)) {
			r = new Region(rx, rz);
			try (InputStream in = Files.newInputStream(file); NativeImage img = NativeImage.read(in)) {
				if (img.getWidth() == REGION && img.getHeight() == REGION) {
					for (int z = 0; z < REGION; z++) for (int x = 0; x < REGION; x++) r.colors[z * REGION + x] = img.getPixel(x, z);
				}
			} catch (IOException | RuntimeException e) {
				StellarClient.LOGGER.warn("Couldn't read map region {}", file, e);
			}
			regions.put(k, r);
			return r;
		}
		if (!create) {
			missing.add(k);
			return null;
		}
		missing.remove(k);
		r = new Region(rx, rz);
		regions.put(k, r);
		return r;
	}

	/** Color at a block, or 0 if never seen. */
	public int color(int x, int z) {
		Region r = region(Math.floorDiv(x, REGION), Math.floorDiv(z, REGION), false);
		return r == null ? 0 : r.colors[Math.floorMod(z, REGION) * REGION + Math.floorMod(x, REGION)];
	}

	/** Stores a scanned 16 x 16 chunk (colors in z-major order). */
	public void putChunk(int cx, int cz, int[] chunkColors) {
		int bx = cx << 4, bz = cz << 4;
		Region r = region(Math.floorDiv(bx, REGION), Math.floorDiv(bz, REGION), true);
		int ox = Math.floorMod(bx, REGION), oz = Math.floorMod(bz, REGION);
		boolean changed = false;
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int i = (oz + z) * REGION + ox + x;
				int c = chunkColors[z * 16 + x];
				if (c != 0 && r.colors[i] != c) {
					r.colors[i] = c;
					changed = true;
				}
			}
		}
		if (changed) {
			r.dirty = true;
			r.textureStale = true;
		}
	}

	/** Saves changed regions every 30 seconds. */
	public void tick() {
		if (System.currentTimeMillis() - lastSave > 30_000) saveDirty();
	}

	public void saveDirty() {
		lastSave = System.currentTimeMillis();
		List<Region> dirty = new ArrayList<>();
		for (Region r : regions.values()) if (r.dirty) dirty.add(r);
		for (Region r : dirty) {
			r.dirty = false;
			int[] copy = r.colors.clone();
			Path file = dir.resolve("r." + r.rx + "." + r.rz + ".png");
			SAVER.execute(() -> {
				try (NativeImage img = new NativeImage(REGION, REGION, false)) {
					for (int z = 0; z < REGION; z++) for (int x = 0; x < REGION; x++) img.setPixel(x, z, copy[z * REGION + x]);
					Files.createDirectories(file.getParent());
					img.writeToFile(file);
				} catch (IOException | RuntimeException e) {
					StellarClient.LOGGER.warn("Couldn't save map region {}", file, e);
				}
			});
		}
	}

	// ---------- textures for the world map ----------

	/** The region's texture, refreshed when its colors changed; null if the region was never explored. */
	public Identifier texture(Minecraft mc, int rx, int rz) {
		Region r = region(rx, rz, false);
		if (r == null) return null;
		if (r.texture == null) {
			NativeImage img = new NativeImage(REGION, REGION, true);
			r.texture = new DynamicTexture(() -> "Stellar map " + rx + "," + rz, img);
			r.textureId = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "map/" + safe(key).toLowerCase(Locale.ROOT) + "/r_" + rx + "_" + rz);
			mc.getTextureManager().register(r.textureId, r.texture);
			r.textureStale = true;
		}
		if (r.textureStale) {
			NativeImage img = r.texture.getPixels();
			if (img != null) {
				for (int z = 0; z < REGION; z++) for (int x = 0; x < REGION; x++) img.setPixel(x, z, r.colors[z * REGION + x]);
				r.texture.upload();
			}
			r.textureStale = false;
		}
		return r.textureId;
	}

	private static void releaseTexture(Minecraft mc, Region r) {
		if (r.textureId != null) mc.getTextureManager().release(r.textureId);
		r.texture = null;
		r.textureId = null;
	}

	/** Frees textures of regions far from what the world map shows. */
	public void releaseTexturesExcept(Minecraft mc, int minRx, int minRz, int maxRx, int maxRz) {
		for (Region r : regions.values()) {
			if (r.texture != null && (r.rx < minRx - 1 || r.rx > maxRx + 1 || r.rz < minRz - 1 || r.rz > maxRz + 1)) releaseTexture(mc, r);
		}
	}
}
