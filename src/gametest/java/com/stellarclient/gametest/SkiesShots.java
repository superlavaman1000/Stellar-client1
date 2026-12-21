package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.cosmetics.sky.SkyIcons;
import com.stellarclient.cosmetics.sky.SkyRender;
import com.stellarclient.cosmetics.sky.Skies;
import com.stellarclient.module.Modules;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * STELLAR_GAMETEST_ONLY=skies: every custom sky from a hilltop at noon, at dusk and at midnight (moving skies twice,
 * a moment apart), one in the rain, with Custom skies turned off, and in the End; their store and wardrobe cards;
 * then the wheel crown before and after hits. Ends by exporting the shop pictures. Pictures are skies-*.png.
 * STELLAR_SKIES=a,b picks some skies (ids, lower case).
 */
final class SkiesShots {
	private SkiesShots() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("weather clear");
		server.runCommand("fill -6 120 -6 6 120 6 minecraft:grass_block");
		server.runCommand("tp @a 0 121 0 180 -20");
		ctx.runOnClient(mc -> {
			com.stellarclient.cosmetics.CosmeticModels.await();
			mc.options.fov().set(70);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Wardrobe.clear();
		});
		ctx.waitTicks(40);
		String only = System.getenv("STELLAR_SKIES");
		java.util.List<String> picked = only == null || only.isBlank() ? null : java.util.Arrays.asList(only.toLowerCase().split(","));
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot != Cosmetic.Slot.SKY) continue;
			String id = c.name().toLowerCase();
			if (picked != null && picked.stream().noneMatch(id::startsWith)) continue;
			wear(ctx, c);
			var art = Skies.art(c);
			float yaw = 180 + art.pictureAzimuth() * 360;
			float pitch = -(float) Math.toDegrees(art.picturePitch()) + 8;
			look(ctx, yaw, pitch);
			ctx.runOnClient(mc -> SkyRender.testTime = art.pictureTime());
			time(ctx, server, "6000");
			snap(ctx, "skies-" + id + "-day");
			time(ctx, server, "12700");
			snap(ctx, "skies-" + id + "-dusk");
			time(ctx, server, "18000");
			snap(ctx, "skies-" + id + "-night");
			if (art.animated()) {
				ctx.runOnClient(mc -> SkyRender.testTime = art.pictureTime() + 1.5f);
				ctx.waitTicks(2);
				snap(ctx, "skies-" + id + "-night-later");
			}
			// straight up
			look(ctx, yaw, -80);
			snap(ctx, "skies-" + id + "-night-up");
			ctx.runOnClient(mc -> SkyRender.testTime = Float.NaN);
		}
		if (picked == null) {
			wear(ctx, Cosmetic.AURORA_VEIL_SKY);
			look(ctx, 180, -20);
			// with Custom skies off: vanilla's sky (and vanilla's fog colour)
			time(ctx, server, "6000");
			ctx.runOnClient(mc -> Modules.COSMETICS.customSkies.set(false));
			ctx.waitTicks(4);
			snap(ctx, "skies-off");
			ctx.runOnClient(mc -> Modules.COSMETICS.customSkies.set(true));
			ctx.waitTicks(4);
			snap(ctx, "skies-on");
			// rain greys the sky as it does vanilla's
			time(ctx, server, "18000");
			server.runCommand("weather rain");
			ctx.waitTicks(120);
			snap(ctx, "skies-rain");
			server.runCommand("weather clear");
			// the End keeps its own sky (creative: no fall damage landing there)
			server.runCommand("gamemode creative @a");
			server.runCommand("execute in minecraft:the_end run tp @a 100 80 0 180 -20");
			ctx.waitTicks(100);
			snap(ctx, "skies-end");
			server.runCommand("execute in minecraft:overworld run tp @a 0 121 0 180 -20");
			ctx.waitTicks(60);
		}
		// the store and the wardrobe
		for (Cosmetic c : new Cosmetic[] {Cosmetic.AURORA_VEIL_SKY, Cosmetic.PETAL_DUSK_SKY}) {
			cards(ctx, c);
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
			ctx.waitTicks(12);
			ctx.takeScreenshot("skies-shop-" + c.name().toLowerCase());
			ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot));
			ctx.waitTicks(4);
			ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
			ctx.waitTicks(12);
			ctx.takeScreenshot("skies-wardrobe-" + c.name().toLowerCase());
		}
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
		crown(ctx, world);
		if (picked == null) {
			int exported = ctx.computeOnClient(mc -> {
				try {
					return com.stellarclient.cosmetics.CosmeticIcons.export(java.nio.file.Path.of("../../shop-export"));
				} catch (Exception ex) {
					throw new RuntimeException(ex);
				}
			});
			if (exported != Cosmetic.values().length) throw new AssertionError("Exported " + exported + " shop pictures");
		}
		ctx.runOnClient(mc -> {
			Modules.FREELOOK.viewForTest(false, 0, 0);
			Wardrobe.clear();
			mc.options.fov().set(55);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(2);
	}

	/** The wheel crown from the front, still, then turning after each of two hits and settled after them. */
	private static void crown(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		time(ctx, server, "6000");
		server.runCommand("gamemode survival @a");
		server.runCommand("effect give @a minecraft:regeneration infinite 4 true");
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			Wardrobe.toggle(Cosmetic.WHEEL_CROWN);
			mc.player.setYRot(180);
			mc.player.setXRot(0);
			mc.player.xRotO = 0;
			mc.player.setYHeadRot(180);
			mc.player.setYBodyRot(180);
			mc.player.yBodyRotO = 180;
			Modules.FREELOOK.viewForTest(true, 20, 14);
		});
		ctx.waitTicks(20);
		ctx.takeScreenshot(TestScreenshotOptions.of("skies-crown-0-still").withSize(960, 720));
		for (int hit = 1; hit <= 2; hit++) {
			server.runCommand("damage @p 1");
			ctx.waitFor(mc -> mc.player.hurtTime > 0, 100);
			ctx.waitTicks(2);
			ctx.takeScreenshot(TestScreenshotOptions.of("skies-crown-" + hit + "-turning").withSize(960, 720));
			ctx.waitTicks(16);
			ctx.takeScreenshot(TestScreenshotOptions.of("skies-crown-" + hit + "-settled").withSize(960, 720));
		}
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, 200, 20));
		ctx.waitTicks(5);
		ctx.takeScreenshot(TestScreenshotOptions.of("skies-crown-back").withSize(960, 720));
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, 90, 10));
		ctx.waitTicks(5);
		ctx.takeScreenshot(TestScreenshotOptions.of("skies-crown-side").withSize(960, 720));
		cards(ctx, Cosmetic.WHEEL_CROWN);
		ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(Cosmetic.WHEEL_CROWN));
		ctx.waitTicks(12);
		ctx.takeScreenshot("skies-shop-wheel_crown");
		ctx.setScreen(() -> null);
		server.runCommand("effect clear @a");
		server.runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(false, 0, 0));
		ctx.waitTicks(4);
	}

	/** Wears just this sky and waits until it's painted. */
	private static void wear(ClientGameTestContext ctx, Cosmetic c) {
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			Wardrobe.toggle(c);
		});
		ctx.waitFor(mc -> SkyRender.showing(), 1200);
	}

	/** Waits for a sky's (or anything's) card picture. */
	private static void cards(ClientGameTestContext ctx, Cosmetic c) {
		if (c.slot != Cosmetic.Slot.SKY) return;
		ctx.waitFor(mc -> SkyIcons.card(c) != null && SkyIcons.stage(c) != null, 1200);
	}

	private static void look(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			mc.player.setYRot(yaw);
			mc.player.setYHeadRot(yaw);
			mc.player.setXRot(pitch);
		});
		ctx.waitTicks(3);
	}

	private static void time(ClientGameTestContext ctx, net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext server, String t) {
		server.runCommand("time set " + t);
		ctx.waitTicks(4);
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 720));
	}
}
//?}
