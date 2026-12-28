package com.stellarclient.practice.hub;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Turns a hub world into HubData (the exporter: game test mode orbitexport), and digests a built world's chunks
 * the same way so the two can be compared. Runs on the server thread. Export is 26.3 code (it only has to run
 * where the hub is edited); the digest is also used on the version the hub was built for.
 */
public final class HubExport {
	private HubExport() {
	}

	/** Every chunk saved in the overworld's region files (the hub's whole area). */
	public static List<long[]> savedChunks(Path world) throws IOException {
		List<long[]> out = new ArrayList<>();
		Path dir = world.resolve("dimensions/minecraft/overworld/region");
		if (!Files.isDirectory(dir)) dir = world.resolve("region");
		try (var list = Files.newDirectoryStream(dir, "r.*.*.mca")) {
			List<Path> files = new ArrayList<>();
			list.forEach(files::add);
			files.sort(null);
			for (Path f : files) {
				String[] p = f.getFileName().toString().split("\\.");
				int rx = Integer.parseInt(p[1]), rz = Integer.parseInt(p[2]);
				try (RandomAccessFile r = new RandomAccessFile(f.toFile(), "r")) {
					if (r.length() < 4096) continue;
					for (int i = 0; i < 1024; i++) {
						if (r.readInt() != 0) out.add(new long[] {rx * 32 + (i & 31), rz * 32 + (i >> 5)});
					}
				}
			}
		}
		return out;
	}

	/** The palettes a digest or an export is written against. */
	public static final class Palettes {
		final Map<String, Integer> blocks = new LinkedHashMap<>(), biomes = new LinkedHashMap<>();
		private final Map<BlockState, Integer> states = new IdentityHashMap<>();
		private final Map<Holder<Biome>, Integer> holders = new IdentityHashMap<>();

		public Palettes() {
		}

		public Palettes(HubData data) {
			for (String b : data.blocks) blocks.put(b, blocks.size());
			for (String b : data.biomes) biomes.put(b, biomes.size());
		}

		int block(BlockState st) {
			return states.computeIfAbsent(st, s -> blocks.computeIfAbsent(BlockStateParser.serialize(s), k -> blocks.size()));
		}

