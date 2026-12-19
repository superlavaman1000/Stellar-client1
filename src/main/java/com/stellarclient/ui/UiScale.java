package com.stellarclient.ui;

import com.mojang.blaze3d.platform.Window;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.core.UiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/**
 * "Stellar menu size": Stellar's screens at their own GUI scale, whatever Minecraft's GUI Scale is.
 *
 * <p>A toolkit screen that takes part ({@link UiScreen#usesUiScale()}) is laid out in a virtual space the size
 * the window would have at the chosen scale, drawn with the pose scaled by {@link #factor}, and gets its
 * mouse position in that space. The scale is a whole number like Minecraft's own, so the UI fonts (one file
 * per scale) and icons are still rasterised at exactly the size they appear: nothing goes soft.
 *
 * <p>Three hooks do the work: {@code UiScreen.init} sets the virtual size, {@code ScreenBackdropMixin} wraps
 * the screen's drawing in {@link #push}/{@link #pop}, and {@code MouseHandlerMixin} divides the mouse by the
 * factor. Screens themselves keep working in plain "GUI pixels".
 */
public final class UiScale {
	private static boolean pushed;
	private static int suspended;

	private UiScale() {
	}

	/** Minecraft's GUI scale right now (1, 2, 3...). */
	public static int real() {
		//? if !=1.21.4 {
		//? if <1.21.2 {
		/*return Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
		*///?} else if >1.21.2 <1.21.6 {
		/*return Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
		*///?} else
		return Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
		//?} else {
		/*return Math.max(1, (int) Minecraft.getInstance().getWindow().getGuiScale());
		*///?}
	}

	/** The largest scale that still leaves a 320x240 screen, like Minecraft's own limit. */
	public static int max() {
		Window w = Minecraft.getInstance().getWindow();
		return Math.max(1, Math.min(w.getWidth() / 320, w.getHeight() / 240));
	}

	/** The scale Stellar's screens are shown at: the player's choice (lowered to fit the window), or Minecraft's. */
	public static int target() {
		//? if =1.21.4 {
		/*if (true) return real(); // 1.21.4 scales the mouse inline in many places, so the menu size option can't apply.
		*///?}
		int chosen = Modules.CUSTOMIZE.chosenScale();
		if (chosen <= 0) return real();
		return Math.max(1, Math.min(chosen, max()));
	}

	/** Pose scale for a screen: 1 for anything that isn't a toolkit screen taking part. */
	public static float factorFor(Screen screen) {
		//? if <=1.21.2
		/*if (true) return 1f; // 1.21 to 1.21.2: no menu size of its own (the mouse could not follow, see MouseHandlerMixin)*/
		if (!(screen instanceof UiScreen ui) || !ui.usesUiScale()) return 1f;
		int real = real();
		int target = target();
		return target == real ? 1f : target / (float) real;
	}

	/** Pose scale of the screen that is open now (1 while suspended for something drawn at Minecraft's scale). */
	public static float factor() {
		if (suspended > 0) return 1f;
		return factorFor(Minecraft.getInstance().gui.screen());
	}

	/** The GUI scale UI text and icons should be rasterised for right now. */
	public static int textScale() {
		if (suspended > 0) return real();
		Screen s = Minecraft.getInstance().gui.screen();
		return s instanceof UiScreen ui && ui.usesUiScale() ? target() : real();
	}

	/** True when {@code (sx, sy)} is exactly the pose scale UI screens draw with (text may then snap to pixels). */
	public static boolean isFactor(float sx, float sy) {
		if (sx != sy) return false;
		return Math.abs(sx - factor()) < 1e-4f;
	}

	/** Scales the pose for the open screen, when it takes part. Paired with {@link #pop}. */
	public static void push(GuiGraphicsExtractor g, Screen screen) {
		float f = factorFor(screen);
		pushed = f != 1f;
		if (!pushed) return;
		g.pose().pushMatrix();
		g.pose().scale(f, f);
	}

	public static void pop(GuiGraphicsExtractor g) {
		if (!pushed) return;
		pushed = false;
		g.pose().popMatrix();
	}

	/** Until {@link #resume()}: draw at Minecraft's own scale (in-game toasts over a scaled screen). */
	public static void suspend() {
		suspended++;
	}

	public static void resume() {
		if (suspended > 0) suspended--;
	}
}
