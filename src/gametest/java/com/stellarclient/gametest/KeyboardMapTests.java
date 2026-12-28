package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.chat.AbilityKeysModule;
import com.stellarclient.module.Modules;
import com.stellarclient.movement.KeybindsScreen;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * STELLAR_GAMETEST_ONLY=keyboardmap: the keyboard on the Keybinds page. Keys in use lit, a clash in red, the
 * hovered row's key ringed, a key's tooltip, clicking a key to list only its binds, clicking a key to give it to
 * a bind that is listening, and the small-window view where the keyboard swaps with the list.
 * Screenshots: stellar-keyboard-*.
 */
final class KeyboardMapTests {
	private KeyboardMapTests() {
	}

	private static void wait(ClientGameTestContext ctx, long ms) {
		for (long t = 0; t < ms; t += 50) {
			ctx.runOnClient(mc -> {
				try {
					Thread.sleep(50);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
			ctx.waitTicks(1);
		}
	}

	private static KeybindsScreen screen(net.minecraft.client.Minecraft mc) {
		return (KeybindsScreen) mc.gui.screen();
	}

	/** Moves the real cursor to a GUI point. */
	private static void cursor(ClientGameTestContext ctx, float[] gui, String what) {
		if (gui == null) throw new AssertionError("Keyboard: no " + what + " on screen");
		double scale = ctx.computeOnClient(mc -> (double) mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(gui[0] * scale, gui[1] * scale);
		ctx.waitTicks(1);
	}

	private static void scale(ClientGameTestContext ctx, int scale) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
		ctx.waitTicks(2);
	}

	static void run(ClientGameTestContext ctx) {
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.waitTicks(40);
			ctx.getInput().resizeWindow(1280, 720);
			ctx.waitTicks(20);
			System.out.println("[keyboardmap] window resized");
			scale(ctx, 2);
			ctx.runOnClient(mc -> {
				// Drop on F clashes with Swap Offhand; an Ability Key on R shows on the keyboard too.
				mc.options.keyDrop.setKey(mc.options.keySwapOffhand.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
				Modules.ABILITY_KEYS.setEnabled(true);
				AbilityKeysModule.Key k = Modules.ABILITY_KEYS.keys.add();
				k.setKey(com.stellarclient.compat.Keys.KEYBOARD.getOrCreate(InputConstants.KEY_R));
				k.setText("/ability 1");
			});
			ctx.setScreen(() -> new KeybindsScreen(null));
			System.out.println("[keyboardmap] page open");
			wait(ctx, 500);
			if (ctx.computeOnClient(mc -> screen(mc).testKeyboardKey("key.keyboard.w")) == null) {
				throw new AssertionError("Keyboard: not beside the list at GUI scale 2");
			}
			ctx.takeScreenshot("stellar-keyboard-side");

			// The hovered row's key is ringed on the keyboard.
			cursor(ctx, ctx.computeOnClient(mc -> screen(mc).testKeyCentre("Jump")), "Jump row");
			wait(ctx, 300);
			ctx.takeScreenshot("stellar-keyboard-row-ring");

			// A key's tooltip says what is on it.
			cursor(ctx, ctx.computeOnClient(mc -> screen(mc).testKeyboardKey("key.keyboard.f")), "F key");
			wait(ctx, 900);
			ctx.takeScreenshot("stellar-keyboard-tooltip");

			// Click F: only the binds on F are listed; click it again for all of them.
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			wait(ctx, 300);
			String filter = ctx.computeOnClient(mc -> screen(mc).testKeyFilter());
			if (!"key.keyboard.f".equals(filter)) throw new AssertionError("Keyboard: clicking F filtered to " + filter);
			if (ctx.computeOnClient(mc -> screen(mc).testKeyCentre("Jump")) != null) throw new AssertionError("Keyboard: Jump listed under F");
			String swap = ctx.computeOnClient(mc -> net.minecraft.network.chat.Component.translatable(mc.options.keySwapOffhand.getName()).getString());
			if (ctx.computeOnClient(mc -> screen(mc).testKeyCentre(swap)) == null) throw new AssertionError("Keyboard: " + swap + " not listed under F");
			ctx.takeScreenshot("stellar-keyboard-filter");
			cursor(ctx, ctx.computeOnClient(mc -> screen(mc).testKeyboardKey("key.keyboard.f")), "F key");
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			wait(ctx, 200);
			if (ctx.computeOnClient(mc -> screen(mc).testKeyFilter()) != null) throw new AssertionError("Keyboard: second click kept the filter");
			System.out.println("[keyboardmap] filter ok");

			// Click Jump's key, then V on the keyboard: Jump is on V.
			cursor(ctx, ctx.computeOnClient(mc -> screen(mc).testKeyCentre("Jump")), "Jump row");
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			wait(ctx, 200);
			cursor(ctx, ctx.computeOnClient(mc -> screen(mc).testKeyboardKey("key.keyboard.v")), "V key");
			wait(ctx, 200);
			ctx.takeScreenshot("stellar-keyboard-listening");
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			wait(ctx, 200);
			String jump = ctx.computeOnClient(mc -> mc.options.keyJump.saveString());
			if (!jump.equals("key.keyboard.v")) throw new AssertionError("Keyboard: clicking V while listening gave Jump " + jump);
			System.out.println("[keyboardmap] bind by click ok");
			// And a mouse button on the drawn mouse.
			cursor(ctx, ctx.computeOnClient(mc -> screen(mc).testKeyCentre("Jump")), "Jump row");
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			wait(ctx, 200);
			String mouse4 = ctx.computeOnClient(mc -> InputConstants.Type.MOUSE.getOrCreate(InputConstants.MOUSE_BUTTON_LEFT + 3).getName());
			cursor(ctx, ctx.computeOnClient(mc -> screen(mc).testKeyboardKey(mouse4)), "mouse button 4");
			ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
			wait(ctx, 200);
			jump = ctx.computeOnClient(mc -> mc.options.keyJump.saveString());
			if (!jump.equals(mouse4)) throw new AssertionError("Keyboard: clicking mouse button 4 gave Jump " + jump);
			System.out.println("[keyboardmap] mouse button ok: " + jump);
			wait(ctx, 300);
			ctx.takeScreenshot("stellar-keyboard-rebound");

			// A small window: the list, with a keyboard button that swaps it for the keyboard.
			ctx.getInput().setCursorPos(2, 2);
			scale(ctx, 3);
			ctx.setScreen(() -> new KeybindsScreen(null));
			wait(ctx, 400);
			if (ctx.computeOnClient(mc -> screen(mc).testKeyboardKey("key.keyboard.w")) != null) {
				throw new AssertionError("Keyboard: shown over the list on a small window");
			}
			ctx.takeScreenshot("stellar-keyboard-small-list");
			ctx.runOnClient(mc -> screen(mc).testToggleKeyboard());
			wait(ctx, 400);
			if (ctx.computeOnClient(mc -> screen(mc).testKeyboardKey("key.keyboard.w")) == null) {
				throw new AssertionError("Keyboard: the button didn't show it");
			}
			ctx.takeScreenshot("stellar-keyboard-small-board");

			ctx.setScreen(() -> null);
			ctx.runOnClient(mc -> {
				mc.options.keyDrop.setKey(mc.options.keyDrop.getDefaultKey());
				mc.options.keyJump.setKey(mc.options.keyJump.getDefaultKey());
				net.minecraft.client.KeyMapping.resetMapping();
				mc.options.guiScale().set(0);
				mc.resizeGui();
			});
			ctx.waitTicks(2);
		}
	}
}
//?}