		int biome(Holder<Biome> h) {
			return holders.computeIfAbsent(h, x -> biomes.computeIfAbsent(x.unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:plains"), k -> biomes.size()));
		}

		public JsonArray blockArray() {
			JsonArray a = new JsonArray();
			blocks.keySet().forEach(a::add);
			return a;
		}

		public JsonArray biomeArray() {
			JsonArray a = new JsonArray();
			biomes.keySet().forEach(a::add);
			return a;
		}
	}

	/** One chunk's body (all sections, bottom up). */
	public static byte[] body(LevelChunk chunk, Palettes p) {
		HubData.ChunkWriter w = new HubData.ChunkWriter();
		int[] blocks = new int[4096], biomes = new int[64];
		for (int i = 0; i < chunk.getSectionsCount(); i++) {
			LevelChunkSection s = chunk.getSection(i);
			for (int j = 0; j < 4096; j++) blocks[j] = p.block(s.getBlockState(j & 15, j >> 8, j >> 4 & 15));
			var bio = s.getBiomes();
			//? if >=26.4 {
			/*// A biome per block on 26.4: read one block from each 4x4x4 cell.
			for (int j = 0; j < 64; j++) biomes[j] = p.biome(bio.get((j & 3) << 2, (j >> 4) << 2, (j >> 2 & 3) << 2));
			*///?} else {
			for (int j = 0; j < 64; j++) biomes[j] = p.biome(bio.get(j & 3, j >> 4, j >> 2 & 3));
			//?}
			w.section(chunk.getMinSectionY() + i, blocks, biomes);
		}
		return w.bytes();
	}

	/** The chunk's block entities as hub JSON, in position order. */
	public static List<JsonObject> blockEntities(LevelChunk chunk, HolderLookup.Provider registries) {
		List<BlockEntity> list = new ArrayList<>(chunk.getBlockEntities().values());
		list.sort((a, b) -> Long.compare(a.getBlockPos().asLong(), b.getBlockPos().asLong()));
		List<JsonObject> out = new ArrayList<>();
		for (BlockEntity be : list) out.add(blockEntity(be, registries));
		return out;
	}

	public static JsonObject blockEntity(BlockEntity be, HolderLookup.Provider registries) {
		var ops = registries.createSerializationContext(JsonOps.INSTANCE);
		JsonObject o = new JsonObject();
		BlockPos pos = be.getBlockPos();
		JsonArray p = new JsonArray();
		p.add(pos.getX());
		p.add(pos.getY());
		p.add(pos.getZ());
		o.add("pos", p);
		o.addProperty("type", String.valueOf(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType())));
		var nbt = be.saveCustomOnly(registries);
		if (be instanceof SignBlockEntity sign) {
			o.addProperty("waxed", sign.isWaxed());
			o.add("front", text(com.stellarclient.compat.Signs.get(sign, true), ops));
			o.add("back", text(com.stellarclient.compat.Signs.get(sign, false), ops));
			for (String k : List.of("front_text", "back_text", "is_waxed")) nbt.remove(k);
		} else if (be instanceof Container c) {
			JsonArray items = new JsonArray();
			for (int i = 0; i < c.getContainerSize(); i++) {
				var stack = c.getItem(i);
				if (stack.isEmpty()) continue;
				JsonObject slot = new JsonObject();
				slot.addProperty("slot", i);
				slot.add("item", HubItems.write(stack, registries));
				items.add(slot);
			}
			o.add("items", items);
			nbt.remove("Items");
		}
		nbt.remove("components");
		if (!nbt.isEmpty()) o.addProperty("nbt", nbt.toString());
		return o;
	}

	private static JsonObject text(SignText t, com.mojang.serialization.DynamicOps<JsonElement> ops) {
		JsonObject o = new JsonObject();
		o.addProperty("color", t.getColor().getSerializedName());
		o.addProperty("glow", t.hasGlowingText());
		JsonArray lines = new JsonArray();
		for (Component c : com.stellarclient.compat.Signs.lines(t, false)) lines.add(ComponentSerialization.CODEC.encodeStart(ops, c).getOrThrow());
		o.add("lines", lines);
		return o;
	}

