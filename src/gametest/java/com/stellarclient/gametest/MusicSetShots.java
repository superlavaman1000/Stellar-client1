package com.stellarclient.gametest;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * STELLAR_GAMETEST_ONLY=musicset: the music set on your player. The boombox pet, the boombox pack, the halo
 * and the piano wings from several sides (the pack and wings also over a cape, a chestplate and an elytra);
 * the two day-cycle capes from behind at eight moments through their day; the store and wardrobe cards; then
 * the shop pictures and launcher models are exported. Pictures are music-*.png.
 */
final class MusicSetShots {
	private MusicSetShots() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("fill -12 95 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 120 12 minecraft:air");
		ctx.runOnClient(mc -> {
			com.stellarclient.cosmetics.CosmeticModels.await();
			mc.options.fov().set(30);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(true);
		});
		ctx.waitTicks(40);
		Cosmetic[] worn = {Cosmetic.BOOMBOX, Cosmetic.BOOMBOX_PACK, Cosmetic.SHEET_MUSIC_HALO, Cosmetic.PIANO_WINGS};
		float[][] views = {{20, 12}, {75, 8}, {270, 10}, {160, 14}, {200, 30}, {335, 40}};
		String[] names = {"front", "frontleft", "side", "back", "backhigh", "above"};
		for (Cosmetic c : worn) {
			stand(ctx, world, "", c);
			String base = "music-" + c.name().toLowerCase() + "-";
			for (int i = 0; i < views.length; i++) {
				view(ctx, views[i][0], views[i][1]);
				snap(ctx, base + names[i]);
			}
			// a moment later, for the moving parts
			ctx.waitTicks(7);
			snap(ctx, base + names[names.length - 1] + "-later");
		}
		for (Cosmetic c : new Cosmetic[] {Cosmetic.BOOMBOX_PACK, Cosmetic.PIANO_WINGS}) {
			String base = "music-" + c.name().toLowerCase() + "-";
			stand(ctx, world, "", c, Cosmetic.KOI);
			view(ctx, 160, 14);
			snap(ctx, base + "cape-back");
			view(ctx, 270, 10);
			snap(ctx, base + "cape-side");
			stand(ctx, world, "armor", c);
			view(ctx, 20, 12);
			snap(ctx, base + "armor-front");
			view(ctx, 160, 14);
			snap(ctx, base + "armor-back");
			stand(ctx, world, "elytra", c);
			view(ctx, 160, 14);
			snap(ctx, base + "elytra-back");
		}
		// The day-cycle capes: eight moments, six seconds apart, through one 48-second day.
		for (Cosmetic c : new Cosmetic[] {Cosmetic.CITY_SKYLINE, Cosmetic.OCEAN_HORIZON}) {
			stand(ctx, world, "", c);
			view(ctx, 180, 8);
			for (int i = 0; i < 8; i++) {
				snap(ctx, "music-" + c.name().toLowerCase() + "-" + i);
				ctx.waitTicks(120);
			}
			view(ctx, 215, 14);
			snap(ctx, "music-" + c.name().toLowerCase() + "-side");
		}
		for (Cosmetic c : new Cosmetic[] {Cosmetic.BOOMBOX, Cosmetic.BOOMBOX_PACK, Cosmetic.CITY_SKYLINE, Cosmetic.SHEET_MUSIC_HALO, Cosmetic.PIANO_WINGS}) {
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
			ctx.waitTicks(12);
			ctx.takeScreenshot("music-shop-" + c.name().toLowerCase());
			ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot));
			ctx.waitTicks(4);
			ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
			ctx.waitTicks(12);
			ctx.takeScreenshot("music-wardrobe-" + c.name().toLowerCase());
		}
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
		int exported = ctx.computeOnClient(mc -> {
			try {
				return com.stellarclient.cosmetics.CosmeticIcons.export(java.nio.file.Path.of("../../shop-export"));
			} catch (Exception ex) {
				throw new RuntimeException(ex);
			}
		});
		if (exported != Cosmetic.values().length) throw new AssertionError("Exported " + exported + " shop pictures");
		ctx.runOnClient(mc -> {
			Modules.FREELOOK.viewForTest(false, 0, 0);
			Wardrobe.clear();
			mc.options.fov().set(55);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		server.runCommand("clear @a");
		ctx.waitTicks(2);
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(960, 720));
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, yaw, pitch));
		ctx.waitTicks(5);
	}

	private static void stand(ClientGameTestContext ctx, TestSingleplayerContext world, String gear, Cosmetic... wear) {
		var server = world.getServer();
		server.runCommand("clear @a");
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			for (Cosmetic c : wear) Wardrobe.toggle(c);
		});
		if (gear.equals("armor")) {
			server.runCommand("item replace entity @a armor.head with minecraft:iron_helmet");
			server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		}
		if (gear.equals("elytra")) server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
		server.runCommand("tp @a 0 100 0 180 0");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(180);
			mc.player.setYHeadRot(180);
			mc.player.setYBodyRot(180);
			mc.player.yBodyRotO = 180;
		});
		ctx.waitTicks(4);
	}
}
