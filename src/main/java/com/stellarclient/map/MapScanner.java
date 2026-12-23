package com.stellarclient.map;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
//? if >=26.1 || <1.21.2
import net.minecraft.client.color.block.BlockTintSource;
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
 * Reads the chunks around you into the map, nearest first: once when a chunk arrives, and again when a block
 * in it changes (within a second close to you, so the minimap shows new builds and broken blocks, less often
 * further away). A tick that has nothing to read costs next to nothing, and no tick spends more than a fixed
 * time on it.
 *
 * For every column it notes the colour of the block on top (its texture's colour, tinted by the biome), the
 * height of the ground, how deep any water is and what kind of thing it is. The shading is done afterwards,
 * off the game thread, by {@link MapShader}.
 */
public final class MapScanner {
	/** The most time a tick spends reading chunks again. Reading ones that aren't on the map yet may take twice that. */
	private static final long BUDGET_NS = 1_000_000;
	private static final int RADIUS = 16;
	/** A chunk that arrives can change the biome colours along the edges of the ones beside it: those are read again after this. */
	private static final long SETTLE_MS = 2000;
	/** Every chunk is read again once in this time, for changes nothing told us about. */
	private static final long REFRESH_MS = 600_000;
	private static final long NEVER = -1;
	private static final int WATER_COLOR = 0xFF3F76E4, LAVA_COLOR = 0xFFF07A1E;
	/** Chunk offsets around you (dx, dz, dx, dz...), nearest ring first. */
	private static final int[] AROUND = around();
	/** Loaded chunks that want reading: the earliest time to do it. */
	private static final Long2LongOpenHashMap wantedAt = chunkTimes();
	/** Loaded chunks: when each was last read, and when something in it last changed. */
	private static final Long2LongOpenHashMap readAt = chunkTimes(), changedAt = chunkTimes();
	/** The world these are about. */
	private static ClientLevel tracked;
	/** The map they were read into. */
	private static MapStore readInto;
	/** What the colours were read from and blended with; other colours mean reading everything again. */
	private static Object colorsFrom;
	private static int biomeBlend = -1;
	/** Nothing in reach is due before this. */
	private static long nextDue;
	private static long keptAt;
	private static int lastX, lastZ, lastRadius, refresh;
	private static MinimapModule minimap;

	// One chunk's worth of results, reused.
	private static final int[] COLORS = new int[256];
	private static final short[] HEIGHTS = new short[256];
	private static final byte[] DEPTH = new byte[256];
	private static final byte[] KINDS = new byte[256];
	private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

	private MapScanner() {
	}

	private static int[] around() {
		List<int[]> list = new ArrayList<>();
		for (int ring = 0; ring <= RADIUS; ring++) {
			for (int dx = -ring; dx <= ring; dx++) {
				for (int dz = -ring; dz <= ring; dz++) if (Math.max(Math.abs(dx), Math.abs(dz)) == ring) list.add(new int[] {dx, dz});
			}
		}
		int[] out = new int[list.size() * 2];
		for (int i = 0; i < list.size(); i++) {
			out[i * 2] = list.get(i)[0];
			out[i * 2 + 1] = list.get(i)[1];
		}
		return out;
	}

	private static Long2LongOpenHashMap chunkTimes() {
		Long2LongOpenHashMap map = new Long2LongOpenHashMap();
		map.defaultReturnValue(NEVER);
		return map;
	}

	static long key(int cx, int cz) {
		return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
	}

	public static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(MapScanner::tick);
		// Also fires when the server sends a chunk again that is already there.
		ClientChunkEvents.CHUNK_LOAD.register((level, chunk) -> loaded(level, chunk.getPos().getMinBlockX() >> 4, chunk.getPos().getMinBlockZ() >> 4));
		ClientChunkEvents.CHUNK_UNLOAD.register((level, chunk) -> {
			if (level != tracked) return;
			long k = key(chunk.getPos().getMinBlockX() >> 4, chunk.getPos().getMinBlockZ() >> 4);
			wantedAt.remove(k);
			readAt.remove(k);
			changedAt.remove(k);
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> mc.execute(() -> {
			leave();
			MapStore.waitForSaves(2000);
		}));
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			MapStore.closeViewing();
			leave();
			MapStore.waitForSaves(5000);
		});
	}

	/** Saves the map and forgets the world you were in. */
	private static void leave() {
		MapStore.closeCurrent();
		CaveMap.clear();
		track(null);
		readInto = null;
	}

	/** The minimap module, looked up once (null before modules exist). */
	static MinimapModule minimap() {
		if (minimap == null) minimap = MinimapModule.instance();
		return minimap;
	}

	// ---------- what wants reading ----------

	private static void track(ClientLevel level) {
		if (level == tracked) return;
		tracked = level;
		wantedAt.clear();
		readAt.clear();
		changedAt.clear();
		nextDue = 0;
	}

	private static void want(long k, long at) {
		long old = wantedAt.get(k);
		if (old != NEVER && old <= at) return;
		wantedAt.put(k, at);
		if (at < nextDue) nextDue = at;
	}

	private static void loaded(ClientLevel level, int cx, int cz) {
		track(level);
		long now = System.currentTimeMillis();
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				long k = key(cx + dx, cz + dz);
				if (dx == 0 && dz == 0) want(k, now);
				else if (readAt.containsKey(k)) want(k, now + SETTLE_MS);
				else continue;
				changedAt.put(k, now);
			}
		}
	}

	/** A block changed on your side of the world (from a mixin, for every change: keep it cheap). */
	public static void blockChanged(ClientLevel level, BlockPos pos) {
		if (level != tracked || !Minecraft.getInstance().isSameThread()) return;
		long k = key(pos.getX() >> 4, pos.getZ() >> 4), now = System.currentTimeMillis();
		changedAt.put(k, now);
		// Too deep to show on the map: it sees the top block and, through water, up to 40 below that.
		if (!level.dimensionType().hasCeiling() && pos.getY() < level.getHeight(Heightmap.Types.WORLD_SURFACE, pos.getX(), pos.getZ()) - 50) return;
		// A moment later, so an explosion or a door is one read.
		want(k, now + 250);
	}

	/** When something in a chunk last changed (or it arrived), or -1. */
	static long changedAt(long chunk) {
		return changedAt.get(chunk);
	}

	/** Everything read so far is read again. */
	private static void readAllAgain() {
		long now = System.currentTimeMillis();
		for (var it = readAt.keySet().iterator(); it.hasNext(); ) want(it.nextLong(), now);
		readAt.clear();
	}

	/** Whether the map is on screen (minimap on, or the world map open). */
	private static boolean shown(Minecraft mc) {
		MinimapModule m = minimap();
		return m != null && m.enabled || mc.gui.screen() instanceof WorldMapScreen;
	}

	// ---------- every tick ----------

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null || mc.player == null) {
			if (level == null && tracked != null) leave();
			return;
		}
		track(level);
		boolean shown = shown(mc);
		if (!shown && !MinimapModule.recordAlways()) return;
		MapStore store = MapStore.get(mc);
		if (store == null) return;
		long perfStart = System.nanoTime();
		Object colors = MapColors.source(mc);
		int blend = mc.options.biomeBlendRadius().get();
		if (store != readInto || colors != colorsFrom || blend != biomeBlend) {
			// Another map, or resources or biome blending changed: nothing read so far counts any more.
			readInto = store;
			colorsFrom = colors;
			biomeBlend = blend;
			readAllAgain();
		}

		int pcx = mc.player.chunkPosition().x(), pcz = mc.player.chunkPosition().z();
		int radius = Math.min(mc.options.getEffectiveRenderDistance(), RADIUS);
		long now = System.currentTimeMillis();
		if (pcx != lastX || pcz != lastZ || radius != lastRadius) {
			lastX = pcx;
			lastZ = pcz;
			lastRadius = radius;
			nextDue = 0; // others are in reach now
		}
		if (now - keptAt > 5000) {
			keptAt = now;
			store.keep(pcx, pcz, radius);
		}
		refreshOne(level, pcx, pcz, now);
		if (now >= nextDue && !wantedAt.isEmpty()) readDue(mc, level, store, pcx, pcz, radius, now);
		store.tick(shown);
		MapPerf.SCAN_TICK.add(System.nanoTime() - perfStart);
	}

	/** One chunk a tick, round and round: read it when it was missed, or was read very long ago. */
	private static void refreshOne(ClientLevel level, int pcx, int pcz, long now) {
		refresh = (refresh + 2) % AROUND.length;
		int cx = pcx + AROUND[refresh], cz = pcz + AROUND[refresh + 1];
		long k = key(cx, cz), read = readAt.get(k);
		if ((read == NEVER ? wantedAt.containsKey(k) : now - read < REFRESH_MS) || !level.hasChunk(cx, cz)) return;
		want(k, now);
	}

	/** The shortest time between two reads of a chunk that keeps changing, by how far it is. */
	private static long pause(int ring) {
		return ring <= 1 ? 1000 : ring <= 4 ? 5000 : 30_000;
	}

	private static void readDue(Minecraft mc, ClientLevel level, MapStore store, int pcx, int pcz, int radius, long now) {
		long start = System.nanoTime(), last = 0, next = Long.MAX_VALUE;
		boolean any = false;
		// First what isn't on the map yet and the chunks right around you, then the ones to read again.
		for (int pass = 0; pass < 2; pass++) {
			int left = wantedAt.size();
			for (int i = 0; i < AROUND.length && left > 0; i += 2) {
				int dx = AROUND[i], dz = AROUND[i + 1], ring = Math.max(Math.abs(dx), Math.abs(dz));
				if (ring > radius) break;
				int cx = pcx + dx, cz = pcz + dz;
				long k = key(cx, cz), due = wantedAt.get(k);
				if (due == NEVER) continue;
				left--;
				long read = readAt.get(k);
				if ((read == NEVER || ring <= 1) != (pass == 0)) continue;
				if (read != NEVER) due = Math.max(due, read + pause(ring));
				if (due > now) {
					next = Math.min(next, due);
					continue;
				}
				// Stop before the budget is gone, going by what the last chunk took. One always gets its turn.
				long before = System.nanoTime();
				if (any && before - start + last > (pass == 0 ? BUDGET_NS * 2 : BUDGET_NS)) {
					nextDue = 0;
					return;
				}
				if (!level.hasChunk(cx, cz)) {
					wantedAt.remove(k);
					readAt.remove(k);
					continue;
				}
				if (!store.ready(cx, cz)) {
					// The region's saved map is still loading.
					wantedAt.put(k, now + 200);
					next = Math.min(next, now + 200);
					continue;
				}
				if (scan(mc, level, cx, cz)) store.putChunk(cx, cz, COLORS, HEIGHTS, DEPTH, KINDS);
				wantedAt.remove(k);
				readAt.put(k, now);
				any = true;
				last = System.nanoTime() - before;
			}
		}
		nextDue = next;
	}

	/** Reads a loaded chunk into the shared arrays (16 x 16, z-major). False when there was nothing to see in it. */
	private static boolean scan(Minecraft mc, ClientLevel level, int cx, int cz) {
		boolean ceiling = level.dimensionType().hasCeiling();
		LevelChunk chunk = level.getChunk(cx, cz);
		BlockPos.MutableBlockPos pos = POS;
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
		//? if >=26.1 || <1.21.2 {
		BlockTintSource source = mc.getBlockColors().getTintSource(state, 0);
		if (source == null) return fallback;
		int c = source.colorInWorld(state, level, pos);
		//?} else
		/*int c = mc.getBlockColors().getColor(state, level, pos, 0);*/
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
