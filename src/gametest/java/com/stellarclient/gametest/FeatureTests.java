package com.stellarclient.gametest;

//? if >=26.1 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.modules.CustomTextModule;
import com.stellarclient.hud.modules.StopwatchModule;
import com.stellarclient.inventory.HotbarModule;
import com.stellarclient.inventory.ScrollableTooltipsModule;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.inventory.Slot;

/**
 * STELLAR_GAMETEST_ONLY=features: Time and Weather, Chunk Borders, Stopwatch, Custom Text, Hotbar and its locked
 * slots, and Scrollable Tooltips, driven with real keys and mouse. Pictures are named feature-*.
 */
final class FeatureTests {
	/** Where hover() last put the mouse, in pixels. */
	private static double[] mouse = {0, 0};

	private FeatureTests() {
	}

	/** In a survival world, standing on the ground. */
	static void run(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("gamemode survival @a");
		world.getServer().runCommand("difficulty peaceful");
		world.getServer().runCommand("time set noon");
		ctx.waitTicks(20);
		sky(ctx);
		borders(ctx);
		texts(ctx);
		locks(ctx, world);
		tooltip(ctx, world);
	}

	private static void shot(ClientGameTestContext ctx, String name) {
		ctx.waitTicks(5);
		ctx.takeScreenshot("feature-" + name);
	}

	private static void sky(ClientGameTestContext ctx) {
		var look = Modules.WORLD_LOOK;
		ctx.runOnClient(mc -> mc.player.setXRot(-15));
		shot(ctx, "sky-off");
		boolean rains = ctx.computeOnClient(mc -> mc.level.isRaining());
		ctx.runOnClient(mc -> {
			look.setEnabledQuietly(true);
			look.time.set("Fixed time");
			look.hour.set(0.0);
		});
		shot(ctx, "sky-midnight");
		ctx.runOnClient(mc -> look.hour.set(18.0));
		shot(ctx, "sky-evening");
		ctx.runOnClient(mc -> look.time.set("Server time"));
		for (String weather : new String[] {"Rain", "Thunder", "Snow", "Clear"}) {
			ctx.runOnClient(mc -> look.weather.set(weather));
			ctx.waitTicks(20);
			shot(ctx, "sky-" + weather.toLowerCase(java.util.Locale.ROOT));
			check(ctx.computeOnClient(mc -> mc.level.isRaining()) == rains, "the game's own weather stays as it is with " + weather + " shown");
		}
		ctx.runOnClient(mc -> look.resetToDefaults());
		ctx.runOnClient(mc -> look.setEnabledQuietly(false));
		shot(ctx, "sky-off-again");
	}

