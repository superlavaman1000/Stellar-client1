package com.stellarclient.smoke;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.stellarclient.chat.ChatMacros;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticModels;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.ShieldColorsModule;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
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
			mc.options.pauseOnLostFocus = false; // another window (a second test) may take the focus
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
			mc.options.fov().set(70);
			Wardrobe.clear();
			mc.player.connection.sendCommand("gamemode survival");
			mc.player.connection.sendCommand("item replace entity @s hotbar.0 with minecraft:shield");
			mc.player.getInventory().selected = 1;
		}, always, 40);
		step("shield-ready", () -> check("shield ready", ownTint(mc), "ff00ff00"), always, 5);
		step("shield-disabled", () -> {
			mc.player.getCooldowns().addCooldown(mc.player.getOffhandItem(), 100000);
			check("shield disabled", ownTint(mc), "ffff0000");
		}, always, 10);
		step("shield-disabled-grey-third-person", () -> {
			Modules.SHIELD_COLORS.grey.set(true);
			mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
		}, always, 10);
		step("shield-banner-ready", () -> {
			Modules.SHIELD_COLORS.grey.set(false);
			mc.player.getCooldowns().removeCooldown(mc.player.getCooldowns().getCooldownGroup(mc.player.getOffhandItem()));
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.player.connection.sendCommand("item replace entity @s weapon.offhand with minecraft:shield[minecraft:base_color=blue,"
				+ "minecraft:banner_patterns=[{pattern:\"minecraft:stripe_center\",color:\"white\"}]]");
		}, always, 30);
		step("shield-banner-third-person", () -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT), always, 10);
		step("shield-skin-third-person", () -> {
			Modules.SHIELD_COLORS.setEnabled(false);
			mc.player.connection.sendCommand("item replace entity @s weapon.offhand with minecraft:shield");
			Wardrobe.toggle(Cosmetic.STELLAR_SHIELD);
		}, always, 30);
		step("shield-skin", () -> mc.options.setCameraType(CameraType.FIRST_PERSON), always, 20);
		step("zoom", () -> {
			Wardrobe.clear();
			Modules.SHIELD_COLORS.setEnabled(true);
			Modules.ABILITY_KEYS.setEnabled(true);
			Modules.ABILITY_KEYS.keys.set(new ArrayList<>()); // an earlier run's are saved
			for (String mod : List.of("None", "Ctrl")) {
				var k = Modules.ABILITY_KEYS.keys.add();
				k.setKey(R);
				k.modifier = mod;
				k.setText("/say with " + mod);
			}
			sent = ChatMacros.sentCount();
			press(ZOOM);
		}, always, 20);
		step("ability-key", () -> {
			check("zoom on C", Math.round(Modules.ZOOM.current()), 4L);
			KeyMapping.set(ZOOM, false);
			press(R);
		}, always, 20);
		step("ability-key-ctrl", () -> {
			KeyMapping.set(R, false);
			check("ability R", ChatMacros.sentCount() - sent + " " + ChatMacros.lastSent(), "1 /say with None");
			KeyMapping.set(CTRL, true);
			check("sprint still on Ctrl", mc.options.keySprint.isDown(), true);
		}, always, 10);
		step("ability-key-ctrl-press", () -> press(R), always, 20);
		step("keybinds", () -> {
			KeyMapping.set(R, false);
			KeyMapping.set(CTRL, false);
			check("ability Ctrl + R", ChatMacros.sentCount() - sent + " " + ChatMacros.lastSent(), "2 /say with Ctrl");
			Modules.ABILITY_KEYS.setEnabled(false);
			mc.setScreen(new com.stellarclient.movement.KeybindsScreen(null));
		}, always, 40);
		// A dialog covers the text under it.
		step("dialog", () -> {
			com.stellarclient.config.Profiles.saveCurrent("Bedwars");
			com.stellarclient.config.Profiles.saveCurrent("Practice");
			var screen = new com.stellarclient.gui.ProfilesScreen(null);
			mc.setScreen(screen);
			screen.confirmDeleteForTest("Bedwars");
		}, always, 40);
		// The quality of life modules.
		step("qol-start", () -> {
			mc.setScreen(null);
			for (String id : new String[] {"look_at", "item_pickups", "sky_clock"}) com.stellarclient.module.Modules.byId(id).setEnabled(true);
			com.stellarclient.module.Modules.byId("keystrokes").setEnabledQuietly(false);
			for (String c : new String[] {"gamemode survival", "clear @s", "time set noon", "execute at @s run tp @s ~ ~ ~ 180 0", "execute at @s run setblock ~ ~1 ~-2 minecraft:diamond_ore"}) mc.player.connection.sendCommand(c);
		}, always, 25);
		step("qol-give", () -> {
			mc.player.connection.sendCommand("give @s minecraft:iron_pickaxe");
			mc.player.connection.sendCommand("give @s minecraft:dirt 5");
		}, always, 25);
		step("qol-look-at", () -> {
			check("Look At", ((com.stellarclient.qol.LookAtModule) com.stellarclient.module.Modules.byId("look_at")).textForTest(mc).get(0), "Diamond Ore");
			check("Item Pickups", ((com.stellarclient.qol.ItemPickupsModule) com.stellarclient.module.Modules.byId("item_pickups")).textForTest().contains("+5 Dirt"), true);
			var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
			sword.set(net.minecraft.core.component.DataComponents.REPAIR_COST, 7);
			check("anvil line", net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc, sword).stream().anyMatch(l -> l.getString().equals("Anvil: +7 levels from earlier work")), true);
		}, always, 25);
		step("qol-night", () -> {
			mc.player.connection.sendCommand("execute at @s run setblock ~ ~1 ~-2 minecraft:air");
			mc.player.connection.sendCommand("execute at @s run tp @s ~ ~ ~ 180 35");
			mc.player.connection.sendCommand("time set midnight");
			com.stellarclient.module.Modules.LIGHT_OVERLAY.setEnabled(true);
		}, always, 70);
		step("qol-light", () -> {
			check("light overlay", com.stellarclient.module.Modules.LIGHT_OVERLAY.countForTest()[0] > 100, true);
		}, always, 25);
		step("qol-walk", () -> {
			com.stellarclient.module.Modules.LIGHT_OVERLAY.setEnabled(false);
			mc.player.connection.sendCommand("time set noon");
			com.stellarclient.module.Modules.AUTO_WALK.bind().setKey(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
			walkFrom = mc.player.getZ();
			net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
		}, always, 25);
		step("qol-walked", () -> {
			check("auto walk", walkFrom - mc.player.getZ() > 2, true);
			net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
			float before = org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN);
			for (int i = 0; i < 12; i++) com.stellarclient.module.Modules.BACKGROUND_VOLUME.step(mc, 0.2f);
			float quiet = org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN);
			for (int i = 0; i < 12; i++) com.stellarclient.module.Modules.BACKGROUND_VOLUME.step(mc, 1);
			check("background volume", Math.abs(quiet - before * 0.2f) < 0.01f && Math.abs(org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN) - before) < 0.01f, true);
			com.stellarclient.module.Modules.AUTO_WALK.bind().setKey(com.mojang.blaze3d.platform.InputConstants.UNKNOWN);
			mc.player.connection.sendCommand("gamemode creative");
		}, always, 25);
		step("qol-end", () -> {
			check("auto walk stopped", com.stellarclient.module.Modules.AUTO_WALK.walking(), false);
			for (String id : new String[] {"look_at", "item_pickups", "sky_clock"}) com.stellarclient.module.Modules.byId(id).setEnabled(false);
		}, always, 25);
		// The practice hub, and a mace duel: the bot's falls count, or it never lands a smash.
		step("hub", () -> {
			mc.setScreen(null);
			com.stellarclient.practice.PracticeWorld.open(mc);
		}, () -> mc.player != null && mc.level != null && mc.screen == null && com.stellarclient.practice.PracticeWorld.inPracticeWorld(mc), 100);
		step("hub-started", () -> {
		}, always, 200);
		step("duel", () -> {
			mc.player.connection.sendCommand("duel mace");
			var server = mc.getSingleplayerServer();
			server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "effect give @a minecraft:resistance infinite 4"));
		}, always, 100);
		step("mace-smash", () -> {
		}, () -> {
			String duel = com.stellarclient.practice.dojo.OrbitHub.duelState(mc.getSingleplayerServer());
			if (waited % 100 == 0) LOG.info("[smoke] {}", duel);
			return duel.contains("smash:");
		}, 1);

		ClientTickEvents.END_CLIENT_TICK.register(this::tick);
	}

	private static final InputConstants.Key ZOOM = InputConstants.getKey("key.keyboard.c"), R = InputConstants.getKey("key.keyboard.r"),
		CTRL = InputConstants.getKey("key.keyboard.left.control");
	private int sent;
	private double walkFrom;

	private static void press(InputConstants.Key key) {
		KeyMapping.set(key, true);
		KeyMapping.click(key);
	}

	private static void check(String what, Object got, Object want) {
		if (!want.equals(got)) throw new IllegalStateException(what + ": " + got + ", wanted " + want);
		LOG.info("[smoke] ok {}: {}", what, got);
	}

	private static String ownTint(Minecraft mc) {
		ShieldColorsModule.beginHand(mc.player.getOffhandItem());
		int t = Modules.SHIELD_COLORS.tint();
		ShieldColorsModule.endHand();
		return Integer.toHexString(t);
	}

	private void step(String name, Runnable action, BooleanSupplier ready, int waitTicks) {
		steps.add(new Step(name, action, ready, waitTicks));
	}

	private void tick(Minecraft mc) {
		totalTicks++;
		if (totalTicks > 20 * 60 * 14) {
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
			if (++waited > 20 * 240) {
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
		// A failed step fails the Gradle task.
		if (!how.equals("done") || results.stream().anyMatch(r -> r.startsWith("FAIL"))) {
			Runtime.getRuntime().addShutdownHook(new Thread(() -> Runtime.getRuntime().halt(1)));
		}
		mc.stop();
	}
}
