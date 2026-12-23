package com.stellarclient.gametest;

import net.fabricmc.api.ClientModInitializer;
//? if >=26.1 {
import com.mojang.authlib.GameProfile;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.map.MinimapModule;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
//?}

/**
 * Real FPS benchmark: gradlew :26.3:runClientBench (docs/PERFORMANCE.md). Unlike the game tests, which run frames in step with
 * ticks, this is the normal game loop, uncapped, in a world with a fixed seed. Every scenario is measured
 * STELLAR_BENCH_ROUNDS times, interleaved, and the medians go to bench-result.json in the run folder.
 * Does nothing unless -Dstellar.bench is set, which only that run does.
 */
public class PerfBench implements ClientModInitializer {
	//? if >=26.1 {
	private static final String WORLD = "stellar-bench";
	private static final int ROUNDS = env("STELLAR_BENCH_ROUNDS", 3);
	private static final int WARMUP_TICKS = env("STELLAR_BENCH_WARMUP", 60);
	private static final int MEASURE_TICKS = env("STELLAR_BENCH_TICKS", 160);
	/** Extra HUD builds per frame in the HUD cost pass, enough to rise above timer noise. */
	private static final int HUD_REPEATS = 10;

	/**
	 * OFF: every Stellar module off, the map recorder too. DEFAULTS: a fresh install. HUD_ALL: every HUD element on.
	 * SIDEBAR: defaults in survival with a server-style scoreboard. PLAYERS_OFF / PLAYERS: 40 players around you,
	 * with Stellar off, and with Stellar's defaults while each of them wears a cape, hat, back item and pet.
	 */
	private enum Scenario { OFF, DEFAULTS, HUD_ALL, SIDEBAR, PLAYERS_OFF, PLAYERS }

	/** STELLAR_BENCH_ONLY=HUD_ALL,DEFAULTS measures just those; STELLAR_BENCH_HUDPASS=0 skips the HUD cost pass (for profiling). */
	private static final List<Scenario> SCENARIOS = scenarios();
	private static final int HUD_PASS_TICKS = env("STELLAR_BENCH_HUDPASS", 1) == 0 ? 0 : 40;

	private static List<Scenario> scenarios() {
		String only = System.getenv("STELLAR_BENCH_ONLY");
		if (only == null || only.isBlank()) return List.of(Scenario.values());
		return Arrays.stream(only.split(",")).map(String::trim).map(Scenario::valueOf).toList();
	}

	private record Sample(double fps, double low, double p50Ms, double kbPerFrame, double hudUs, double hudKb, double gcMs) {
	}

	private static final com.sun.management.ThreadMXBean THREADS = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
	private static final Map<Scenario, List<Sample>> RESULTS = new LinkedHashMap<>();
	private static final float[] FRAMES = new float[400_000];

	private static int stage;
	private static int wait;
	private static int run;
	private static boolean measuring;
	private static boolean hudPass;
	private static int frames;
	private static long lastFrame;
	private static long allocStart;
	private static long hudNs;
	private static long hudBytes;
	private static int hudCalls;
	private static Method hudRender;
	/** RemoteCosmetics' own table of who wears what (private there). */
	private static Map<UUID, Map<Cosmetic.Slot, Cosmetic>> WORN;
	private static double fps, low, p50Ms, kb, gcMs;
	private static long gcStart;
	private static final List<RemotePlayer> CROWD = new ArrayList<>();

	private static int env(String name, int fallback) {
		String v = System.getenv(name);
		return v == null || v.isBlank() ? fallback : Integer.parseInt(v.trim());
	}
	//?}

