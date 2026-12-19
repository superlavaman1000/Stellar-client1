package com.stellarclient.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * STELLAR_GAMETEST_ONLY=wearables: every hat, face item, scarf, back item and tail on your player from the
 * front, the side and the back, then the awkward cases (armour, sneaking, running, swimming, an elytra, a cape
 * underneath, everything at once) and the store and wardrobe. STELLAR_WEAR=a,b picks items by id (lower case)
 * or the sections "each", "cases", "screens"; the shop pictures and launcher models are exported at the end.
 */
final class WearablesTests {
	private static final Cosmetic.Slot[] SLOTS = {Cosmetic.Slot.HAT, Cosmetic.Slot.FACE, Cosmetic.Slot.NECK, Cosmetic.Slot.BACK, Cosmetic.Slot.TAIL};

	private WearablesTests() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("fill -12 95 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 120 12 minecraft:air");
		server.runCommand("tp @a 0 100 0 180 0");
		ctx.runOnClient(mc -> {
			com.stellarclient.cosmetics.CosmeticModels.await();
			mc.options.fov().set(30);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(true);
		});
		ctx.waitTicks(40);
		String only = System.getenv("STELLAR_WEAR");
		Set<String> pick = only == null ? null : Set.of(only.split(","));
		List<Cosmetic> items = new ArrayList<>();
		for (Cosmetic c : Cosmetic.values()) for (Cosmetic.Slot s : SLOTS) if (c.slot == s) items.add(c);
		for (Cosmetic c : items) {
			if (pick != null && !pick.contains("each") && !pick.contains(c.name().toLowerCase())) continue;
			stand(ctx, world, "", c);
			String base = "wear-" + c.slot.name().toLowerCase() + "-" + c.name().toLowerCase() + "-";
			boolean head = c.slot == Cosmetic.Slot.HAT || c.slot == Cosmetic.Slot.FACE;
			view(ctx, head ? 335 : 20, 12);
			snap(ctx, base + "front");
			view(ctx, 270, 10);
			snap(ctx, base + "side");
			view(ctx, head ? 200 : 160, 14);
			snap(ctx, base + "back");
		}
		if (pick == null || pick.contains("cases")) cases(ctx, world);
		if (pick == null || pick.contains("screens")) screens(ctx);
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
			Modules.COSMETICS.hideHatsUnderHelmets.set(true);
			Wardrobe.clear();
			mc.options.fov().set(55);
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		server.runCommand("clear @a");
		ctx.waitTicks(2);
	}

	private static void cases(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		Cosmetic[][] outfits = {
			{Cosmetic.PIRATE_TRICORN, Cosmetic.EYE_PATCH, Cosmetic.BANDANA, Cosmetic.GREATSWORD, Cosmetic.DEVIL_TAIL},
			{Cosmetic.COWBOY_HAT, Cosmetic.SUNGLASSES, Cosmetic.WANDERER_SCARF, Cosmetic.GUITAR, Cosmetic.FOX_TAIL},
			{Cosmetic.ASTRONAUT_HELMET, Cosmetic.STELLAR_VISOR, Cosmetic.STELLAR_SCARF, Cosmetic.FAIRY_LANTERN, Cosmetic.DRAGON_TAIL},
			{Cosmetic.MUSHROOM_CAP, Cosmetic.ONI_MASK, Cosmetic.WINTER_SCARF, Cosmetic.EXPLORER_PACK, Cosmetic.CAT_TAIL},
			{Cosmetic.PROPELLER_CAP, Cosmetic.GAS_MASK, Cosmetic.WANDERER_SCARF, Cosmetic.QUIVER, Cosmetic.FOX_TAIL},
			{Cosmetic.FLOWER_CROWN, Cosmetic.PLAGUE_MASK, Cosmetic.STELLAR_SCARF, Cosmetic.FAIRY_LANTERN, Cosmetic.CAT_TAIL},
			{Cosmetic.CHEF_HAT, Cosmetic.MONOCLE, Cosmetic.BANDANA, Cosmetic.EXPLORER_PACK, Cosmetic.DRAGON_TAIL},
			{Cosmetic.TRAFFIC_CONE, Cosmetic.SUNGLASSES, Cosmetic.WINTER_SCARF, Cosmetic.QUIVER, Cosmetic.DEVIL_TAIL},
		};
		for (int i = 0; i < outfits.length; i++) {
			String n = "wearcase-" + i + "-";
			Cosmetic[] o = outfits[i];
			// everything at once, plain
			stand(ctx, world, "", o);
			view(ctx, 20, 12);
			snap(ctx, n + "all-front");
			view(ctx, 160, 14);
			snap(ctx, n + "all-back");
			// full armour (hats and face wear shown over the helmet)
			stand(ctx, world, "armor", o);
			view(ctx, 20, 12);
			snap(ctx, n + "armor-front");
			view(ctx, 270, 10);
			snap(ctx, n + "armor-side");
			view(ctx, 160, 14);
			snap(ctx, n + "armor-back");
			if (i >= 4) continue;
			// over a cape
			Cosmetic[] caped = java.util.Arrays.copyOf(o, o.length + 1);
			caped[o.length] = Cosmetic.KOI;
			stand(ctx, world, "", caped);
			view(ctx, 160, 14);
			snap(ctx, n + "cape-back");
			view(ctx, 270, 10);
			snap(ctx, n + "cape-side");
			// sneaking
			stand(ctx, world, "", o);
			ctx.getInput().holdKey(InputConstants.KEY_LSHIFT);
			ctx.waitTicks(8);
			view(ctx, 270, 12);
			snap(ctx, n + "sneak-side");
			view(ctx, 150, 16);
			snap(ctx, n + "sneak-back");
			ctx.getInput().releaseKey(InputConstants.KEY_LSHIFT);
			// running, then just after stopping
			stand(ctx, world, "", caped);
			view(ctx, 250, 10);
			ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
			ctx.getInput().holdKey(InputConstants.KEY_W);
			ctx.waitTicks(14);
			snap(ctx, n + "run-1");
			ctx.waitTicks(4);
			snap(ctx, n + "run-2");
			ctx.getInput().releaseKey(InputConstants.KEY_W);
			ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
			ctx.waitTicks(3);
			snap(ctx, n + "run-stop");
			stand(ctx, world, "", o);
			view(ctx, 250, 10);
			ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
			ctx.getInput().holdKey(InputConstants.KEY_W);
			ctx.waitTicks(14);
			snap(ctx, n + "run-nocape");
			ctx.getInput().releaseKey(InputConstants.KEY_W);
			ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
			// an elytra folded on the back, then gliding
			stand(ctx, world, "elytra", o);
			view(ctx, 160, 14);
			snap(ctx, n + "elytra-back");
			view(ctx, 270, 10);
			snap(ctx, n + "elytra-side");
			server.runCommand("gamemode creative @a");
			server.runCommand("tp @a 0 200 0 180 20");
			ctx.waitTicks(8);
			server.runOnServer(srv -> srv.getPlayerList().getPlayers().forEach(p -> p.startFallFlying()));
			ctx.waitTicks(12);
			view(ctx, 260, 20);
			snap(ctx, n + "glide-side");
			view(ctx, 180, 40);
			snap(ctx, n + "glide-behind");
			server.runCommand("tp @a 0 100 0 180 0");
			ctx.waitTicks(4);
			// swimming
			stand(ctx, world, "", o);
			server.runCommand("fill -12 95 -40 12 101 12 minecraft:water");
			server.runCommand("tp @a 0 97 0 180 0");
			ctx.waitTicks(6);
			view(ctx, 250, 25);
			ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
			ctx.getInput().holdKey(InputConstants.KEY_W);
			ctx.waitTicks(25);
			snap(ctx, n + "swim-side");
			view(ctx, 180, 45);
			snap(ctx, n + "swim-behind");
			ctx.getInput().releaseKey(InputConstants.KEY_W);
			ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
			server.runCommand("fill -12 95 -40 12 101 12 minecraft:air");
			server.runCommand("fill -12 95 -40 12 99 12 minecraft:smooth_stone");
		}
	}

	private static void screens(ClientGameTestContext ctx) {
		for (Cosmetic c : new Cosmetic[] {Cosmetic.ONI_MASK, Cosmetic.STELLAR_SCARF, Cosmetic.FOX_TAIL, Cosmetic.PIRATE_TRICORN, Cosmetic.FAIRY_LANTERN}) {
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
			ctx.waitTicks(12);
			ctx.takeScreenshot("wearscreen-shop-" + c.name().toLowerCase());
			ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot));
			ctx.waitTicks(4);
			ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
			ctx.waitTicks(12);
			ctx.takeScreenshot("wearscreen-wardrobe-" + c.name().toLowerCase());
		}
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(960, 720));
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, yaw, pitch));
		ctx.waitTicks(5);
	}

	/** Stands the player at the origin facing north wearing these, in the given gear ("armor", "elytra" or ""). */
	private static void stand(ClientGameTestContext ctx, TestSingleplayerContext world, String gear, Cosmetic... wear) {
		var server = world.getServer();
		server.runCommand("clear @a");
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			for (Cosmetic c : wear) Wardrobe.toggle(c);
			Modules.COSMETICS.hideHatsUnderHelmets.set(false);
		});
		if (gear.equals("armor")) {
			server.runCommand("item replace entity @a armor.head with minecraft:iron_helmet");
			server.runCommand("item replace entity @a armor.chest with minecraft:diamond_chestplate");
			server.runCommand("item replace entity @a armor.legs with minecraft:iron_leggings");
			server.runCommand("item replace entity @a armor.feet with minecraft:iron_boots");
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
