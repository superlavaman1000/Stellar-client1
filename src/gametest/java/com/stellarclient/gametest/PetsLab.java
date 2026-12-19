package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticModels;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.module.Modules;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * The pets and companions for STELLAR_GAMETEST_ONLY=pets (STELLAR_PETS=a,b picks some by enum name, lower
 * case): each one worn and photographed close up from the front-left and from behind; the ones that follow
 * on their own are also shot while you run, just after you stop, after a quick turn, up a step, and in first
 * person (where nothing of them may be in the way). Then the store and wardrobe cards, and the launcher export.
 */
final class PetsLab {
	private PetsLab() {
	}

	static final Cosmetic[] PETS = {
		Cosmetic.SCOUT_DRONE, Cosmetic.WISP, Cosmetic.SPELLBOOK, Cosmetic.POCKET_MOON, Cosmetic.BABY_JELLYFISH, Cosmetic.LANTERN_SPIRIT, Cosmetic.TINY_UFO,
		Cosmetic.AXOLOTL, Cosmetic.RED_PANDA, Cosmetic.FRUIT_BAT, Cosmetic.CROW,
		Cosmetic.MALLARD, Cosmetic.MINI_GOLEM, Cosmetic.PUPPY, Cosmetic.TURTLE,
		Cosmetic.POND_FROG, Cosmetic.NEST_CHICK, Cosmetic.GARDEN_SNAIL, Cosmetic.SLEEPY_CAT,
		Cosmetic.GINGERBREAD, Cosmetic.BOOMBOX,
	};

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 960));
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, yaw, pitch));
		ctx.waitTicks(5);
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("fill -12 95 -60 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -60 12 120 12 minecraft:air");
		// a step up and a slab, on the running track
		server.runCommand("fill -3 100 -14 3 100 -22 minecraft:polished_andesite");
		server.runCommand("fill -3 100 -12 3 100 -13 minecraft:smooth_stone_slab");
		ctx.runOnClient(mc -> {
			CosmeticModels.await();
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(true);
		});
		String only = System.getenv("STELLAR_PETS");
		Set<String> pick = only == null ? null : Set.of(only.split(","));
		for (Cosmetic c : PETS) {
			String id = c.name().toLowerCase();
			if (pick != null && !pick.contains(id)) continue;
			Model model = ctx.computeOnClient(mc -> CosmeticModels.get(c));
			if (model == null) throw new AssertionError("No model for " + c);
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(c);
				mc.options.fov().set(c.slot == Cosmetic.Slot.HAT || model.shoulder != null ? 30 : 42);
			});
			server.runCommand("tp @a 0 100 0 180 0");
			ctx.waitTicks(3);
			ctx.runOnClient(mc -> {
				mc.player.setYRot(180);
				mc.player.setYHeadRot(180);
				mc.player.setYBodyRot(180);
				mc.player.yBodyRotO = 180;
			});
			ctx.waitTicks(24);
			view(ctx, 325, 14);
			snap(ctx, "pet-" + id + "-front");
			view(ctx, 200, 20);
			snap(ctx, "pet-" + id + "-back");
			if (c == Cosmetic.GINGERBREAD) {
				// the sculpted one: more angles, and the wave (it waves at ticks 60 to 110 of its loop)
				view(ctx, 345, 4);
				snap(ctx, "pet-" + id + "-face");
				view(ctx, 290, 8);
				snap(ctx, "pet-" + id + "-side");
				view(ctx, 20, 30);
				snap(ctx, "pet-" + id + "-above");
			}
			if (model.follow == null) continue;
			// Running away past the camera, over a slab and a full step, then stopping.
			ctx.runOnClient(mc -> mc.options.fov().set(55));
			view(ctx, 250, 12);
			ctx.getInput().holdKey(InputConstants.KEY_LCONTROL);
			ctx.getInput().holdKey(InputConstants.KEY_W);
			ctx.waitTicks(14);
			snap(ctx, "pet-" + id + "-run1");
			ctx.getInput().holdKey(InputConstants.KEY_SPACE);
			ctx.waitTicks(22);
			snap(ctx, "pet-" + id + "-run2");
			ctx.getInput().releaseKey(InputConstants.KEY_SPACE);
			ctx.getInput().releaseKey(InputConstants.KEY_W);
			ctx.getInput().releaseKey(InputConstants.KEY_LCONTROL);
			ctx.waitTicks(4);
			snap(ctx, "pet-" + id + "-stop");
			ctx.waitTicks(40);
			snap(ctx, "pet-" + id + "-settled");
			// A sudden half turn: it should swing round, not snap or cut through you.
			ctx.runOnClient(mc -> {
				mc.player.setYRot(0);
				mc.player.setYHeadRot(0);
				mc.player.setYBodyRot(0);
			});
			ctx.waitTicks(3);
			snap(ctx, "pet-" + id + "-turn");
			// First person, looking ahead and then back and down at it: nothing may cover the view ahead.
			ctx.runOnClient(mc -> {
				Modules.FREELOOK.viewForTest(false, 0, 0);
				mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
				mc.player.setXRot(0);
			});
			ctx.waitTicks(12);
			snap(ctx, "pet-" + id + "-firstperson");
			ctx.runOnClient(mc -> Modules.FREELOOK.setEnabled(true));
		}
		ctx.runOnClient(mc -> mc.options.fov().set(55));
		if (pick == null || pick.contains("screens")) {
			for (Cosmetic c : new Cosmetic[] {Cosmetic.GINGERBREAD, Cosmetic.SPELLBOOK, Cosmetic.PUPPY, Cosmetic.SLEEPY_CAT, Cosmetic.RED_PANDA, Cosmetic.STELLAR_SHIELD, Cosmetic.TRIM_IVY, Cosmetic.EMOTE_WAVE}) {
				ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
				ctx.waitTicks(10);
				ctx.takeScreenshot("pet-shop-" + c.name().toLowerCase());
				ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot).spin(c.slot == Cosmetic.Slot.HAT ? 200 : 150));
				ctx.waitTicks(4);
				ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
				ctx.waitTicks(10);
				ctx.takeScreenshot("pet-wardrobe-" + c.name().toLowerCase());
			}
			ctx.setScreen(() -> null);
			ctx.waitTicks(4);
		}
		// Shop pictures and 3D models for the launcher.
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
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(2);
	}
}
//?}
