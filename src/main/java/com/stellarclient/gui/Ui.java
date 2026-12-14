package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Small drawing helpers shared by Stellar's screens. */
public final class Ui {
	public static final int TOGGLE_W = 20;
	public static final int TOGGLE_H = 10;

	private Ui() {
	}

	/** An on/off switch: purple track with the knob on the right when on. */
	public static void toggle(GuiGraphicsExtractor g, int x, int y, boolean on) {
		Theme.rounded(g, x, y, TOGGLE_W, TOGGLE_H, 2, on ? Theme.PRIMARY : 0xFF3F3F46);
		int knobX = on ? x + TOGGLE_W - 9 : x + 1;
		Theme.rounded(g, knobX, y + 1, 8, 8, 2, on ? Theme.TEXT : 0xFFA1A1AA);
	}

	/** Cuts text to fit maxWidth, adding an ellipsis when it was too long. */
	public static String ellipsize(Font font, String text, int maxWidth) {
		if (font.width(text) <= maxWidth) return text;
		String dots = "…";
		int end = text.length();
		while (end > 0 && font.width(text.substring(0, end) + dots) > maxWidth) end--;
		return text.substring(0, end).stripTrailing() + dots;
	}

	public static boolean inside(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}

	public static void click() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0f));
	}

	/** Ctrl held: from the event's modifiers, or the live key state when the event carries none. */
	public static boolean ctrl(InputWithModifiers event) {
		return event.hasControlDown() || InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
			|| InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
	}

	public static boolean shift(InputWithModifiers event) {
		return event.hasShiftDown() || InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)
			|| InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);
	}
}
