package com.stellarclient.map;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

/**
 * Cave mode for the minimap: a live map of the floor around your own height, so underground (and in the
 * Nether) you see the caves you're in instead of the surface above. Kept in memory only and rebuilt when
 * you move up or down a few blocks.
 */
public final class CaveMap {
	private static final int PER_TICK = 4;
	private static final int RADIUS = 6; // chunks
	private static final int ROCK = 0xFF15151C;
	private static final Map<Long, int[]> chunks = new HashMap<>();
	private static final Map<Long, Long> scannedAt = new HashMap<>();
	/** The Y the layer was scanned for, and the level it belongs to. */
	private static int layerY = Integer.MIN_VALUE;
	private static ClientLevel layerLevel;

	private CaveMap() {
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
		chunks.clear();
		scannedAt.clear();
		layerY = Integer.MIN_VALUE;
		layerLevel = null;
	}

	/** Scans a few chunks around you, nearest first. Called each tick while cave mode is showing. */
	public static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) return;
		int y = mc.player.getBlockY();
		if (level != layerLevel || Math.abs(y - layerY) > 2) {
			chunks.clear();
			scannedAt.clear();
			layerY = y;
			layerLevel = level;
		}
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
					chunks.put(k, scan(mc, level, cx, cz, layerY));
					done++;
				}
			}
		}
	}

	private static long key(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	/** Colour of the cave floor at a block, or 0 when that chunk hasn't been scanned yet. */
	public static int color(int x, int z) {
		int[] c = chunks.get(key(x >> 4, z >> 4));
		return c == null ? 0 : c[(z & 15) * 16 + (x & 15)];
	}

	private static int[] scan(Minecraft mc, ClientLevel level, int cx, int cz, int playerY) {
		int[] out = new int[256];
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		int top = playerY + 2;
		int bx = cx << 4, bz = cz << 4;
		for (int z = 0; z < 16; z++) {
			for (int x = 0; x < 16; x++) {
				out[z * 16 + x] = column(mc, level, pos, bx + x, bz + z, top);
			}
		}
		return out;
	}

	/** Walks down from just above your head: rock stays dark, open space shows the floor, darker the deeper it is. */
	private static int column(Minecraft mc, ClientLevel level, BlockPos.MutableBlockPos pos, int x, int z, int top) {
		int min = Math.max(level.getMinY(), top - 40);
		int y = top;
		// Inside rock at head height: look a little lower for an opening, else it's a wall.
		int solid = 0;
		while (y > min && solid(level, pos, x, y, z)) {
			y--;
			if (++solid > 4) return ROCK;
		}
		// Through the open space to the floor.
		while (y > min && !solid(level, pos, x, y, z)) {
			BlockState s = level.getBlockState(pos.set(x, y, z));
			if (s.getFluidState().is(FluidTags.LAVA)) return 0xFFFF7A1A;
			if (s.getFluidState().is(FluidTags.WATER)) return MapScanner.darken(0xFF3F76E4, 0.85f);
			y--;
		}
		if (y <= min) return 0xFF050508;
		BlockState floor = level.getBlockState(pos.set(x, y, z));
		MapColor mc0 = floor.getMapColor(level, pos);
		int color = 0xFF000000 | (mc0 == MapColor.NONE ? 0x7F7F7F : mc0.col);
		float depth = Math.min(1f, (top - y) / 24f);
		return MapScanner.darken(color, 1.1f - depth * 0.55f);
	}

	private static boolean solid(ClientLevel level, BlockPos.MutableBlockPos pos, int x, int y, int z) {
		BlockState s = level.getBlockState(pos.set(x, y, z));
		return !s.isAir() && s.getFluidState().isEmpty() && s.isSolid();
	}
}
