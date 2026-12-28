package com.stellarclient.practice.hub;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.stellarclient.StellarClient;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
//? if >=1.21.2 && !=1.21.5
import net.minecraft.world.level.storage.TagValueInput;

/**
 * Builds the Combat Hub from HubData on the running Minecraft version, in a world of its own:
 *
 * 1. The client creates a flat world (the hub data's layers) in the hub's folder and opens it, in spectator,
 *    behind a progress screen that doesn't pause the game. A hub_build.json in the folder marks it unfinished.
 * 2. The server loads every chunk of the hub with a forced ticket, a window at a time. Minecraft generates each
 *    one; HubTerrain lays the hub's blocks and biomes in at the terrain step, and Minecraft lights it. Once a
 *    chunk is full, its chests, signs and other block entities get their contents (filtered for this version).
 * 3. Game rules, time, weather and spawn are set, the Orbit post-step (OrbitHubFilter) marks kits and supply
 *    chests that need a newer Minecraft, and the world is saved.
 * 4. The client leaves, turns the folder into the hub (level.dat in adventure without the build player, the
 *    marker files), removes hub_build.json and opens it as the Combat Hub.
 *
 * If the game stops halfway, the folder still has hub_build.json and the next Practice continues: chunks that
 * were saved load as they are, the rest generate from the data, and every block entity is filled again.
 */
public final class HubBuilder {
	private HubBuilder() {
	}

	/** In the hub folder while it is being built. */
	public static final String MARKER = "hub_build.json";
	/** What this build left out or changed for the running version (also read by OrbitHub). */
	public static final String REPORT = "hub_version.txt";
	/** Chunks loading at once. */
	private static final int WINDOW = 96;

	public static volatile Session session;
	/** The data to build from instead of the bundled map (the exporter's round trip). */
	public static volatile HubData override;
	/** Runs on the server thread after the block entities are filled: marks kits and chests (OrbitHubFilter). */
	public static volatile PostStep post;

	public interface PostStep {
		List<String> apply(ServerLevel level, List<HubItems.Removed> removed);
	}

	/** Finishes the folder on the client: the marker files Practice needs (PracticeWorld). */
	public interface Finisher {
		void finish(Path dir, Session s) throws IOException;
	}

	public static boolean pending(Path dir) {
		return Files.isRegularFile(dir.resolve(MARKER));
	}

	public static boolean building() {
		return session != null;
	}

	/**
	 * Starts (or continues) building the hub into dir, whose folder name is the save's name. False, and the
	 * reason logged, when there is no hub data or the folder can't be prepared.
	 */
	public static boolean start(Minecraft mc, Path dir, Finisher finisher, String notice) {
		try {
			HubData data = override != null ? override : HubData.bundled();
			if (data == null) throw new IOException("the hub data is missing from the mod");
			Files.createDirectories(dir);
			JsonObject m = new JsonObject();
			m.addProperty("for", HubVersions.target());
			m.addProperty("data", data.header.get("minecraft").getAsString() + " " + data.header.get("exported").getAsString());
			Files.writeString(dir.resolve(MARKER), HubData.GSON.toJson(m));
			Session s = new Session(dir, data, finisher, notice);
			session = s;
			String id = dir.getFileName().toString();
			StellarClient.LOGGER.info("Building the Combat Hub in {} for Minecraft {} ({} chunks)", id, s.target, s.total);
			if (Files.isRegularFile(dir.resolve("level.dat"))) {
				mc.createWorldOpenFlows().openWorld(id, () -> fail(mc, "opening was cancelled"));
			} else {
				//? if !=1.21.4 && !=1.21.6 {
				//? if >=26.1 {
				LevelSettings settings = new LevelSettings(id, GameType.SPECTATOR, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true,
					WorldDataConfiguration.DEFAULT);
				//?} else if =1.21.5 {
				/*LevelSettings settings = new LevelSettings(id, GameType.SPECTATOR, false, Difficulty.NORMAL, true,
					new net.minecraft.world.level.GameRules(net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS), WorldDataConfiguration.DEFAULT);
				*///?} else if >=1.21.4 {
				/*LevelSettings settings = new LevelSettings(id, GameType.SPECTATOR, false, Difficulty.NORMAL, true,
					new net.minecraft.world.level.gamerules.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
				*///?} else if =1.21.2 {
				/*LevelSettings settings = new LevelSettings(id, GameType.SPECTATOR, false, Difficulty.NORMAL, true,
					new net.minecraft.world.level.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
				*///?} else {
				/*LevelSettings settings = new LevelSettings(id, GameType.SPECTATOR, false, Difficulty.NORMAL, true,
					new net.minecraft.world.level.GameRules(), WorldDataConfiguration.DEFAULT);
				*///?}
				//?} else {
				/*LevelSettings settings = new LevelSettings(id, GameType.SPECTATOR, false, Difficulty.NORMAL, true,
					new net.minecraft.world.level.GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
				*///?}
				mc.createWorldOpenFlows().createFreshLevel(id, settings, new WorldOptions(0L, false, false), registries -> dimensions(registries, data),
					new TitleScreen());
			}
			return true;
		} catch (Exception e) {
			StellarClient.LOGGER.error("Couldn't start building the Combat Hub", e);
			session = null;
			return false;
		}
	}

