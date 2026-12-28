package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.cosmetics.trim.TrimColor;
import com.stellarclient.module.Modules;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;

/**
 * Shield skins and cosmetic armor trims for STELLAR_GAMETEST_ONLY=skins. Every shield skin is equipped and
 * shot in first person (held and blocking) and in third person (front and back); then item slots, PvP
 * Optimizer's tint, another player's skin, each trim on netherite from the front and back, trims on other
 * armor and in other colours, and the wardrobe and store. STELLAR_SKINS=a,b picks parts: shields, trims,
 * extras, screens, or cosmetic ids in lower case (galaxy_shield, trim_ivy). Screenshots: skin-*.
 */
final class SkinsCloseups {
	private SkinsCloseups() {
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of("skin-" + name).withSize(1280, 960));
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			Modules.FREELOOK.viewForTest(true, yaw, pitch);
		});
		ctx.waitTicks(6);
	}

	private static void firstPerson(ClientGameTestContext ctx) {
		// Free look puts the old camera back when it ends, so let it end first.
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(false, 0, 0));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			// the hand is only drawn while the HUD shows
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.player.setYRot(180);
			mc.player.setXRot(4);
		});
		ctx.waitTicks(6);
	}

	private static void face(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("tp @a 0 100 0 180 0");
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(180);
			mc.player.setYHeadRot(180);
			mc.player.setYBodyRot(180);
			mc.player.yBodyRotO = 180;
		});
		ctx.waitTicks(3);
	}

	/**
	 * STELLAR_GAMETEST_ONLY=shieldanim: every shield skin in third person, blocking towards the camera, shot at four
	 * moments of its animation (skin-anim-<id>-<n>). Each skin's texture has to change over time, and stay put with
	 * "Animated shield skins" off.
	 */
	static void animation(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -12 99 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 112 12 minecraft:air");
		server.runCommand("fill -6 100 -9 6 106 -9 minecraft:gray_concrete");
		ctx.runOnClient(mc -> {
			com.stellarclient.cosmetics.CosmeticModels.await();
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(true);
			Modules.PVP_OPTIMIZER.setEnabledQuietly(false);
			Modules.COSMETICS.setEnabledQuietly(true);
			Modules.COSMETICS.animatedShieldSkins.set(true);
			Wardrobe.clear();
		});
		face(ctx, world);
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		ctx.waitTicks(10);
		String only = System.getenv("STELLAR_SKINS");
		StringBuilder failed = new StringBuilder();
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.runOnClient(mc -> mc.options.fov().set(40));
		view(ctx, 20, 24);
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot != Cosmetic.Slot.SHIELD) continue;
			String id = c.name().toLowerCase();
			if (only != null && !only.isBlank() && !Set.of(only.split(",")).contains(id)) continue;
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(c);
				Modules.COSMETICS.animatedShieldSkins.set(true);
			});
			ctx.waitTicks(6);
			java.util.Set<String> seen = new java.util.HashSet<>();
			for (int n = 1; n <= 4; n++) {
				snap(ctx, "anim-" + id + "-" + n);
				seen.add(frame(ctx, c));
				ctx.waitTicks(n == 2 ? 23 : 11);
			}
			if (seen.size() < 3) failed.append(id).append(" barely moves ").append(seen).append("; ");
			// Off: back to the still picture, then no more frames.
			ctx.runOnClient(mc -> Modules.COSMETICS.animatedShieldSkins.set(false));
			ctx.waitTicks(4);
			String still = ctx.computeOnClient(mc -> com.stellarclient.cosmetics.shield.ShieldSkins.shown(c));
			ctx.waitTicks(20);
			String later = ctx.computeOnClient(mc -> com.stellarclient.cosmetics.shield.ShieldSkins.shown(c));
			if (!still.equals(later) || !still.endsWith("@0.0")) failed.append(id).append(" moves with animation off ").append(still).append(" -> ").append(later).append("; ");
			if (id.equals("galaxy_shield")) snap(ctx, "anim-" + id + "-off");
		}
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
		ctx.runOnClient(mc -> {
			Modules.COSMETICS.animatedShieldSkins.set(true);
			mc.options.fov().set(70);
			Wardrobe.clear();
		});
		if (failed.length() > 0) throw new AssertionError("Shield animation: " + failed);
	}

	/** The face part of the skin's frame fingerprint (without the frame count). */
	private static String frame(ClientGameTestContext ctx, Cosmetic c) {
		String s = ctx.computeOnClient(mc -> com.stellarclient.cosmetics.shield.ShieldSkins.shown(c));
		if (s == null) throw new AssertionError(c + " was never drawn");
		String[] p = s.split("/");
		return p[0] + "/" + p[1];
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		String only = System.getenv("STELLAR_SKINS");
		Set<String> pick = only == null || only.isBlank() ? null : Set.of(only.split(","));
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -12 99 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 112 12 minecraft:air");
		server.runCommand("fill -6 100 -9 6 106 -9 minecraft:gray_concrete");
		ctx.runOnClient(mc -> {
			com.stellarclient.cosmetics.CosmeticModels.await();
			mc.options.fov().set(70);
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(true);
			Modules.PVP_OPTIMIZER.setEnabledQuietly(false);
			Modules.COSMETICS.setEnabledQuietly(true);
			Wardrobe.clear();
		});
		face(ctx, world);

		// ---- every shield skin: first person held and blocking, third person front, side and back ----
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
		ctx.waitTicks(10);
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot != Cosmetic.Slot.SHIELD) continue;
			String id = c.name().toLowerCase();
			if (pick != null && !pick.contains("shields") && !pick.contains(id)) continue;
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(c);
				mc.options.fov().set(70);
			});
			firstPerson(ctx);
			ctx.waitTicks(4);
			snap(ctx, id + "-1-first");
			ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			ctx.waitTicks(12);
			snap(ctx, id + "-2-first-block");
			ctx.runOnClient(mc -> mc.options.fov().set(38));
			view(ctx, 20, 8);
			snap(ctx, id + "-3-third-block");
			ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_RIGHT);
			ctx.waitTicks(8);
			view(ctx, 285, 6);
			snap(ctx, id + "-4-third-side");
			view(ctx, 110, 10);
			snap(ctx, id + "-5-third-back");
		}
		ctx.runOnClient(mc -> mc.options.fov().set(70));

		if (pick == null || pick.contains("extras")) {
			// Shield Colors' tint on a skin: ready (green), and with the tint off the skin's own colours.
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.CRYSTAL_SHIELD);
				Modules.SHIELD_COLORS.setEnabledQuietly(true);
				Modules.SHIELD_COLORS.others.set(true);
			});
			firstPerson(ctx);
			snap(ctx, "x-tint-ready-first");
			// A banner shield always stays vanilla: the banner shows, not the skin.
			server.runCommand("item replace entity @a weapon.offhand with minecraft:shield[minecraft:base_color=\"red\"]");
			ctx.runOnClient(mc -> Modules.SHIELD_COLORS.setEnabledQuietly(false));
			ctx.waitTicks(8);
			snap(ctx, "x-banner-kept");
			server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
			// Item slots: the hotbar and the inventory show your skin on every shield.
			server.runCommand("item replace entity @a hotbar.0 with minecraft:shield");
			server.runCommand("item replace entity @a hotbar.1 with minecraft:diamond_sword");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.GALAXY_SHIELD);
				if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
			server.runCommand("gamemode survival @a");
			ctx.waitTicks(10);
			ctx.takeScreenshot("skin-x-hotbar");
			ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
			ctx.waitTicks(10);
			ctx.takeScreenshot("skin-x-inventory");
			ctx.runOnClient(mc -> Wardrobe.toggle(Cosmetic.STELLAR_SHIELD));
			ctx.waitTicks(10);
			ctx.takeScreenshot("skin-x-inventory-changed");
			ctx.runOnClient(mc -> {
				mc.gui.setScreen(null);
				if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			});
			server.runCommand("gamemode creative @a");
			server.runCommand("item replace entity @a hotbar.0 with minecraft:air");
			server.runCommand("item replace entity @a hotbar.1 with minecraft:air");
			// Another Stellar player: a mannequin told to be wearing Molten and a trim, then with its shield disabled.
			server.runCommand("summon minecraft:mannequin 0 100 -3 {Tags:[\"stellar_skin\"],Rotation:[0f,0f],equipment:{offhand:{id:\"minecraft:shield\",count:1},"
				+ "head:{id:\"minecraft:diamond_helmet\",count:1},chest:{id:\"minecraft:diamond_chestplate\",count:1},legs:{id:\"minecraft:diamond_leggings\",count:1},feet:{id:\"minecraft:diamond_boots\",count:1}}}");
			ctx.waitTicks(20);
			ctx.runOnClient(mc -> {
				for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
					if (!GameTestCompat.isMannequin(e)) continue;
					com.google.gson.JsonObject worn = new com.google.gson.JsonObject();
					worn.addProperty("shield", "MOLTEN_SHIELD");
					worn.addProperty("trim", "TRIM_REGAL");
					worn.addProperty("trim_color", "GOLD");
					com.google.gson.JsonObject players = new com.google.gson.JsonObject();
					players.add(e.getUUID().toString(), worn);
					RemoteCosmetics.receive(players);
				}
				mc.options.fov().set(40);
			});
			firstPerson(ctx);
			snap(ctx, "x-other-player");
			ctx.runOnClient(mc -> Modules.SHIELD_COLORS.setEnabledQuietly(true));
			ctx.waitTicks(4);
			snap(ctx, "x-other-ready");
			server.runCommand("playsound minecraft:item.shield.break player @a 0 100 -3");
			ctx.waitTicks(4);
			snap(ctx, "x-other-disabled");
			server.runCommand("kill @e[tag=stellar_skin]");
			ctx.runOnClient(mc -> {
				Modules.SHIELD_COLORS.setEnabledQuietly(false);
				RemoteCosmetics.clear();
				mc.options.fov().set(70);
			});
		}

		// ---- every trim on netherite, front and back ----
		server.runCommand("clear @a");
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot != Cosmetic.Slot.TRIM) continue;
			String id = c.name().toLowerCase();
			if (pick != null && !pick.contains("trims") && !pick.contains(id)) continue;
			armor(world, "netherite");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(c);
				mc.options.fov().set(30);
			});
			face(ctx, world);
			view(ctx, 330, 8);
			snap(ctx, id + "-1-front");
			view(ctx, 150, 10);
			snap(ctx, id + "-2-back");
		}
		if (pick == null || pick.contains("extras")) {
			// One trim across materials and colours; a piece with a real trim keeps the real one.
			String[] materials = {"diamond", "iron", "golden", "leather", "chainmail"};
			TrimColor[] colors = {TrimColor.GOLD, TrimColor.AMETHYST, TrimColor.AQUA, TrimColor.RUBY, TrimColor.PEARL};
			for (int i = 0; i < materials.length; i++) {
				armor(world, materials[i]);
				TrimColor color = colors[i];
				ctx.runOnClient(mc -> {
					Wardrobe.clear();
					Wardrobe.toggle(Cosmetic.TRIM_REGAL);
					Wardrobe.setTrimColor(color);
					mc.options.fov().set(30);
				});
				face(ctx, world);
				view(ctx, 330, 8);
				snap(ctx, "x-trim-" + materials[i] + "-" + color.name().toLowerCase());
			}
			armor(world, "netherite");
			server.runCommand("item replace entity @a armor.chest with minecraft:netherite_chestplate[minecraft:trim={pattern:\"minecraft:sentry\",material:\"minecraft:gold\"}]");
			ctx.waitTicks(8);
			snap(ctx, "x-trim-real-chest-kept");
		}
		server.runCommand("clear @a");

		if (pick == null || pick.contains("screens")) {
			ctx.runOnClient(mc -> Wardrobe.clear());
			for (Cosmetic c : new Cosmetic[] {Cosmetic.CRYSTAL_SHIELD, Cosmetic.GALAXY_SHIELD, Cosmetic.TRIM_CONSTELLATION, Cosmetic.TRIM_REGAL}) {
				ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot));
				ctx.waitTicks(4);
				ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
				ctx.waitTicks(30);
				ctx.takeScreenshot("skin-s-wardrobe-" + c.name().toLowerCase());
				ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
				ctx.waitTicks(30);
				ctx.takeScreenshot("skin-s-shop-" + c.name().toLowerCase());
			}
			ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(Cosmetic.Slot.TRIM));
			ctx.waitTicks(4);
			ctx.runOnClient(mc -> {
				com.stellarclient.gui.WardrobeScreen s = (com.stellarclient.gui.WardrobeScreen) mc.gui.screen();
				s.equipForTest(Cosmetic.TRIM_CIRCUIT);
				s.pickTrimColor(TrimColor.ROSE);
			});
			ctx.waitTicks(30);
			ctx.takeScreenshot("skin-s-wardrobe-trim-colour");
			ctx.setScreen(() -> null);
			ctx.waitTicks(4);
		}
		// Shop pictures for the launcher.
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
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(70);
			Wardrobe.clear();
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(2);
	}

	/**
	 * STELLAR_GAMETEST_ONLY=constellation: the Constellation trim on another Stellar player (a mannequin in a full
	 * suit) in two materials and three colours, seen from the front, the side and the back, whole and up close on the
	 * legs and boots; then its leggings without boots (the part boots hide), and the card pictures.
	 * Screenshots: skin-con-*.
	 */
	static void constellation(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -12 99 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 112 12 minecraft:air");
		server.runCommand("clear @a");
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(false);
			Modules.COSMETICS.setEnabledQuietly(true);
			Modules.COSMETICS.showOthers.set(true);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(30);
			Wardrobe.clear();
		});
		String[][] suits = {{"netherite", "AQUA"}, {"diamond", "GOLD"}, {"netherite", "AMETHYST"}};
		for (String[] suit : suits) {
			String m = suit[0];
			server.runCommand("kill @e[tag=stellar_con]");
			// let the last one's puff of smoke clear
			ctx.waitTicks(40);
			server.runCommand("summon minecraft:mannequin 0.5 100 -3.5 {Tags:[\"stellar_con\"],Rotation:[0f,0f],equipment:{"
				+ "head:{id:\"minecraft:" + m + "_helmet\",count:1},chest:{id:\"minecraft:" + m + "_chestplate\",count:1},"
				+ "legs:{id:\"minecraft:" + m + "_leggings\",count:1},feet:{id:\"minecraft:" + m + "_boots\",count:1}}}");
			ctx.waitTicks(20);
			wearConstellation(ctx, suit[1]);
			String id = "con-" + m + "-" + suit[1].toLowerCase();
			String[][] sides = {{"0", "front"}, {"-60", "frontleft"}, {"90", "side"}, {"180", "back"}};
			for (String[] side : sides) {
				server.runCommand("data merge entity @e[tag=stellar_con,limit=1] {Rotation:[" + side[0] + "f,0f]}");
				lookFrom(ctx, world, 0.5, 10);
				snap(ctx, id + "-" + side[1]);
				if (!side[1].equals("frontleft")) {
					lookFrom(ctx, world, -1.4, 32);
					snap(ctx, id + "-" + side[1] + "-legs");
				}
			}
		}
		// Leggings without boots: the part of the constellation the boots cover.
		// (a fresh mannequin: one turned round by data merge keeps its body turned away)
		server.runCommand("kill @e[tag=stellar_con]");
		ctx.waitTicks(40);
		server.runCommand("summon minecraft:mannequin 0.5 100 -3.5 {Tags:[\"stellar_con\"],Rotation:[0f,0f],equipment:{"
			+ "chest:{id:\"minecraft:netherite_chestplate\",count:1},legs:{id:\"minecraft:netherite_leggings\",count:1}}}");
		ctx.waitTicks(20);
		wearConstellation(ctx, "AMETHYST");
		lookFrom(ctx, world, -1.4, 32);
		snap(ctx, "con-no-boots-legs");
		server.runCommand("kill @e[tag=stellar_con]");
		ctx.runOnClient(mc -> RemoteCosmetics.clear());
		// Vanilla trims on the same suits, to hold the Constellation up against.
		String[][] vanilla = {{"netherite", "silence", "diamond"}, {"netherite", "sentry", "diamond"}, {"diamond", "wayfinder", "gold"}};
		for (String[] v : vanilla) {
			server.runCommand("kill @e[tag=stellar_con]");
			ctx.waitTicks(40);
			String trim = ",components:{\"minecraft:trim\":{material:\"minecraft:" + v[2] + "\",pattern:\"minecraft:" + v[1] + "\"}}";
			StringBuilder eq = new StringBuilder();
			String[][] slots = {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}};
			for (String[] s : slots) eq.append(eq.isEmpty() ? "" : ",").append(s[0]).append(":{id:\"minecraft:").append(v[0]).append('_').append(s[1]).append("\",count:1").append(trim).append('}');
			server.runCommand("summon minecraft:mannequin 0.5 100 -3.5 {Tags:[\"stellar_con\"],Rotation:[0f,0f],equipment:{" + eq + "}}");
			ctx.waitTicks(20);
			lookFrom(ctx, world, 0.5, 10);
			snap(ctx, "con-vanilla-" + v[1] + "-" + v[0] + "-front");
			lookFrom(ctx, world, -1.4, 32);
			snap(ctx, "con-vanilla-" + v[1] + "-" + v[0] + "-front-legs");
		}
		server.runCommand("kill @e[tag=stellar_con]");
		Cosmetic c = Cosmetic.TRIM_CONSTELLATION;
		ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
		ctx.waitTicks(30);
		ctx.takeScreenshot("skin-con-shop");
		ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot));
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
		ctx.waitTicks(30);
		ctx.takeScreenshot("skin-con-wardrobe");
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
			mc.options.fov().set(70);
			Wardrobe.clear();
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(2);
	}

	/**
	 * STELLAR_GAMETEST_ONLY=festivetrims: each Winter Festival trim on another Stellar player (a mannequin in a
	 * full suit): on netherite in its own colour from the front, front-left and close on the legs, and on diamond
	 * in a picked colour from the front and on the legs; the fairy lights twice, a moment apart, to see them
	 * twinkle; a vanilla trim to hold them up against; then the store, the wardrobe and the card pictures.
	 * Screenshots: skin-fest-*.
	 */
	static void festiveTrims(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("time set noon");
		server.runCommand("weather clear");
		server.runCommand("gamemode creative @a");
		server.runCommand("fill -12 99 -40 12 99 12 minecraft:smooth_stone");
		server.runCommand("fill -12 100 -40 12 112 12 minecraft:air");
		server.runCommand("clear @a");
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			Modules.FREELOOK.setEnabled(false);
			Modules.COSMETICS.setEnabledQuietly(true);
			Modules.COSMETICS.showOthers.set(true);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(30);
			Wardrobe.clear();
		});
		// each trim, and the colour it is picked in on diamond (on netherite it wears its own)
		String[][] trims = {{"TRIM_CANDY_CANE", "EMERALD"}, {"TRIM_SNOWFLAKE", "PEARL"}, {"TRIM_HOLLY", "GOLD"}, {"TRIM_ICING", "PEARL"},
			{"TRIM_RIBBON", "RUBY"}, {"TRIM_FAIRY_LIGHTS", "GOLD"}};
		for (String[] t : trims) {
			String name = t[0].substring(5).toLowerCase();
			if (!GameTestCompat.MANNEQUINS) { // before 1.21.9: on you instead, in third person
				for (String[] s : new String[][] {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}}) {
					server.runCommand("item replace entity @a armor." + s[0] + " with minecraft:netherite_" + s[1]);
				}
				ctx.runOnClient(mc -> {
					Wardrobe.clear();
					Wardrobe.toggle(Cosmetic.valueOf(t[0]));
					mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
				});
				ctx.waitTicks(20);
				snap(ctx, "fest-" + name + "-worn");
				ctx.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
				continue;
			}
			for (String m : new String[] {"netherite", "diamond"}) {
				boolean own = m.equals("netherite");
				server.runCommand("kill @e[tag=stellar_con]");
				ctx.waitTicks(40);
				server.runCommand("summon minecraft:mannequin 0.5 100 -3.5 {Tags:[\"stellar_con\"],Rotation:[0f,0f],equipment:{"
					+ "head:{id:\"minecraft:" + m + "_helmet\",count:1},chest:{id:\"minecraft:" + m + "_chestplate\",count:1},"
					+ "legs:{id:\"minecraft:" + m + "_leggings\",count:1},feet:{id:\"minecraft:" + m + "_boots\",count:1}}}");
				ctx.waitTicks(20);
				wearTrim(ctx, t[0], own ? null : t[1]);
				String id = "fest-" + name + "-" + m;
				lookFrom(ctx, world, 0.5, 10);
				snap(ctx, id + "-front");
				lookFrom(ctx, world, -1.4, 32);
				snap(ctx, id + "-legs");
				if (t[0].equals("TRIM_FAIRY_LIGHTS")) {
					ctx.waitTicks(10);
					snap(ctx, id + "-legs-twinkle");
				}
				if (own) {
					server.runCommand("data merge entity @e[tag=stellar_con,limit=1] {Rotation:[-60f,0f]}");
					lookFrom(ctx, world, 0.5, 10);
					snap(ctx, id + "-frontleft");
				}
			}
		}
		server.runCommand("kill @e[tag=stellar_con]");
		ctx.runOnClient(mc -> RemoteCosmetics.clear());
		// a vanilla trim on netherite, for comparison
		ctx.waitTicks(40);
		String trim = ",components:{\"minecraft:trim\":{material:\"minecraft:redstone\",pattern:\"minecraft:sentry\"}}";
		StringBuilder eq = new StringBuilder();
		String[][] slots = {{"head", "helmet"}, {"chest", "chestplate"}, {"legs", "leggings"}, {"feet", "boots"}};
		for (String[] s : slots) eq.append(eq.isEmpty() ? "" : ",").append(s[0]).append(":{id:\"minecraft:netherite_").append(s[1]).append("\",count:1").append(trim).append('}');
		server.runCommand("summon minecraft:mannequin 0.5 100 -3.5 {Tags:[\"stellar_con\"],Rotation:[0f,0f],equipment:{" + eq + "}}");
		ctx.waitTicks(20);
		lookFrom(ctx, world, 0.5, 10);
		snap(ctx, "fest-vanilla-sentry-netherite-front");
		server.runCommand("kill @e[tag=stellar_con]");
		Cosmetic c = Cosmetic.TRIM_FAIRY_LIGHTS;
		ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
		ctx.waitTicks(30);
		ctx.takeScreenshot("skin-fest-shop");
		ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot));
		ctx.waitTicks(4);
		ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(Cosmetic.TRIM_CANDY_CANE));
		ctx.waitTicks(30);
		ctx.takeScreenshot("skin-fest-wardrobe");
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
			mc.options.fov().set(70);
			Wardrobe.clear();
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		ctx.waitTicks(2);
	}

	/** Tells the game the mannequin is a Stellar player wearing the Constellation trim in this colour. */
	private static void wearConstellation(ClientGameTestContext ctx, String color) {
		wearTrim(ctx, "TRIM_CONSTELLATION", color);
	}

	/** Tells the game the mannequin is a Stellar player wearing this trim, in this colour (null: the trim's own). */
	private static void wearTrim(ClientGameTestContext ctx, String trim, String color) {
		ctx.runOnClient(mc -> {
			for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
				if (!GameTestCompat.isMannequin(e)) continue;
				com.google.gson.JsonObject worn = new com.google.gson.JsonObject();
				worn.addProperty("trim", trim);
				if (color != null) worn.addProperty("trim_color", color);
				com.google.gson.JsonObject players = new com.google.gson.JsonObject();
				players.add(e.getUUID().toString(), worn);
				RemoteCosmetics.receive(players);
			}
		});
		ctx.waitTicks(4);
	}

	/** Stands you at z (the mannequin stands at z -3.5, facing you), looking down by pitch. */
	private static void lookFrom(ClientGameTestContext ctx, TestSingleplayerContext world, double z, float pitch) {
		world.getServer().runCommand("tp @a 0.5 100 " + z + " 180 " + pitch);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			mc.player.setYRot(180);
			mc.player.yRotO = 180;
			mc.player.setXRot(pitch);
			mc.player.xRotO = pitch;
		});
		ctx.waitTicks(4);
	}

	private static void armor(TestSingleplayerContext world, String material) {
		var server = world.getServer();
		server.runCommand("item replace entity @a armor.head with minecraft:" + material + "_helmet");
		server.runCommand("item replace entity @a armor.chest with minecraft:" + material + "_chestplate");
		server.runCommand("item replace entity @a armor.legs with minecraft:" + material + "_leggings");
		server.runCommand("item replace entity @a armor.feet with minecraft:" + material + "_boots");
	}
}
//?}
