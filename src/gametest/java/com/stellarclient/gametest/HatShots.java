package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticModels;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.cosmetics.voxel.Mesh;
import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.module.Modules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;

/**
 * STELLAR_GAMETEST_ONLY=hats: every hat (not the head pets) on your player from the front, front-left, side,
 * back and above, a few frames later for the moving ones, over an iron helmet, then its store and wardrobe
 * cards; the shop pictures and launcher models are exported at the end, with each hat's voxel and face count
 * in build/hat-stats.txt. STELLAR_HATS=a,b picks hats by id (lower case); STELLAR_HAT_TAG names the pictures
 * (default "hat"), so before and after runs can sit side by side.
 */
final class HatShots {
	/** Creatures that sit on the head, and the music set's halo: not hats in the sense of this test. */
	private static final Set<Cosmetic> NOT_HATS = EnumSet.of(Cosmetic.POND_FROG, Cosmetic.NEST_CHICK, Cosmetic.GARDEN_SNAIL,
		Cosmetic.SLEEPY_CAT, Cosmetic.LIZARD, Cosmetic.SHEET_MUSIC_HALO);

	private HatShots() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("fill -12 95 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 120 12 minecraft:air");
		ctx.runOnClient(mc -> {
			CosmeticModels.await();
			mc.options.fov().set(30);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(true);
		});
		ctx.waitTicks(40);
		String tag = System.getenv().getOrDefault("STELLAR_HAT_TAG", "hat");
		String only = System.getenv("STELLAR_HATS");
		Set<String> pick = only == null || only.isBlank() ? null : Set.of(only.split(","));
		List<Cosmetic> hats = new ArrayList<>();
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot != Cosmetic.Slot.HAT) continue;
			if (pick == null ? NOT_HATS.contains(c) : !pick.contains(c.name().toLowerCase())) continue;
			hats.add(c);
		}
		StringBuilder stats = new StringBuilder();
		float[][] views = {{0, 8}, {320, 14}, {270, 6}, {180, 16}, {200, 55}};
		String[] names = {"front", "frontleft", "side", "back", "top"};
		for (Cosmetic c : hats) {
			Model model = CosmeticModels.get(c);
			int voxels = 0, faces = 0;
			boolean moves = false;
			for (Model.Part p : model.parts) {
				voxels += p.voxels.size();
				for (int g = 0; g < 3; g++) faces += p.mesh.faces(g);
				moves |= p.animated();
			}
			stats.append(c.name()).append(" voxels=").append(voxels).append(" faces=").append(faces).append(" parts=").append(model.parts.size()).append('\n');
			String base = tag + "-" + c.name().toLowerCase() + "-";
			stand(ctx, world, false, c);
			for (int i = 0; i < views.length; i++) {
				view(ctx, views[i][0], views[i][1]);
				snap(ctx, base + names[i]);
			}
			if (moves) {
				view(ctx, 320, 14);
				for (int f = 1; f <= 2; f++) {
					ctx.waitTicks(9);
					snap(ctx, base + "frontleft-later" + f);
				}
			}
			stand(ctx, world, true, c);
			view(ctx, 330, 14);
			snap(ctx, base + "helmet-frontleft");
			view(ctx, 270, 6);
			snap(ctx, base + "helmet-side");
		}
		for (Cosmetic c : hats) {
			ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
			ctx.waitTicks(12);
			ctx.takeScreenshot(tag + "-shop-" + c.name().toLowerCase());
			ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot));
			ctx.waitTicks(4);
			ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
			ctx.waitTicks(12);
			ctx.takeScreenshot(tag + "-wardrobe-" + c.name().toLowerCase());
		}
		ctx.setScreen(() -> null);
		ctx.waitTicks(4);
		int exported = ctx.computeOnClient(mc -> {
			try {
				Files.writeString(Path.of("../../hat-stats.txt"), stats);
				return com.stellarclient.cosmetics.CosmeticIcons.export(Path.of("../../shop-export"));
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

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of(name).withSize(1280, 960));
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(true, yaw, pitch));
		ctx.waitTicks(5);
	}

	/** Stands the player at the origin facing north wearing c, with an iron helmet on or not (hats shown over it). */
	private static void stand(ClientGameTestContext ctx, TestSingleplayerContext world, boolean helmet, Cosmetic c) {
		var server = world.getServer();
		server.runCommand("clear @a");
		ctx.runOnClient(mc -> {
			Wardrobe.clear();
			Wardrobe.toggle(c);
			Modules.COSMETICS.hideHatsUnderHelmets.set(false);
		});
		if (helmet) server.runCommand("item replace entity @a armor.head with minecraft:iron_helmet");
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
//?}
