package dev.stellarclient.modules;

import dev.stellarclient.core.Anchor;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.input.InputStats;
import dev.stellarclient.module.Category;
import dev.stellarclient.module.HudModule;
import dev.stellarclient.module.Setting;
import dev.stellarclient.module.Size;
import dev.stellarclient.ui.Draw;
import dev.stellarclient.ui.Theme;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** WASD, mouse buttons with separate left/right CPS, jump, sprint and sneak, labelled from the real bindings. */
public final class KeystrokesModule extends HudModule {
	public static final int WIDTH = 56; // 112 px at the GUI scale 2 reference
	private static final int KEY = 18;
	private static final int GAP = 1;
	private static final int MOUSE_H = 22;
	private static final int BAR_H = 10;
	private static final int SMALL_H = 12;

	public KeystrokesModule() {
		super("keystrokes", "Keystrokes", "Movement keys, mouse buttons and CPS.", Category.PVP, "K");
		add(Setting.bool("cps", "Show CPS", true));
		add(Setting.bool("extras", "Jump, sprint and sneak", true));
	}

	@Override
	public boolean enabledByDefault() {
		return true;
	}

	@Override
	public WidgetLayout defaultLayout() {
		// 10 px (GUI-scale-2 reference: 5) below the FPS / ping line.
		return new WidgetLayout(Anchor.TOP_LEFT, 8, 8 + 13 + 5);
	}

	@Override
	public String dataNote() {
		return "CPS counts each press of your attack and use bindings over a rolling second, left and right separately.";
	}

	@Override
	public Size measure(Minecraft mc, Font font, boolean allowSample) {
		setShowingSample(false);
		int h = KEY * 2 + GAP + GAP + MOUSE_H;
		if (bool("extras")) {
			h += GAP + BAR_H + GAP + SMALL_H;
		}
		return new Size(WIDTH, h);
	}

	@Override
	public void render(GuiGraphics g, Minecraft mc, Font font, Size size) {
		var o = mc.options;
		int y = 0;
		key(g, font, o.keyUp, KEY + GAP, y, KEY, KEY);
		y += KEY + GAP;
		key(g, font, o.keyLeft, 0, y, KEY, KEY);
		key(g, font, o.keyDown, KEY + GAP, y, KEY, KEY);
		key(g, font, o.keyRight, (KEY + GAP) * 2, y, KEY, KEY);
		y += KEY + GAP;

		int half = (WIDTH - GAP) / 2;
		long now = InputStats.now();
		mouse(g, font, o.keyAttack, 0, y, half, InputStats.LEFT.cps(now));
		mouse(g, font, o.keyUse, half + GAP, y, WIDTH - half - GAP, InputStats.RIGHT.cps(now));
		y += MOUSE_H;

		if (bool("extras")) {
			y += GAP;
			cell(g, 0, y, WIDTH, BAR_H, o.keyJump.isDown());
			int barColor = o.keyJump.isDown() ? Theme.ON_LAVENDER : Theme.TEXT_2;
			g.fill(WIDTH / 2 - 10, y + BAR_H / 2, WIDTH / 2 + 10, y + BAR_H / 2 + 1, barColor);
			y += BAR_H + GAP;
			labelled(g, font, "Sprint", o.keySprint.isDown() || (mc.player != null && mc.player.isSprinting()), 0, y, half);
			labelled(g, font, "Sneak", o.keyShift.isDown(), half + GAP, y, WIDTH - half - GAP);
		}
	}

	private void cell(GuiGraphics g, int x, int y, int w, int h, boolean down) {
		if (down) {
			g.fill(x, y, x + w, y + h, Theme.LAVENDER);
		} else if (bool("background")) {
			g.fill(x, y, x + w, y + h, Theme.HUD_BG);
		}
	}

	private void key(GuiGraphics g, Font font, KeyMapping km, int x, int y, int w, int h) {
		boolean down = km.isDown();
		cell(g, x, y, w, h, down);
		String label = Draw.ellipsize(font, shortName(km), w - 2);
		g.drawString(font, label, x + (w - font.width(label)) / 2 + 1, y + (h - 8) / 2, down ? Theme.ON_LAVENDER : Theme.TEXT,
			!down && bool("shadow"));
	}

	private void mouse(GuiGraphics g, Font font, KeyMapping km, int x, int y, int w, int cps) {
		boolean down = km.isDown();
		cell(g, x, y, w, MOUSE_H, down);
		int fg = down ? Theme.ON_LAVENDER : Theme.TEXT;
		boolean shadow = !down && bool("shadow");
		String label = Draw.ellipsize(font, shortName(km), w - 2);
		if (bool("cps")) {
			g.drawString(font, label, x + (w - font.width(label)) / 2 + 1, y + 3, fg, shadow);
			String c = cps + " CPS";
			float s = 0.75f;
			Draw.textScaled(g, font, c, x + (w - font.width(c) * s) / 2f + 0.5f, y + 13, s,
				down ? Theme.ON_LAVENDER : Theme.TEXT_2, shadow);
		} else {
			g.drawString(font, label, x + (w - font.width(label)) / 2 + 1, y + (MOUSE_H - 8) / 2, fg, shadow);
		}
	}

	private void labelled(GuiGraphics g, Font font, String text, boolean down, int x, int y, int w) {
		cell(g, x, y, w, SMALL_H, down);
		float s = 0.75f;
		Draw.textScaled(g, font, text, x + (w - font.width(text) * s) / 2f + 0.5f, y + 3, s,
			down ? Theme.ON_LAVENDER : Theme.TEXT_2, !down && bool("shadow"));
	}

	/** Short label from the actual binding: "W", "LMB", "Space"... */
	static String shortName(KeyMapping km) {
		String saved = km.saveString();
		switch (saved) {
			case "key.mouse.left":
				return "LMB";
			case "key.mouse.right":
				return "RMB";
			case "key.mouse.middle":
				return "MMB";
			case "key.keyboard.unknown":
				return "-";
			default:
				break;
		}
		if (saved.startsWith("key.mouse.")) {
			return "M" + saved.substring("key.mouse.".length());
		}
		return km.getTranslatedKeyMessage().getString();
	}
}
