package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudText;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.Theme;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** WASD, mouse buttons (with CPS) and space bar, and sneak and sprint if you like; keys light up while held. */
public class KeystrokesModule extends HudModule {
	private static final int SPACE_H = 10;
	/** Left at this, the pressed colour is the accent colour. */
	private static final int DEFAULT_PRESSED = 0xFFA78BFA;
	private static final int UP = 0, LEFT = 1, DOWN = 2, RIGHT = 3, ATTACK = 4, USE = 5, JUMP = 6, SNEAK = 7, SPRINT = 8;

	public final BooleanSetting showMouse = add(new BooleanSetting("show_mouse", "Mouse buttons", true));
	public final BooleanSetting showCps = add(new BooleanSetting("show_cps", "Clicks per second on the mouse buttons", true));
	public final BooleanSetting showSpace = add(new BooleanSetting("show_space", "Space bar", true));
	public final BooleanSetting showSneak = add(new BooleanSetting("show_sneak", "Sneak key", false));
	public final BooleanSetting showSprint = add(new BooleanSetting("show_sprint", "Sprint key", false));
	public final NumberSetting keySize = add(new NumberSetting("key_size", "Key size", 22, 16, 40, 1, "px"));
	public final NumberSetting keyGap = add(new NumberSetting("key_gap", "Gap between keys", 2, 0, 8, 1, "px"));
	public final ColorSetting pressedColor = add(new ColorSetting("pressed_color", "Pressed key color", DEFAULT_PRESSED));
	public final NumberSetting fade = add(new NumberSetting("fade", "Fade after letting go", 0, 0, 500, 10, "ms"));

	/** When each key was last seen held, for the fade. */
	private final long[] heldAt = new long[9];
	/** The letters on the movement keys, and what they were worked out for. */
	private final String[] labels = new String[4];
	private final String[] labelKeys = new String[4];
	private int labelSize, labelFonts = -1;
	private long labelsAt;

	public KeystrokesModule() {
		super("keystrokes", "Keystrokes", "WASD, mouse buttons and space, lit while held.", com.stellarclient.module.Category.HUD, false, 4, 56, false, false);
		showCps.setUsable(showMouse::get);
		pressedColor.setHint("The colour of a held key. Left at its default it follows the accent colour.");
		fade.setHint("How long a key takes to go dark again. 0 switches it off at once.");
	}

	private int key() {
		return keySize.get().intValue();
	}

	private int gap() {
		return keyGap.get().intValue();
	}

	/** Height of the sneak and sprint keys. */
	private static int lowKey(int key) {
		return Math.round(key * 0.6f);
	}

	@Override
	public int width(Minecraft mc) {
		return key() * 3 + gap() * 2;
	}

	@Override
	public int height(Minecraft mc) {
		int key = key(), gap = gap();
		int h = key * 2 + gap;
		if (showMouse.get()) h += gap + key;
		if (showSpace.get()) h += gap + SPACE_H;
		if (showSneak.get() || showSprint.get()) h += gap + lowKey(key);
		return h;
	}

	private int pressed() {
		if (pressedColor.raw() == DEFAULT_PRESSED && !pressedColor.chroma()) return Theme.withAlpha(accent(), 0xCC);
		int c = pressedColor.get();
		return Theme.withAlpha(c, Math.round((c >>> 24) * 0.8f));
	}

	private int released() {
		int panel = panelColor();
		return (panel >>> 24) > 0 ? panel : 0x2209090F;
	}

	/** How lit a key is: 1 while held, then down to 0 over the fade time (at once without one). */
	private float lit(int id, boolean down) {
		int ms = fade.get().intValue();
		if (ms <= 0) return down ? 1 : 0;
		long now = System.nanoTime();
		if (down) {
			heldAt[id] = now;
			return 1;
		}
		if (heldAt[id] == 0) return 0;
		float left = 1 - (now - heldAt[id]) / (ms * 1_000_000f);
		if (left > 0) return left;
		heldAt[id] = 0;
		return 0;
	}

