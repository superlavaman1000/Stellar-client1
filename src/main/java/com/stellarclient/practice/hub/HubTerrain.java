package com.stellarclient.practice.hub;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Lays the hub's blocks and biomes into chunks while the world generates them (HubTerrainHook, on the
 * generation threads), in place of the flat world's layers. Minecraft then lights them, primes the heightmaps
 * and promotes them to full chunks itself, exactly as for any generated chunk. Chests and signs get their
 * contents later, on the server thread (HubBuilder).
 */
public final class HubTerrain {
	private HubTerrain() {
	}

	/** Called by the mixin for every chunk that reaches the terrain step. True: the hub filled it. */
	public static boolean fill(ServerLevel level, ChunkAccess chunk) {
		HubBuilder.Session s = HubBuilder.session;
		if (s == null || level.dimension() != Level.OVERWORLD || !s.serves(level.getServer())) return false;
		var pos = chunk.getPos();
		//? if !=1.21.4 {
		//? if <=1.21.2 {
		/*HubData.Chunk c = s.data.chunk(pos.x, pos.z);
		*///?} else
		HubData.Chunk c = s.data.chunk(pos.x(), pos.z());
		//?} else {
		/*HubData.Chunk c = s.data.chunk(pos.x, pos.z);
		*///?}
		if (c == null) return false;
		BlockState[] states = s.states();
		@SuppressWarnings("unchecked") Holder<Biome>[] biomes = (Holder<Biome>[]) s.biomes(level);
		int minSection = chunk.getMinSectionY();
		int sections = chunk.getSectionsCount();
		@SuppressWarnings("unchecked") Holder<Biome>[][] cells = new Holder[sections][];
		HubData.readChunk(c.body(), (y, ids, bio) -> {
			int index = y - minSection;
			if (index < 0 || index >= sections) return;
			LevelChunkSection section = chunk.getSection(index);
			for (int i = 0; i < 4096; i++) {
				BlockState st = states[ids[i]];
				if (!st.isAir()) section.setBlockState(i & 15, i >> 8, i >> 4 & 15, st, false);
			}
			Holder<Biome>[] cell = new Holder[64];
			for (int i = 0; i < 64; i++) cell[i] = biomes[bio[i]];
			cells[index] = cell;
		});
		//? if >=26.4 {
		/*// 26.4 keeps a biome per block and asks by block position; the hub data has one per 4x4x4 cell.
		chunk.fillBiomes((bx, by, bz) -> {
			int qx = bx >> 2, qy = by >> 2, qz = bz >> 2;
		*///?} else if >=26.3 {
		chunk.fillBiomesFromNoise((qx, qy, qz) -> {
		//?} else
		/*chunk.fillBiomesFromNoise((qx, qy, qz, sampler) -> {*/
			int index = (qy >> 2) - minSection;
			Holder<Biome>[] cell = index >= 0 && index < sections ? cells[index] : null;
			return cell == null ? biomes[0] : cell[(qy & 3) << 4 | (qz & 3) << 2 | qx & 3];
		//? if >=26.3 {
		});
		//?} else
		/*}, null);*/
		Heightmap.primeHeightmaps(chunk, EnumSet.allOf(Heightmap.Types.class));
		s.generated.incrementAndGet();
		return true;
	}

	// ------------------------------------------------------------------ palettes

	/** The block for a palette entry ("minecraft:chest[facing=west,type=right]") in the target version. */
	public static BlockState state(String text, List<HubItems.Removed> removed) {
		int b = text.indexOf('[');
		String id = b < 0 ? text : text.substring(0, b);
		String props = b < 0 ? "" : text.substring(b + 1, text.length() - 1);
		String used = id;
		if (!block(id)) {
			String fb = HubVersions.fallback(id);
			used = fb != null && block(fb) ? fb : HubVersions.LAST_RESORT;
			removed.add(new HubItems.Removed("palette", "block " + id + " (built as " + used + ")", HubVersions.since("block", id)));
		}
		Block block = BuiltInRegistries.BLOCK.getValue(HubItems.id(used));
		BlockState st = block.defaultBlockState();
		if (!props.isEmpty()) {
			for (String kv : props.split(",")) {
				int e = kv.indexOf('=');
				if (e > 0) st = with(st, kv.substring(0, e), kv.substring(e + 1));
			}
		}
		return st;
	}

	private static boolean block(String id) {
		var k = HubItems.id(id);
		return k != null && BuiltInRegistries.BLOCK.containsKey(k) && HubVersions.allowed("block", id);
	}

	/** Sets one property by name, skipping properties or values this version's block doesn't have. */
	private static BlockState with(BlockState st, String name, String value) {
		Property<?> p = st.getBlock().getStateDefinition().getProperty(name);
		return p == null ? st : with(st, p, value);
	}

	private static <T extends Comparable<T>> BlockState with(BlockState st, Property<T> p, String value) {
		return p.getValue(value).map(v -> st.setValue(p, v)).orElse(st);
	}

	/** The biome holders for the palette; missing ones are plains. */
	static Holder<?>[] biomes(ServerLevel level, String[] ids, List<HubItems.Removed> removed) {
		var lookup = level.registryAccess().lookupOrThrow(Registries.BIOME);
		Holder<?>[] out = new Holder[ids.length];
		for (int i = 0; i < ids.length; i++) {
			var k = HubItems.id(ids[i]);
			var h = k == null ? java.util.Optional.<Holder.Reference<Biome>>empty() : lookup.get(ResourceKey.create(Registries.BIOME, k));
			if (h.isEmpty()) {
				removed.add(new HubItems.Removed("palette", "biome " + ids[i] + " (built as plains)", null));
				out[i] = lookup.getOrThrow(Biomes.PLAINS);
			} else out[i] = h.get();
		}
		return out;
	}

	static BlockState air() {
		return Blocks.AIR.defaultBlockState();
	}
}