	@Override
	public void onInitializeClient() {
		//? if >=26.1 {
		if (System.getProperty("stellar.bench") == null) return;
		try {
			hudRender = StellarHud.class.getDeclaredMethod("render", GuiGraphicsExtractor.class, DeltaTracker.class);
			hudRender.setAccessible(true);
			var worn = RemoteCosmetics.class.getDeclaredField("WORN");
			worn.setAccessible(true);
			@SuppressWarnings("unchecked")
			Map<UUID, Map<Cosmetic.Slot, Cosmetic>> table = (Map<UUID, Map<Cosmetic.Slot, Cosmetic>>) worn.get(null);
			WORN = table;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			try {
				tick(mc);
			} catch (Throwable t) {
				log("FAILED at stage " + stage + ": " + t);
				t.printStackTrace();
				mc.stop();
			}
		});
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("stellar-gametest", "bench"), PerfBench::frame);
		//?}
	}

	//? if >=26.1 {
	private static void log(String text) {
		System.out.println("[BENCH] " + text);
	}

	private static void frame(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (stage >= 4 && mc.player != null) {
			// The view sweeps left and right all the time, so chunk culling and direction readouts work as in play.
			mc.player.setYRot(-45 + 35 * (float) Math.sin(System.nanoTime() / 1.2e9));
			mc.player.setXRot(20);
		}
		if (!measuring) return;
		long now = System.nanoTime();
		if (hudPass) {
			long bytes = THREADS.getCurrentThreadAllocatedBytes();
			long t = System.nanoTime();
			try {
				for (int i = 0; i < HUD_REPEATS; i++) hudRender.invoke(null, g, delta);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
			hudNs += System.nanoTime() - t;
			hudBytes += THREADS.getCurrentThreadAllocatedBytes() - bytes;
			hudCalls += HUD_REPEATS;
			return;
		}
		if (lastFrame == 0) allocStart = THREADS.getCurrentThreadAllocatedBytes();
		else if (frames < FRAMES.length) FRAMES[frames++] = (now - lastFrame) / 1_000_000f;
		lastFrame = now;
	}

	private static void tick(Minecraft mc) throws java.io.IOException {
		wait++;
		switch (stage) {
			case 0 -> {
				if (mc.gui.overlay() != null || mc.gui.screen() == null) {
					wait = 0;
					return;
				}
				if (wait < 40) return;
				mc.options.enableVsync().set(false);
				mc.options.framerateLimit().set(260);
				mc.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
				mc.options.renderDistance().set(12);
				mc.options.simulationDistance().set(6);
				mc.options.pauseOnLostFocus = false;
				mc.getWindow().setWindowed(1920, 1080);
				if (Files.isRegularFile(mc.gameDirectory.toPath().resolve("saves").resolve(WORLD).resolve("level.dat"))) {
					mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.gui.setScreen(new TitleScreen()));
				} else {
					LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true,
						WorldDataConfiguration.DEFAULT);
					mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(12345L, true, false),
						r -> r.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).value().createWorldDimensions(), new TitleScreen());
				}
				next();
			}
			case 1 -> {
				if (mc.player == null || mc.level == null || mc.gui.screen() != null) {
					if (wait > 3600) throw new IllegalStateException("the world didn't open");
					return;
				}
				for (String c : List.of("gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "time set noon", "weather clear",
					"kill @e[type=!player]", "fill -2 118 -2 20 118 20 minecraft:stone", "tp @p 0 121 0 -45 20", "setblock 0 120 0 minecraft:barrier")) command(mc, c);
				next();
			}
			case 2 -> {
				if (wait < 600) return; // chunks load and the JIT settles
				log("backend " + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + ", rd " + mc.options.renderDistance().get());
				next();
			}
			case 3 -> {
				if (run >= (ROUNDS + 1) * SCENARIOS.size()) {
					write(mc);
					stage = 6;
					wait = 0;
					return;
				}
				apply(mc, scenario());
				next();
			}
			case 4 -> {
				if (wait == WARMUP_TICKS / 2 && run < SCENARIOS.size()) {
					Screenshot.grab(mc.gameDirectory, "bench-" + scenario() + ".png", mc.gameRenderer.mainRenderTarget(), 1, m -> { });
				}
				if (wait == WARMUP_TICKS) {
					frames = 0;
					lastFrame = 0;
					hudPass = false;
					gcStart = gcMillis();
					measuring = true;
				}
				if (wait < WARMUP_TICKS + MEASURE_TICKS) return;
				measuring = false;
				double kbNow = (THREADS.getCurrentThreadAllocatedBytes() - allocStart) / 1024.0 / Math.max(1, frames);
				gcMs = gcMillis() - gcStart;
				score(kbNow);
				hudNs = hudBytes = 0;
				hudCalls = 0;
				hudPass = true;
				measuring = HUD_PASS_TICKS > 0;
				next();
			}
			case 5 -> {
				if (wait < HUD_PASS_TICKS) return;
				measuring = false;
				Sample s = new Sample(fps, low, p50Ms, kb, hudNs / 1000.0 / Math.max(1, hudCalls), hudBytes / 1024.0 / Math.max(1, hudCalls), gcMs);
				// Round 0 only warms up the JIT and the shader caches: it is never counted.
				int round = run / SCENARIOS.size();
				if (round > 0) RESULTS.computeIfAbsent(scenario(), k -> new ArrayList<>()).add(s);
				log(scenario() + " round " + round + ": " + s);
				run++;
				stage = 3;
				wait = 0;
			}
			case 6 -> {
				if (wait > 20) mc.stop();
			}
			default -> {
			}
		}
	}

	private static Scenario scenario() {
		return SCENARIOS.get(run % SCENARIOS.size());
	}

	private static void next() {
		stage++;
		wait = 0;
	}

	private static void command(Minecraft mc, String command) {
		var server = mc.getSingleplayerServer();
		server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command));
	}

	private static void apply(Minecraft mc, Scenario s) {
		Modules.all().forEach(Module::resetToDefaults);
		if (s == Scenario.OFF || s == Scenario.PLAYERS_OFF) Modules.all().forEach(m -> m.setEnabled(false));
		if (s == Scenario.HUD_ALL) for (HudModule m : StellarHud.MODULES) m.setEnabled(true);
		// Measured on a window that may not have focus, so its background limit must not kick in.
		Modules.BACKGROUND_FPS.setEnabled(false);
		if (s == Scenario.OFF || s == Scenario.PLAYERS_OFF) MinimapModule.instance().alwaysRecord.set(false);
		command(mc, "scoreboard objectives remove bench");
		command(mc, s == Scenario.SIDEBAR ? "gamemode survival @p" : "gamemode creative @p");
		if (s == Scenario.SIDEBAR) {
			command(mc, "scoreboard objectives add bench dummy {\"text\":\"BENCH SMP\",\"color\":\"gold\",\"bold\":true}");
			command(mc, "scoreboard objectives setdisplay sidebar bench");
			for (int i = 0; i < 14; i++) command(mc, "scoreboard players set Some_line_" + i + " bench " + (14 - i));
		}
		for (RemotePlayer p : CROWD) mc.level.removeEntity(p.getId(), Entity.RemovalReason.DISCARDED);
		CROWD.clear();
		WORN.clear();
		if (s == Scenario.PLAYERS || s == Scenario.PLAYERS_OFF) crowd(mc, s == Scenario.PLAYERS);
	}

	/** Forty players standing in front of the camera, only on this client (no server knows them). */
	private static void crowd(Minecraft mc, boolean dressed) {
		Map<Cosmetic.Slot, List<Cosmetic>> bySlot = new java.util.EnumMap<>(Cosmetic.Slot.class);
		for (Cosmetic c : Cosmetic.values()) bySlot.computeIfAbsent(c.slot, k -> new ArrayList<>()).add(c);
		for (int i = 0; i < 40; i++) {
			UUID id = new UUID(0x5354454cL, i);
			RemotePlayer p = new RemotePlayer(mc.level, new GameProfile(id, "Bench_" + i));
			p.setId(1_000_000 + i);
			p.snapTo(4 + i % 8 * 1.6, 119, 4 + i / 8 * 1.8, i * 37 % 360, 0);
			p.yBodyRot = p.yHeadRot = p.getYRot();
			mc.level.addEntity(p);
			CROWD.add(p);
			if (!dressed) continue;
			Map<Cosmetic.Slot, Cosmetic> worn = new java.util.EnumMap<>(Cosmetic.Slot.class);
			for (Cosmetic.Slot slot : List.of(Cosmetic.Slot.CAPE, Cosmetic.Slot.HAT, Cosmetic.Slot.BACK, Cosmetic.Slot.PET)) {
				List<Cosmetic> all = bySlot.get(slot);
				worn.put(slot, all.get(i % Math.min(12, all.size())));
			}
			WORN.put(id, worn);
		}
	}

	/** Milliseconds the game has spent paused or stalled for garbage collection so far. */
	private static long gcMillis() {
		long ms = 0;
		for (var gc : ManagementFactory.getGarbageCollectorMXBeans()) {
			// ZGC and G1's concurrent beans count work done beside the game, not pauses.
			if (gc.getName().contains("Cycles") || gc.getName().contains("Concurrent")) continue;
			ms += gc.getCollectionTime();
		}
		return ms;
	}

	private static void score(double kbPerFrame) {
		float[] sorted = Arrays.copyOf(FRAMES, frames);
		double total = 0;
		for (float f : sorted) total += f;
		Arrays.sort(sorted);
		int worst = Math.max(1, sorted.length / 100);
		double slow = 0;
		for (int i = Math.max(0, sorted.length - worst); i < sorted.length; i++) slow += sorted[i];
		p50Ms = sorted.length == 0 ? 0 : sorted[sorted.length / 2];
		fps = 1000 * sorted.length / total;
		low = 1000 / (slow / worst);
		kb = kbPerFrame;
	}

	private static double median(List<Sample> list, java.util.function.ToDoubleFunction<Sample> f) {
		double[] v = list.stream().mapToDouble(f).sorted().toArray();
		return v.length % 2 == 1 ? v[v.length / 2] : (v[v.length / 2 - 1] + v[v.length / 2]) / 2;
	}

	private static void write(Minecraft mc) throws java.io.IOException {
		StringBuilder out = new StringBuilder("{\n");
		out.append("  \"entitiesInView\": ").append(mc.level.getEntityCount()).append(",\n");
		int left = RESULTS.size();
		for (var e : RESULTS.entrySet()) {
			List<Sample> l = e.getValue();
			out.append(String.format(Locale.ROOT, "  \"%s\": {\"fps\": %.1f, \"low1\": %.1f, \"p50Ms\": %.3f, \"allocKbPerFrame\": %.1f, \"hudMicros\": %.2f, \"hudAllocKb\": %.2f, \"gcMs\": %.0f, \"fpsRounds\": \"%s\"}%s%n",
				e.getKey(), median(l, Sample::fps), median(l, Sample::low), median(l, Sample::p50Ms), median(l, Sample::kbPerFrame), median(l, Sample::hudUs),
				median(l, Sample::hudKb), median(l, Sample::gcMs), l.stream().map(s -> String.valueOf(Math.round(s.fps()))).toList(), --left > 0 ? "," : ""));
		}
		out.append("}\n");
		Path file = mc.gameDirectory.toPath().resolve("bench-result.json");
		Files.writeString(file, out);
		log("wrote " + file.toAbsolutePath() + "\n" + out);
	}
	//?}
}
