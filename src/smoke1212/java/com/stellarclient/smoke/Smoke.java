package com.stellarclient.smoke;

import com.mojang.blaze3d.platform.Window;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticModels;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The 1.21.2 smoke test: Fabric API for 1.21.2 has no client game test module, so this small mod drives the game
 * from the client tick instead. Each step does something, waits, and saves a screenshot to screenshots/. A step that
 * throws is logged ("[smoke] FAIL") and the test goes on; at the end it writes smoke-result.txt and quits.
 */
public final class Smoke implements ClientModInitializer {
	private static final Logger LOG = LoggerFactory.getLogger("stellar-smoke");

	private record Step(String name, Runnable action, BooleanSupplier ready, int waitTicks) {
	}

	private final List<Step> steps = new ArrayList<>();
	private final List<String> results = new ArrayList<>();
	private int index = -1;
	private int waited;
	private int totalTicks;
	private boolean acted;

	@Override
	public void onInitializeClient() {
		if (!Boolean.getBoolean("stellar.smoke")) return;
		Minecraft mc = Minecraft.getInstance();
		BooleanSupplier always = () -> true;
		BooleanSupplier inWorld = () -> mc.level != null && mc.player != null && mc.screen == null && mc.getOverlay() == null;

		step("title", () -> {
		}, () -> mc.getOverlay() == null && mc.screen != null, 200);
		step("title-vanilla", () -> mc.setScreen(new TitleScreen()), always, 40);
		step("menu", () -> mc.setScreen(new com.stellarclient.gui.StellarMenuScreen(null)), always, 40);
		step("multiplayer", () -> mc.setScreen(new net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen(new TitleScreen())), always, 40);
		step("options", () -> mc.setScreen(new net.minecraft.client.gui.screens.options.OptionsScreen(new TitleScreen(), mc.options)), always, 30);
		step("create-world", () -> {
			mc.setScreen(null);
			LevelSettings settings = new LevelSettings("stellar-smoke-" + System.currentTimeMillis(), GameType.CREATIVE, false,
				Difficulty.PEACEFUL, true, new GameRules(WorldDataConfiguration.DEFAULT.enabledFeatures()), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel(settings.levelName(), settings, new WorldOptions(1L, false, false),
				WorldPresets::createFlatWorldDimensions, new TitleScreen());
		}, inWorld, 100);
		step("hud", () -> {
			for (String id : List.of("cps", "coordinates", "keystrokes", "minimap", "armor_status", "potion_effects", "fps")) {
				Module m = Modules.byId(id);
				if (m != null) m.setEnabledQuietly(true);
			}
			mc.player.connection.sendCommand("time set noon");
			mc.player.connection.sendCommand("effect give @s minecraft:speed 600 1");
			mc.player.connection.sendCommand("item replace entity @s armor.chest with minecraft:diamond_chestplate");
			mc.player.connection.sendCommand("item replace entity @s weapon.mainhand with minecraft:diamond_sword");
			mc.player.connection.sendCommand("item replace entity @s weapon.offhand with minecraft:shield");
		}, always, 60);
		step("sky", () -> {
			mc.player.setXRot(-55);
			mc.player.connection.sendCommand("effect give @s minecraft:jump_boost 600 1");
		}, always, 80);
		step("look-down", () -> mc.player.setXRot(60), always, 40);
		step("chat", () -> {
			mc.player.setXRot(0);
			mc.gui.getChat().addMessage(Component.literal("Stellar smoke test: a chat line"));
			mc.setScreen(new ChatScreen(""));
		}, always, 30);
		step("pause", () -> mc.setScreen(new com.stellarclient.gui.StellarPauseScreen()), always, 40);
		step("hud-editor", () -> mc.setScreen(new com.stellarclient.gui.HudEditorScreen(null, null)), always, 40);
		step("inventory", () -> mc.setScreen(new InventoryScreen(mc.player)), always, 30);
		step("worldmap", () -> mc.setScreen(new com.stellarclient.map.WorldMapScreen()), always, 60);
		step("wardrobe", () -> mc.setScreen(new com.stellarclient.gui.WardrobeScreen(null)), always, 60);
		step("cosmetics-front", () -> {
			mc.setScreen(null);
			CosmeticModels.await();
			Wardrobe.clear();
			Wardrobe.toggle(Cosmetic.TOP_HAT);
			Wardrobe.toggle(Cosmetic.PUPPY);
			for (Cosmetic c : Cosmetic.values()) {
				if (c.slot.name().equals("CAPE")) {
					Wardrobe.toggle(c);
					break;
				}
			}
			mc.options.hideGui = true;
			mc.options.fov().set(50);
			Modules.FREELOOK.setEnabled(true);
			Modules.FREELOOK.viewForTest(true, 180, 10);
		}, always, 60);
		step("cosmetics-back", () -> Modules.FREELOOK.viewForTest(true, 0, 15), always, 30);
		step("cosmetics-side", () -> Modules.FREELOOK.viewForTest(true, 270, 10), always, 30);
		step("first-person", () -> {
			Modules.FREELOOK.viewForTest(false, 0, 0);
			mc.options.hideGui = false;
		}, always, 40);

		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private void step(String name, Runnable action, BooleanSupplier ready, int waitTicks) {
		steps.add(new Step(name, action, ready, waitTicks));
	}

	private void tick(Minecraft mc) {
		totalTicks++;
		if (totalTicks > 20 * 60 * 8) {
			finish(mc, "timed out at step " + (index < 0 ? "start" : steps.get(index).name()));
			return;
		}
		if (index >= steps.size()) return;
		if (index < 0) {
			index = 0;
			acted = false;
		}
		Step step = steps.get(index);
		if (!acted) {
			acted = true;
			waited = 0;
			try {
				step.action().run();
			} catch (Throwable t) {
				LOG.error("[smoke] FAIL {}: action threw", step.name(), t);
				results.add("FAIL " + step.name() + ": " + t);
				next(mc);
				return;
			}
		}
		boolean ready;
		try {
			ready = step.ready().getAsBoolean();
		} catch (Throwable t) {
			ready = false;
		}
		if (!ready) {
			if (++waited > 20 * 90) {
				LOG.error("[smoke] FAIL {}: never became ready (screen {})", step.name(), mc.screen);
				results.add("FAIL " + step.name() + ": never ready");
				next(mc);
			}
			return;
		}
		if (++waited < step.waitTicks()) return;
		String file = String.format("smoke-%02d-%s.png", index + 1, step.name());
		try {
			Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), message -> {
			});
			Window w = mc.getWindow();
			LOG.info("[smoke] OK {} (screen {}, {}x{})", step.name(), mc.screen == null ? "none" : mc.screen.getClass().getSimpleName(),
				w.getWidth(), w.getHeight());
			results.add("OK " + step.name() + " -> " + file);
		} catch (Throwable t) {
			LOG.error("[smoke] FAIL {}: screenshot", step.name(), t);
			results.add("FAIL " + step.name() + ": screenshot " + t);
		}
		next(mc);
	}

	private void next(Minecraft mc) {
		index++;
		acted = false;
		if (index >= steps.size()) finish(mc, "done");
	}

	private void finish(Minecraft mc, String how) {
		index = steps.size();
		results.add("END " + how);
		try {
			Files.write(new File(mc.gameDirectory, "smoke-result.txt").toPath(), results);
		} catch (IOException e) {
			LOG.error("[smoke] could not write the result", e);
		}
		LOG.info("[smoke] {}: {}", how, results);
		mc.stop();
	}
}
