package com.stellarclient.gametest;

//? if >=1.21.4 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.cosmetics.items.ItemSkins;
import com.stellarclient.module.Modules;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.client.CameraType;

/**
 * Weapon, tool and elytra skins for STELLAR_GAMETEST_ONLY=itemskins. Each weapon and tool skin is held in
 * first person, then shot in third person from the front and from behind, swinging, and enchanted (the glint
 * stays); the gem's tier colours on every material in the hotbar; each elytra skin from behind standing and
 * gliding; another player's skins and the "Other players' item skins" switch; the Wardrobe tabs and the Store.
 * STELLAR_ITEMSKINS=a,b picks parts: weapons, tiers, elytra, others, screens, or cosmetic ids in lower case.
 * Screenshots: item-*.
 */
final class ItemSkinShots {
	private ItemSkinShots() {
	}

	private static void snap(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot(TestScreenshotOptions.of("item-" + name).withSize(1280, 960));
	}

	/** First-person shots keep the window's size, so the hand and the HUD sit where they do in game. */
	private static void snapFirst(ClientGameTestContext ctx, String name) {
		ctx.takeScreenshot("item-" + name);
	}

	private static void view(ClientGameTestContext ctx, float yaw, float pitch) {
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			// facing the wall, as face() left it (first-person shots look the other way)
			mc.player.setYRot(180);
			mc.player.setYHeadRot(180);
			mc.player.setYBodyRot(180);
			mc.player.yBodyRotO = 180;
			mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
			Modules.FREELOOK.viewForTest(true, yaw, pitch);
		});
		ctx.waitTicks(6);
	}

	private static void firstPerson(ClientGameTestContext ctx) {
		firstPerson(ctx, 0);
	}

	private static void firstPerson(ClientGameTestContext ctx, float yaw) {
		ctx.runOnClient(mc -> Modules.FREELOOK.viewForTest(false, 0, 0));
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> {
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			// away from the wall, so dark blades show against the floor and sky
			mc.player.setYRot(yaw);
			mc.player.setXRot(4);
		});
		// the hand finishes raising a newly given item
		ctx.waitTicks(16);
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

	private static String itemFor(Cosmetic c, String tier) {
		return switch (c.slot) {
			case SWORD -> tier + "_sword";
			case AXE -> tier + "_axe";
			case PICKAXE -> tier + "_pickaxe";
			default -> "mace";
		};
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		String only = System.getenv("STELLAR_ITEMSKINS");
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
			Modules.FREELOOK.setEnabled(true);
			Modules.PVP_OPTIMIZER.setEnabledQuietly(false);
			Modules.COSMETICS.setEnabledQuietly(true);
			Wardrobe.clear();
		});
		face(ctx, world);
		StringBuilder failed = new StringBuilder();

		// ---- vanilla items for comparison: the skins must point the same way ----
		if (pick == null || pick.contains("vanilla")) {
			for (String item : new String[] {"diamond_sword", "diamond_axe", "diamond_pickaxe", "mace"}) {
				server.runCommand("clear @a");
				server.runCommand("item replace entity @a weapon.mainhand with minecraft:" + item);
				ctx.runOnClient(mc -> {
					Wardrobe.clear();
					mc.options.fov().set(70);
				});
				firstPerson(ctx);
				ctx.waitTicks(4);
				snapFirst(ctx, "vanilla-" + item + "-1-first");
				ctx.runOnClient(mc -> mc.options.fov().set(38));
				view(ctx, 330, 10);
				snap(ctx, "vanilla-" + item + "-3-third-front");
				view(ctx, 150, 12);
				snap(ctx, "vanilla-" + item + "-4-third-back");
				view(ctx, 270, 6);
				snap(ctx, "vanilla-" + item + "-5-third-side");
			}
		}

		// ---- every weapon and tool skin: first person, third person front and back, a swing, enchanted ----
		for (Cosmetic c : Cosmetic.values()) {
			if (!ItemSkins.isItemSlot(c.slot)) continue;
			String id = c.name().toLowerCase();
			if (pick != null && !pick.contains("weapons") && !pick.contains(id)) continue;
			server.runCommand("clear @a");
			server.runCommand("item replace entity @a weapon.mainhand with minecraft:" + itemFor(c, "diamond"));
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(c);
				mc.options.fov().set(70);
			});
			firstPerson(ctx);
			ctx.waitTicks(4);
			snapFirst(ctx, id + "-1-first");
			// the model the game draws for it: the skin's, for this tier
			String model = ctx.computeOnClient(mc -> String.valueOf(ItemSkins.swap(mc.player.getMainHandItem(),
				net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(mc.player.getMainHandItem().getItem()), mc.player)));
			String want = "stellar:skins/" + id + (c.slot == Cosmetic.Slot.MACE ? "" : "/diamond");
			if (!model.equals(want)) failed.append(id).append(" draws ").append(model).append(" not ").append(want).append("; ");
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(2);
			snapFirst(ctx, id + "-2-first-swing");
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> mc.options.fov().set(38));
			view(ctx, 330, 10);
			snap(ctx, id + "-3-third-front");
			view(ctx, 150, 12);
			snap(ctx, id + "-4-third-back");
			view(ctx, 270, 6);
			snap(ctx, id + "-5-third-side");
			// enchanted: the glint stays on the skin
			server.runCommand("enchant @a " + (c.slot == Cosmetic.Slot.PICKAXE ? "efficiency" : c.slot == Cosmetic.Slot.MACE ? "density" : "sharpness") + " 3");
			ctx.waitTicks(4);
			view(ctx, 330, 10);
			snap(ctx, id + "-6-third-enchanted");
			firstPerson(ctx);
			snapFirst(ctx, id + "-7-first-enchanted");
		}

		// ---- the gem shows the tier: every material in the hotbar, and in the inventory ----
		if (pick == null || pick.contains("tiers")) {
			server.runCommand("clear @a");
			String[] tiers = {"wooden", "stone", "iron", "golden", "diamond", "netherite"};
			for (int i = 0; i < tiers.length; i++) server.runCommand("item replace entity @a hotbar." + i + " with minecraft:" + tiers[i] + "_sword");
			server.runCommand("item replace entity @a hotbar.6 with minecraft:netherite_axe");
			server.runCommand("item replace entity @a hotbar.7 with minecraft:diamond_pickaxe");
			server.runCommand("item replace entity @a hotbar.8 with minecraft:mace");
			server.runCommand("item replace entity @a inventory.0 with minecraft:diamond_sword");
			server.runCommand("item replace entity @a inventory.1 with minecraft:iron_axe");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.STARFORGED_SWORD);
				Wardrobe.toggle(Cosmetic.RUNECLEAVER_AXE);
				Wardrobe.toggle(Cosmetic.GEODE_PICKAXE);
				Wardrobe.toggle(Cosmetic.THUNDERHEAD_MACE);
				mc.options.fov().set(70);
			});
			firstPerson(ctx);
			server.runCommand("gamemode survival @a");
			ctx.waitTicks(10);
			ctx.takeScreenshot("item-x-hotbar");
			ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
			ctx.waitTicks(10);
			ctx.takeScreenshot("item-x-inventory");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.FROSTBITE_SWORD);
				Wardrobe.toggle(Cosmetic.FRONTIER_AXE);
				Wardrobe.toggle(Cosmetic.PROSPECTOR_PICKAXE);
			});
			ctx.waitTicks(10);
			ctx.takeScreenshot("item-x-inventory-sprites");
			// a custom model a server gave the item stays as it is
			ctx.runOnClient(mc -> mc.gui.setScreen(null));
			server.runCommand("gamemode creative @a");
			server.runCommand("item replace entity @a hotbar.0 with minecraft:diamond_sword[minecraft:item_model=\"minecraft:blaze_rod\"]");
			ctx.waitTicks(6);
			String kept = ctx.computeOnClient(mc -> {
				var stack = mc.player.getInventory().getItem(0);
				return String.valueOf(ItemSkins.swap(stack, stack.get(net.minecraft.core.component.DataComponents.ITEM_MODEL), mc.player));
			});
			if (!kept.equals("minecraft:blaze_rod")) failed.append("a custom item model became ").append(kept).append("; ");
			ctx.takeScreenshot("item-x-custom-model-kept");
			ctx.getInput().pressKey(InputConstants.KEY_6);
			ctx.waitTicks(6);
			ctx.takeScreenshot("item-x-first-netherite");
		}

		// ---- elytra: from behind standing, then gliding ----
		for (Cosmetic c : Cosmetic.values()) {
			if (c.slot != Cosmetic.Slot.ELYTRA) continue;
			String id = c.name().toLowerCase();
			if (pick != null && !pick.contains("elytra") && !pick.contains(id)) continue;
			server.runCommand("clear @a");
			server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(c);
				mc.options.fov().set(38);
			});
			face(ctx, world);
			view(ctx, 160, 14);
			snap(ctx, id + "-1-back");
			view(ctx, 230, 18);
			snap(ctx, id + "-2-back-side");
			ctx.waitTicks(9);
			snap(ctx, id + "-3-back-side-later");
			server.runCommand("tp @a 0 220 0 180 20");
			ctx.waitTicks(8);
			server.runOnServer(srv -> srv.getPlayerList().getPlayers().forEach(p -> p.startFallFlying()));
			ctx.waitTicks(12);
			ctx.runOnClient(mc -> mc.options.fov().set(50));
			view(ctx, 180, 35);
			snap(ctx, id + "-4-glide-behind");
			view(ctx, 260, 15);
			snap(ctx, id + "-5-glide-side");
			view(ctx, 0, -30);
			snap(ctx, id + "-6-glide-below");
			server.runCommand("tp @a 0 100 0 180 0");
			ctx.waitTicks(6);
		}
		if (pick == null || pick.contains("elytra")) {
			// with a cape too: the wings show the elytra skin, and enchanted wings keep their glint
			server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
			server.runCommand("enchant @a unbreaking 3");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.KOI);
				Wardrobe.toggle(Cosmetic.EMBER_PLUME_ELYTRA);
			});
			face(ctx, world);
			view(ctx, 160, 14);
			snap(ctx, "x-elytra-with-cape-enchanted");
			ctx.runOnClient(mc -> Wardrobe.toggle(Cosmetic.EMBER_PLUME_ELYTRA));
			ctx.waitTicks(4);
			snap(ctx, "x-elytra-cape-only");
			// at night the glowing skins glow
			server.runCommand("time set midnight");
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				Wardrobe.toggle(Cosmetic.STARGAZER_ELYTRA);
			});
			ctx.waitTicks(10);
			snap(ctx, "x-elytra-night");
			server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
			ctx.runOnClient(mc -> Wardrobe.toggle(Cosmetic.STARFORGED_SWORD));
			view(ctx, 330, 10);
			snap(ctx, "x-sword-night");
			server.runCommand("time set noon");
		}

		// ---- another Stellar player: an armor stand told to be wearing skins, then others' item skins off ----
		if (pick == null || pick.contains("others")) {
			server.runCommand("clear @a");
			server.runCommand("summon minecraft:armor_stand 0 100 -3 {Tags:[\"stellar_item\"],ShowArms:1b,NoGravity:1b,Rotation:[0f,0f]}");
			server.runCommand("item replace entity @e[tag=stellar_item] weapon.mainhand with minecraft:netherite_sword");
			server.runCommand("item replace entity @e[tag=stellar_item] weapon.offhand with minecraft:netherite_axe");
			ctx.waitTicks(10);
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
					// entity tags stay on the server, so the stand is found by its type
					if (!(e instanceof net.minecraft.world.entity.decoration.ArmorStand)) continue;
					com.google.gson.JsonObject worn = new com.google.gson.JsonObject();
					worn.addProperty("sword", "EMBERFANG_SWORD");
					worn.addProperty("axe", "RUNECLEAVER_AXE");
					com.google.gson.JsonObject players = new com.google.gson.JsonObject();
					players.add(e.getUUID().toString(), worn);
					RemoteCosmetics.receive(players);
				}
				mc.options.fov().set(40);
			});
			firstPerson(ctx, 180);
			snap(ctx, "x-other-player");
			ctx.runOnClient(mc -> Modules.COSMETICS.othersItemSkins.set(false));
			ctx.waitTicks(4);
			snap(ctx, "x-other-player-hidden");
			String hidden = ctx.computeOnClient(mc -> {
				for (net.minecraft.world.entity.Entity e : mc.level.entitiesForRendering()) {
					if (e instanceof net.minecraft.world.entity.decoration.ArmorStand l) {
						return String.valueOf(ItemSkins.swap(l.getMainHandItem(), net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(l.getMainHandItem().getItem()), l));
					}
				}
				return "no stand";
			});
			if (!hidden.equals("minecraft:netherite_sword")) failed.append("others hidden still draws ").append(hidden).append("; ");
			ctx.runOnClient(mc -> {
				Modules.COSMETICS.othersItemSkins.set(true);
				RemoteCosmetics.clear();
				mc.options.fov().set(70);
			});
			server.runCommand("kill @e[tag=stellar_item]");
		}

		// ---- the Wardrobe and the Store ----
		if (pick == null || pick.contains("screens")) {
			ctx.runOnClient(mc -> Wardrobe.clear());
			for (Cosmetic c : new Cosmetic[] {Cosmetic.STARFORGED_SWORD, Cosmetic.FROSTBITE_SWORD, Cosmetic.RUNECLEAVER_AXE, Cosmetic.GEODE_PICKAXE,
				Cosmetic.THUNDERHEAD_MACE, Cosmetic.STARGAZER_ELYTRA, Cosmetic.EMBER_PLUME_ELYTRA}) {
				ctx.setScreen(() -> new com.stellarclient.gui.WardrobeScreen(null).slot(c.slot));
				ctx.waitTicks(4);
				ctx.runOnClient(mc -> ((com.stellarclient.gui.WardrobeScreen) mc.gui.screen()).previewForTest(c));
				ctx.waitTicks(30);
				ctx.takeScreenshot("item-s-wardrobe-" + c.name().toLowerCase());
				ctx.setScreen(() -> new com.stellarclient.gui.ShopScreen(null).open(c));
				ctx.waitTicks(30);
				ctx.takeScreenshot("item-s-shop-" + c.name().toLowerCase());
			}
			ctx.setScreen(() -> null);
			ctx.waitTicks(4);
			// the launcher shop's pictures (copied by node tools/catalog/sync.js --pictures)
			int exported = ctx.computeOnClient(mc -> {
				try {
					return com.stellarclient.cosmetics.CosmeticIcons.export(java.nio.file.Path.of("../../shop-export"));
				} catch (Exception ex) {
					throw new RuntimeException(ex);
				}
			});
			if (exported != Cosmetic.values().length) failed.append("exported ").append(exported).append(" shop pictures; ");
		}
		ctx.runOnClient(mc -> {
			Modules.FREELOOK.viewForTest(false, 0, 0);
			mc.options.setCameraType(CameraType.FIRST_PERSON);
			mc.options.fov().set(70);
			Wardrobe.clear();
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		server.runCommand("clear @a");
		ctx.waitTicks(2);
		if (failed.length() > 0) throw new AssertionError("Item skins: " + failed);
	}
}
//?}
