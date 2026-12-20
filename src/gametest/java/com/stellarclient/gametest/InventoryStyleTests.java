package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.inventory.InventoryStyleModule;
import com.stellarclient.module.Modules;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Inventory Style screenshots: each preset on the inventory, a chest, a crafting table and a furnace, at GUI scale 2 and 1. */
final class InventoryStyleTests {
	private static final BlockPos AT = new BlockPos(0, 100, 2);
	private static final String CHEST_ITEMS = "{Items:[{Slot:0b,id:\"diamond_sword\",count:1},{Slot:1b,id:\"golden_apple\",count:12},"
		+ "{Slot:4b,id:\"ender_pearl\",count:16},{Slot:10b,id:\"netherite_chestplate\",count:1},{Slot:13b,id:\"totem_of_undying\",count:1},"
		+ "{Slot:20b,id:\"cooked_beef\",count:48},{Slot:26b,id:\"obsidian\",count:64}]}";

	private InventoryStyleTests() {
	}

	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		QaInventoryTests.setup(ctx, world);
		world.getServer().runCommand("effect clear @a");
		world.getServer().runCommand("item replace entity @a armor.chest with diamond_chestplate");
		ctx.runOnClient(mc -> Modules.INVENTORY.watermark.set(true));
		ctx.getInput().resizeWindow(1280, 720);
		String[] presets = {InventoryStyleModule.VANILLA, InventoryStyleModule.DARK, InventoryStyleModule.MIDNIGHT,
			InventoryStyleModule.GLASS, InventoryStyleModule.CLEAR, InventoryStyleModule.CUSTOM};
		String only = System.getenv("STELLAR_STYLE_PRESETS");
		for (int scale : new int[] {2, 1}) {
			ctx.runOnClient(mc -> {
				mc.options.guiScale().set(scale);
				mc.resizeGui();
			});
			for (String p : presets) {
				if (only != null && !only.contains(p)) continue;
				ctx.runOnClient(mc -> {
					var m = Modules.INVENTORY_STYLE;
					m.setEnabled(!p.equals(InventoryStyleModule.VANILLA));
					m.preset.set(p);
					if (p.equals(InventoryStyleModule.CUSTOM)) {
						m.panelColor.set(0xFF2A1238);
						m.panelOpacity.set(92.0);
						m.slotColor.set(0xFF12081A);
						m.slotOpacity.set(90.0);
						m.slotBorder.set(0xFF5B2C7A);
						m.roundness.set(10.0);
						m.shade.set(60.0);
						m.accentStrip.set(true);
						m.outlineColor.set(0xFFFF7AC8);
						m.hoverColor.set(0xFFFF7AC8);
						m.titleColor.set(0xFFFFD6F0);
						m.titleShadow.set(true);
						m.dim.set(30.0);
						m.blur.set(true);
					}
				});
				String tag = "style-gui" + scale + "-" + p.toLowerCase();
				ctx.getInput().pressKey(o -> o.keyInventory);
				ctx.waitForScreen(InventoryScreen.class);
				ctx.waitTicks(3);
				QaInventoryTests.hoverPlayerSlot(ctx, 9);
				ctx.takeScreenshot(tag + "-inventory");
				ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
				ctx.waitTicks(2);
				open(ctx, world, "chest[facing=north]" + CHEST_ITEMS);
				ctx.takeScreenshot(tag + "-chest");
				close(ctx);
				open(ctx, world, "crafting_table");
				ctx.takeScreenshot(tag + "-crafting");
				close(ctx);
				open(ctx, world, "furnace[facing=north]{Items:[{Slot:0b,id:\"raw_iron\",count:8},{Slot:1b,id:\"coal\",count:5}]}");
				ctx.waitTicks(20);
				ctx.takeScreenshot(tag + "-furnace");
				close(ctx);
				if (scale == 2 && (p.equals(InventoryStyleModule.DARK) || p.equals(InventoryStyleModule.GLASS))) {
					String[] extra = {"anvil", "enchanting_table", "brewing_stand", "smithing_table", "hopper[facing=down]", "barrel[facing=up]"};
					for (String b : extra) {
						open(ctx, world, b);
						ctx.takeScreenshot(tag + "-" + b.replaceAll("\\[.*", ""));
						close(ctx);
					}
					// The recipe book beside the inventory and the crafting table.
					world.getServer().runCommand("recipe give @a *");
					world.getServer().runCommand("give @a sugar 4");
					world.getServer().runCommand("give @a redstone 4");
					ctx.runOnClient(mc -> mc.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING, true));
					open(ctx, world, "crafting_table");
					ctx.waitTicks(5);
					ctx.takeScreenshot(tag + "-crafting-book");
					close(ctx);
					ctx.getInput().pressKey(o -> o.keyInventory);
					ctx.waitForScreen(InventoryScreen.class);
					ctx.waitTicks(5);
					ctx.takeScreenshot(tag + "-inventory-book");
					ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
					ctx.waitTicks(2);
					ctx.runOnClient(mc -> mc.player.getRecipeBook().setOpen(net.minecraft.world.inventory.RecipeBookType.CRAFTING, false));
					// A brew in progress: bubbles, the arrow and the fuel gauge, with the guide beside it.
					String water = "{id:\"minecraft:potion\",count:1,components:{\"minecraft:potion_contents\":{potion:\"minecraft:water\"}}}";
					open(ctx, world, "brewing_stand{Items:[" + water.replace("{id", "{Slot:0b,id") + "," + water.replace("{id", "{Slot:1b,id") + ","
						+ water.replace("{id", "{Slot:2b,id") + ",{Slot:3b,id:\"minecraft:nether_wart\",count:4},{Slot:4b,id:\"minecraft:blaze_powder\",count:8}]}");
					ctx.waitTicks(60);
					ctx.takeScreenshot(tag + "-brewing-active");
					close(ctx);
				}
			}
		}
		world.getServer().runCommand("gamemode creative @a");
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(2);
			mc.resizeGui();
			Modules.INVENTORY_STYLE.setEnabled(true);
			Modules.INVENTORY_STYLE.preset.set(InventoryStyleModule.DARK);
		});
		ctx.waitTicks(5);
		ctx.getInput().pressKey(o -> o.keyInventory);
		ctx.waitTicks(10);
		QaInventoryTests.restCursor(ctx);
		ctx.waitTicks(2);
		ctx.takeScreenshot("style-gui2-dark-creative");
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
		ctx.setScreen(() -> new com.stellarclient.gui.StellarMenuScreen(Modules.INVENTORY_STYLE));
		ctx.waitTicks(10);
		ctx.takeScreenshot("style-settings-page");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		ctx.runOnClient(mc -> Modules.INVENTORY_STYLE.setEnabled(false));
	}

	private static void open(ClientGameTestContext ctx, TestSingleplayerContext world, String state) {
		world.getServer().runCommand("setblock " + AT.getX() + " " + AT.getY() + " " + AT.getZ() + " air");
		ctx.waitTicks(1);
		world.getServer().runCommand("setblock " + AT.getX() + " " + AT.getY() + " " + AT.getZ() + " " + state);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
			new BlockHitResult(Vec3.atCenterOf(AT).add(0, 0, -0.5), Direction.NORTH, AT, false)));
		for (int i = 0; i < 40; i++) {
			ctx.waitTicks(1);
			if (ctx.computeOnClient(mc -> mc.gui.screen() instanceof AbstractContainerScreen<?>)) break;
		}
		ctx.waitTicks(3);
		QaInventoryTests.hoverPlayerSlot(ctx, 9);
		ctx.waitTicks(2);
	}

	private static void close(ClientGameTestContext ctx) {
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(3);
	}
}
//?}
