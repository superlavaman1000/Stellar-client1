package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.practice.PracticeWorld;
import com.stellarclient.practice.dojo.OrbitHub;
import com.stellarclient.practice.dojo.OrbitHubBuild;
import com.stellarclient.practice.dojo.OrbitHubSurvey;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Dev tool for STELLAR_GAMETEST_ONLY=orbitbuild (not a test): rebuilds the Orbit hub as the compact Orbit Hall.
 * STELLAR_ORBIT_PHASE=survey only maps the old hub (build/orbit/terrain.txt, before.txt, screenshots);
 * build (the default) unpacks the bundled map, runs OrbitHubBuild, checks every kit and supply chest came across
 * slot for slot, reopens it as an Orbit Hall, takes screenshots and packs build/orbit/orbit-hub.zip.
 * STELLAR_ORBIT_PHASE=shots only opens the bundled map and takes the screenshots.
 */
final class OrbitBuildTool {
	private OrbitBuildTool() {
	}

	private static final Path OUT = FabricLoader.getInstance().getGameDir().resolve("../orbit").normalize();

	static void run(ClientGameTestContext ctx) {
		String phase = System.getenv().getOrDefault("STELLAR_ORBIT_PHASE", "build");
		Path saves = ctx.computeOnClient(mc -> mc.getLevelSource().getBaseDir());
		clear(saves);
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(16);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		Path dir = open(ctx, null);
		if (dir == null) return;
		try {
			Files.createDirectories(OUT);
			if (phase.equals("shots")) {
				shots(ctx, "hall");
				leave(ctx);
				return;
			}
			List<String> before = server(ctx, p -> OrbitHubSurvey.chests(p.level().getServer(), true));
			Files.write(OUT.resolve("before.txt"), before);
			if (phase.equals("survey")) {
				server(ctx, p -> {
					try {
						OrbitHubSurvey.terrain(p.level().getServer(), OUT.resolve("terrain.txt"), 56);
					} catch (IOException e) {
						throw new java.io.UncheckedIOException(e);
					}
					return null;
				});
				shots(ctx, "old");
				leave(ctx);
				return;
			}
			String report = server(ctx, p -> OrbitHubBuild.build(p.level().getServer()));
			System.out.println("[ORBITBUILD] " + report);
			leave(ctx);
			// The world is the Orbit Hall now: its own marker, not the add-on era's.
			Files.deleteIfExists(dir.resolve("summit.txt"));
			Files.writeString(dir.resolve("orbit_hub.txt"), "Stellar Orbit Hall: the compact hub Stellar Client ships.\nlayout " + PracticeWorld.LAYOUT + "\n");
			Files.deleteIfExists(dir.resolve("restock.cfg"));
			open(ctx, dir.getFileName().toString());
			boolean hall = server(ctx, p -> OrbitHub.active(p.level().getServer()));
			List<String> after = server(ctx, p -> OrbitHubSurvey.chests(p.level().getServer(), false));
			Files.write(OUT.resolve("after.txt"), after);
			int same = 0;
			List<String> wrong = new ArrayList<>();
			for (int i = 0; i < before.size(); i++) {
				if (OrbitHubSurvey.contents(before.get(i)).equals(OrbitHubSurvey.contents(after.get(i)))) same++;
				else wrong.add(before.get(i).split(" \\| ")[0]);
			}
			System.out.println("[ORBITBUILD] hall active " + hall + ", chests identical " + same + "/" + before.size() + (wrong.isEmpty() ? "" : " DIFFERENT " + wrong));
			shots(ctx, "hall");
			leave(ctx);
			pack(dir, OUT.resolve("orbit-hub.zip"));
			System.out.println("[ORBITBUILD] packed " + OUT.resolve("orbit-hub.zip") + " " + Files.size(OUT.resolve("orbit-hub.zip")));
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static void clear(Path saves) {
		String where = saves.toAbsolutePath().normalize().toString().replace('\\', '/');
		if (!where.contains("/build/run/")) throw new IllegalStateException("Not a test run folder: " + where);
		try (var list = Files.exists(saves) ? Files.list(saves) : java.util.stream.Stream.<Path>empty()) {
			for (Path d : list.toList()) {
				if (d.getFileName().toString().startsWith("Stellar Orbit")) delete(d);
			}
		} catch (IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static void delete(Path d) throws IOException {
		try (var walk = Files.walk(d)) {
			for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
		}
	}

	/** Opens the practice hub (name null) or a save by folder name; returns its folder. */
	private static Path open(ClientGameTestContext ctx, String name) {
		if (name == null) ctx.runOnClient(PracticeWorld::open);
		else ctx.runOnClient(mc -> mc.createWorldOpenFlows().openWorld(name, () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen())));
		for (int i = 0; i < 2000; i++) {
			boolean in = ctx.computeOnClient(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inPracticeWorld(mc));
			if (in) break;
			ctx.waitTick();
		}
		ctx.waitTicks(60);
		return ctx.computeOnClient(mc -> mc.getSingleplayerServer() == null ? null : mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize());
	}

	private static void leave(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE));
		for (int i = 0; i < 600 && ctx.computeOnClient(mc -> mc.getSingleplayerServer() != null); i++) ctx.waitTick();
		ctx.waitTicks(20);
	}

	private static <T> T server(ClientGameTestContext ctx, Function<ServerPlayer, T> f) {
		MinecraftServer server = ctx.computeOnClient(mc -> mc.getSingleplayerServer());
		UUID id = ctx.computeOnClient(mc -> mc.player.getUUID());
		CompletableFuture<T> done = server.submit(() -> f.apply(server.getPlayerList().getPlayer(id)));
		for (int i = 0; i < 4000 && !done.isDone(); i++) ctx.waitTick();
		return done.join();
	}

	private static void command(ClientGameTestContext ctx, String cmd) {
		server(ctx, p -> {
			p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), cmd);
			return null;
		});
		ctx.waitTicks(4);
	}

	/** Stands (or floats, in builder mode) at x,y,z looking yaw/pitch and takes a screenshot. */
	private static void shot(ClientGameTestContext ctx, String name, double x, double y, double z, float yaw, float pitch, int wait) {
		server(ctx, p -> {
			ServerLevel w = (ServerLevel) p.level();
			p.teleportTo(w, x, y, z, Set.of(), yaw, pitch, true);
			if (p.isCreative()) {
				p.getAbilities().flying = true;
				p.onUpdateAbilities();
			}
			return null;
		});
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setXRot(pitch);
			mc.player.setYHeadRot(yaw);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			mc.gui.hud.getChat().clearMessages(false);
		});
		ctx.waitTicks(wait);
		ctx.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		ctx.waitTicks(2);
		ctx.takeScreenshot("orbitbuild-" + name);
	}

	private static void shots(ClientGameTestContext ctx, String tag) {
		command(ctx, "hub");
		ctx.waitTicks(40);
		shot(ctx, tag + "-01-spawn-north", .5, 65, .5, 180, 0, 40);
		shot(ctx, tag + "-02-spawn-east", .5, 65, .5, 270, 0, 10);
		shot(ctx, tag + "-03-spawn-south", .5, 65, .5, 0, 0, 10);
		shot(ctx, tag + "-04-spawn-west", .5, 65, .5, 90, 0, 10);
		shot(ctx, tag + "-05-spawn-up", .5, 65, .5, 180, -60, 10);
		shot(ctx, tag + "-06-gallery", 3.5, 65, -9.5, 200, 8, 10);
		shot(ctx, tag + "-07-stock", -9.5, 65, -0.5, 90, 0, 10);
		shot(ctx, tag + "-08-south-wall", 0.5, 65, 5.5, 0, 0, 10);
		shot(ctx, tag + "-09-corner", 12.5, 65, 10.5, 135, 5, 10);
		command(ctx, "builder on");
		shot(ctx, tag + "-10-overview", .5, 130, -0.5, 180, 90, 100);
		shot(ctx, tag + "-11-aerial", 38.5, 96, 34.5, 135, 32, 60);
		shot(ctx, tag + "-12-aerial-north", -30.5, 90, -45.5, -35, 28, 60);
		shot(ctx, tag + "-13-outside", 0.5, 78, 32.5, 180, 14, 40);
		shot(ctx, tag + "-14-hero-center", 0.5, 71, 11.5, 180, 12, 40);
		shot(ctx, tag + "-15-hero-corner", -12.5, 72, 11.5, 222, 16, 20);
		shot(ctx, tag + "-16-hero-east", 12.5, 72, 11.5, 138, 16, 20);
		command(ctx, "builder off");
		command(ctx, "hub");
	}

	/**
	 * The bundled map: level.dat without player data, the markers, settings and the overworld regions. The client
	 * generates extra chunks around the hub while it builds: before shipping, keep only the chunks the previous
	 * orbit-hub.zip had in each region (r.-1.-1, r.-1.0, r.0.-1 and r.0.0 grow from ~0.7 MB to ~4 MB otherwise).
	 */
	static void pack(Path dir, Path zip) throws IOException {
		Files.deleteIfExists(zip);
		try (var z = new ZipOutputStream(Files.newOutputStream(zip))) {
			z.setLevel(9);
			var tag = NbtIo.readCompressed(dir.resolve("level.dat"), NbtAccounter.unlimitedHeap());
			var data = tag.getCompoundOrEmpty("Data");
			for (String k : List.of("Player", "singleplayer_uuid", "WanderingTraderId", "LastPlayed")) data.remove(k);
			data.putString("LevelName", "Stellar Orbit Hub");
			data.putInt("GameType", 2);
			var b = new java.io.ByteArrayOutputStream();
			NbtIo.writeCompressed(tag, b);
			z.putNextEntry(new ZipEntry("level.dat"));
			z.write(b.toByteArray());
			z.closeEntry();
			for (String name : List.of("combat_hub.txt", "orbit_hub.txt", "deepslate.txt", "training.cfg", "icon.png",
				"data/minecraft/world_gen_settings.dat", "data/minecraft/game_rules.dat", "data/minecraft/weather.dat", "data/minecraft/world_clocks.dat")) {
				Path f = dir.resolve(name);
				if (!Files.isRegularFile(f)) continue;
				z.putNextEntry(new ZipEntry(name));
				Files.copy(f, z);
				z.closeEntry();
			}
			// 1.21.11 and older keep the overworld's region files at the top of the world folder.
			//? if !=1.21.4 {
			String region = Files.isDirectory(dir.resolve("dimensions/minecraft/overworld/region")) ? "dimensions/minecraft/overworld/region/" : "region/";
			//?} else {
			/*String region = "dimensions/minecraft/overworld/region/";
			*///?}
			try (var list = Files.newDirectoryStream(dir.resolve(region), "r.*.*.mca")) {
				for (Path r : list) {
					z.putNextEntry(new ZipEntry(region + r.getFileName()));
					Files.copy(r, z);
					z.closeEntry();
				}
			}
		}
	}
}
//?}
