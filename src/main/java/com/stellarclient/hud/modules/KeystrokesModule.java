package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.Theme;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** WASD, mouse buttons (with CPS) and space bar; keys light up in the accent color while held. */
public class KeystrokesModule extends HudModule {
	private static final int KEY = 22;
	private static final int GAP = 2;
	private static final int WIDTH = KEY * 3 + GAP * 2;
	private static final int MOUSE_W = (WIDTH - GAP) / 2;
	private static final int SPACE_H = 10;

	public KeystrokesModule() {
		super("keystrokes", "Keystrokes", "WASD, mouse buttons and space, lit while held.", com.stellarclient.module.Category.HUD, false, 4, 56, false, false);
	}

	@Override
	public int width(Minecraft mc) {
		return WIDTH;
	}

	@Override
	public int height(Minecraft mc) {
		return KEY * 3 + GAP * 3 + SPACE_H;
	}

	private int keyColor(boolean down) {
		if (down) return Theme.withAlpha(accent(), 0xCC);
		int panel = panelColor();
		return (panel >>> 24) > 0 ? panel : 0x2209090F;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		var o = mc.options;
		int row2 = top + KEY + GAP;
		int row3 = row2 + KEY + GAP;
		int row4 = row3 + KEY + GAP;

		key(g, mc, o.keyUp, left + KEY + GAP, top, KEY, KEY, null);
		key(g, mc, o.keyLeft, left, row2, KEY, KEY, null);
		key(g, mc, o.keyDown, left + KEY + GAP, row2, KEY, KEY, null);
		key(g, mc, o.keyRight, left + (KEY + GAP) * 2, row2, KEY, KEY, null);
		key(g, mc, o.keyAttack, left, row3, MOUSE_W, KEY, "LMB");
		key(g, mc, o.keyUse, left + MOUSE_W + GAP, row3, WIDTH - MOUSE_W - GAP, KEY, "RMB");

		// Space bar: a short bar with a line through it instead of a label.
		boolean jump = o.keyJump.isDown();
		Theme.panel(g, left, row4, WIDTH, SPACE_H, keyColor(jump));
		int lineY = row4 + SPACE_H / 2;
		g.fill(left + 16, lineY, left + WIDTH - 16, lineY + 1, jump ? Theme.TEXT : Theme.withAlpha(text(), 0xAA));
	}

	private void key(GuiGraphicsExtractor g, Minecraft mc, KeyMapping mapping, int x, int y, int w, int h, String mouseLabel) {
		boolean down = mapping.isDown();
		Theme.panel(g, x, y, w, h, keyColor(down));
		int color = down ? Theme.TEXT : text();

		if (mouseLabel == null) {
			String label = mapping.getTranslatedKeyMessage().getString();
			if (mc.font.width(label) > w - 4) {
				label = label.substring(0, 1);
			}
			g.centeredText(mc.font, label, x + w / 2, y + (h - mc.font.lineHeight) / 2 + 1, color);
			return;
		}

		int cps = mapping == mc.options.keyAttack ? StellarHud.LEFT_CLICKS.cps() : StellarHud.RIGHT_CLICKS.cps();
		g.centeredText(mc.font, mouseLabel, x + w / 2, y + 3, color);
		g.pose().pushMatrix();
		g.pose().translate(x + w / 2f, y + 13);
		g.pose().scale(0.75f, 0.75f);
		g.centeredText(mc.font, cps + " CPS", 0, 0, down ? Theme.TEXT : accent());
		g.pose().popMatrix();
	}
}