	private static void borders(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> mc.gui.hud.toggle()); // nothing yellow or red of ours in the picture
		int before = lines(ctx);
		var entry = net.minecraft.client.gui.components.debug.DebugScreenEntries.CHUNK_BORDERS;
		ctx.runOnClient(mc -> mc.debugEntries.toggleStatus(entry));
		int f3 = lines(ctx);
		ctx.runOnClient(mc -> mc.debugEntries.toggleStatus(entry));
		ctx.runOnClient(mc -> Modules.CHUNK_BORDERS.setEnabledQuietly(true));
		int ours = lines(ctx);
		check(ctx.computeOnClient(mc -> !mc.debugEntries.isCurrentlyEnabled(entry)), "the player's own F3+G choice isn't touched");
		ctx.runOnClient(mc -> Modules.CHUNK_BORDERS.setEnabledQuietly(false));
		int after = lines(ctx);
		ctx.runOnClient(mc -> mc.gui.hud.toggle());
		System.out.println("[Stellar] border pixels: before " + before + ", F3+G " + f3 + ", ours " + ours + ", after " + after);
		check(before == 0 && after == 0, "no border lines before and after");
		check(f3 > 200 && Math.abs(ours - f3) < f3 / 5, "the same border lines as F3+G");
	}

	/**
	 * How many pixels of a real F2 screenshot are yellow or red. Fabric's own screenshots draw the frame once more,
	 * and lines like these only live for one.
	 */
	private static int lines(ClientGameTestContext ctx) {
		ctx.waitTicks(10);
		java.nio.file.Path dir = ctx.computeOnClient(mc -> mc.gameDirectory.toPath().resolve("screenshots"));
		java.util.Set<java.nio.file.Path> had = pictures(dir);
		ctx.getInput().pressKey(o -> o.keyScreenshot);
		java.nio.file.Path[] found = new java.nio.file.Path[1];
		ctx.waitFor(mc -> {
			for (java.nio.file.Path p : pictures(dir)) if (!had.contains(p)) found[0] = p;
			return found[0] != null;
		}, 200);
		ctx.waitTicks(20); // it is written on another thread
		try {
			var picture = javax.imageio.ImageIO.read(found[0].toFile());
			int n = 0;
			for (int y = 0; y < picture.getHeight(); y++) for (int x = 0; x < picture.getWidth(); x++) {
				int rgb = picture.getRGB(x, y), r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
				if (r > 170 && b < 90 && (g > 170 || g < 90)) n++;
			}
			return n;
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	private static java.util.Set<java.nio.file.Path> pictures(java.nio.file.Path dir) {
		try (var files = java.nio.file.Files.list(dir)) {
			return files.filter(p -> p.toString().endsWith(".png")).collect(java.util.stream.Collectors.toSet());
		} catch (java.io.IOException e) {
			return java.util.Set.of();
		}
	}

	private static void texts(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			Module stopwatch = Modules.byId("stopwatch"), custom = Modules.byId("custom_text"), keys = Modules.byId("keystrokes");
			stopwatch.setEnabledQuietly(true);
			custom.setEnabledQuietly(true);
			keys.setEnabledQuietly(true);
			((CustomTextModule) custom).text.set("{fps} FPS at {x} {y} {z} on {server}, {time}");
			for (var setting : keys.settings()) {
				if (setting instanceof com.stellarclient.setting.BooleanSetting b && setting.id().startsWith("show")) b.set(true);
			}
		});
		shot(ctx, "hud-texts");
		ctx.runOnClient(mc -> {
			Modules.byId("stopwatch").setEnabledQuietly(false);
			Modules.byId("custom_text").setEnabledQuietly(false);
			Modules.byId("keystrokes").resetToDefaults();
			Modules.byId("keystrokes").setEnabledQuietly(false);
		});
	}

	private static void locks(ClientGameTestContext ctx, TestSingleplayerContext world) {
		HotbarModule hotbar = Modules.HOTBAR;
		world.getServer().runCommand("clear @a");
		world.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:diamond 32");
		world.getServer().runCommand("item replace entity @a hotbar.1 with minecraft:stone 32");
		ctx.runOnClient(mc -> {
			hotbar.setEnabledQuietly(true);
			hotbar.key().setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_L));
			KeyMapping.resetMapping();
			mc.player.getInventory().setSelectedSlot(0);
		});
		ctx.waitTicks(10);
		check(count(ctx, 0) == 32 && count(ctx, 1) == 32, "the test items are there");
		ctx.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		ctx.waitTicks(5);
		hover(ctx, 0);
		ctx.getInput().pressKey(InputConstants.KEY_L);
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> hotbar.locked(0) && !hotbar.locked(1)), "the key locks the slot under the mouse and no other");
		shot(ctx, "locked-slot");
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(5);
		check(count(ctx, 0) == 32, "the drop key leaves a locked slot alone");
		shiftClick(ctx);
		check(count(ctx, 0) == 32, "shift-click leaves a locked slot alone");
		hover(ctx, 1);
		shiftClick(ctx);
		check(count(ctx, 1) == 0, "shift-click still moves a slot that isn't locked");
		world.getServer().runCommand("clear @a minecraft:stone");
		world.getServer().runCommand("item replace entity @a hotbar.1 with minecraft:stone 32");
		ctx.waitTicks(10); // and no double-click with the clicks above
		hover(ctx, 0);
		ctx.getInput().pressKey(InputConstants.KEY_2);
		ctx.waitTicks(5);
		check(item(ctx, 0).equals("diamond") && item(ctx, 1).equals("stone"), "a number key can't swap a locked slot");
		hover(ctx, 1);
		ctx.getInput().pressKey(InputConstants.KEY_1);
		ctx.waitTicks(5);
		check(item(ctx, 0).equals("diamond") && item(ctx, 1).equals("stone"), "nor swap something into it");
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(5);
		check(count(ctx, 1) == 31, "a slot that isn't locked still drops");
		ctx.setScreen(() -> null);
		ctx.waitTicks(5);
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(5);
		check(count(ctx, 0) == 32, "the drop key in the world leaves a locked slot alone");
		ctx.runOnClient(mc -> hotbar.setEnabledQuietly(false));
		ctx.getInput().pressKey(o -> o.keyDrop);
		ctx.waitTicks(5);
		check(count(ctx, 0) == 31, "with the module off it drops as always");

		// The wheel: down goes one slot to the right.
		ctx.getInput().scroll(-1);
		ctx.waitTicks(2);
		check(selected(ctx) == 1, "the wheel moves one slot, as always");
		ctx.runOnClient(mc -> {
			hotbar.setEnabledQuietly(true);
			hotbar.scroll.set("Reversed");
		});
		ctx.getInput().scroll(-1);
		ctx.waitTicks(2);
		check(selected(ctx) == 0, "reversed, it moves the other way");
		ctx.runOnClient(mc -> hotbar.stopAtEnds.set(true));
		ctx.getInput().scroll(-1);
		ctx.waitTicks(2);
		check(selected(ctx) == 0, "it stops at the first slot when asked to");
		ctx.runOnClient(mc -> hotbar.scroll.set("Off"));
		ctx.getInput().scroll(1);
		ctx.waitTicks(2);
		check(selected(ctx) == 0, "off, it does nothing");
		ctx.runOnClient(mc -> {
			hotbar.resetToDefaults();
			hotbar.setEnabledQuietly(false);
		});
	}

	private static void tooltip(ClientGameTestContext ctx, TestSingleplayerContext world) {
		StringBuilder lore = new StringBuilder();
		for (int i = 1; i <= 90; i++) lore.append(i == 1 ? "" : ",").append("'Line ").append(i).append("'");
		world.getServer().runCommand("item replace entity @a hotbar.2 with minecraft:paper[minecraft:lore=[" + lore + "]]");
		ScrollableTooltipsModule tooltips = Modules.SCROLLABLE_TOOLTIPS;
		ctx.runOnClient(mc -> tooltips.setEnabledQuietly(true));
		ctx.waitTicks(5);
		ctx.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
		ctx.waitTicks(5);
		hover(ctx, 2);
		shot(ctx, "tooltip-top");
		check(ctx.computeOnClient(mc -> tooltips.showing()), "the tall tooltip is seen as one");
		ctx.getInput().scroll(-10);
		shot(ctx, "tooltip-scrolled");
		ctx.setScreen(() -> null);
		ctx.runOnClient(mc -> tooltips.setEnabledQuietly(false));
	}

	/** Puts the mouse over a hotbar slot of the open inventory. */
	private static void hover(ClientGameTestContext ctx, int hotbarSlot) {
		double[] at = ctx.computeOnClient(mc -> {
			var screen = (AbstractContainerScreen<?>) mc.gui.screen();
			double scale = mc.getWindow().getGuiScale();
			Slot slot = screen.getMenu().slots.stream()
				.filter(s -> s.container == mc.player.getInventory() && s.getContainerSlot() == hotbarSlot).findFirst().orElseThrow();
			// the inventory panel is 176 x 166, in the middle
			return new double[] {((screen.width - 176) / 2 + slot.x + 8) * scale, ((screen.height - 166) / 2 + slot.y + 8) * scale};
		});
		mouse = at;
		ctx.getInput().setCursorPos(at[0], at[1]);
		ctx.waitTicks(3);
		check(ctx.computeOnClient(mc -> {
			Slot slot = ((ScrollableTooltipsModule.HoveredSlot) mc.gui.screen()).stellar$hovered();
			return slot != null && slot.getContainerSlot() == hotbarSlot;
		}), "the mouse is over hotbar slot " + hotbarSlot);
	}

	/** Shift-clicks where the mouse is. Fabric's own pressMouse always says that no modifier key is down. */
	private static void shiftClick(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			double scale = mc.getWindow().getGuiScale();
			var click = new net.minecraft.client.input.MouseButtonEvent(mouse[0] / scale, mouse[1] / scale,
				new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT, 1));
			if (!click.hasShiftDown()) throw new AssertionError("1 is not Shift in this version");
			mc.gui.screen().mouseClicked(click, false);
			mc.gui.screen().mouseReleased(click);
		});
		ctx.waitTicks(5);
	}

	/** What the server has there: the client alone could be wrong about it. */
	private static int count(ClientGameTestContext ctx, int slot) {
		return ctx.computeOnClient(mc -> mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()).getInventory().getItem(slot).getCount());
	}

	private static String item(ClientGameTestContext ctx, int slot) {
		return ctx.computeOnClient(mc -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
			mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID()).getInventory().getItem(slot).getItem()).getPath());
	}

	private static int selected(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot());
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("Not so: " + what);
		System.out.println("[Stellar] ok: " + what);
	}
}
//?}
