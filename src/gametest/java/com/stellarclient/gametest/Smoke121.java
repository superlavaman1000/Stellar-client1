package com.stellarclient.gametest;

import net.fabricmc.api.ClientModInitializer;

/**
 * Minecraft 1.21-1.21.1 smoke test (docs/port/1.21.md). Fabric API for 1.21 has no client game test API, so the
 * game tests in this folder are left out of the 1.21 build and this walks through the main screens on client
 * ticks instead, saving screenshots (smoke121-*.png in the run folder's screenshots) and logging [SMOKE121] lines:
 * title screen, Stellar menu, a new flat world (HUD, a custom sky by day and night, avatar from the front, pause menu,
 * chat, inventory), Shield Colors, a shield skin, Zoom, Ability Keys and the Keybinds page, then Practice (the Combat Hub is built from its data, kit 1 given). Then the game closes.
 * On every other version this is an empty client entrypoint.
 */
public class Smoke121 implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		//? if <1.21.2 {
		/*if (System.getProperty("fabric.client.gametest") == null) return; // only in the game test run
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(Smoke121::tick);
		*///?}
	}

	//? if <1.21.2 {
	/*private static int step, wait, skyAt;
	private static final String WORLD = "smoke121-" + System.currentTimeMillis();

	private static void log(String text) {
		System.out.println("[SMOKE121] " + text);
	}

	private static void shot(net.minecraft.client.Minecraft mc, String name) {
		net.minecraft.client.Screenshot.grab(mc.gameDirectory, "smoke121-" + name + ".png", mc.getMainRenderTarget(), msg -> {});
		log("screenshot " + name + " (screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()) + ")");
	}

	private static void time(net.minecraft.client.Minecraft mc, long t) {
		var server = mc.getSingleplayerServer();
		server.execute(() -> server.getAllLevels().forEach(level -> level.setDayTime(t)));
	}

	private static final com.mojang.blaze3d.platform.InputConstants.Key ZOOM = com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.c"),
		R = com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.r"), CTRL = com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.left.control");
	private static int part, sent;
	private static double walkFrom;

	private static void cmd(net.minecraft.client.Minecraft mc, String command) {
		mc.player.connection.sendCommand(command);
	}

	private static void check(String what, Object got, Object want) {
		if (!want.equals(got)) throw new IllegalStateException(what + ": " + got + ", wanted " + want);
		log("ok " + what + ": " + got);
	}

	private static String ownTint(net.minecraft.client.Minecraft mc) {
		com.stellarclient.pvp.ShieldColorsModule.beginHand(mc.player.getOffhandItem());
		int t = com.stellarclient.module.Modules.SHIELD_COLORS.tint();
		com.stellarclient.pvp.ShieldColorsModule.endHand();
		return Integer.toHexString(t);
	}

	// Features that need no screen. Each part does something, and the next one looks at it 20 ticks later.
	private static boolean features(net.minecraft.client.Minecraft mc) {
		if (wait < 20) return false;
		wait = 0;
		var colors = com.stellarclient.module.Modules.SHIELD_COLORS;
		var keys = com.stellarclient.module.Modules.ABILITY_KEYS;
		switch (part++) {
			case 0 -> {
				cmd(mc, "gamemode survival");
				cmd(mc, "item replace entity @s weapon.offhand with minecraft:shield");
				cmd(mc, "item replace entity @s hotbar.0 with minecraft:shield");
				mc.player.getInventory().selected = 1;
			}
			case 1 -> {
				check("shield ready", ownTint(mc), "ff00ff00");
				shot(mc, "shield-ready");
				mc.player.getCooldowns().addCooldown(mc.player.getOffhandItem(), 100000);
			}
			case 2 -> {
				check("shield disabled", ownTint(mc), "ffff0000");
				shot(mc, "shield-disabled");
				colors.grey.set(true);
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
			}
			case 3 -> {
				shot(mc, "shield-disabled-grey-third-person");
				colors.grey.set(false);
				mc.player.getCooldowns().removeCooldown(net.minecraft.world.item.Items.SHIELD);
				mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
				cmd(mc, "item replace entity @s weapon.offhand with minecraft:shield[minecraft:base_color=blue,minecraft:banner_patterns=[{pattern:\"minecraft:stripe_center\",color:\"white\"}]]");
			}
			case 4 -> {
				shot(mc, "shield-banner-ready");
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
			}
			case 5 -> {
				shot(mc, "shield-banner-third-person");
				colors.setEnabled(false);
				cmd(mc, "item replace entity @s weapon.offhand with minecraft:shield");
				com.stellarclient.cosmetics.Wardrobe.toggle(com.stellarclient.cosmetics.Cosmetic.STELLAR_SHIELD);
			}
			case 6 -> {
				shot(mc, "shield-skin-third-person");
				mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
			}
			case 7 -> {
				shot(mc, "shield-skin");
				com.stellarclient.cosmetics.Wardrobe.clear();
				colors.setEnabled(true);
				keys.setEnabled(true);
				for (String mod : new String[] {"None", "Ctrl"}) {
					var k = keys.keys.add();
					k.setKey(R);
					k.modifier = mod;
					k.setText("/say with " + mod);
				}
				sent = com.stellarclient.chat.ChatMacros.sentCount();
				net.minecraft.client.KeyMapping.set(ZOOM, true);
				net.minecraft.client.KeyMapping.click(ZOOM);
			}
			case 8 -> {
				check("zoom on C", Math.round(com.stellarclient.module.Modules.ZOOM.current()), 4L);
				shot(mc, "zoom");
				net.minecraft.client.KeyMapping.set(ZOOM, false);
				net.minecraft.client.KeyMapping.set(R, true);
				net.minecraft.client.KeyMapping.click(R);
			}
			case 9 -> {
				net.minecraft.client.KeyMapping.set(R, false);
				check("ability R", com.stellarclient.chat.ChatMacros.sentCount() - sent + " " + com.stellarclient.chat.ChatMacros.lastSent(), "1 /say with None");
				net.minecraft.client.KeyMapping.set(CTRL, true);
			}
			case 10 -> {
				check("sprint still on Ctrl", mc.options.keySprint.isDown(), true);
				net.minecraft.client.KeyMapping.set(R, true);
				net.minecraft.client.KeyMapping.click(R);
			}
			case 11 -> {
				net.minecraft.client.KeyMapping.set(R, false);
				net.minecraft.client.KeyMapping.set(CTRL, false);
				check("ability Ctrl + R", com.stellarclient.chat.ChatMacros.sentCount() - sent + " " + com.stellarclient.chat.ChatMacros.lastSent(), "2 /say with Ctrl");
				keys.setEnabled(false);
				cmd(mc, "gamemode creative");
				mc.setScreen(new com.stellarclient.movement.KeybindsScreen(null));
			}
			case 12 -> {
				shot(mc, "keybinds");
				// A dialog covers the text under it.
				com.stellarclient.config.Profiles.saveCurrent("Bedwars");
				com.stellarclient.config.Profiles.saveCurrent("Practice");
				var screen = new com.stellarclient.gui.ProfilesScreen(null);
				mc.setScreen(screen);
				screen.confirmDeleteForTest("Bedwars");
			}
			case 13 -> {
				shot(mc, "dialog");
				mc.setScreen(null);
				for (String id : new String[] {"look_at", "item_pickups", "sky_clock"}) com.stellarclient.module.Modules.byId(id).setEnabled(true);
				com.stellarclient.module.Modules.byId("keystrokes").setEnabledQuietly(false);
				for (String c : new String[] {"gamemode survival", "clear @s", "time set noon", "execute at @s run tp @s ~ ~ ~ 180 0", "execute at @s run setblock ~ ~1 ~-2 minecraft:diamond_ore"}) cmd(mc, c);
			}
			case 14 -> {
				cmd(mc, "give @s minecraft:iron_pickaxe");
				cmd(mc, "give @s minecraft:dirt 5");
			}
			case 15 -> {
				check("Look At", ((com.stellarclient.qol.LookAtModule) com.stellarclient.module.Modules.byId("look_at")).textForTest(mc).get(0), "Diamond Ore");
				check("Item Pickups", ((com.stellarclient.qol.ItemPickupsModule) com.stellarclient.module.Modules.byId("item_pickups")).textForTest().contains("+5 Dirt"), true);
				var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD);
				sword.set(net.minecraft.core.component.DataComponents.REPAIR_COST, 7);
				check("anvil line", net.minecraft.client.gui.screens.Screen.getTooltipFromItem(mc, sword).stream().anyMatch(l -> l.getString().equals("Anvil: +7 levels from earlier work")), true);
				shot(mc, "qol-look-at");
			}
			case 16 -> {
				cmd(mc, "execute at @s run setblock ~ ~1 ~-2 minecraft:air");
				cmd(mc, "execute at @s run tp @s ~ ~ ~ 180 35");
				cmd(mc, "time set midnight");
				com.stellarclient.module.Modules.LIGHT_OVERLAY.setEnabled(true);
			}
			case 17 -> {
			}
			case 18 -> {
			}
			case 19 -> {
				check("light overlay", com.stellarclient.module.Modules.LIGHT_OVERLAY.countForTest()[0] > 100, true);
				shot(mc, "qol-light");
			}
			case 20 -> {
				com.stellarclient.module.Modules.LIGHT_OVERLAY.setEnabled(false);
				cmd(mc, "time set noon");
				com.stellarclient.module.Modules.AUTO_WALK.bind().setKey(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
				walkFrom = mc.player.getZ();
				net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
			}
			case 21 -> {
				check("auto walk", walkFrom - mc.player.getZ() > 2, true);
				net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.getKey("key.keyboard.g"));
				float before = org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN);
				for (int i = 0; i < 12; i++) com.stellarclient.module.Modules.BACKGROUND_VOLUME.step(mc, 0.2f);
				float quiet = org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN);
				for (int i = 0; i < 12; i++) com.stellarclient.module.Modules.BACKGROUND_VOLUME.step(mc, 1);
				check("background volume", Math.abs(quiet - before * 0.2f) < 0.01f && Math.abs(org.lwjgl.openal.AL10.alGetListenerf(org.lwjgl.openal.AL10.AL_GAIN) - before) < 0.01f, true);
				cmd(mc, "gamemode creative");
			}
			case 22 -> {
				check("auto walk stopped", com.stellarclient.module.Modules.AUTO_WALK.walking(), false);
				com.stellarclient.module.Modules.AUTO_WALK.bind().setKey(com.mojang.blaze3d.platform.InputConstants.UNKNOWN);
				for (String id : new String[] {"look_at", "item_pickups", "sky_clock"}) com.stellarclient.module.Modules.byId(id).setEnabled(false);
				return true;
			}
		}
		return false;
	}

	private static void next() {
		step++;
		wait = 0;
	}

	private static void tick(net.minecraft.client.Minecraft mc) {
		wait++;
		try {
			run(mc);
		} catch (Throwable t) {
			log("FAILED at step " + step + ": " + t);
			t.printStackTrace();
			System.out.flush();
			Runtime.getRuntime().halt(1); // so the run counts as failed
		}
	}

	private static void run(net.minecraft.client.Minecraft mc) {
		switch (step) {
			case 0 -> {
				if (mc.getOverlay() != null || mc.screen == null) { wait = 0; return; }
				mc.options.pauseOnLostFocus = false; // another window (a second test) may take the focus
				if (wait < 60) return;
				shot(mc, "title");
				next();
			}
			case 1 -> {
				mc.setScreen(new com.stellarclient.gui.StellarMenuScreen(null));
				next();
			}
			case 2 -> {
				if (wait < 40) return;
				shot(mc, "menu");
				next();
			}
			case 3 -> {
				mc.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
				var settings = new net.minecraft.world.level.LevelSettings(WORLD, net.minecraft.world.level.GameType.CREATIVE, false,
					net.minecraft.world.Difficulty.PEACEFUL, true, new net.minecraft.world.level.GameRules(),
					net.minecraft.world.level.WorldDataConfiguration.DEFAULT);
				mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new net.minecraft.world.level.levelgen.WorldOptions(0L, false, false),
					registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET)
						.getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions(),
					new net.minecraft.client.gui.screens.TitleScreen());
				log("creating world " + WORLD);
				next();
			}
			case 4 -> {
				if (mc.player == null || mc.level == null || mc.screen != null) { if (wait > 2400) throw new IllegalStateException("world didn't open"); return; }
				if (wait < 100) return;
				log("in world");
				shot(mc, "world");
				// a custom sky (drawn inline in renderSky on 1.21), by day and by night
				com.stellarclient.cosmetics.Wardrobe.clear();
				com.stellarclient.cosmetics.Wardrobe.toggle(com.stellarclient.cosmetics.Cosmetic.BOREALIS_SKY);
				mc.player.setXRot(-20);
				skyAt = -1;
				next();
			}
			case 5 -> {
				if (skyAt < 0) {
					if (!com.stellarclient.cosmetics.sky.SkyRender.showing()) { if (wait > 1200) throw new IllegalStateException("the sky wasn't painted"); return; }
					skyAt = wait;
					time(mc, 6000);
					return;
				}
				if (wait == skyAt + 30) {
					shot(mc, "sky-day");
					time(mc, 18000);
				}
				if (wait < skyAt + 60) return;
				shot(mc, "sky-night");
				com.stellarclient.cosmetics.Wardrobe.clear();
				time(mc, 6000);
				mc.player.setXRot(0);
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
				next();
			}
			case 6 -> {
				if (wait < 40) return;
				shot(mc, "avatar");
				mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
				mc.pauseGame(false);
				next();
			}
			case 7 -> {
				if (wait < 40) return;
				shot(mc, "pause");
				mc.setScreen(new net.minecraft.client.gui.screens.ChatScreen("Stellar on 1.21"));
				next();
			}
			case 8 -> {
				if (wait < 30) return;
				shot(mc, "chat");
				mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
				next();
			}
			case 9 -> {
				if (part == 0) {
					if (wait < 30) return;
					shot(mc, "inventory");
					mc.setScreen(null);
				}
				if (!features(mc)) return;
				log("opening Practice");
				com.stellarclient.practice.PracticeWorld.open(mc);
				next();
			}
			case 10 -> {
				boolean in = mc.player != null && mc.level != null && com.stellarclient.practice.PracticeWorld.inPracticeWorld(mc);
				if (wait % 200 == 0) log("waiting for the hub (" + wait + " ticks, screen "
					+ (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()) + ")");
				if (wait == 600) shot(mc, "hub-building");
				if (!in || mc.screen != null) { if (wait > 12000) throw new IllegalStateException("the hub didn't open"); return; }
				if (wait < 100) return;
				log("in the hub");
				next();
			}
			case 11 -> {
				if (wait < 100) return;
				shot(mc, "hub");
				mc.player.connection.sendCommand("kit 1");
				next();
			}
			case 12 -> {
				if (wait < 60) return;
				shot(mc, "hub-kit1");
				mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
				next();
			}
			case 13 -> {
				if (wait < 30) return;
				shot(mc, "hub-inventory");
				mc.setScreen(null);
				mc.player.connection.sendCommand("duel mace");
				var server = mc.getSingleplayerServer();
				server.execute(() -> server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "effect give @a minecraft:resistance infinite 4"));
				next();
			}
			case 14 -> {
				// The bot's falls count, or it never lands a smash.
				String duel = com.stellarclient.practice.dojo.OrbitHub.duelState(mc.getSingleplayerServer());
				if (wait % 100 == 0) log(duel);
				if (!duel.contains("smash:")) { if (wait > 20 * 120) throw new IllegalStateException("the mace bot never smashed: " + duel); return; }
				log("mace smash: " + duel);
				shot(mc, "duel-mace");
				log("done");
				next();
			}
			case 15 -> {
				if (wait < 20) return;
				mc.stop();
				next();
			}
			default -> {
			}
		}
	}
	*///?}
}
