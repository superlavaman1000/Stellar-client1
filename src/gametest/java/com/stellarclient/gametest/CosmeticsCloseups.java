package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.world.entity.animal.parrot.Parrot;

/**
 * Close-ups of shoulder pets and hats for STELLAR_GAMETEST_ONLY=cosmetics with STELLAR_CLOSEUPS=a,b (or "all"):
 * a zoomed-in camera from several sides, armour, a real parrot on the shoulder, sneaking, running, swimming
 * and gliding, and a strip of frames through the idle animation.
 */
final class CosmeticsCloseups {
	private CosmeticsCloseups() {
	}

	private record Scene(Cosmetic[] wear, String gear, String action) {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world, String which) {
		Map<String, Scene> scenes = new LinkedHashMap<>();
		scenes.put("parrot", new Scene(new Cosmetic[] {Cosmetic.PARROT}, "", "anim"));
		scenes.put("capy", new Scene(new Cosmetic[] {Cosmetic.SLEEPY_CAPYBARA}, "", "anim"));
		scenes.put("lizard", new Scene(new Cosmetic[] {Cosmetic.LIZARD}, "", "anim"));
		scenes.put("lizard-helmet", new Scene(new Cosmetic[] {Cosmetic.LIZARD}, "helmet", ""));
		scenes.put("parrot-armor", new Scene(new Cosmetic[] {Cosmetic.PARROT, Cosmetic.KOI, Cosmetic.ANGEL_WINGS}, "chest", ""));
		scenes.put("capy-back", new Scene(new Cosmetic[] {Cosmetic.SLEEPY_CAPYBARA, Cosmetic.RED_TIDE, Cosmetic.JETPACK, Cosmetic.TOP_HAT}, "", ""));
		scenes.put("parrot-dragon", new Scene(new Cosmetic[] {Cosmetic.PARROT, Cosmetic.NEBULA, Cosmetic.DRAGON_WINGS, Cosmetic.LIZARD}, "", ""));
		scenes.put("capy-wings", new Scene(new Cosmetic[] {Cosmetic.SLEEPY_CAPYBARA, Cosmetic.GOLDEN_HOUR, Cosmetic.BUTTERFLY_WINGS, Cosmetic.CAT_EARS}, "", ""));
		scenes.put("parrot-vanilla", new Scene(new Cosmetic[] {Cosmetic.PARROT}, "vparrot", ""));
		scenes.put("capy-vanilla2", new Scene(new Cosmetic[] {Cosmetic.SLEEPY_CAPYBARA}, "vparrot2", ""));
		scenes.put("parrot-sneak", new Scene(new Cosmetic[] {Cosmetic.PARROT, Cosmetic.EMBER_MOON}, "", "sneak"));
		scenes.put("capy-sneak", new Scene(new Cosmetic[] {Cosmetic.SLEEPY_CAPYBARA}, "chest", "sneak"));
		scenes.put("parrot-run", new Scene(new Cosmetic[] {Cosmetic.PARROT, Cosmetic.EMBER_MOON}, "", "run"));
		scenes.put("capy-run", new Scene(new Cosmetic[] {Cosmetic.SLEEPY_CAPYBARA, Cosmetic.RED_TIDE}, "", "run"));
		scenes.put("parrot-swim", new Scene(new Cosmetic[] {Cosmetic.PARROT}, "", "swim"));
		scenes.put("capy-swim", new Scene(new Cosmetic[] {Cosmetic.SLEEPY_CAPYBARA}, "", "swim"));
		scenes.put("parrot-glide", new Scene(new Cosmetic[] {Cosmetic.PARROT, Cosmetic.LIZARD}, "elytra", "glide"));
		scenes.put("capy-glide", new Scene(new Cosmetic[] {Cosmetic.SLEEPY_CAPYBARA}, "elytra", "glide"));
		Set<String> pick = "all".equals(which) ? scenes.keySet() : Set.of(which.split(","));
		ctx.runOnClient(mc -> mc.options.fov().set(30));
		for (var e : scenes.entrySet()) {
			if (!pick.contains(e.getKey())) continue;
			shoot(ctx, world, e.getKey(), e.getValue());
		}
		if (pick.contains("screens")) {
			// The new items in the store and the wardrobe.
			for (Cosmetic c : new Cosmetic[] {Cosmetic.PARROT, Cosmetic.SLEEPY_CAPYBARA, Cosmetic.LIZARD}) {
				ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
				ctx.waitTicks(10);
				ctx.takeScreenshot("cu-shop-" + c.name().toLowerCase());
				ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot).spin(c.slot == Cosmetic.Slot.HAT ? 200 : 150));
				ctx.waitTicks(4);
				ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
				ctx.waitTicks(10);
				ctx.takeScreenshot("cu-wardrobe-" + c.name().toLowerCase());
			}
			ctx.setScreen(() -> null);
			ctx.waitTicks(4);
		}
		if (pick.contains("allbacks")) {
			// Every back item over a cape.
			for (Cosmetic c : Cosmetic.values()) {
				if (c.slot != Cosmetic.Slot.BACK) continue;
				shoot(ctx, world, "cape-" + c.name().toLowerCase(), new Scene(new Cosmetic[] {c, Cosmetic.KOI}, "", "brief"));
			}
		}
		if (pick.contains("allhats")) {
			// Every hat over an iron helmet (with hats shown under helmets), front three-quarter and back.
			ctx.runOnClient(mc -> Modules.COSMETICS.hideHatsUnderHelmets.set(false));
			for (Cosmetic c : Cosmetic.values()) {
				if (c.slot != Cosmetic.Slot.HAT) continue;
				shoot(ctx, world, "helmet-" + c.name().toLowerCase(), new Scene(new Cosmetic[] {c}, "helmet", "brief"));
			}
			ctx.runOnClient(mc -> Modules.COSMETICS.hideHatsUnderHelmets.set(true));
		}
		ctx.runOnClient(mc -> {
			mc.options.fov().set(55);
			Modules.COSMETICS.hideHatsUnderHelmets.set(true);
		});
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 960));
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, yaw, pitch));
		ctx.waitTicks(6);
	}

	private static void shoot(ClientGameTestContext ctx, TestSingleplayerContext world, String name, Scene s) {
		var server = world.getServer();
		server.runCommand("clear @a");
		server.runCommand("fill -12 95 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 120 12 minecraft:air");
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			for (Cosmetic c : s.wear) Wardrobe.toggle(c);
			GameTestCompat.shoulderParrot(mc.player, true, Optional.empty());
			GameTestCompat.shoulderParrot(mc.player, false, Optional.empty());
		});
		if (s.gear.contains("helmet")) {
			ctx.runOnClient(mc -> Modules.COSMETICS.hideHatsUnderHelmets.set(false));
			server.runCommand("item replace entity @a armor.head with minecraft:iron_helmet");
		}
		if (s.gear.contains("chest")) server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
		if (s.gear.contains("elytra")) server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
		server.runCommand("tp @a 0 100 0 180 0");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(180);
			mc.player.setYHeadRot(180);
			mc.player.setYBodyRot(180);
			mc.player.yBodyRotO = 180;
			if (s.gear.contains("vparrot")) GameTestCompat.shoulderParrot(mc.player, true, Optional.of(Parrot.Variant.RED_BLUE));
			if (s.gear.contains("vparrot2")) GameTestCompat.shoulderParrot(mc.player, false, Optional.of(Parrot.Variant.BLUE));
		});
		ctx.waitTicks(4);
		String base = "cu-" + name + "-";
		switch (s.action) {
			case "sneak" -> {
				ctx.getInput().holdKey(InputConstants.KEY_LSHIFT);
				ctx.waitTicks(8);
				view(ctx, 270, 12);
				snap(ctx, base + "side");
				view(ctx, 215, 18);
				snap(ctx, base + "three-quarter");
				view(ctx, 330, 10);
				snap(ctx, base + "front");
				ctx.getInput().releaseKey(InputConstants.KEY_LSHIFT);
			}
			case "run" -> {
				view(ctx, 250, 10);
				ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
				ctx.getInput().holdKey(InputConstants.KEY_W);
				ctx.waitTicks(12);
				snap(ctx, base + "1");
				ctx.waitTicks(3);
				snap(ctx, base + "2");
				view(ctx, 140, 15);
				snap(ctx, base + "3");
				ctx.getInput().releaseKey(InputConstants.KEY_W);
				ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
				ctx.waitTicks(4);
			}
			case "swim" -> {
				server.runCommand("fill -12 95 -40 12 101 12 minecraft:water");
				server.runCommand("tp @a 0 97 0 180 0");
				ctx.waitTicks(6);
				view(ctx, 250, 25);
				ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
				ctx.getInput().holdKey(InputConstants.KEY_W);
				ctx.waitTicks(25);
				snap(ctx, base + "side");
				view(ctx, 180, 45);
				snap(ctx, base + "behind");
				view(ctx, 300, 20);
				snap(ctx, base + "front");
				ctx.getInput().releaseKey(InputConstants.KEY_W);
				ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
				server.runCommand("fill -12 95 -40 12 101 12 minecraft:air");
				server.runCommand("fill -12 95 -40 12 99 12 minecraft:smooth_stone");
			}
			case "glide" -> {
				server.runCommand("gamemode creative @a");
				server.runCommand("tp @a 0 200 0 180 20");
				ctx.waitTicks(8);
				server.runOnServer(srv -> srv.getPlayerList().getPlayers().forEach(p -> p.startFallFlying()));
				ctx.waitTicks(12);
				view(ctx, 260, 20);
				snap(ctx, base + "side");
				view(ctx, 180, 40);
				snap(ctx, base + "behind");
				view(ctx, 330, 15);
				snap(ctx, base + "front");
				server.runCommand("tp @a 0 100 0 180 0");
				ctx.waitTicks(4);
			}
			case "brief" -> {
				view(ctx, 330, 14);
				snap(ctx, base + "front-left");
				view(ctx, 200, 20);
				snap(ctx, base + "back");
			}
			default -> {
				String[] views = {"back", "left", "front", "three-quarter", "front-left", "top", "right"};
				float[][] angles = {{180, 18}, {270, 8}, {0, 10}, {225, 22}, {320, 14}, {180, 70}, {90, 10}};
				for (int i = 0; i < views.length; i++) {
					view(ctx, angles[i][0], angles[i][1]);
					snap(ctx, base + views[i]);
				}
				if (s.action.equals("anim")) {
					// Frames through the idle loop, three-quarter from the front-left.
					view(ctx, 315, 14);
					for (int f = 0; f < 12; f++) {
						snap(ctx, base + "anim" + (f < 10 ? "0" : "") + f);
						ctx.waitTicks(20);
					}
				}
			}
		}
		server.runCommand("clear @a");
	}
}
//?}
