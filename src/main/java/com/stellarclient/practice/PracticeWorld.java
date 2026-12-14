package com.stellarclient.practice;

import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * The Stellar Practice world: a superflat world kept just for practice, so kits never touch a survival inventory.
 * Created the first time you practice, then reopened.
 */
public final class PracticeWorld {
	public static final String LEVEL_ID = "stellar-practice";
	public static final String LEVEL_NAME = "Stellar Practice";

	/** Start a match as soon as the practice world has loaded. */
	private static boolean pendingStart;

	private PracticeWorld() {
	}

	public static boolean inPracticeWorld(Minecraft mc) {
		MinecraftServer server = mc.getSingleplayerServer();
		return server != null && mc.player != null && LEVEL_NAME.equals(server.getWorldData().getLevelName());
	}

	/** Opens (or creates) the practice world and starts a match there. */
	public static void open(Minecraft mc) {
		pendingStart = true;
		if (inPracticeWorld(mc)) {
			start(mc);
			return;
		}
		if (mc.level != null) mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
		TitleScreen title = new TitleScreen();
		if (mc.getLevelSource().levelExists(LEVEL_ID)) {
			mc.createWorldOpenFlows().openWorld(LEVEL_ID, () -> mc.gui.setScreen(title));
		} else {
			LevelSettings settings = new LevelSettings(LEVEL_NAME, GameType.ADVENTURE,
				new LevelSettings.DifficultySettings(Difficulty.NORMAL, false, false), true, WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel(LEVEL_ID, settings, new WorldOptions(0L, false, false),
				registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), title);
		}
	}

	/** Starts a match in the world you're in now. */
	public static void start(Minecraft mc) {
		pendingStart = false;
		MinecraftServer server = mc.getSingleplayerServer();
		if (server == null || mc.player == null) return;
		PracticeModule m = Modules.PRACTICE;
		PracticeMatch.Options options = new PracticeMatch.Options(PracticeKit.byName(m.kit.get()), PracticeArena.byName(m.arena.get()),
			BotDifficulty.byName(m.difficulty.get()), m.infiniteTotems.get(), m.autoRestart.get());
		var id = mc.player.getUUID();
		server.execute(() -> PracticeMatch.start(server, id, options));
	}

	public static void stop(Minecraft mc) {
		pendingStart = false;
		MinecraftServer server = mc.getSingleplayerServer();
		if (server != null) server.execute(() -> PracticeMatch.stop(server));
	}

	static void tick(Minecraft mc) {
		if (pendingStart && inPracticeWorld(mc) && mc.player.tickCount > 40) start(mc);
	}
}