	/** The whole hub: every saved chunk, its block entities, the world's settings and marker files. */
	public static HubData export(ServerLevel level, String layout) throws IOException {
		Path world = level.getServer().getWorldPath(LevelResource.ROOT);
		var registries = level.registryAccess();
		Palettes p = new Palettes();
		p.block(net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
		Map<Long, HubData.Chunk> chunks = new LinkedHashMap<>();
		JsonArray bes = new JsonArray();
		for (long[] c : savedChunks(world)) {
			int x = (int) c[0], z = (int) c[1];
			LevelChunk chunk = level.getChunk(x, z);
			byte[] body = body(chunk, p);
			List<JsonObject> list = blockEntities(chunk, registries);
			list.forEach(bes::add);
			chunks.put(HubData.key(x, z), new HubData.Chunk(x, z, HubData.hash(body, list), body));
		}
		JsonObject header = new JsonObject();
		header.addProperty("name", "Stellar Orbit Hall");
		header.addProperty("layout", layout);
		header.addProperty("minecraft", HubVersions.running());
		header.addProperty("exported", java.time.LocalDate.now().toString());
		header.add("blocks", p.blockArray());
		header.add("biomes", p.biomeArray());
		header.add("world", world(level));
		JsonObject files = new JsonObject();
		for (String f : List.of("combat_hub.txt", "orbit_hub.txt", "deepslate.txt", "training.cfg", "icon.png")) {
			Path file = world.resolve(f);
			if (Files.isRegularFile(file)) files.addProperty(f, Base64.getEncoder().encodeToString(Files.readAllBytes(file)));
		}
		header.add("files", files);
		return new HubData(header, chunks, bes);
	}

	/**
	 * Compares a built world with the data it was built from, chunk by chunk (blocks, biomes and block entities,
	 * through the same digest the export wrote). Returns one line per chunk that differs, at most limit.
	 */
	public static List<String> verify(ServerLevel level, HubData data, int limit) {
		var registries = level.registryAccess();
		Palettes p = new Palettes(data);
		List<String> out = new ArrayList<>();
		int bad = 0;
		for (HubData.Chunk c : data.chunks.values()) {
			LevelChunk chunk = level.getChunk(c.x(), c.z());
			byte[] body = body(chunk, p);
			List<JsonObject> list = blockEntities(chunk, registries);
			if (HubData.hash(body, list) == c.hash()) continue;
			bad++;
			if (out.size() < limit) {
				out.add("chunk " + c.x() + "," + c.z() + ": " + (java.util.Arrays.equals(body, c.body()) ? "block entities differ" : "blocks or biomes differ")
					+ firstDifference(data, c, body));
			}
		}
		if (bad > out.size()) out.add("... " + bad + " chunks differ in all");
		return out;
	}

	private static String firstDifference(HubData data, HubData.Chunk c, byte[] body) {
		List<int[]> want = new ArrayList<>(), got = new ArrayList<>();
		HubData.readChunk(c.body(), (y, b, bio) -> want.add(concat(y, b, bio)));
		HubData.readChunk(body, (y, b, bio) -> got.add(concat(y, b, bio)));
		for (int s = 0; s < Math.min(want.size(), got.size()); s++) {
			int[] a = want.get(s), b = got.get(s);
			for (int i = 1; i < a.length; i++) {
				if (a[i] == b[i]) continue;
				if (i <= 4096) {
					int j = i - 1;
					String w = a[i] < data.blocks.length ? data.blocks[a[i]] : "#" + a[i];
					return " (first at " + ((c.x() << 4) + (j & 15)) + " " + ((a[0] << 4) + (j >> 8)) + " " + ((c.z() << 4) + (j >> 4 & 15)) + ": wanted " + w + ", got #" + b[i] + ")";
				}
				return " (a biome in section " + a[0] + ")";
			}
		}
		return "";
	}

	private static int[] concat(int y, int[] blocks, int[] biomes) {
		int[] out = new int[1 + 4096 + 64];
		out[0] = y;
		System.arraycopy(blocks, 0, out, 1, 4096);
		System.arraycopy(biomes, 0, out, 4097, 64);
		return out;
	}

	/** Spawn, time, weather and the game rules that differ from a new world's. */
	static JsonObject world(ServerLevel level) {
		//? if =1.21.2 {
		/*// Exporting runs on the newest Minecraft only (docs/MULTIVERSION-HUB.md); the data builds on every version.
		throw new UnsupportedOperationException("The Combat Hub is exported on the newest Minecraft version only");
		*///?} else {
		JsonObject w = new JsonObject();
		//? if <1.21.2 {
		/*JsonArray pos = new JsonArray();
		pos.add(level.getSharedSpawnPos().getX());
		pos.add(level.getSharedSpawnPos().getY());
		pos.add(level.getSharedSpawnPos().getZ());
		w.add("spawn", pos);
		w.addProperty("yaw", level.getSharedSpawnAngle());
		w.addProperty("time", level.getDayTime() % 24000);
		*///?} else if =1.21.5 {
		/*var spawn = level.getLevelData().getSpawnPos();
		JsonArray pos = new JsonArray();
		pos.add(spawn.getX());
		pos.add(spawn.getY());
		pos.add(spawn.getZ());
		w.add("spawn", pos);
		w.addProperty("yaw", level.getLevelData().getSpawnAngle());
		w.addProperty("time", level.getDayTime() % 24000);
		*///?} else {
		//? if !=1.21.4 && !=1.21.6 {
		var spawn = level.getRespawnData();
		//?} else {
		/*var spawnPos = level.getSharedSpawnPos();
		float spawnYaw = level.getSharedSpawnAngle();
		*///?}
		JsonArray pos = new JsonArray();
		//? if !=1.21.4 && !=1.21.6 {
		pos.add(spawn.pos().getX());
		pos.add(spawn.pos().getY());
		pos.add(spawn.pos().getZ());
		//?} else {
		/*pos.add(spawnPos.getX());
		pos.add(spawnPos.getY());
		pos.add(spawnPos.getZ());
		*///?}
		w.add("spawn", pos);
		//? if !=1.21.4 && !=1.21.6 {
		w.addProperty("yaw", spawn.yaw());
		//?} else {
		/*w.addProperty("yaw", spawnYaw);
		*///?}
		w.addProperty("time", level.getOverworldClockTime() % 24000);
		//?}
		w.addProperty("difficulty", level.getDifficulty().getSerializedName());
		w.addProperty("gameType", "adventure");
		// The land beyond the hub's chunks: the source world's flat layers (a world on another generator gets a
		// plain sandstone flat, which is what the hub has always had).
		JsonObject flat = new JsonObject();
		JsonArray layers = new JsonArray();
		if (level.getChunkSource().getGenerator() instanceof net.minecraft.world.level.levelgen.FlatLevelSource f) {
			flat.addProperty("biome", f.settings().getBiome().unwrapKey().map(k -> k.identifier().toString()).orElse("minecraft:desert"));
			for (var l : f.settings().getLayersInfo()) {
				JsonArray a = new JsonArray();
				a.add(BuiltInRegistries.BLOCK.getKey(l.getBlockState().getBlock()).toString());
				a.add(l.getHeight());
				layers.add(a);
			}
		} else {
			flat.addProperty("biome", "minecraft:desert");
			for (String[] l : new String[][] {{"minecraft:bedrock", "1"}, {"minecraft:sandstone", "67"}}) {
				JsonArray a = new JsonArray();
				a.add(l[0]);
				a.add(Integer.parseInt(l[1]));
				layers.add(a);
			}
		}
		flat.add("layers", layers);
		w.add("flat", flat);
		JsonObject rules = new JsonObject();
		// Not on 1.21, 1.21.2, 1.21.9 and 1.21.10 (export runs on the newest version only).
		//? if >=1.21.11 || =1.21.4 {
		var now = level.getGameRules();
		//? if !=1.21.4 && !=1.21.6 {
		var fresh = new net.minecraft.world.level.gamerules.GameRules(level.enabledFeatures());
		now.visitGameRuleTypes(new net.minecraft.world.level.gamerules.GameRuleTypeVisitor() {
		//?} else {
		/*var fresh = new net.minecraft.world.level.GameRules(level.enabledFeatures());
		now.visitGameRuleTypes(new net.minecraft.world.level.GameRules.GameRuleTypeVisitor() {
		*///?}
			@Override
			//? if !=1.21.4 && !=1.21.6 {
			public <T> void visit(net.minecraft.world.level.gamerules.GameRule<T> rule) {
				String v = rule.serialize(now.get(rule));
				if (!v.equals(rule.serialize(fresh.get(rule)))) rules.addProperty(rule.id(), v);
			//?} else {
			/*public <T extends net.minecraft.world.level.GameRules.Value<T>> void visit(net.minecraft.world.level.GameRules.Key<T> key,
					net.minecraft.world.level.GameRules.Type<T> type) {
				String v = now.getRule(key).serialize();
				if (!v.equals(fresh.getRule(key).serialize())) rules.addProperty(key.getId(), v);
			*///?}
			}
		});
		//?}
		// (export runs on the newest version only; older game rules are not exported)
		w.add("gamerules", rules);
		return w;
		//?}
	}
}
