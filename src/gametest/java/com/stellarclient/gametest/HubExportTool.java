package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.practice.PracticeWorld;
import com.stellarclient.practice.dojo.OrbitHubSurvey;
import com.stellarclient.practice.hub.HubBuilder;
import com.stellarclient.practice.hub.HubData;
import com.stellarclient.practice.hub.HubExport;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.zip.ZipFile;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Dev tool for STELLAR_GAMETEST_ONLY=orbitexport (not a test): turns a hub world into the version-independent hub
 * data (docs/MULTIVERSION-HUB.md), then proves the builder makes the same world from it.
 *
 * STELLAR_HUB_SOURCE is the hub to export: a world folder or a ZIP of one (the old orbit-hub.zip, or a world you
 * edited in builder mode). Without it, the hub built from the bundled data is exported again (a round trip).
 * Writes build/orbit/orbit-hub.hub (copy it to src/main/resources/assets/stellar/practice/), before.txt and
 * after.txt (every kit and supply chest, slot by slot) and screenshots orbitexport-source-* and -built-*.
 * Prints "[HUBEXPORT] ..." lines; "chunks identical N/N" and "chests identical 61/61" are the proof.
 */
final class HubExportTool {
	private HubExportTool() {
	}

	private static final Path OUT = FabricLoader.getInstance().getGameDir().resolve("../orbit").normalize();