	private static void fail(Minecraft mc, String why) {
		StellarClient.LOGGER.error("Combat Hub build stopped: {}", why);
		session = null;
		mc.gui.setScreen(new TitleScreen());
	}

	/** The overworld: a flat world of the data's layers (what lies beyond the hub's own chunks). */
	static net.minecraft.world.level.levelgen.WorldDimensions dimensions(HolderLookup.Provider registries, HubData data) {
		JsonObject flat = data.header.getAsJsonObject("world").getAsJsonObject("flat");
		var biomes = registries.lookupOrThrow(Registries.BIOME);
		var biomeId = HubItems.id(flat.get("biome").getAsString());
		Holder<net.minecraft.world.level.biome.Biome> biome = biomes.get(ResourceKey.create(Registries.BIOME, biomeId))
			.map(h -> (Holder<net.minecraft.world.level.biome.Biome>) h)
			.orElseGet(() -> biomes.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS));
		FlatLevelGeneratorSettings settings = new FlatLevelGeneratorSettings(Optional.empty(), biome, List.of());
		for (JsonElement e : flat.getAsJsonArray("layers")) {
			JsonArray l = e.getAsJsonArray();
			var block = BuiltInRegistries.BLOCK.getOptional(HubItems.id(l.get(0).getAsString())).orElse(net.minecraft.world.level.block.Blocks.STONE);
			settings.getLayersInfo().add(new FlatLayerInfo(l.get(1).getAsInt(), block));
		}
		settings.updateLayers();
		//? if <1.21.2 {
		/*var access = (net.minecraft.core.RegistryAccess) registries; // 1.21 hands createFreshLevel's function a RegistryAccess
		return WorldPresets.createNormalWorldDimensions(access).replaceOverworldGenerator(access, new FlatLevelSource(settings));
		*///?} else
		return WorldPresets.createNormalWorldDimensions(registries).replaceOverworldGenerator(registries, new FlatLevelSource(settings));
	}

	// ------------------------------------------------------------------ the session

	public static final class Session {
		public final Path dir;
		public final HubData data;
		public final String target;
		final Finisher finisher;
		public final String notice;
		final Map<Long, List<JsonObject>> blockEntities;
		final long[] order;
		public final int total;
		final List<Long> loading = new ArrayList<>();
		int next;
		public volatile int done;
		/** Chunks HubTerrain filled (the rest were already saved). */
		public final AtomicInteger generated = new AtomicInteger();
		/** 0 settings, 1 terrain, 2 orbit, 3 save, 4 done. */
		public volatile int stage;
		public volatile String error;
		private volatile MinecraftServer server;
		private volatile BlockState[] states;
		private volatile Holder<?>[] biomes;
		public final List<HubItems.Removed> removed = Collections.synchronizedList(new ArrayList<>());
		public final List<String> report = new ArrayList<>();
		int client;
		ProgressScreen screen;
		final long started = System.currentTimeMillis();

		Session(Path dir, HubData data, Finisher finisher, String notice) {
			this.dir = dir.toAbsolutePath().normalize();
			this.data = data;
			this.target = HubVersions.target();
			this.finisher = finisher;
			this.notice = notice;
			this.blockEntities = data.blockEntitiesByChunk();
			this.order = data.chunks.keySet().stream().mapToLong(Long::longValue).toArray();
			this.total = order.length;
		}

		/** True for the integrated server running this session's folder. */
		public boolean serves(MinecraftServer s) {
			if (s == null) return false;
			if (server == s) return true;
			if (server != null && server.isRunning()) return false;
			if (!s.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().equals(dir)) return false;
			server = s;
			return true;
		}

		BlockState[] states() {
			BlockState[] st = states;
			if (st == null) {
				synchronized (this) {
					if (states == null) {
						BlockState[] out = new BlockState[data.blocks.length];
						for (int i = 0; i < out.length; i++) out[i] = HubTerrain.state(data.blocks[i], removed);
						states = out;
					}
					st = states;
				}
			}
			return st;
		}

		Holder<?>[] biomes(ServerLevel level) {
			Holder<?>[] b = biomes;
			if (b == null) {
				synchronized (this) {
					if (biomes == null) biomes = HubTerrain.biomes(level, data.biomes, removed);
					b = biomes;
				}
			}
			return b;
		}

		public int percent() {
			return stage >= 4 ? 100 : stage >= 2 ? 99 : Math.max(1, done * 98 / Math.max(1, total));
		}
	}

	// ------------------------------------------------------------------ server side

	/** Every server tick (ServerHook). */
	public static void serverTick(MinecraftServer server) {
		Session s = session;
		if (s == null || s.error != null || s.stage >= 4 || !s.serves(server)) return;
		try {
			ServerLevel level = server.overworld();
			switch (s.stage) {
				case 0 -> {
					settings(server, s);
					s.stage = 1;
				}
				case 1 -> terrain(level, s);
				case 2 -> {
					if (post != null) s.report.addAll(post.apply(level, s.removed));
					report(s);
					s.stage = 3;
				}
				case 3 -> {
					server.saveEverything(true, true, true);
					StellarClient.LOGGER.info("Combat Hub built in {} s: {} chunks ({} generated), {} things left out for {}", (System.currentTimeMillis() - s.started) / 1000,
						s.total, s.generated.get(), s.removed.size(), s.target);
					s.stage = 4;
				}
				default -> {
				}
			}
		} catch (Throwable t) {
			s.error = String.valueOf(t);
			StellarClient.LOGGER.error("Combat Hub build failed", t);
		}
	}

	private static void terrain(ServerLevel level, Session s) {
		var chunks = level.getChunkSource();
		for (var it = s.loading.iterator(); it.hasNext(); ) {
			long k = it.next();
			int x = (int) k, z = (int) (k >> 32);
			if (chunks.getChunkNow(x, z) == null) continue;
			fill(level, s, k);
			chunks.updateChunkForced(new ChunkPos(x, z), false);
			it.remove();
			s.done++;
		}
		while (s.loading.size() < WINDOW && s.next < s.total) {
			long k = s.order[s.next++];
			chunks.updateChunkForced(new ChunkPos((int) k, (int) (k >> 32)), true);
			s.loading.add(k);
		}
		if (s.done >= s.total) s.stage = 2;
	}

	/** One full chunk's block entities. */
	private static void fill(ServerLevel level, Session s, long key) {
		var list = s.blockEntities.get(key);
		if (list == null) return;
		for (JsonObject o : list) {
			JsonArray p = o.getAsJsonArray("pos");
			BlockPos pos = new BlockPos(p.get(0).getAsInt(), p.get(1).getAsInt(), p.get(2).getAsInt());
			BlockEntity be = level.getBlockEntity(pos);
			if (be == null) {
				s.removed.add(new HubItems.Removed(pos.getX() + " " + pos.getY() + " " + pos.getZ(), "block entity " + o.get("type").getAsString() + " (its block isn't there)", null));
				continue;
			}
			apply(be, o, level.registryAccess(), s.removed);
			be.setChanged();
			BlockState st = level.getBlockState(pos);
			level.sendBlockUpdated(pos, st, st, 3);
		}
	}

	/** Puts a block entity's hub JSON into it: raw data first, then chest items or sign text. */
	public static void apply(BlockEntity be, JsonObject o, HolderLookup.Provider registries, List<HubItems.Removed> removed) {
		BlockPos pos = be.getBlockPos();
		String where = pos.getX() + " " + pos.getY() + " " + pos.getZ();
		if (o.has("nbt")) {
			try {
				var tag = TagParser.parseCompoundFully(o.get("nbt").getAsString());
				//? if <1.21.2 || =1.21.5 {
				/*be.loadCustomOnly(tag, registries);
				*///?} else
				be.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag));
			} catch (Exception e) {
				removed.add(new HubItems.Removed(where, "block entity data " + o.get("type").getAsString(), null));
			}
		}
		if (o.has("items") && be instanceof Container c) {
			c.clearContent();
			for (JsonElement e : o.getAsJsonArray("items")) {
				JsonObject slot = e.getAsJsonObject();
				int i = slot.get("slot").getAsInt();
				ItemStack stack = HubItems.read(slot.getAsJsonObject("item"), registries, where + " " + i, removed);
				if (!stack.isEmpty() && i < c.getContainerSize()) c.setItem(i, stack);
			}
		}
		if (be instanceof SignBlockEntity sign) {
			var ops = registries.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
			if (o.has("front")) com.stellarclient.compat.Signs.set(sign, text(o.getAsJsonObject("front"), ops), true);
			if (o.has("back")) com.stellarclient.compat.Signs.set(sign, text(o.getAsJsonObject("back"), ops), false);
			sign.setWaxed(o.has("waxed") && o.get("waxed").getAsBoolean());
		}
	}

	static SignText text(JsonObject o, com.mojang.serialization.DynamicOps<JsonElement> ops) {
		List<Component> lines = new ArrayList<>();
		for (JsonElement e : o.getAsJsonArray("lines")) lines.add(ComponentSerialization.CODEC.parse(ops, e).result().orElse(Component.empty()));
		while (lines.size() < 4) lines.add(Component.empty());
		DyeColor color = DyeColor.byName(o.get("color").getAsString(), DyeColor.BLACK);
		return com.stellarclient.compat.Signs.of(lines, color, o.get("glow").getAsBoolean());
	}

	/** Game rules (renamed for older versions), time of day, clear weather and the spawn point, by command. */
	private static void settings(MinecraftServer server, Session s) {
		JsonObject w = s.data.header.getAsJsonObject("world");
		var src = server.createCommandSourceStack().withSuppressedOutput();
		//? if >=26.4 {
		/*// 26.4 has no public dispatcher: run the command and listen for its result.
		var commands = server.getCommands();
		java.util.function.Predicate<String> run = cmd -> {
			boolean[] ok = {false};
			try {
				commands.performPrefixedCommand(src.withCallback((success, result) -> ok[0] = success), cmd);
			} catch (Exception e) {
				return false;
			}
			return ok[0];
		};
		*///?} else {
		var dispatcher = server.getCommands().getDispatcher();
		java.util.function.Predicate<String> run = cmd -> {
			try {
				dispatcher.execute(cmd, src);
				return true;
			} catch (Exception e) {
				return false;
			}
		};
		//?}
		for (var e : w.getAsJsonObject("gamerules").entrySet()) {
			String name = HubVersions.ruleName(e.getKey()), value = e.getValue().getAsString();
			if (name.startsWith("!")) {
				name = name.substring(1);
				value = value.equals("true") ? "false" : value.equals("false") ? "true" : value;
			}
			if (run.test("gamerule " + name + " " + value)) continue;
			// A rule that became a number (fire spread) was on/off before.
			if (value.matches("\\d+") && run.test("gamerule " + name + " " + (!value.equals("0")))) continue;
			// The version has the new name after all (a pretend version in tests, or the rename came earlier).
			if (!name.equals(e.getKey()) && run.test("gamerule " + e.getKey() + " " + e.getValue().getAsString())) continue;
			s.report.add("game rule " + e.getKey() + " not in this version");
		}
		run.test("time set " + w.get("time").getAsInt());
		run.test("weather clear");
		run.test("difficulty " + w.get("difficulty").getAsString());
		JsonArray p = w.getAsJsonArray("spawn");
		String at = p.get(0).getAsInt() + " " + p.get(1).getAsInt() + " " + p.get(2).getAsInt();
		int yaw = Math.round(w.get("yaw").getAsFloat());
		if (!run.test("setworldspawn " + at + " " + yaw + " 0") && !run.test("setworldspawn " + at + " " + yaw)) run.test("setworldspawn " + at);
	}

	/** hub_version.txt: what was built for which version, and what was left out. */
	private static void report(Session s) throws IOException {
		List<String> lines = new ArrayList<>();
		lines.add("Stellar Orbit built for Minecraft " + s.target + " from the hub data of " + s.data.header.get("minecraft").getAsString()
			+ " (" + s.data.header.get("exported").getAsString() + ").");
		lines.addAll(s.report);
		synchronized (s.removed) {
			for (var r : s.removed) lines.add("left out: " + r.what() + " at " + r.where() + (r.since() == null ? "" : " (needs " + r.since() + ")"));
		}
		Files.write(s.dir.resolve(REPORT), lines, StandardCharsets.UTF_8);
	}

	// ------------------------------------------------------------------ client side

	/** Every client tick (PracticeWorld.tick): the progress screen, then turning the build world into the hub. */
	public static void clientTick(Minecraft mc) {
		Session s = session;
		if (s == null) return;
		if (s.client == 0) {
			MinecraftServer server = mc.getSingleplayerServer();
			if (server == null || mc.player == null || !s.serves(server)) return;
			if (mc.gui.screen() != s.screen || s.screen == null) {
				s.screen = new ProgressScreen(false) {
					@Override
					public boolean isPauseScreen() {
						return false;
					}
				};
				s.screen.progressStartNoAbort(Component.literal("Building Stellar Orbit for Minecraft " + s.target));
				mc.gui.setScreen(s.screen);
			}
			String stage = s.stage <= 1 ? "Placing the hub, " + s.done + " of " + s.total + " chunks" : s.stage == 2 ? "Filling the kit chests" : "Saving";
			s.screen.progressStage(Component.literal(stage));
			s.screen.progressStagePercentage(s.percent());
			if (s.error != null || s.stage >= 4) {
				s.client = 1;
				mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
			}
		} else if (s.client == 1) {
			if (mc.getSingleplayerServer() != null || mc.level != null) return;
			session = null;
			if (s.error != null) {
				StellarClient.LOGGER.error("The Combat Hub wasn't built ({}). Practice tries again next time.", s.error);
				mc.gui.setScreen(new TitleScreen());
				return;
			}
			try {
				finish(s);
			} catch (IOException e) {
				StellarClient.LOGGER.error("Couldn't finish the Combat Hub folder", e);
				mc.gui.setScreen(new TitleScreen());
				return;
			}
			TitleScreen title = new TitleScreen();
			mc.createWorldOpenFlows().openWorld(s.dir.getFileName().toString(), () -> mc.gui.setScreen(title));
		}
	}

	/** The folder becomes the hub: level.dat without the build's player, in adventure; the data's files. */
	private static void finish(Session s) throws IOException {
		Path level = s.dir.resolve("level.dat");
		var tag = NbtIo.readCompressed(level, NbtAccounter.unlimitedHeap());
		var data = tag.getCompoundOrEmpty("Data");
		data.remove("Player");
		data.putString("LevelName", s.dir.getFileName().toString());
		data.putInt("GameType", GameType.ADVENTURE.getId());
		NbtIo.writeCompressed(tag, level);
		for (String d : List.of("playerdata", "players", "stats", "advancements")) deleteTree(s.dir.resolve(d));
		for (var e : s.data.header.getAsJsonObject("files").entrySet()) {
			Files.write(s.dir.resolve(e.getKey()), Base64.getDecoder().decode(e.getValue().getAsString()));
		}
		if (s.finisher != null) s.finisher.finish(s.dir, s);
		Files.deleteIfExists(s.dir.resolve(MARKER));
	}

	private static void deleteTree(Path dir) throws IOException {
		if (!Files.exists(dir)) return;
		try (var walk = Files.walk(dir)) {
			for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
		}
	}

	/** Short text for chat on arrival: what this version's hub lacks. Null when it has everything. */
	public static String summary(Session s) {
		List<String> needs = new ArrayList<>();
		for (String r : s.report) if (r.contains(" needs ")) needs.add(r);
		int other = s.removed.size();
		if (needs.isEmpty() && other == 0) return null;
		StringBuilder b = new StringBuilder("Stellar Orbit is built for Minecraft " + s.target + ".");
		if (!needs.isEmpty()) b.append(" Not in this version: ").append(String.join(", ", needs.stream().map(n -> n.replace(" needs ", " (needs ").concat("+)")).toList())).append('.');
		b.append(" Details in ").append(REPORT).append(" in the world folder.");
		return b.toString();
	}
}
