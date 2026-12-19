package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.module.Modules;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * STELLAR_GAMETEST_ONLY=looks: the four-colour themes (menu and Customize page), developer-mode unlocks in the
 * wardrobe and store, Locator Heads with a mannequin, and the PvP Styles item icons (screenshots looks-*).
 */
final class LooksShots {
	private LooksShots() {
	}

	static void run(ClientGameTestContext ctx) {
		ctx.getInput().resizeWindow(1280, 720);
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(2);
				mc.resizeGui();
			});
			ctx.waitTicks(40);
			themes(ctx);
			devUnlock(ctx);
			pvpIcons(ctx);
			locator(ctx, world);
			ctx.runOnClient(StellarClientGameTest::resetAll);
		}
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(0);
			mc.resizeGui();
		});
	}

	private static void themes(ClientGameTestContext ctx) {
		for (String scheme : new String[] {"Midnight Red", "Arctic Blue", "Phantom Purple", "Emerald", "Monochrome"}) {
			String tag = scheme.toLowerCase(java.util.Locale.ROOT).replace(' ', '-');
			ctx.runOnClient(mc -> Modules.CUSTOMIZE.scheme.set(scheme));
			ctx.waitTicks(3); // the scheme's accent theme follows on the next tick
			shot(ctx, "looks-theme-" + tag + "-menu", () -> new StellarMenuScreen(null));
			shot(ctx, "looks-theme-" + tag + "-page", () -> new StellarMenuScreen(Modules.CUSTOMIZE));
		}
		ctx.runOnClient(mc -> {
			Modules.CUSTOMIZE.scheme.set("Stellar Dark");
			Modules.SETTINGS.theme.set("Nebula");
		});
		ctx.waitTicks(3);
	}

	private static void devUnlock(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> System.setProperty("stellar.dev", "true"));
		shot(ctx, "looks-dev-wardrobe-capes", () -> new com.stellarclient.gui.WardrobeScreen(null).slot(Cosmetic.Slot.CAPE).spin(165));
		shot(ctx, "looks-dev-shop", () -> new com.stellarclient.gui.ShopScreen(null));
		ctx.runOnClient(mc -> {
			boolean all = true;
			for (Cosmetic c : Cosmetic.values()) all &= com.stellarclient.cosmetics.Stardust.owns(c);
			System.clearProperty("stellar.dev");
			boolean earnedLocked = false;
			for (Cosmetic c : Cosmetic.values()) if (c.earned != null && !com.stellarclient.cosmetics.Stardust.owns(c)) earnedLocked = true;
			if (!all) throw new AssertionError("developer mode: not every cosmetic is owned");
			if (!earnedLocked) throw new AssertionError("without developer mode an earned cosmetic should be locked");
		});
	}

	private static void pvpIcons(ClientGameTestContext ctx) {
		shot(ctx, "looks-pvp-list", () -> new com.stellarclient.pvpstyles.PvpStylesScreen(null));
		shot(ctx, "looks-pvp-nethpot", () -> new com.stellarclient.pvpstyles.PvpStylesScreen(null).show("nethpot"));
	}

	private static void locator(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode survival @a");
		server.runCommand("fill -30 99 -30 30 99 30 minecraft:grass_block");
		server.runCommand("fill -20 100 -20 20 115 20 minecraft:air");
		server.runCommand("tp @a 0 100 0 180 0");
		// Two mannequins that send waypoints: one ahead and level, one off to the side and above (an up arrow).
		server.runCommand("summon minecraft:mannequin 3 100 -14 {Tags:[\"lh\"]}");
		server.runCommand("summon minecraft:mannequin -9 106 -12 {Tags:[\"lh\"],NoGravity:1b}");
		server.runCommand("attribute @e[tag=lh,limit=1,sort=nearest] minecraft:waypoint_transmit_range base set 1000");
		server.runCommand("execute as @e[tag=lh] run attribute @s minecraft:waypoint_transmit_range base set 1000");
		ctx.waitTicks(60);
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> Modules.LOCATOR_HEADS.enabled = false);
		ctx.waitTicks(5);
		ctx.takeScreenshot("looks-locator-dots");
		ctx.runOnClient(mc -> Modules.LOCATOR_HEADS.enabled = true);
		ctx.waitTicks(5);
		ctx.takeScreenshot("looks-locator-heads");
		ctx.runOnClient(mc -> Modules.LOCATOR_HEADS.enabled = false);
	}

	private static void shot(ClientGameTestContext ctx, String name, java.util.function.Supplier<net.minecraft.client.gui.screens.Screen> open) {
		ctx.setScreen(open);
		ctx.getInput().setCursorPos(1, 1);
		for (int i = 0; i < 14; i++) {
			ctx.runOnClient(mc -> {
				try {
					Thread.sleep(50);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
			ctx.waitTicks(1);
		}
		ctx.takeScreenshot(name);
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}
}
//?}
