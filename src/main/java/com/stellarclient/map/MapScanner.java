package com.stellarclient.map;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
//? if !=1.21.4 {
//? if !=1.21.2
import net.minecraft.client.color.block.BlockTintSource;
//?}
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;

/**
 * Reads the chunks around you into the map, a few per tick, nearest first, and keeps the closest ones fresh
 * so the minimap shows changes (new builds, broken blocks) within a second.
 *
 * For every column it notes the colour of the block on top (its texture's colour, tinted by the biome), the
 * height of the ground, how deep any water is and what kind of thing it is. The shading is done afterwards,
 * off the game thread, by {@link MapShader}.
 */
public final class MapScanner {
	private static final int PER_TICK = 10;
	private static final int WATER_COLOR = 0xFF3F76E4, LAVA_COLOR = 0xFFF07A1E;
	private static final Map<Long, Long> scannedAt = new HashMap<>();
	private static String storeKey;

	// One chunk's worth of results, reused.
	private static final int[] COLORS = new int[256];
	private static final short[] HEIGHTS = new short[256];
	private static final byte[] DEPTH = new byte[256];
	private static final byte[] KINDS = new byte[256];

	private MapScanner() {
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(MapScanner::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> {
			MapStore.closeCurrent();
			CaveMap.clear();
			scannedAt.clear();
			storeKey = null;
		}));
	}

	/** Whether anything uses the map right now (minimap on, or the world map open). */
	private static boolean wanted(Minecraft mc) {
		return com.stellarclient.module.Modules.byId("minimap") instanceof MinimapModule m && m.enabled
			|| mc.gui.screen() instanceof WorldMapScreen
			|| MinimapModule.recordAlways();
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null || !wanted(mc)) return;
		MapStore store = MapStore.get(mc);
		if (store == null) return;
		String key = MapStore.keyFor(mc);
		if (!key.equals(storeKey)) {
			storeKey = key;
			scannedAt.clear();
		}
		long perfStart = System.nanoTime();

		int pcx = mc.player.chunkPosition().x(), pcz = mc.player.chunkPosition().z();
		int radius = Math.min(mc.options.getEffectiveRenderDistance(), 16);
		long now = System.currentTimeMillis();
		int done = 0;
		// Square rings outward from the player: nearest chunks first.
		for (int ring = 0; ring <= radius && done < PER_TICK; ring++) {
			for (int dx = -ring; dx <= ring && done < PER_TICK; dx++) {
				for (int dz = -ring; dz <= ring && done < PER_TICK; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					int cx = pcx + dx, cz = pcz + dz;
					if (!level.hasChunk(cx, cz)) continue;
					long k = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
					Long last = scannedAt.get(k);
					long maxAge = ring <= 1 ? 1000 : ring <= 4 ? 5000 : 30000;
					if (last != null && now - last < maxAge) continue;
					// A chunk with nothing in it yet, or a region whose saved map is still loading, is read again soon.
					if (scan(mc, level, cx, cz) && store.putChunk(cx, cz, COLORS, HEIGHTS, DEPTH, KINDS)) scannedAt.put(k, now);
					else scannedAt.put(k, now - 29_000);
					done++;
				}
			}
		}
		if (scannedAt.size() > 20000) scannedAt.clear();
		store.tick();
		MapPerf.SCAN_TICK.add(System.nanoTime() - perfStart);
	}

	/** Reads a loaded chunk into the shared arrays (16 x 16, z-major). False when there was nothing to see in it. */
	private static boolean scan(Minecraft mc, ClientLevel level, int cx, int cz) {
		boolean ceiling = level.dimensionType().hasCeiling();
		LevelChunk chunk = level.getChunk(cx, cz);
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int bx = cx << 4, bz = cz << 4;
		int minY = level.getMinY();
		boolean any = false;
		if (chunk.isEmpty()) {
			java.util.Arrays.fill(COLORS, 0);
			return false;
		}
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int i = z * 16 + x;
				COLORS[i] = 0;
				DEPTH[i] = 0;
				KINDS[i] = MapStore.LAND;
				int wx = bx + x, wz = bz + z;
				int y;
				if (ceiling) {
					y = roofedFloor(chunk, pos, wx, wz, Math.min(110, level.getMaxY()), minY);
					if (y == Integer.MAX_VALUE) continue; // open all the way down (or nothing loaded here yet)
					if (y == Integer.MIN_VALUE) {
						// Solid all the way down: rock.
						COLORS[i] = 0xFF17181F;
						HEIGHTS[i] = 110;
						KINDS[i] = MapStore.ROCK;
						continue;
					}
				} else {
					y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
					if (y < minY) continue;
					// Skip see-through blocks with no map color (glass panes, barriers...).
					for (int n = 0; n < 8 && y > minY; n++) {
						if (chunk.getBlockState(pos.set(wx, y, wz)).getMapColor(level, pos) != MapColor.NONE) break;
						y--;
					}
				}
				column(mc, level, chunk, pos, wx, y, wz, i, minY);
				any = true;
			}
		}
		return any;
	}

	/** In dimensions with a roof (the Nether): the floor of the first open space below the roof. */
	private static int roofedFloor(LevelChunk chunk, BlockPos.MutableBlockPos pos, int x, int z, int top, int minY) {
		boolean air = false;
		for (int y = top; y > minY; y--) {
			BlockState s = chunk.getBlockState(pos.set(x, y, z));
			if (s.isAir()) air = true;
			else if (air) return y;
		}
		return air ? Integer.MAX_VALUE : Integer.MIN_VALUE;
	}

	/** Works out one column from its top block at y. */
	static void column(Minecraft mc, ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos pos, int x, int y, int z, int i, int minY) {
		BlockState state = chunk.getBlockState(pos.set(x, y, z));
		FluidState fluid = state.getFluidState();
		if (fluid.is(FluidTags.LAVA)) {
			COLORS[i] = LAVA_COLOR;
			HEIGHTS[i] = (short) y;
			KINDS[i] = MapStore.LAVA;
			return;
		}
		if (fluid.is(FluidTags.WATER) && state.getCollisionShape(level, pos).isEmpty()) {
			int water = tint(mc, level, state, pos, WATER_COLOR);
			int depth = 1;
			BlockState floor = state;
			while (depth < 40 && y - depth > minY) {
				floor = chunk.getBlockState(pos.set(x, y - depth, z));
				if (!floor.getFluidState().is(FluidTags.WATER) && !floor.getCollisionShape(level, pos).isEmpty()) break;
				depth++;
			}
			int floorColor = MapColors.of(mc, level, floor, pos);
			// The floor shows through the shallows and fades out with depth.
			float mix = Math.min(0.93f, 0.5f + depth * 0.07f);
			COLORS[i] = blend(floorColor, water, mix);
			HEIGHTS[i] = (short) y;
			DEPTH[i] = (byte) depth;
			KINDS[i] = MapStore.WATER;
			return;
		}
		int color = MapColors.of(mc, level, state, pos);
		byte kind = MapStore.LAND;
		int ground = y;
		if (state.is(BlockTags.LEAVES)) {
			kind = MapStore.LEAVES;
		} else if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) {
			kind = MapStore.SNOW;
			if (state.is(Blocks.SNOW)) ground = y - 1;
		} else if (state.is(BlockTags.ICE)) {
			kind = MapStore.ICE;
		} else if (state.getCollisionShape(level, pos).isEmpty()) {
			// Grass, flowers, crops, torches: the height is the ground they stand on, and some of it shows through.
			kind = MapStore.PLANT;
			BlockState below = state;
			for (int n = 0; n < 5 && ground > minY; n++) {
				ground--;
				below = chunk.getBlockState(pos.set(x, ground, z));
				if (!below.getCollisionShape(level, pos).isEmpty() || !below.getFluidState().isEmpty()) break;
			}
			if (below.getMapColor(level, pos) != MapColor.NONE) color = blend(MapColors.of(mc, level, below, pos), color, 0.55f);
		}
		COLORS[i] = color;
		HEIGHTS[i] = (short) ground;
		KINDS[i] = kind;
	}

	static int[] colors() {
		return COLORS;
	}

	static short[] heights() {
		return HEIGHTS;
	}

	static byte[] depths() {
		return DEPTH;
	}

	static byte[] kinds() {
		return KINDS;
	}

	/** The biome's water colour. */
	private static int tint(Minecraft mc, ClientLevel level, BlockState state, BlockPos pos, int fallback) {
		//? if =1.21.2 {
		/*int c = mc.getBlockColors().getColor(state, level, pos, 0);
		*///?} else {
		//? if !=1.21.4 {
		BlockTintSource source = mc.getBlockColors().getTintSource(state, 0);
		if (source == null) return fallback;
		int c = source.colorInWorld(state, level, pos);
		//?} else {
		/*int c = mc.getBlockColors().getColor(state, level, pos, 0);
		*///?}
		//?}
		if (c == -1 || c == 0) return fallback;
		return darken(0xFF000000 | c, 0.9f);
	}

	static int darken(int argb, float f) {
		int r = Math.min(255, Math.round(((argb >> 16) & 0xFF) * f));
		int g = Math.min(255, Math.round(((argb >> 8) & 0xFF) * f));
		int b = Math.min(255, Math.round((argb & 0xFF) * f));
		return (argb & 0xFF000000) | r << 16 | g << 8 | b;
	}

	static int blend(int a, int b, float t) {
		int r = Math.round(((a >> 16) & 0xFF) * (1 - t) + ((b >> 16) & 0xFF) * t);
		int g = Math.round(((a >> 8) & 0xFF) * (1 - t) + ((b >> 8) & 0xFF) * t);
		int bl = Math.round((a & 0xFF) * (1 - t) + (b & 0xFF) * t);
		return 0xFF000000 | r << 16 | g << 8 | bl;
	}
}
