package com.stellarclient.map;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Cave mode for the minimap: a live map of the floor around your own height, so underground (and in the
 * Nether) you see the caves you're in instead of the surface above. Kept in memory only; when you move up or
 * down a few blocks the layer is read again, and the old one stays on screen until the new one replaces it.
 */
public final class CaveMap {
	private static final int PER_TICK = 4;
	private static final int RADIUS = 6; // chunks
	private static final int ROCK = 0xFF17181F;
	private static final MapStore STORE = MapStore.memory("caves", true);
	private static final Map<Long, Long> scannedAt = new HashMap<>();
	/** The Y the layer was scanned for, and the level it belongs to. */
	private static int layerY = Integer.MIN_VALUE;
	private static ClientLevel layerLevel;

	private CaveMap() {
	}

	/** The cave layer's map (drawn like any other, by layer). */
	static MapStore store() {
		return STORE;
	}

	/** Whether the minimap should show caves now: in the Nether, or with a thick roof over your head. */
	public static boolean underground(Minecraft mc) {
		if (mc.player == null || mc.level == null) return false;
		if (mc.level.dimensionType().hasCeiling()) return true;
		int x = mc.player.getBlockX(), z = mc.player.getBlockZ();
		int top = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
		return top > mc.player.getEyeY() + 3;
	}

	public static void clear() {
		STORE.clear();
		scannedAt.clear();
		layerY = Integer.MIN_VALUE;
		layerLevel = null;
	}

	/** Scans a few chunks around you, nearest first. Called each tick while cave mode is showing. */
	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		int y = mc.player.getBlockY();
		if (level != layerLevel) {
			STORE.clear();
			scannedAt.clear();
			layerY = y;
			layerLevel = level;
		} else if (Math.abs(y - layerY) > 2) {
			// A new layer: read everything again, over the top of what is showing.
			scannedAt.clear();
			layerY = y;
		}
		STORE.layerY = layerY;
		int pcx = mc.player.chunkPosition().x(), pcz = mc.player.chunkPosition().z();
		long now = System.currentTimeMillis();
		int done = 0;
		for (int ring = 0; ring <= RADIUS && done < PER_TICK; ring++) {
			for (int dx = -ring; dx <= ring && done < PER_TICK; dx++) {
				for (int dz = -ring; dz <= ring && done < PER_TICK; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
					int cx = pcx + dx, cz = pcz + dz;
					if (!level.hasChunk(cx, cz)) continue;
					long k = key(cx, cz);
					Long last = scannedAt.get(k);
					if (last != null && now - last < (ring <= 1 ? 1000 : 4000)) continue;
					scannedAt.put(k, now);
					scan(mc, level, cx, cz, layerY);
					STORE.putChunk(cx, cz, MapScanner.colors(), MapScanner.heights(), MapScanner.depths(), MapScanner.kinds());
					done++;
				}
			}
		}
		STORE.tick();
	}

	private static long key(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	/** Scanned colour of the cave layer at a block, or 0 when that chunk hasn't been read yet. */
	public static int color(int x, int z) {
		return STORE.color(x, z);
	}

	private static void scan(Minecraft mc, ClientLevel level, int cx, int cz, int playerY) {
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		LevelChunk chunk = level.getChunk(cx, cz);
		int top = playerY + 2;
		int bx = cx << 4, bz = cz << 4;
		int minY = level.getMinY();
		int[] colors = MapScanner.colors();
		short[] heights = MapScanner.heights();
		byte[] depth = MapScanner.depths(), kinds = MapScanner.kinds();
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				int i = z * 16 + x;
				depth[i] = 0;
				int y = floor(level, chunk, pos, bx + x, bz + z, top, minY);
				if (y == Integer.MIN_VALUE) {
					colors[i] = ROCK;
					heights[i] = (short) top;
					kinds[i] = MapStore.ROCK;
				} else if (y == Integer.MAX_VALUE) {
					// A drop with no floor in reach.
					colors[i] = 0xFF07070A;
					heights[i] = (short) (top - 40);
					kinds[i] = MapStore.LAND;
				} else {
					kinds[i] = MapStore.LAND;
					MapScanner.column(mc, level, chunk, pos, bx + x, y, bz + z, i, minY);
				}
			}
		}
	}

	/** Walks down from just above your head to the floor of the open space; MIN_VALUE inside rock, MAX_VALUE over a deep drop. */
	private static int floor(ClientLevel level, LevelChunk chunk, BlockPos.MutableBlockPos pos, int x, int z, int top, int minY) {
		int min = Math.max(minY, top - 40);
		int y = top;
		// Inside rock at head height: look a little lower for an opening, else it's a wall.
		int solid = 0;
		while (y > min && solid(chunk, pos, x, y, z)) {
			y--;
			if (++solid > 4) return Integer.MIN_VALUE;
		}
		// Through the open space to the floor (or the surface of a pool).
		while (y > min) {
			BlockState s = chunk.getBlockState(pos.set(x, y, z));
			if (!s.isAir() && (!s.getFluidState().isEmpty() || s.isSolid())) return y;
			y--;
		}
		return Integer.MAX_VALUE;
	}

	private static boolean solid(LevelChunk chunk, BlockPos.MutableBlockPos pos, int x, int y, int z) {
		BlockState s = chunk.getBlockState(pos.set(x, y, z));
		return !s.isAir() && s.getFluidState().isEmpty() && s.isSolid();
	}
}
