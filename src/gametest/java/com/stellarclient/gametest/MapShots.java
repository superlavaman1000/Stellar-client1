package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.map.MapPerf;
import com.stellarclient.map.MapStore;
import com.stellarclient.map.MinimapModule;
import com.stellarclient.map.WorldMapScreen;
import com.stellarclient.module.Modules;
import com.stellarclient.performance.Benchmark;
import com.stellarclient.waypoints.Waypoints;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Pictures of the minimap and the world map for STELLAR_GAMETEST_ONLY=mapshots, in a real (not flat) world with
 * a fixed seed, so the same places can be compared before and after a change to the map: forest, peaks, a river,
 * a coast, a village, a cave and the Nether. STELLAR_MAPSHOTS=forest,peaks picks places (forest,compare: the
 * terrain drawn by the graphics card next to the painted one); STELLAR_MAPSHOTS_TAG
 * names the set (the pictures are map-&lt;tag&gt;-&lt;place&gt;-...). Also prints how long the map's work takes.
 */
final class MapShots {
	private static final String SEED = "stellar-map-shots";

	private MapShots() {
	}

	private static String tag() {
		String t = System.getenv("STELLAR_MAPSHOTS_TAG");
		return t == null || t.isBlank() ? "now" : t;
	}

	private static boolean want(String place) {
		String only = System.getenv("STELLAR_MAPSHOTS");
		return only == null || only.isBlank() || List.of(only.split(",")).contains(place);
	}

