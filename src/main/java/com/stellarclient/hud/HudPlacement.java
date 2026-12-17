package com.stellarclient.hud;

import net.minecraft.client.Minecraft;

/** Finds a free spot for a HUD element that was just turned on, so it doesn't land on top of another one. */
public final class HudPlacement {
	private static final int STEP = 4;
	private static final int MARGIN = 2;
	/** Height of the vanilla hotbar plus the status rows above it, from the bottom of the screen. */
	private static final int HOTBAR_AREA = 40;

	private HudPlacement() {
	}

	public static void placeIfOverlapping(HudModule module) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.getWindow() == null) return;
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		int w = module.screenWidth(mc);
		int h = module.screenHeight(mc);
		int left = module.screenLeft(mc, sw);
		int top = module.screenTop(mc, sh);
		if (isFree(mc, module, left, top, w, h, sw, sh)) return;

		// Scan columns from the module's own side of the screen inwards, top to bottom.
		boolean fromRight = left + w / 2 > sw / 2;
		for (int col = 0; col <= (sw - w) / STEP; col++) {
			int x = fromRight ? sw - 4 - w - col * STEP * 8 : 4 + col * STEP * 8;
			if (x < 0 || x + w > sw) break;
			for (int y = 4; y + h <= sh - 4; y += STEP) {
				if (isFree(mc, module, x, y, w, h, sw, sh)) {
					module.moveTo(mc, x, y, sw, sh);
					return;
				}
			}
		}
	}

	private static boolean isFree(Minecraft mc, HudModule self, int x, int y, int w, int h, int sw, int sh) {
		// The hotbar with its offhand slots, and the health, armor and food rows above it.
		int hx = sw / 2 - 91 - 29;
		int hw = (91 + 29) * 2;
		if (x < hx + hw && x + w > hx && y + h > sh - HOTBAR_AREA) return false;
		for (HudModule other : StellarHud.MODULES) {
			if (other == self || !other.enabled) continue;
			int ox = other.screenLeft(mc, sw);
			int oy = other.screenTop(mc, sh);
			int ow = other.screenWidth(mc);
			int oh = other.screenHeight(mc);
			if (x < ox + ow + MARGIN && x + w + MARGIN > ox && y < oy + oh + MARGIN && y + h + MARGIN > oy) return false;
		}
		return true;
	}
}
