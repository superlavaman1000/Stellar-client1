package com.stellarclient.gametest;

import net.fabricmc.api.ClientModInitializer;

/**
 * Minecraft 1.21-1.21.1 smoke test (docs/port/1.21.md). Fabric API for 1.21 has no client game test API, so the
 * game tests in this folder are left out of the 1.21 build and this walks through the main screens on client
 * ticks instead, saving screenshots (smoke121-*.png in the run folder's screenshots) and logging [SMOKE121] lines:
 * title screen, Stellar menu, a new flat world (HUD, a custom sky by day and night, avatar from the front, pause menu,
 * chat, inventory), then Practice (the Combat Hub is built from its data, kit 1 given). Then the game closes.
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
			mc.stop();
		}
	}

	private static void run(net.minecraft.client.Minecraft mc) {
		switch (step) {
			case 0 -> {
				if (mc.getOverlay() != null || mc.screen == null) { wait = 0; return; }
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
				com.stellarclient.cosmetics.Wardrobe.toggle(com.stellarclient.cosmetics.Cosmetic.AURORA_VEIL_SKY);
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
				if (wait < 30) return;
				shot(mc, "inventory");
				mc.setScreen(null);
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
				log("done");
				next();
			}
			case 14 -> {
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
