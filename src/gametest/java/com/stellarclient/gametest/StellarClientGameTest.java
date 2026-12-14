package com.stellarclient.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.HudEditorScreen;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Drives the Stellar menu and HUD editor in a real game and saves screenshots of each step.
 * Run with: gradlew runClientGameTest
 */
public class StellarClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext ctx) {
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.waitTicks(60);
			ctx.takeScreenshot("stellar-1-hud");

			// Right Shift opens the menu through the real keybind.
			ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
			ctx.waitForScreen(StellarMenuScreen.class);
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-2-menu");

			ctx.getInput().typeChars("key");
			ctx.waitTicks(5);
			ctx.takeScreenshot("stellar-3-search");

			HudModule keystrokes = StellarHud.MODULES.stream().filter(m -> m.id().equals("keystrokes")).findFirst().orElseThrow();
			ctx.setScreen(() -> new StellarMenuScreen(keystrokes));
			ctx.waitTicks(10);
			ctx.takeScreenshot("stellar-4-settings");

			// HUD editor: drag the FPS element with the mouse and check that it moved.
			HudModule fps = StellarHud.MODULES.get(0);
			ctx.setScreen(() -> new HudEditorScreen(null, fps));
			ctx.waitTicks(5);
			int[] before = ctx.computeOnClient(mc -> new int[] {
				fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
				fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()),
				mc.getWindow().getGuiScale(),
			});
			int scale = before[2];
			ctx.getInput().setCursorPos((before[0] + 4) * scale, (before[1] + 4) * scale);
			ctx.waitTick();
			ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTick();
			for (int i = 0; i < 10; i++) {
				ctx.getInput().moveCursor(12 * scale, 6 * scale);
				ctx.waitTick();
			}
			ctx.takeScreenshot("stellar-5-editor-dragging");
			ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
			ctx.waitTicks(5);
			int[] after = ctx.computeOnClient(mc -> new int[] {
				fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
				fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()),
			});
			if (after[0] <= before[0] || after[1] <= before[1]) {
				throw new AssertionError("FPS element did not move: " + before[0] + "," + before[1] + " -> " + after[0] + "," + after[1]);
			}

			// Undo puts it back.
			ctx.getInput().holdControl();
			ctx.getInput().pressKey(InputConstants.KEY_Z);
			ctx.getInput().releaseControl();
			ctx.waitTicks(2);
			int[] undone = ctx.computeOnClient(mc -> new int[] {
				fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
				fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()),
			});
			if (undone[0] != before[0] || undone[1] != before[1]) {
				throw new AssertionError("Undo did not restore the FPS element position: " + undone[0] + "," + undone[1]);
			}
			ctx.takeScreenshot("stellar-6-editor-undo");

			// Ctrl+Y redoes the move.
			ctx.getInput().holdControl();
			ctx.getInput().pressKey(InputConstants.KEY_Y);
			ctx.getInput().releaseControl();
			ctx.waitTicks(2);
			int[] redone = ctx.computeOnClient(mc -> new int[] {
				fps.screenLeft(mc, mc.getWindow().getGuiScaledWidth()),
				fps.screenTop(mc, mc.getWindow().getGuiScaledHeight()),
			});
			if (redone[0] != after[0] || redone[1] != after[1]) {
				throw new AssertionError("Redo did not reapply the move: " + redone[0] + "," + redone[1]);
			}
			// Undo again so the saved layout is left as it was.
			ctx.getInput().holdControl();
			ctx.getInput().pressKey(InputConstants.KEY_Z);
			ctx.getInput().releaseControl();
			ctx.waitTicks(2);
			ctx.setScreen(() -> null);
		}
	}
}
