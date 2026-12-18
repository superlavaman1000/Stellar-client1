package com.stellarclient.map;

import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * Turns the chunks around you into map colors, a few per tick, nearest first, and keeps the
 * closest ones fresh so the minimap shows changes (new builds, broken blocks) within a second.
 *
 * Colors come from each block's map color, with grass, leaves and water tinted by their biome
 * and shading from the height difference to the block north, like a relief map.
 */
public final class MapScanner {
	private static final int PER_TICK = 10;
	private static final Map<Long, Long> scannedAt = new HashMap<>();
	private static String storeKey;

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
		store.tick();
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
					scannedAt.put(k, now);
					store.putChunk(cx, cz, scan(mc, level, cx, cz));
					done++;
				}
			}
		}
		if (scannedAt.size() > 20000) scannedAt.clear();
		MapPerf.SCAN_TICK.add(System.nanoTime() - perfStart);
	}

	/** The 16 x 16 colors of a loaded chunk, z-major. */
	static int[] scan(Minecraft mc, ClientLevel level, int cx, int cz) {
		int[] out = new int[256];
		boolean ceiling = level.dimensionType().hasCeiling();
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int bx = cx << 4, bz = cz << 4;
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int wx = bx + x, wz = bz + z;
				int y = surface(level, pos, wx, wz, ceiling);
				if (y == Integer.MIN_VALUE) continue;
				int north = surface(level, pos, wx, wz - 1, ceiling);
				int west = surface(level, pos, wx - 1, wz, ceiling);
				out[z * 16 + x] = shade(columnColor(mc, level, pos, wx, y, wz), y, north == Integer.MIN_VALUE ? y : north, west == Integer.MIN_VALUE ? y : west);
			}
		}
		return out;
	}

	/** Y of the top visible block; in dimensions with a roof (the Nether), the first floor below y 100. */
	private static int surface(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int z, boolean ceiling) {
		if (!ceiling) {
			int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
			if (y < level.getMinY()) return Integer.MIN_VALUE;
			// Skip see-through blocks with no map color (glass panes, barriers...).
			for (int i = 0; i < 8 && y > level.getMinY(); i++) {
				if (level.getBlockState(pos.set(x, y, z)).getMapColor(level, pos) != MapColor.NONE) break;
				y--;
			}
			return y;
		}
		int top = Math.min(100, level.getMaxY());
		boolean air = false;
		for (int y = top; y > level.getMinY(); y--) {
			BlockState s = level.getBlockState(pos.set(x, y, z));
			if (s.isAir()) {
				air = true;
			} else if (air) {
				return y;
			}
		}
		return Integer.MIN_VALUE;
	}

	private static int columnColor(Minecraft mc, ClientLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z) {
		BlockState state = level.getBlockState(pos.set(x, y, z));
		if (state.getFluidState().is(FluidTags.WATER)) {
			int depth = 0;
			while (depth < 24 && level.getBlockState(pos.set(x, y - depth - 1, z)).getFluidState().is(FluidTags.WATER)) depth++;
			int water = tint(mc, level, state, pos.set(x, y, z), 0xFF3F76E4);
			BlockState floor = level.getBlockState(pos.set(x, y - depth - 1, z));
			int floorColor = blockColor(mc, level, floor, pos);
			// Shallows show the floor; deeper water hides it and gets darker, so depth reads at a glance.
			float mix = Math.min(0.92f, 0.4f + depth * 0.06f);
			return blend(floorColor, darken(water, 1f - Math.min(0.55f, depth * 0.035f)), mix);
		}
		return blockColor(mc, level, state, pos);
	}

	private static int blockColor(Minecraft mc, ClientLevel level, BlockState state, BlockPos pos) {
		MapColor mapColor = state.getMapColor(level, pos);
		int base = 0xFF000000 | (mapColor == MapColor.NONE ? 0x7F7F7F : mapColor.col);
		return tint(mc, level, state, pos, base);
	}

	/** Biome-tinted blocks (grass, leaves, vines, water) take their tint instead of the flat map color. */
	private static int tint(Minecraft mc, ClientLevel level, BlockState state, BlockPos pos, int fallback) {
		BlockTintSource source = mc.getBlockColors().getTintSource(state, 0);
		if (source == null) return fallback;
		int c = source.colorInWorld(state, level, pos);
		if (c == -1 || c == 0) return fallback;
		return darken(0xFF000000 | c, 0.86f);
	}

	/**
	 * Relief shading, lit from the north-west: brighter facing up a slope, darker going down, and a height
	 * tint on top (valleys and pits darker, hills and peaks lighter) so the map shows depth, not just colour.
	 */
	private static int shade(int color, int y, int northY, int westY) {
		float slope = Math.max(-0.42f, Math.min(0.34f, (y - northY) * 0.09f + (y - westY) * 0.06f));
		float height = Math.max(-0.32f, Math.min(0.2f, (y - 64) * 0.006f));
		return darken(color, Math.max(0.35f, 1f + slope + height));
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