	static void run(ClientGameTestContext ctx) {
		try {
			Files.createDirectories(OUT);
			Path saves = ctx.computeOnClient(mc -> mc.getLevelSource().getBaseDir());
			clear(saves);
			ctx.runOnClient(mc -> {
				mc.options.renderDistance().set(12);
				if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
			String source = System.getenv("STELLAR_HUB_SOURCE");
			String name;
			if (source == null || source.isBlank()) {
				ctx.runOnClient(PracticeWorld::open);
				if (!waitIn(ctx, 24000)) throw new IllegalStateException("the bundled hub didn't open");
				name = null;
			} else {
				name = "Stellar Hub Source";
				Path dir = saves.resolve(name);
				unpack(Path.of(source), dir);
				ctx.runOnClient(mc -> mc.createWorldOpenFlows().openWorld(name, () -> mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen())));
				if (!waitIn(ctx, 4000)) throw new IllegalStateException("the source world didn't open");
			}
			ctx.waitTicks(60);
			long t0 = System.currentTimeMillis();
			HubData data = server(ctx, p -> {
				try {
					return HubExport.export((ServerLevel) p.level(), "2");
				} catch (IOException e) {
					throw new UncheckedIOException(e);
				}
			});
			Path file = OUT.resolve("orbit-hub.hub");
			try (var out = Files.newOutputStream(file)) {
				data.write(out);
			}
			System.out.println("[HUBEXPORT] exported " + data.chunks.size() + " chunks, " + data.blocks.length + " block states, " + data.biomes.length + " biomes, "
				+ data.blockEntities.size() + " block entities in " + (System.currentTimeMillis() - t0) + " ms: " + file + " " + Files.size(file) + " bytes");
			List<String> before = server(ctx, p -> OrbitHubSurvey.chests(p.level().getServer(), false));
			Files.write(OUT.resolve("before.txt"), before);
			shots(ctx, "source");
			leave(ctx);
			// The builder, from the file just written.
			clear(saves);
			HubBuilder.override = HubData.read(Files.newInputStream(file));
			long t1 = System.currentTimeMillis();
			ctx.runOnClient(PracticeWorld::open);
			boolean in = waitIn(ctx, 24000);
			System.out.println("[HUBEXPORT] built and opened " + in + " in " + (System.currentTimeMillis() - t1) / 1000 + " s");
			HubBuilder.override = null;
			if (!in) return;
			ctx.waitTicks(60);
			List<String> diff = server(ctx, p -> HubExport.verify((ServerLevel) p.level(), data, 20));
			System.out.println("[HUBEXPORT] chunks identical " + (data.chunks.size() - count(diff, data.chunks.size())) + "/" + data.chunks.size());
			for (String d : diff) System.out.println("[HUBEXPORT]   " + d);
			List<String> after = server(ctx, p -> OrbitHubSurvey.chests(p.level().getServer(), false));
			Files.write(OUT.resolve("after.txt"), after);
			int same = 0;
			List<String> wrong = new ArrayList<>();
			for (int i = 0; i < before.size(); i++) {
				if (OrbitHubSurvey.contents(before.get(i)).equals(OrbitHubSurvey.contents(after.get(i)))) same++;
				else wrong.add(before.get(i).split(" \\| ")[0]);
			}
			System.out.println("[HUBEXPORT] chests identical " + same + "/" + before.size() + (wrong.isEmpty() ? "" : " DIFFERENT " + wrong));
			Path report = ctx.computeOnClient(mc -> mc.getSingleplayerServer().getWorldPath(LevelResource.ROOT)).resolve(HubBuilder.REPORT);
			if (Files.isRegularFile(report)) for (String l : Files.readAllLines(report)) System.out.println("[HUBEXPORT] report: " + l);
			shots(ctx, "built");
			leave(ctx);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static int count(List<String> diff, int all) {
		if (diff.isEmpty()) return 0;
		String last = diff.get(diff.size() - 1);
		if (last.startsWith("... ")) return Integer.parseInt(last.split(" ")[1]);
		return diff.size();
	}

	private static void unpack(Path source, Path dir) throws IOException {
		if (Files.isDirectory(source)) {
			try (var walk = Files.walk(source)) {
				for (Path p : walk.toList()) {
					Path out = dir.resolve(source.relativize(p).toString());
					if (Files.isDirectory(p)) Files.createDirectories(out);
					else Files.copy(p, out);
				}
			}
			return;
		}
		try (ZipFile z = new ZipFile(source.toFile())) {
			String prefix = z.stream().anyMatch(e -> e.getName().equals("level.dat")) ? "" : "saves/Stellar Orbit/";
			for (var e : java.util.Collections.list(z.entries())) {
				if (e.isDirectory() || !e.getName().startsWith(prefix)) continue;
				Path out = dir.resolve(e.getName().substring(prefix.length())).normalize();
				if (!out.startsWith(dir)) continue;
				Files.createDirectories(out.getParent());
				try (var in = z.getInputStream(e)) {
					Files.copy(in, out);
				}
			}
		}
	}

	private static void clear(Path saves) throws IOException {
		String where = saves.toAbsolutePath().normalize().toString().replace('\\', '/');
		if (!where.contains("/build/run/")) throw new IllegalStateException("Not a test run folder: " + where);
		if (!Files.exists(saves)) return;
		try (var list = Files.list(saves)) {
			for (Path d : list.toList()) {
				String n = d.getFileName().toString();
				if (n.startsWith("Stellar Orbit") || n.startsWith("Stellar Hub")) {
					try (var walk = Files.walk(d)) {
						for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
					}
				}
			}
		}
	}

	private static boolean waitIn(ClientGameTestContext ctx, int ticks) {
		for (int i = 0; i < ticks; i++) {
			boolean in = ctx.computeOnClient(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null && PracticeWorld.inOrbit(mc));
			if (in) return true;
			ctx.waitTick();
		}
		return false;
	}

	private static void leave(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE));
		for (int i = 0; i < 600 && ctx.computeOnClient(mc -> mc.getSingleplayerServer() != null); i++) ctx.waitTick();
		ctx.waitTicks(20);
	}

	private static <T> T server(ClientGameTestContext ctx, Function<ServerPlayer, T> f) {
		MinecraftServer server = ctx.computeOnClient(Minecraft::getSingleplayerServer);
		UUID id = ctx.computeOnClient(mc -> mc.player.getUUID());
		CompletableFuture<T> done = server.submit(() -> f.apply(server.getPlayerList().getPlayer(id)));
		for (int i = 0; i < 20000 && !done.isDone(); i++) ctx.waitTick();
		return done.join();
	}

	private static void command(ClientGameTestContext ctx, String cmd) {
		server(ctx, p -> {
			p.level().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), cmd);
			return null;
		});
		ctx.waitTicks(4);
	}

	private static void shot(ClientGameTestContext ctx, String name, double x, double y, double z, float yaw, float pitch, int wait) {
		server(ctx, p -> {
			p.teleportTo((ServerLevel) p.level(), x, y, z, Set.of(), yaw, pitch, true);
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
		ctx.takeScreenshot("orbitexport-" + name);
	}

	/** The same views of both worlds: the hall from spawn, an arena, the ice circuit and the parkour. */
	private static void shots(ClientGameTestContext ctx, String tag) {
		command(ctx, "hub");
		ctx.waitTicks(40);
		shot(ctx, tag + "-01-spawn-north", .5, 65, .5, 180, 0, 60);
		shot(ctx, tag + "-02-spawn-south", .5, 65, .5, 0, 0, 10);
		command(ctx, "builder on");
		shot(ctx, tag + "-03-aerial", 38.5, 96, 34.5, 135, 32, 80);
		shot(ctx, tag + "-04-arena-mushroom", 2304.5, 90, 820.5, 180, 25, 120);
		shot(ctx, tag + "-05-arena-forest", 5376.5, 90, 820.5, 180, 25, 120);
		shot(ctx, tag + "-06-arena-netherite", 768.5, 80, 800.5, 180, 25, 100);
		shot(ctx, tag + "-07-ice", 73.5, 80, 30.5, 180, 25, 100);
		shot(ctx, tag + "-08-parkour", -13.5, 75, 40.5, 0, 15, 100);
		command(ctx, "builder off");
		command(ctx, "hub");
	}
}
//?}
