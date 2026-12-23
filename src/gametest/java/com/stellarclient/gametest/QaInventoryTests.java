package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.inventory.ContainerWatermark;
import com.stellarclient.inventory.InventorySearch;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * QA for inventories and containers (STELLAR_GAMETEST_ONLY=inventory): the Stellar mark under every container,
 * shulker box tooltips, inventory search, drop protection, and the Inventory HUD and item counters.
 * Collects every failure and reports them together at the end, so one run shows everything.
 */
final class QaInventoryTests {
	private static final BlockPos AT = new BlockPos(0, 100, 2);
	private static final List<String> FAILURES = new ArrayList<>();

	private QaInventoryTests() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		FAILURES.clear();
		setup(ctx, world);
		// The watermark is off on a fresh install; these checks place it, so switch it on.
		ctx.runOnClient(mc -> Modules.INVENTORY.watermark.set(true));
		survivalInventory(ctx, world);
		dropProtection(ctx, world);
		containers(ctx, world);
		scales(ctx, world);
		creative(ctx, world);
		huds(ctx, world);
		if (!FAILURES.isEmpty()) throw new AssertionError("Inventory QA failed:\n - " + String.join("\n - ", FAILURES));
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			FAILURES.add(what);
			System.out.println("[inventory-qa] FAIL " + what);
		} else {
			System.out.println("[inventory-qa] ok " + what);
		}
	}

	private static final String PURPLE = "shulker_box[container=[{slot:0,item:{id:\"diamond_sword\",count:1}},"
		+ "{slot:1,item:{id:\"golden_apple\",count:12}},{slot:4,item:{id:\"ender_pearl\",count:16}},{slot:13,item:{id:\"totem_of_undying\",count:1}},"
		+ "{slot:20,item:{id:\"netherite_chestplate\",count:1}},{slot:26,item:{id:\"cooked_beef\",count:48}}]]";

	/** A box with all 27 slots full: 27 stacks, mixed counts. */
	private static String fullBox(String id) {
		String[] items = {"obsidian", "end_crystal", "experience_bottle", "arrow", "cobweb", "golden_carrot", "respawn_anchor", "glowstone", "tnt"};
		StringBuilder b = new StringBuilder(id).append("[container=[");
		for (int i = 0; i < 27; i++) {
			if (i > 0) b.append(',');
			b.append("{slot:").append(i).append(",item:{id:\"").append(items[i % items.length]).append("\",count:").append(i % 3 == 0 ? 64 : 1 + i).append("}}");
		}
		return b.append("]]").toString();
	}

	static void setup(ClientGameTestContext ctx, TestSingleplayerContext world) {
		var server = world.getServer();
		server.runCommand("gamemode survival @a");
		server.runCommand("time set noon");
		server.runCommand("fill -4 99 -4 4 99 6 stone");
		server.runCommand("fill -4 100 -4 4 104 6 air");
		server.runCommand("tp @a 0.5 100 0.5 0 20");
		server.runCommand("clear @a");
		server.runCommand("item replace entity @a hotbar.0 with " + PURPLE);
		server.runCommand("item replace entity @a hotbar.1 with " + fullBox("red_shulker_box"));
		server.runCommand("item replace entity @a hotbar.2 with shulker_box");
		server.runCommand("item replace entity @a hotbar.3 with diamond_sword[damage=1200]");
		server.runCommand("item replace entity @a hotbar.4 with enchanted_book[stored_enchantments={\"minecraft:sharpness\":5,\"minecraft:mending\":1}]");
		server.runCommand("item replace entity @a hotbar.5 with splash_potion[potion_contents={potion:\"minecraft:strong_healing\"}]");
		server.runCommand("item replace entity @a inventory.12 with splash_potion[potion_contents={potion:\"minecraft:strong_healing\"}]");
		server.runCommand("item replace entity @a hotbar.6 with ender_pearl 16");
		server.runCommand("item replace entity @a inventory.0 with " + fullBox("white_shulker_box"));
		server.runCommand("item replace entity @a inventory.1 with " + fullBox("black_shulker_box"));
		server.runCommand("item replace entity @a inventory.2 with " + fullBox("yellow_shulker_box"));
		server.runCommand("item replace entity @a inventory.3 with " + PURPLE.replace("shulker_box[", "cyan_shulker_box["));
		server.runCommand("item replace entity @a inventory.9 with ender_pearl 16");
		server.runCommand("item replace entity @a inventory.10 with splash_potion[potion_contents={potion:\"minecraft:swiftness\"}] 1");
		server.runCommand("item replace entity @a inventory.11 with totem_of_undying");
		server.runCommand("item replace entity @a weapon.offhand with totem_of_undying");
		server.runCommand("item replace entity @a inventory.18 with golden_apple 32");
		server.runCommand("item replace entity @a inventory.19 with arrow 40");
		// A few effects so vanilla's effect list sits beside the inventory.
		server.runCommand("effect give @a speed 600 1");
		server.runCommand("effect give @a strength 600 0");
		server.runCommand("effect give @a fire_resistance 600 0");
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
	}

	// ------------------------------------------------------------------ survival inventory

	private static void survivalInventory(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitForScreen(InventoryScreen.class);
		ctx.waitTicks(3);
		restCursor(ctx);
		ctx.waitTicks(2);
		ctx.takeScreenshot("inv-01-survival");
		check(ctx.computeOnClient(mc -> watermarkTop(mc) >= 0), "watermark shows under the survival inventory at 854x480");

		// Shulker tooltip without Shift: summary and the hint, no picture.
		hoverPlayerSlot(ctx, 0);
		ctx.takeScreenshot("inv-02-shulker-hint");
		List<String> lines = tooltip(ctx, 0);
		check(lines.contains("6 stacks, 79 items"), "purple box summary reads 6 stacks, 79 items: " + lines);
		check(lines.contains("Hold Shift to see inside"), "hint shown without Shift");
		check(lines.stream().noneMatch(l -> l.contains(" x12") || l.contains("Golden Apple x")), "vanilla item list removed: " + lines);
		check(!ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).getTooltipImage().isPresent()), "no picture without Shift");

		// With Shift: the picture, and no hint.
		ctx.getInput().holdShift();
		ctx.waitTicks(3);
		ctx.takeScreenshot("inv-03-shulker-shift");
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(0).getTooltipImage().isPresent()), "picture with Shift");
		check(!tooltip(ctx, 0).contains("Hold Shift to see inside"), "hint gone with Shift");
		hoverPlayerSlot(ctx, 1);
		ctx.takeScreenshot("inv-04-shulker-full-red");
		check(tooltip(ctx, 1).contains("27 stacks, " + fullCount() + " items"), "full box summary: " + tooltip(ctx, 1));
		for (int[] s : new int[][] {{9, 5}, {10, 6}, {11, 7}, {12, 8}}) {
			hoverPlayerSlot(ctx, s[0]);
			ctx.takeScreenshot("inv-0" + s[1] + "-shulker-colour-" + s[0]);
		}
		hoverPlayerSlot(ctx, 2);
		ctx.takeScreenshot("inv-09-shulker-empty");
		List<String> empty = tooltip(ctx, 2);
		check(empty.contains("Empty") && !empty.contains("Hold Shift to see inside"), "empty box says Empty, no hint: " + empty);
		check(!ctx.computeOnClient(mc -> mc.player.getInventory().getItem(2).getTooltipImage().isPresent()), "empty box has no picture");
		ctx.getInput().releaseShift();

		// Setting off: vanilla's list comes back.
		ctx.runOnClient(mc -> Modules.INVENTORY.shulkerPreview.set(false));
		// "12 x Golden Apple" on newer versions, "Golden Apple x12" on older ones
		check(tooltip(ctx, 0).stream().anyMatch(l -> l.contains("12 x Golden Apple") || l.contains("Golden Apple x12")), "vanilla list back with the setting off: " + tooltip(ctx, 0));
		ctx.runOnClient(mc -> Modules.INVENTORY.shulkerPreview.set(true));

		// Durability and enchantment lines.
		check(tooltip(ctx, 3).stream().anyMatch(l -> l.startsWith("Durability: 23%")), "durability line on the sword");
		check(tooltip(ctx, 4).stream().anyMatch(l -> l.contains("Sharpness")), "enchantment description on the book");
		hoverPlayerSlot(ctx, 4);
		ctx.takeScreenshot("inv-10-enchant-book");

		// Inventory search with real keys: Ctrl+F, type, Enter keeps the filter, Escape clears it.
		ctx.getInput().holdControl();
		ctx.getInput().pressKey(InputConstants.KEY_F);
		ctx.getInput().releaseControl();
		typeReal(ctx, "pearl");
		ctx.waitTicks(2);
		restCursor(ctx);
		ctx.waitTicks(2);
		ctx.takeScreenshot("inv-11-search-pearl");
		check(ctx.computeOnClient(mc -> InventorySearch.filtering(mc.gui.screen()) && InventorySearch.matches(mc.player.getInventory().getItem(6))
			&& !InventorySearch.matches(mc.player.getInventory().getItem(3))), "search filters to pearls");
		ctx.getInput().pressKey(InputConstants.KEY_E);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof InventoryScreen), "E types into the search instead of closing");
		ctx.getInput().pressKey(InputConstants.KEY_RETURN);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.gui.screen() == null), "Escape after Enter closes the inventory");
		check(ctx.computeOnClient(QaInventoryTests::textInputOff), "text input off after Enter and closing");
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitForScreen(InventoryScreen.class);
		check(ctx.computeOnClient(mc -> !InventorySearch.filtering(mc.gui.screen())), "search forgotten when reopened");
		ctx.getInput().holdControl();
		ctx.getInput().pressKey(InputConstants.KEY_F);
		ctx.getInput().releaseControl();
		typeReal(ctx, "sharp");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> mc.gui.screen() instanceof InventoryScreen && !InventorySearch.filtering(mc.gui.screen())),
			"Escape while typing clears the search and keeps the inventory open");
		check(ctx.computeOnClient(QaInventoryTests::textInputOff), "text input off once the search stops");

		// The recipe book beside the inventory.
		toggleRecipeBook(ctx);
		restCursor(ctx);
		ctx.waitTicks(3);
		ctx.takeScreenshot("inv-12-recipe-book");
		check(ctx.computeOnClient(mc -> watermarkTop(mc) >= 0), "watermark with the recipe book open");
		toggleRecipeBook(ctx);
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
	}

	private static int fullCount() {
		int n = 0;
		for (int i = 0; i < 27; i++) n += i % 3 == 0 ? 64 : 1 + i;
		return n;
	}

	// ------------------------------------------------------------------ drop protection

	private static void dropProtection(ClientGameTestContext ctx, TestSingleplayerContext world) {
		// In the world: the drop key on a held shulker box needs a second press.
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(2));
		ctx.waitTicks(2);
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(4);
		check(ctx.computeOnClient(mc -> !mc.player.getInventory().getItem(2).isEmpty()), "first Q keeps a held shulker box");
		ctx.takeScreenshot("inv-13-drop-protection-world");
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(4);
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(2).isEmpty()), "second Q drops it");
		// Ordinary items drop at once.
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(6));
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(4);
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(6).getCount() == 15), "a pearl drops on the first Q");

		// In the inventory: the drop key over a slot.
		world.getServer().runCommand("item replace entity @a hotbar.2 with shulker_box");
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
		ctx.waitTicks(4);
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitForScreen(InventoryScreen.class);
		hoverPlayerSlot(ctx, 2);
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(4);
		check(ctx.computeOnClient(mc -> !mc.player.getInventory().getItem(2).isEmpty()), "first Q over a shulker box slot keeps it");
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(4);
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(2).isEmpty()), "second Q over the slot drops it");
		hoverPlayerSlot(ctx, 6);
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(4);
		check(ctx.computeOnClient(mc -> mc.player.getInventory().getItem(6).getCount() == 14), "a pearl drops from a slot on the first Q");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		world.getServer().runCommand("item replace entity @a hotbar.2 with shulker_box");
		world.getServer().runCommand("kill @e[type=item]");
		ctx.waitTicks(4);
	}

	// ------------------------------------------------------------------ containers

	private record Block(String name, String state, BlockPos second, String secondState) {
		Block(String name, String state) {
			this(name, state, null, null);
		}
	}

	private static void containers(ClientGameTestContext ctx, TestSingleplayerContext world) {
		String chestItems = "{Items:[{Slot:0b,id:\"minecraft:diamond\",count:5},{Slot:4b,id:\"minecraft:ender_pearl\",count:16}]}";
		List<Block> blocks = List.of(
			new Block("chest", "chest[facing=north]" + chestItems),
			new Block("double-chest", "chest[facing=north,type=left]" + chestItems, AT.east(), "chest[facing=north,type=right]"),
			new Block("barrel", "barrel[facing=north]" + chestItems),
			new Block("shulker-box", "blue_shulker_box" + chestItems),
			new Block("ender-chest", "ender_chest[facing=north]"),
			new Block("hopper", "hopper"),
			new Block("dispenser", "dispenser[facing=north]"),
			new Block("dropper", "dropper[facing=north]"),
			new Block("furnace", "furnace[facing=north]"),
			new Block("blast-furnace", "blast_furnace[facing=north]"),
			new Block("smoker", "smoker[facing=north]"),
			new Block("crafting-table", "crafting_table"),
			new Block("brewing-stand", "brewing_stand"),
			new Block("anvil", "anvil[facing=north]"),
			new Block("enchanting-table", "enchanting_table"),
			new Block("smithing-table", "smithing_table"),
			new Block("grindstone", "grindstone[face=floor,facing=north]"),
			new Block("stonecutter", "stonecutter[facing=north]"),
			new Block("loom", "loom[facing=north]"),
			new Block("cartography-table", "cartography_table"),
			new Block("beacon", "beacon"));
		int n = 20;
		for (Block b : blocks) {
			world.getServer().runCommand("setblock " + AT.east().getX() + " " + AT.getY() + " " + AT.getZ() + " air");
			world.getServer().runCommand("setblock " + AT.getX() + " " + AT.getY() + " " + AT.getZ() + " air");
			ctx.waitTicks(1);
			world.getServer().runCommand("setblock " + AT.getX() + " " + AT.getY() + " " + AT.getZ() + " " + b.state());
			if (b.second() != null) {
				world.getServer().runCommand("setblock " + b.second().getX() + " " + b.second().getY() + " " + b.second().getZ() + " " + b.secondState());
			}
			ctx.waitTicks(3);
			ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
				new BlockHitResult(Vec3.atCenterOf(AT).add(0, 0, -0.5), Direction.NORTH, AT, false)));
			boolean opened = false;
			for (int i = 0; i < 40 && !opened; i++) {
				ctx.waitTicks(1);
				opened = ctx.computeOnClient(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?>);
			}
			check(opened, b.name() + " opened");
			if (!opened) continue;
			ctx.waitTicks(3);
			restCursor(ctx);
			ctx.waitTicks(2);
			String name = "inv-" + n++ + "-" + b.name();
			ctx.takeScreenshot(name);
			String info = ctx.computeOnClient(mc -> describe(mc));
			System.out.println("[inventory-qa] " + b.name() + ": " + info);
			check(ctx.computeOnClient(QaInventoryTests::watermarkFits), b.name() + " watermark placement is sane: " + info);
			if (b.name().equals("chest")) {
				// A shulker box tooltip with Shift inside a chest screen.
				hoverPlayerSlot(ctx, 0);
				ctx.getInput().holdShift();
				ctx.waitTicks(3);
				ctx.takeScreenshot("inv-" + n++ + "-chest-shulker-shift");
				ctx.getInput().releaseShift();
				// Search works in chests too.
				ctx.getInput().holdControl();
				ctx.getInput().pressKey(InputConstants.KEY_F);
				ctx.getInput().releaseControl();
				typeReal(ctx, "diamond");
				ctx.waitTicks(2);
				restCursor(ctx);
				ctx.waitTicks(2);
				ctx.takeScreenshot("inv-" + n++ + "-chest-search");
				// The chest closing while still typing (the server can close it) must turn text input off.
				ctx.runOnClient(mc -> mc.player.closeContainer());
				ctx.waitTicks(3);
				check(ctx.computeOnClient(QaInventoryTests::textInputOff), "text input off when a chest closes mid-search");
				continue;
			}
			if (b.name().equals("crafting-table")) {
				toggleRecipeBook(ctx);
				restCursor(ctx);
				ctx.waitTicks(3);
				ctx.takeScreenshot("inv-" + n++ + "-crafting-recipe-book");
				check(ctx.computeOnClient(QaInventoryTests::watermarkFits), "crafting table + recipe book watermark");
				toggleRecipeBook(ctx);
			}
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(3);
		}
		world.getServer().runCommand("setblock " + AT.east().getX() + " " + AT.getY() + " " + AT.getZ() + " air");
		world.getServer().runCommand("setblock " + AT.getX() + " " + AT.getY() + " " + AT.getZ() + " chest[facing=north]" + chestItems);
		// The setting turns the mark off.
		openAt(ctx);
		ctx.runOnClient(mc -> Modules.INVENTORY.watermark.set(false));
		ctx.waitTicks(2);
		check(ctx.computeOnClient(mc -> watermarkTop(mc) < 0), "watermark setting off hides it");
		ctx.takeScreenshot("inv-" + n + "-chest-watermark-off");
		ctx.runOnClient(mc -> Modules.INVENTORY.watermark.set(true));
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
	}

	private static void openAt(ClientGameTestContext ctx) {
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(AT).add(0, 0, -0.5), Direction.NORTH, AT, false)));
		for (int i = 0; i < 40; i++) {
			ctx.waitTicks(1);
			if (ctx.computeOnClient(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?>)) break;
		}
		ctx.waitTicks(3);
		restCursor(ctx);
		ctx.waitTicks(2);
	}

	// ------------------------------------------------------------------ GUI scales and window sizes

	private static void scales(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("setblock " + AT.east().getX() + " " + AT.getY() + " " + AT.getZ() + " chest[facing=north,type=right]");
		world.getServer().runCommand("setblock " + AT.getX() + " " + AT.getY() + " " + AT.getZ() + " chest[facing=north,type=left]");
		int[][] sizes = {{1920, 1080, 3}, {1920, 1080, 4}, {1280, 720, 4}, {854, 480, 4}, {854, 480, 3}, {1280, 960, 4}};
		for (int[] s : sizes) {
			ctx.getInput().resizeWindow(s[0], s[1]);
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(s[2]);
				mc.resizeGui();
			});
			ctx.waitTicks(3);
			String tag = s[0] + "x" + s[1] + "-gui" + s[2];
			// Survival inventory.
			ctx.getInput().pressKey(o -> o.keyInventory);
			ctx.waitForScreen(InventoryScreen.class);
			ctx.waitTicks(3);
			restCursor(ctx);
			ctx.waitTicks(2);
			ctx.takeScreenshot("inv-s-" + tag + "-inventory");
			String info = ctx.computeOnClient(QaInventoryTests::describe);
			System.out.println("[inventory-qa] inventory " + tag + ": " + info);
			check(ctx.computeOnClient(QaInventoryTests::watermarkFits), "inventory " + tag + " watermark fits: " + info);
			hoverPlayerSlot(ctx, 1);
			ctx.getInput().holdShift();
			ctx.waitTicks(3);
			ctx.takeScreenshot("inv-s-" + tag + "-shulker-shift");
			ctx.getInput().releaseShift();
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(2);
			// Double chest.
			openAt(ctx);
			ctx.takeScreenshot("inv-s-" + tag + "-double-chest");
			info = ctx.computeOnClient(QaInventoryTests::describe);
			System.out.println("[inventory-qa] double chest " + tag + ": " + info);
			check(ctx.computeOnClient(QaInventoryTests::watermarkFits), "double chest " + tag + " watermark fits: " + info);
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			ctx.waitTicks(2);
		}
		ctx.getInput().resizeWindow(854, 480);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(0);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
	}

	// ------------------------------------------------------------------ creative

	private static void creative(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode creative @a");
		ctx.waitTicks(5);
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitForScreen(CreativeModeInventoryScreen.class);
		ctx.waitTicks(3);
		restCursor(ctx);
		ctx.waitTicks(2);
		ctx.takeScreenshot("inv-60-creative");
		String info = ctx.computeOnClient(QaInventoryTests::describe);
		System.out.println("[inventory-qa] creative: " + info);
		check(ctx.computeOnClient(QaInventoryTests::watermarkFits), "creative watermark below the tabs: " + info);
		// The creative inventory tab, then the shulker box with Shift.
		ctx.runOnClient(mc -> {
			var screen = (CreativeModeInventoryScreen) mc.gui.screen();
			try {
				var m = CreativeModeInventoryScreen.class.getDeclaredMethod("selectTab", net.minecraft.world.item.CreativeModeTab.class);
				m.setAccessible(true);
				m.invoke(screen, net.minecraft.world.item.CreativeModeTabs.tabs().stream()
					.filter(t -> t.getType() == net.minecraft.world.item.CreativeModeTab.Type.INVENTORY).findFirst().orElseThrow());
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		ctx.waitTicks(3);
		hoverPlayerSlot(ctx, 0);
		ctx.takeScreenshot("inv-61-creative-shulker-hint");
		ctx.getInput().holdShift();
		ctx.waitTicks(3);
		ctx.takeScreenshot("inv-62-creative-shulker-shift");
		ctx.getInput().releaseShift();
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		world.getServer().runCommand("gamemode survival @a");
		ctx.waitTicks(5);
	}

	// ------------------------------------------------------------------ HUD modules

	private static void huds(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> {
			Modules.byId("inventory_hud").setEnabled(true);
			Modules.byId("item_counter").setEnabled(true);
			Modules.byId("totem_counter").setEnabled(true);
			Modules.byId("pearl_counter").setEnabled(true);
			Modules.byId("potion_counter").setEnabled(true);
			Modules.byId("gapple_counter").setEnabled(true);
			Modules.byId("arrow_counter").setEnabled(true);
			mc.player.getInventory().setSelectedSlot(5);
		});
		ctx.waitTicks(5);
		ctx.takeScreenshot("inv-70-huds-potion-held");
		String potions = ctx.computeOnClient(mc -> hudText(mc, "item_counter"));
		System.out.println("[inventory-qa] item counter holding Healing II splash: " + potions);
		check("x2".equals(potions), "item counter counts only the held potion type (x2, not the Swiftness one), got " + potions);
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(6));
		ctx.waitTicks(3);
		String pearls = ctx.computeOnClient(mc -> hudText(mc, "item_counter"));
		check("x30".equals(pearls), "item counter counts pearls across slots (x30), got " + pearls);
		String totems = ctx.computeOnClient(mc -> hudText(mc, "totem_counter"));
		check("x2".equals(totems), "totem counter includes the offhand (x2), got " + totems);
		ctx.takeScreenshot("inv-71-huds-pearls-held");
		// Holding nothing hides the item counter.
		ctx.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(8));
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> !Modules.byId("item_counter").enabled || !((com.stellarclient.hud.HudModule) Modules.byId("item_counter")).shouldRender(mc)),
			"item counter hidden with an empty hand");
		ctx.takeScreenshot("inv-72-huds-empty-hand");
		// The HUD inside an open inventory.
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitForScreen(InventoryScreen.class);
		ctx.waitTicks(3);
		ctx.takeScreenshot("inv-73-huds-inventory-open");
		check(ctx.computeOnClient(mc -> !((com.stellarclient.hud.HudModule) Modules.byId("inventory_hud")).shouldRender(mc)),
			"inventory HUD steps aside while a container is open");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		// Inventory HUD hides with an empty main inventory.
		world.getServer().runCommand("clear @a");
		ctx.waitTicks(5);
		check(ctx.computeOnClient(mc -> !((com.stellarclient.hud.HudModule) Modules.byId("inventory_hud")).shouldRender(mc)), "inventory HUD hides when empty");
		ctx.takeScreenshot("inv-74-huds-empty-inventory");
		ctx.runOnClient(StellarClientGameTest::resetAll);
	}

	private static String hudText(Minecraft mc, String id) {
		var m = (com.stellarclient.hud.HudModule) Modules.byId(id);
		if (!m.shouldRender(mc)) return null;
		try {
			var f = com.stellarclient.hud.IconText.class.getDeclaredMethod("current", Minecraft.class);
			f.setAccessible(true);
			return (String) f.invoke(m, mc);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	// ------------------------------------------------------------------ helpers

	private static int watermarkTop(Minecraft mc) {
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s)) return -1;
		return ContainerWatermark.top(s, (int) read(s, "topPos"), (int) read(s, "imageHeight"));
	}

	/** The mark is either hidden, or below every active slot and inside the window. */
	private static boolean watermarkFits(Minecraft mc) {
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s)) return false;
		int top = watermarkTop(mc);
		if (top < 0) return true;
		int topPos = read(s, "topPos");
		for (Slot slot : s.getMenu().slots) {
			if (slot.isActive() && topPos + slot.y + 16 > top) return false;
		}
		return top + 10 <= s.height;
	}

	private static String describe(Minecraft mc) {
		if (!(mc.gui.screen() instanceof AbstractContainerScreen<?> s)) return String.valueOf(mc.gui.screen());
		return s.getClass().getSimpleName() + " gui=" + s.width + "x" + s.height + " panel=" + (int) read(s, "leftPos") + "," + (int) read(s, "topPos")
			+ " " + (int) read(s, "imageWidth") + "x" + (int) read(s, "imageHeight") + " mark=" + watermarkTop(mc);
	}

	private static List<String> tooltip(ClientGameTestContext ctx, int inventorySlot) {
		return ctx.computeOnClient(mc -> Screen.getTooltipFromItem(mc, mc.player.getInventory().getItem(inventorySlot)).stream()
			.map(c -> c.getString()).toList());
	}

	/** Puts the cursor over the slot showing the player's inventory slot {@code index}. */
	static void hoverPlayerSlot(ClientGameTestContext ctx, int index) {
		// Creative wraps player slots and renumbers them, so match the stack itself as well as the index.
		hoverSlot(ctx, slot -> {
			if (!(slot.container instanceof Inventory) || !slot.isActive()) return false;
			ItemStack stack = Minecraft.getInstance().player.getInventory().getItem(index);
			return stack.isEmpty() ? slot.getContainerSlot() == index : slot.getItem() == stack;
		});
		ctx.waitTicks(3);
	}

	private static void hoverSlot(ClientGameTestContext ctx, Predicate<Slot> which) {
		double[] at = ctx.computeOnClient(mc -> {
			AbstractContainerScreen<?> s = (AbstractContainerScreen<?>) mc.gui.screen();
			Slot slot = null;
			for (Slot candidate : s.getMenu().slots) {
				if (which.test(candidate)) slot = candidate;
			}
			if (slot == null) throw new AssertionError("No such slot in " + s.getClass().getSimpleName());
			int scale = mc.getWindow().getGuiScale();
			return new double[] {((int) read(s, "leftPos") + slot.x + 8) * (double) scale, ((int) read(s, "topPos") + slot.y + 8) * (double) scale};
		});
		ctx.getInput().setCursorPos(at[0], at[1]);
	}

	/** Whether the window's (SDL) text input is on; in 26.x typed letters only arrive while it is. */
	private static boolean textInputOn(Minecraft mc) {
		//? if !=1.21.4 {
		//? if >=26.1 {
		try {
			java.lang.reflect.Field f = com.mojang.blaze3d.platform.TextInputManager.class.getDeclaredField("textInputEnabled");
			f.setAccessible(true);
			return f.getBoolean(mc.textInputManager());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		//?} else
		/*return true; // no text input switch before 26.1: the window always sends characters*/
		//?} else {
		/*try {
			java.lang.reflect.Field f = com.mojang.blaze3d.platform.TextInputManager.class.getDeclaredField("textInputEnabled");
			f.setAccessible(true);
			return f.getBoolean(mc.textInputManager());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
		*///?}
	}

	/** Whether text input is off again. Before 26.1 there is no switch to leave on, so nothing to check. */
	private static boolean textInputOff(Minecraft mc) {
		//? if >=26.1 {
		return !textInputOn(mc);
		//?} else
		/*return true;*/
	}

	/**
	 * Types like a real keyboard: TestInput.typeChars hands characters to the game directly, but a real window
	 * only sends them while text input is on. So check it's on first, then type.
	 */
	private static void typeReal(ClientGameTestContext ctx, String text) {
		ctx.waitTicks(1);
		check(ctx.computeOnClient(QaInventoryTests::textInputOn), "text input on before typing '" + text + "' into the inventory search");
		ctx.getInput().typeChars(text);
	}

	static void restCursor(ClientGameTestContext ctx) {
		double[] at = ctx.computeOnClient(mc -> new double[] {mc.getWindow().getScreenWidth() * 0.04, mc.getWindow().getScreenHeight() * 0.5});
		ctx.getInput().setCursorPos(at[0], at[1]);
	}

	private static void toggleRecipeBook(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			Screen s = mc.gui.screen();
			for (var child : s.children()) {
				if (child instanceof net.minecraft.client.gui.components.ImageButton b) {
					//? if >=1.21.9
					b.onPress(new net.minecraft.client.input.KeyEvent(InputConstants.KEY_RETURN, 0, 0));
					//? else
					//b.onPress();
					return;
				}
			}
			throw new AssertionError("No recipe book button");
		});
		ctx.waitTicks(2);
	}

	@SuppressWarnings("unchecked")
	private static <T> T read(Object o, String name) {
		for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
			try {
				java.lang.reflect.Field f = c.getDeclaredField(name);
				f.setAccessible(true);
				return (T) f.get(o);
			} catch (NoSuchFieldException e) {
				// look in the superclass
			} catch (IllegalAccessException e) {
				throw new AssertionError(e);
			}
		}
		throw new AssertionError("No field " + name + " on " + o.getClass().getName());
	}
}
//?}