	static void run(ClientGameTestContext ctx) {
		boolean resize = !"vulkan".equals(System.getProperty("stellar.graphicsBackend"));
		if (resize) ctx.getInput().resizeWindow(1280, 720);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.options.renderDistance().set(16);
			mc.options.simulationDistance().set(5);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
		try (TestSingleplayerContext world = ctx.worldBuilder().setUseConsistentSettings(false).adjustSettings(c -> {
			c.setSeed(SEED);
			c.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
			c.setAllowCommands(true);
			//? if >=1.21.11 {
			c.getGameRules().set(GameRules.ADVANCE_TIME, false, null);
			c.getGameRules().set(GameRules.ADVANCE_WEATHER, false, null);
			c.getGameRules().set(GameRules.SPAWN_MOBS, false, null);
			//?} else {
			/*c.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, null);
			c.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
			c.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
			*///?}
		}).create()) {
			ctx.runOnClient(mc -> {
				Modules.all().forEach(com.stellarclient.module.Module::resetToDefaults);
				Modules.byId("minimap").setEnabledQuietly(true);
				for (var w : new ArrayList<>(Waypoints.here(mc))) Waypoints.remove(mc, w);
			});
			world.getServer().runCommand("time set noon");
			world.getServer().runCommand("weather clear");
			world.getServer().runCommand("gamemode spectator @a");
			ctx.waitTicks(20);

			BlockPos spawn = ctx.computeOnClient(mc -> mc.player.blockPosition());
			Map<String, BlockPos> places = new LinkedHashMap<>();
			if (want("forest")) places.put("forest", biome(world, spawn, Biomes.FOREST, Biomes.BIRCH_FOREST, Biomes.DARK_FOREST));
			if (want("peaks")) places.put("peaks", biome(world, spawn, Biomes.JAGGED_PEAKS, Biomes.FROZEN_PEAKS, Biomes.STONY_PEAKS));
			if (want("river")) places.put("river", biome(world, spawn, Biomes.RIVER));
			if (want("coast")) places.put("coast", biome(world, spawn, Biomes.BEACH));
			if (want("village")) {
				places.put("village", world.getServer().computeOnServer(s -> s.overworld().findNearestMapStructure(StructureTags.VILLAGE, spawn, 100, false)));
			}
			System.out.println("[MAPSHOTS] places " + places);

			BlockPos forest = null;
			for (Map.Entry<String, BlockPos> e : places.entrySet()) {
				if (e.getValue() == null) {
					System.out.println("[MAPSHOTS] no " + e.getKey() + " found");
					continue;
				}
				surface(ctx, world, e.getValue());
				shots(ctx, e.getKey());
				if (e.getKey().equals("forest")) {
					forest = e.getValue();
					if (want("busy")) busy(ctx, world, forest);
					if (want("compare")) compare(ctx);
					if (want("perf")) perf(ctx);
				}
				if (e.getKey().equals("peaks") && want("wide")) wide(ctx, world, e.getValue());
			}

			if (want("cave")) {
				BlockPos around = forest != null ? forest : spawn;
				if (forest == null) surface(ctx, world, around);
				BlockPos cave = world.getServer().computeOnServer(s -> pocket(s.overworld(), around, 30, -40, 3));
				System.out.println("[MAPSHOTS] cave " + cave);
				if (cave != null) {
					world.getServer().runCommand("gamemode creative @a");
					go(ctx, world, "minecraft:overworld", cave.getX() + 0.5, cave.getY(), cave.getZ() + 0.5);
					ctx.runOnClient(mc -> ((MinimapModule) Modules.byId("minimap")).caves.set("Auto"));
					ctx.waitTicks(120);
					hud(ctx, "cave");
					ctx.runOnClient(mc -> ((MinimapModule) Modules.byId("minimap")).caves.reset());
					world.getServer().runCommand("gamemode spectator @a");
				}
			}
			if (want("nether")) {
				go(ctx, world, "minecraft:the_nether", spawn.getX() / 8 + 0.5, 70, spawn.getZ() / 8 + 0.5);
				ctx.waitTicks(100);
				BlockPos at = ctx.computeOnClient(mc -> mc.player.blockPosition());
				BlockPos open = world.getServer().computeOnServer(s -> pocket(s.getLevel(Level.NETHER), at, 90, 34, 5));
				System.out.println("[MAPSHOTS] nether " + open);
				if (open != null) {
					world.getServer().runCommand("gamemode creative @a");
					go(ctx, world, "minecraft:the_nether", open.getX() + 0.5, open.getY(), open.getZ() + 0.5);
					waitMapped(ctx, 96);
					ctx.runOnClient(mc -> ((MinimapModule) Modules.byId("minimap")).caves.set("Auto"));
					ctx.waitTicks(150);
					shots(ctx, "nether");
					ctx.runOnClient(mc -> ((MinimapModule) Modules.byId("minimap")).caves.reset());
				}
			}
			ctx.runOnClient(mc -> {
				for (var w : new ArrayList<>(Waypoints.here(mc))) Waypoints.remove(mc, w);
				Modules.all().forEach(com.stellarclient.module.Module::resetToDefaults);
			});
		}
		if (resize) ctx.getInput().resizeWindow(854, 480);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(0);
			mc.options.renderDistance().set(12);
			mc.resizeGui();
		});
	}

	@SafeVarargs
	private static BlockPos biome(TestSingleplayerContext world, BlockPos from, ResourceKey<Biome>... biomes) {
		return world.getServer().computeOnServer(s -> {
			for (ResourceKey<Biome> key : biomes) {
				var found = s.overworld().findClosestBiome3d(h -> h.is(key), from, 6400, 32, 64);
				if (found != null) return found.getFirst();
			}
			return null;
		});
	}

	/** An open spot (air with a floor and room around it) between two heights near a position. */
	private static BlockPos pocket(ServerLevel level, BlockPos around, int top, int bottom, int room) {
		BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
		for (int r = 0; r <= 144; r += 4) {
			for (int dx = -r; dx <= r; dx += 4) {
				for (int dz = -r; dz <= r; dz += 4) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
					int x = around.getX() + dx, z = around.getZ() + dz;
					for (int y = top; y >= bottom; y--) {
						if (!open(level, p, x, y, z) || !open(level, p, x, y + 1, z) || !open(level, p, x, y + 2, z)) continue;
						BlockState floor = level.getBlockState(p.set(x, y - 1, z));
						if (!floor.isSolid()) continue;
						if (open(level, p, x + room, y + 1, z) && open(level, p, x - room, y + 1, z) && open(level, p, x, y + 1, z + room)
							&& open(level, p, x, y + 1, z - room) && open(level, p, x + room * 2, y + 1, z + room)) {
							return new BlockPos(x, y, z);
						}
					}
				}
			}
		}
		return null;
	}

	private static boolean open(ServerLevel level, BlockPos.MutableBlockPos p, int x, int y, int z) {
		return level.getBlockState(p.set(x, y, z)).isAir();
	}

	private static void go(ClientGameTestContext ctx, TestSingleplayerContext world, String dimension, double x, double y, double z) {
		world.getServer().runCommand("execute in " + dimension + " run tp @a " + x + " " + y + " " + z + " 200 30");
		ctx.waitTicks(40);
	}

	/** Flies to a spot, 40 blocks above the ground, and waits until the map around it is drawn. */
	private static void surface(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos at) {
		go(ctx, world, "minecraft:overworld", at.getX() + 0.5, 200, at.getZ() + 0.5);
		ctx.waitTicks(40);
		int ground = world.getServer().computeOnServer((MinecraftServer s) -> s.overworld().getHeight(Heightmap.Types.WORLD_SURFACE, at.getX(), at.getZ()));
		go(ctx, world, "minecraft:overworld", at.getX() + 0.5, ground + 40, at.getZ() + 0.5);
		waitMapped(ctx, 184);
	}

	private static void waitMapped(ClientGameTestContext ctx, int reach) {
		int waited = 0;
		while (waited < 2400) {
			boolean done = ctx.computeOnClient(mc -> {
				MapStore store = MapStore.get(mc);
				if (store == null) return false;
				int x = mc.player.getBlockX(), z = mc.player.getBlockZ();
				return store.color(x + reach, z + reach) != 0 && store.color(x - reach, z - reach) != 0
					&& store.color(x + reach, z - reach) != 0 && store.color(x - reach, z + reach) != 0;
			});
			if (done) break;
			ctx.waitTicks(10);
			waited += 10;
		}
		System.out.println("[MAPSHOTS] mapped after " + waited + " ticks (reach " + reach + ")");
		ctx.waitTicks(40);
	}

	private static void pause(ClientGameTestContext ctx, long ms) {
		for (long t = 0; t < ms; t += 50) {
			ctx.runOnClient(mc -> {
				try {
					Thread.sleep(50);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
			ctx.waitTicks(1);
		}
	}

	/** The HUD with the minimap as it comes, then a big one (to see the terrain drawing itself) at two zooms. */
	private static void hud(ClientGameTestContext ctx, String place) {
		MinimapModule minimap = (MinimapModule) Modules.byId("minimap");
		ctx.waitTicks(5);
		ctx.takeScreenshot("map-" + tag() + "-" + place + "-minimap");
		ctx.runOnClient(mc -> {
			minimap.size.set(160.0);
			minimap.scale.set(2.0);
			minimap.zoom.set(1.0);
		});
		ctx.waitTicks(8);
		ctx.takeScreenshot("map-" + tag() + "-" + place + "-minimap-big-1x");
		ctx.runOnClient(mc -> minimap.zoom.set(0.25));
		ctx.waitTicks(8);
		ctx.takeScreenshot("map-" + tag() + "-" + place + "-minimap-big-quarter");
		ctx.runOnClient(mc -> {
			minimap.size.reset();
			minimap.scale.reset();
			minimap.zoom.reset();
		});
		ctx.waitTicks(3);
	}

	private static void shots(ClientGameTestContext ctx, String place) {
		hud(ctx, place);
		ctx.setScreen(WorldMapScreen::new);
		ctx.waitTicks(10);
		pause(ctx, 500);
		int ww = ctx.computeOnClient(mc -> mc.getWindow().getWidth()), wh = ctx.computeOnClient(mc -> mc.getWindow().getHeight());
		ctx.getInput().setCursorPos(ww * 0.5, wh * 0.5);
		ctx.waitTicks(2);
		pause(ctx, 400);
		ctx.takeScreenshot("map-" + tag() + "-" + place + "-world-1");
		for (int i = 0; i < 3; i++) {
			ctx.getInput().scroll(-1);
			ctx.waitTick();
		}
		pause(ctx, 600);
		ctx.takeScreenshot("map-" + tag() + "-" + place + "-world-out");
		for (int i = 0; i < 7; i++) {
			ctx.getInput().scroll(1);
			ctx.waitTick();
		}
		pause(ctx, 600);
		ctx.takeScreenshot("map-" + tag() + "-" + place + "-world-in");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
	}

	/** A busy spot: a dozen waypoints near and far, an area, and animals and monsters all around. */
	private static void busy(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos at) {
		MinimapModule minimap = (MinimapModule) Modules.byId("minimap");
		ctx.runOnClient(mc -> {
			int x = mc.player.getBlockX(), y = mc.player.getBlockY() - 40, z = mc.player.getBlockZ();
			String[] names = {"Home", "Mine entrance", "Farm", "Portal", "Village", "Stash", "Spawner", "Bridge", "Camp", "Tower", "Dock", "Far base", "Outpost", "Ruins"};
			int[][] spots = {{6, 4}, {10, 6}, {8, 9}, {-14, 3}, {-30, -22}, {22, -31}, {3, -36}, {-40, 18}, {12, 5}, {70, 20}, {-90, -60}, {400, 300}, {-800, 100}, {150, -1200}};
			for (int i = 0; i < names.length; i++) {
				var w = Waypoints.add(mc, names[i], x + spots[i][0], y, z + spots[i][1]);
				if (i % 3 == 1) w.icon = Waypoints.ICONS[1 + i % (Waypoints.ICONS.length - 1)];
			}
			var area = Waypoints.add(mc, "Trap", x - 20, y, z + 14);
			area.sizeX = 9;
			area.sizeZ = 7;
			area.color = 0xFFEF4444;
			Waypoints.changed();
			minimap.players.set(true);
			minimap.mobs.set(true);
			minimap.animals.set(true);
		});
		int y = ctx.computeOnClient(mc -> mc.player.getBlockY());
		for (int i = 0; i < 26; i++) {
			int dx = (int) Math.round(Math.cos(i * 2.4) * (4 + i * 1.6)), dz = (int) Math.round(Math.sin(i * 2.4) * (4 + i * 1.6));
			String type = i % 3 == 0 ? "zombie" : i % 3 == 1 ? "cow" : "sheep";
			world.getServer().runCommand("summon minecraft:" + type + " " + (at.getX() + dx) + " " + (y - 6) + " " + (at.getZ() + dz) + " {NoAI:1b,NoGravity:1b,PersistenceRequired:1b}");
		}
		ctx.waitTicks(30);
		ctx.takeScreenshot("map-" + tag() + "-busy-minimap");
		ctx.runOnClient(mc -> {
			minimap.size.set(160.0);
			minimap.scale.set(2.0);
		});
		ctx.waitTicks(8);
		ctx.takeScreenshot("map-" + tag() + "-busy-minimap-big");
		for (String p : new String[] {"Minimal", "Everything"}) {
			ctx.runOnClient(mc -> minimap.preset.set(p));
			ctx.waitTicks(8);
			ctx.takeScreenshot("map-" + tag() + "-busy-minimap-" + p.toLowerCase(java.util.Locale.ROOT));
		}
		ctx.runOnClient(mc -> minimap.preset.set("Standard"));
		ctx.runOnClient(mc -> {
			minimap.size.reset();
			minimap.scale.reset();
		});
		ctx.setScreen(WorldMapScreen::new);
		ctx.waitTicks(10);
		pause(ctx, 900);
		ctx.takeScreenshot("map-" + tag() + "-busy-world");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
		world.getServer().runCommand("kill @e[type=!minecraft:player]");
		ctx.runOnClient(mc -> {
			for (var w : new ArrayList<>(Waypoints.here(mc))) Waypoints.remove(mc, w);
			minimap.players.reset();
			minimap.mobs.reset();
			minimap.animals.reset();
		});
		ctx.waitTicks(10);
	}

	/** The terrain drawn by the graphics card next to the painted one: turned, round and square, with grid, slime chunks and an area. */
	private static void compare(ClientGameTestContext ctx) {
		MinimapModule minimap = (MinimapModule) Modules.byId("minimap");
		ctx.runOnClient(mc -> {
			mc.player.setYRot(137);
			var area = Waypoints.add(mc, "Trap", mc.player.getBlockX() - 20, mc.player.getBlockY() - 40, mc.player.getBlockZ() + 14);
			area.sizeX = 9;
			area.sizeZ = 7;
			area.color = 0xFFEF4444;
			Waypoints.changed();
			minimap.size.set(160.0);
			minimap.scale.set(2.0);
			minimap.grid.set(true);
			minimap.slimeChunks.set(true);
		});
		for (String shape : new String[] {"Square", "Circle"}) {
			for (double zoom : new double[] {1, 0.25}) {
				for (boolean paint : new boolean[] {true, false}) {
					ctx.runOnClient(mc -> {
						minimap.shape.set(shape);
						minimap.zoom.set(zoom);
						MinimapModule.paintForTests = paint;
					});
					ctx.waitTicks(8);
					ctx.takeScreenshot("map-" + tag() + "-compare-" + shape.toLowerCase(java.util.Locale.ROOT) + "-" + (zoom < 1 ? "quarter" : "1x") + (paint ? "-painted" : "-gpu"));
				}
			}
		}
		// The game thread's time per frame for a big map that turns, painted and not.
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(4);
			minimap.zoom.reset();
		});
		ctx.waitTicks(40);
		for (boolean paint : new boolean[] {true, false, true, false}) {
			ctx.runOnClient(mc -> {
				MinimapModule.paintForTests = paint;
				MapPerf.reset();
				Benchmark.start(mc, "compare", 6, true, null);
			});
			while (ctx.computeOnClient(mc -> Benchmark.running())) ctx.waitTicks(5);
			System.out.println("[MAPSHOTS] big map " + (paint ? "painted: " : "on the graphics card: ") + ctx.computeOnClient(mc -> fps() + " | " + MapPerf.MINIMAP_FRAME));
		}
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(16);
			for (var w : new ArrayList<>(Waypoints.here(mc))) Waypoints.remove(mc, w);
			minimap.resetToDefaults();
			minimap.setEnabledQuietly(true);
		});
		ctx.waitTicks(40);
	}

	/** More of the map around a spot (four more stops), for the zoomed-out world map. */
	private static void wide(ClientGameTestContext ctx, TestSingleplayerContext world, BlockPos at) {
		int[][] stops = {{-400, -400}, {400, -400}, {400, 400}, {-400, 400}};
		for (int[] s : stops) {
			go(ctx, world, "minecraft:overworld", at.getX() + s[0] + 0.5, 230, at.getZ() + s[1] + 0.5);
			waitMapped(ctx, 200);
		}
		go(ctx, world, "minecraft:overworld", at.getX() + 0.5, 230, at.getZ() + 0.5);
		ctx.waitTicks(100);
		ctx.setScreen(WorldMapScreen::new);
		ctx.waitTicks(10);
		pause(ctx, 500);
		int ww = ctx.computeOnClient(mc -> mc.getWindow().getWidth()), wh = ctx.computeOnClient(mc -> mc.getWindow().getHeight());
		ctx.getInput().setCursorPos(ww * 0.5, wh * 0.5);
		for (int i = 0; i < 4; i++) {
			ctx.getInput().scroll(-1);
			ctx.waitTick();
		}
		pause(ctx, 900);
		ctx.takeScreenshot("map-" + tag() + "-wide-world-out");
		for (int i = 0; i < 4; i++) {
			ctx.getInput().scroll(-1);
			ctx.waitTick();
		}
		pause(ctx, 900);
		ctx.takeScreenshot("map-" + tag() + "-wide-world-far");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
	}

	/** How long the map's own work takes: standing and turning, flying over new ground, and with the world map open. */
	private static void perf(ClientGameTestContext ctx) {
		// Turning on the spot with the minimap on (the map redraws every frame as it turns with you).
		ctx.waitTicks(40);
		ctx.runOnClient(mc -> {
			MapPerf.reset();
			Benchmark.start(mc, "turning", 6, true, null);
		});
		while (ctx.computeOnClient(mc -> Benchmark.running())) ctx.waitTicks(5);
		System.out.println("[MAPSHOTS] perf turning: " + ctx.computeOnClient(mc -> fps() + " | " + MapPerf.report()));

		// The same with the minimap off, for the frame rate without it.
		ctx.runOnClient(mc -> {
			Modules.byId("minimap").setEnabledQuietly(false);
			MapPerf.reset();
			Benchmark.start(mc, "no minimap", 6, true, null);
		});
		while (ctx.computeOnClient(mc -> Benchmark.running())) ctx.waitTicks(5);
		System.out.println("[MAPSHOTS] perf minimap off: " + ctx.computeOnClient(mc -> fps() + " | " + MapPerf.report()));
		ctx.runOnClient(mc -> Modules.byId("minimap").setEnabledQuietly(true));

		// Flying fast over ground that hasn't been mapped yet.
		ctx.runOnClient(mc -> {
			MapPerf.reset();
			Benchmark.start(mc, "flying", 10, false, null);
		});
		while (ctx.computeOnClient(mc -> Benchmark.running())) {
			ctx.runOnClient(mc -> mc.player.setPos(mc.player.getX() + 1.6, mc.player.getY(), mc.player.getZ() + 0.4));
			ctx.waitTick();
		}
		System.out.println("[MAPSHOTS] perf flying: " + ctx.computeOnClient(mc -> fps() + " | " + MapPerf.report()));

		// The world map, open and being dragged around.
		ctx.setScreen(WorldMapScreen::new);
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			MapPerf.reset();
			Benchmark.start(mc, "world map", 5, false, null);
		});
		int ww = ctx.computeOnClient(mc -> mc.getWindow().getWidth()), wh = ctx.computeOnClient(mc -> mc.getWindow().getHeight());
		ctx.getInput().setCursorPos(ww * 0.5, wh * 0.5);
		int n = 0;
		while (ctx.computeOnClient(mc -> Benchmark.running())) {
			ctx.getInput().scroll(n++ / 6 % 2 == 0 ? -1 : 1);
			ctx.waitTick();
		}
		System.out.println("[MAPSHOTS] perf world map: " + ctx.computeOnClient(mc -> fps() + " | " + MapPerf.report()));
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
	}

	private static String fps() {
		Benchmark.Result r = Benchmark.last();
		return r == null ? "no result" : String.format(java.util.Locale.ROOT, "%.0f fps avg, %.0f fps 1%% low, %.2f ms", r.avgFps(), r.lowFps(), r.avgFrameMs());
	}
}
//?}