	private static int mix(int off, int on, float lit) {
		return lit <= 0 ? off : lit >= 1 ? on : Theme.mix(off, on, lit);
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		var o = mc.options;
		int key = key(), gap = gap(), step = key + gap;
		int w = key * 3 + gap * 2;
		int half = (w - gap) / 2;
		int y = top;

		moveKey(g, mc, UP, o.keyUp, left + step, y, key);
		y += step;
		moveKey(g, mc, LEFT, o.keyLeft, left, y, key);
		moveKey(g, mc, DOWN, o.keyDown, left + step, y, key);
		moveKey(g, mc, RIGHT, o.keyRight, left + step * 2, y, key);
		y += step;
		if (showMouse.get()) {
			mouseKey(g, mc, ATTACK, o.keyAttack, left, y, half, key, "LMB");
			mouseKey(g, mc, USE, o.keyUse, left + half + gap, y, w - half - gap, key, "RMB");
			y += step;
		}
		if (showSpace.get()) {
			// Space bar: a short bar with a line through it instead of a label.
			float lit = lit(JUMP, o.keyJump.isDown());
			Theme.panel(g, left, y, w, SPACE_H, mix(released(), pressed(), lit));
			int lineY = y + SPACE_H / 2, inset = Math.round(w * 16 / 70f);
			g.fill(left + inset, lineY, left + w - inset, lineY + 1, mix(Theme.withAlpha(text(), 0xAA), Theme.TEXT, lit));
			y += SPACE_H + gap;
		}
		boolean sneak = showSneak.get(), sprint = showSprint.get();
		if (sneak) lowKey(g, mc, SNEAK, o.keyShift, left, y, sprint ? half : w, lowKey(key), "Sneak");
		if (sprint) lowKey(g, mc, SPRINT, o.keySprint, sneak ? left + half + gap : left, y, sneak ? w - half - gap : w, lowKey(key), "Sprint");
	}

	private void moveKey(GuiGraphicsExtractor g, Minecraft mc, int id, KeyMapping mapping, int x, int y, int size) {
		float lit = lit(id, mapping.isDown());
		Theme.panel(g, x, y, size, size, mix(released(), pressed(), lit));
		HudText.centered(g, mc.font, label(mc, id, mapping, size), x + size / 2, y + (size - mc.font.lineHeight) / 2 + 1, mix(text(), Theme.TEXT, lit));
	}

	/**
	 * The key's name, or its first letter when it doesn't fit. Worked out again when the key, size, language or font
	 * changes, and twice a second because the names follow the keyboard layout, which can be switched in game. */
	private String label(Minecraft mc, int id, KeyMapping mapping, int size) {
		long now = System.nanoTime();
		if (labelSize != size || labelFonts != HudText.generation() || now - labelsAt > 500_000_000L) {
			labelsAt = now;
			labelSize = size;
			labelFonts = HudText.generation();
			java.util.Arrays.fill(labelKeys, null);
		}
		String bound = mapping.saveString();
		if (!bound.equals(labelKeys[id])) {
			String label = mapping.getTranslatedKeyMessage().getString();
			if (mc.font.width(label) > size - 4) label = label.substring(0, 1);
			labels[id] = label;
			labelKeys[id] = bound;
		}
		return labels[id];
	}

	private void mouseKey(GuiGraphicsExtractor g, Minecraft mc, int id, KeyMapping mapping, int x, int y, int w, int h, String label) {
		float lit = lit(id, mapping.isDown());
		Theme.panel(g, x, y, w, h, mix(released(), pressed(), lit));
		int color = mix(text(), Theme.TEXT, lit);
		if (!showCps.get()) {
			HudText.centered(g, mc.font, label, x + w / 2, y + (h - mc.font.lineHeight) / 2 + 1, color);
			return;
		}
		int cps = id == ATTACK ? StellarHud.LEFT_CLICKS.cps() : StellarHud.RIGHT_CLICKS.cps();
		int labelY = y + (h - 16) / 2;
		HudText.centered(g, mc.font, label, x + w / 2, labelY, color);
		small(g, mc, cps + " CPS", x + w / 2f, labelY + 10, mix(accent(), Theme.TEXT, lit));
	}

	private void lowKey(GuiGraphicsExtractor g, Minecraft mc, int id, KeyMapping mapping, int x, int y, int w, int h, String label) {
		float lit = lit(id, mapping.isDown());
		Theme.panel(g, x, y, w, h, mix(released(), pressed(), lit));
		small(g, mc, label, x + w / 2f, y + (h - 6) / 2, mix(text(), Theme.TEXT, lit));
	}

	/** Centred text at three quarters of the size. */
	private static void small(GuiGraphicsExtractor g, Minecraft mc, String text, float x, int y, int color) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(0.75f, 0.75f);
		HudText.centered(g, mc.font, text, 0, 0, color);
		g.pose().popMatrix();
	}
}
