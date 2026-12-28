package com.stellarclient.movement;

import static com.mojang.blaze3d.platform.InputConstants.*;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.compat.Keys;
import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A keyboard and mouse beside the keybind list. Keys in use are lit, keys bound twice are red, and the key of
 * the row under the mouse (or of the bind being changed) is ringed. Hover a key to see what is on it; click it
 * to list only those binds, or, while a bind listens for a key, to give it that key.
 */
final class KeyboardMap extends Node {
	/** Size in key units: the main block, then the editing keys and arrows, number pad and mouse below it. */
	private static final float UNITS_W = 15;
	private static final float UNITS_H = 11.85f;
	private static final float HEADER = 14;
	private static final float LEGEND = 13;

	/** The names of the binds on each key, by key name ("key.keyboard.r"). */
	Map<String, List<String>> uses = Map.of();
	/** Keys with a clash on them. */
	Set<String> clashing = Set.of();
	/** The key to ring: the hovered row's, or the one of the bind listening. */
	String ringed;
	/** The key the list is narrowed to, or null. */
	String selected;
	/** A bind is waiting for a key: clicking a key gives it that key. */
	boolean listening;
	Consumer<InputConstants.Key> onClick = k -> {
	};

	// Keys whose InputConstants name differs between versions, or that have none: 26.3 numbers keys like SDL,
	// older versions like GLFW (and count mouse buttons from 0).
	//? if >=26.3 {
	private static final boolean SDL = true;
	//?} else
	/*private static final boolean SDL = false;*/
	private static final int LEFT_WIN = SDL ? 227 : 343;
	private static final int RIGHT_WIN = SDL ? 231 : 347;
	private static final int MENU = SDL ? 101 : 348;
	private static final int NUM_DIVIDE = SDL ? 84 : 331;
	private static final int NUM_SUBTRACT = SDL ? 86 : 333;
	private static final int NUM_DECIMAL = SDL ? 99 : 330;
	private static final int MOUSE_4 = SDL ? 4 : 3;
	private static final int MOUSE_5 = SDL ? 5 : 4;

	private final List<Cap> caps = new ArrayList<>();
	private float unit;
	private float ox;
	private float oy;
	/** The mouse's body, in key units. */
	private float bodyX;
	private float bodyY;

	KeyboardMap() {
		key(KEY_ESCAPE, "Esc", 0, 0, 1);
		for (int i = 0; i < 12; i++) key(KEY_F1 + i, "F" + (i + 1), 2 + i + (i / 4) * 0.5f, 0, 1);
		float y = 1.35f;
		row(y, 0, "`1234567890-=", KEY_GRAVE, KEY_1, KEY_2, KEY_3, KEY_4, KEY_5, KEY_6,
			KEY_7, KEY_8, KEY_9, KEY_0, KEY_MINUS, KEY_EQUALS);
		key(KEY_BACKSPACE, "Back", 13, y, 2);
		y++;
		key(KEY_TAB, "Tab", 0, y, 1.5f);
		row(y, 1.5f, "QWERTYUIOP[]", KEY_Q, KEY_W, KEY_E, KEY_R, KEY_T, KEY_Y, KEY_U, KEY_I,
			KEY_O, KEY_P, KEY_LBRACKET, KEY_RBRACKET);
		row(y, 13.5f, "\\", KEY_BACKSLASH);
		caps.getLast().uw = 1.5f;
		y++;
		key(KEY_CAPSLOCK, "Caps", 0, y, 1.75f);
		row(y, 1.75f, "ASDFGHJKL;'", KEY_A, KEY_S, KEY_D, KEY_F, KEY_G, KEY_H, KEY_J, KEY_K,
			KEY_L, KEY_SEMICOLON, KEY_APOSTROPHE);
		key(KEY_RETURN, "Enter", 12.75f, y, 2.25f);
		y++;
		key(KEY_LSHIFT, "Shift", 0, y, 2.25f);
		row(y, 2.25f, "ZXCVBNM,./", KEY_Z, KEY_X, KEY_C, KEY_V, KEY_B, KEY_N, KEY_M, KEY_COMMA,
			KEY_PERIOD, KEY_SLASH);
		key(KEY_RSHIFT, "Shift", 12.25f, y, 2.75f);
		y++;
		key(KEY_LCONTROL, "Ctrl", 0, y, 1.25f);
		key(LEFT_WIN, "Win", 1.25f, y, 1.25f);
		key(KEY_LALT, "Alt", 2.5f, y, 1.25f);
		key(KEY_SPACE, "Space", 3.75f, y, 6.25f);
		key(KEY_RALT, "Alt", 10, y, 1.25f);
		key(RIGHT_WIN, "Win", 11.25f, y, 1.25f);
		key(MENU, "Menu", 12.5f, y, 1.25f);
		key(KEY_RCONTROL, "Ctrl", 13.75f, y, 1.25f);

		// Below the main block: the editing keys and arrows, the number pad and the mouse.
		y = 6.85f;
		key(KEY_PRINTSCREEN, "Prt", 0, y, 1);
		key(KEY_SCROLLLOCK, "Scr", 1, y, 1);
		key(KEY_PAUSE, "Brk", 2, y, 1);
		key(KEY_INSERT, "Ins", 0, y + 1, 1);
		key(KEY_HOME, "Home", 1, y + 1, 1);
		key(KEY_PAGEUP, "PgUp", 2, y + 1, 1);
		key(KEY_DELETE, "Del", 0, y + 2, 1);
		key(KEY_END, "End", 1, y + 2, 1);
		key(KEY_PAGEDOWN, "PgDn", 2, y + 2, 1);
		key(KEY_UP, "", 1, y + 3, 1).arrow = 0;
		key(KEY_LEFT, "", 0, y + 4, 1).arrow = 1;
		key(KEY_DOWN, "", 1, y + 4, 1).arrow = 2;
		key(KEY_RIGHT, "", 2, y + 4, 1).arrow = 3;

		float nx = 3.5f;
		key(KEY_NUMLOCK, "Num", nx, y, 1);
		key(NUM_DIVIDE, "/", nx + 1, y, 1);
		key(KEY_MULTIPLY, "*", nx + 2, y, 1);
		key(NUM_SUBTRACT, "-", nx + 3, y, 1);
		for (int i = 0; i < 9; i++) key(KEY_NUMPAD1 + i, Integer.toString(i + 1), nx + i % 3, y + 3 - i / 3, 1);
		cap(Keys.KEYBOARD.getOrCreate(KEY_ADD), "+", nx + 3, y + 1, 1, 2);
		cap(Keys.KEYBOARD.getOrCreate(KEY_NUMPADENTER), "Ent", nx + 3, y + 3, 1, 2);
		cap(Keys.KEYBOARD.getOrCreate(KEY_NUMPAD0), "0", nx, y + 4, 2, 1);
		key(NUM_DECIMAL, ".", nx + 2, y + 4, 1);

		// The mouse: left, wheel and right across the top, the two side buttons on its left.
		bodyX = 10.25f;
		bodyY = y;
		InputConstants.Type mouse = InputConstants.Type.MOUSE;
		cap(mouse.getOrCreate(MOUSE_BUTTON_LEFT), "L", bodyX, y, 1.2f, 2).round = true;
		cap(mouse.getOrCreate(MOUSE_BUTTON_MIDDLE), "M", bodyX + 1.2f, y + 0.35f, 0.6f, 1.3f).round = true;
		cap(mouse.getOrCreate(MOUSE_BUTTON_RIGHT), "R", bodyX + 1.8f, y, 1.2f, 2).round = true;
		cap(mouse.getOrCreate(MOUSE_5), "5", bodyX - 0.75f, y + 2.25f, 0.6f, 0.95f).round = true;
		cap(mouse.getOrCreate(MOUSE_4), "4", bodyX - 0.75f, y + 3.3f, 0.6f, 0.95f).round = true;
	}

	private void row(float y, float x, String chars, int... codes) {
		for (int i = 0; i < codes.length; i++) {
			InputConstants.Key k = Keys.KEYBOARD.getOrCreate(codes[i]);
			// The key's own name on this keyboard layout (AZERTY shows A where QWERTY has Q), else the US one.
			String shown = k.getDisplayName().getString();
			cap(k, shown.length() == 1 ? shown.toUpperCase(Locale.ROOT) : String.valueOf(chars.charAt(i)), x + i, y, 1, 1);
		}
	}

	private Cap key(int code, String label, float x, float y, float w) {
		return cap(Keys.KEYBOARD.getOrCreate(code), label, x, y, w, 1);
	}

	private Cap cap(InputConstants.Key key, String label, float x, float y, float w, float h) {
		Cap c = add(new Cap(key, label, x, y, w, h));
		caps.add(c);
		return c;
	}

	/** The key under the mouse, or null. */
	InputConstants.Key hoveredKey() {
		if (!visible) return null;
		for (Cap c : caps) if (c.isHovered()) return c.key;
		return null;
	}

	/** For tests: the centre (GUI px) of a key's cap, or null. */
	float[] centreOf(String keyName) {
		for (Cap c : caps) if (c.key.getName().equals(keyName)) return new float[] {c.x + c.w / 2f, c.y + c.h / 2f};
		return null;
	}

	@Override
	protected void layout() {
		float room = h - HEADER - LEGEND;
		unit = Math.max(5, Math.min(w / UNITS_W, room / UNITS_H));
		ox = x + (w - unit * UNITS_W) / 2f;
		oy = y + HEADER;
		for (Cap c : caps) c.bounds(ox + c.ux * unit, oy + c.uy * unit, c.uw * unit, c.uh * unit);
	}

	@Override
	protected void draw(Ctx c) {
		float mid = y + HEADER / 2f - 1;
		Paint.rect(c.g, ox, mid - 4, 2, 8, 1, Tokens.accent());
		Text.drawTracked(c.g, TextRole.CAPTION, "KEYBOARD", ox + 6, mid, 0.6f, Tokens.TEXT_BODY);
		int used = 0;
		for (Cap cap : caps) if (uses.containsKey(cap.key.getName())) used++;
		float right = ox + unit * UNITS_W;
		String hint = listening ? "Click a key to use it" : selected != null ? "Click it again to show all" : "Click a key to see its binds";
		int hintColor = listening ? Tokens.accent() : Tokens.TEXT_FAINT;
		// On a narrow keyboard the hint doesn't fit beside the legend: it takes the count's place up here instead.
		float legendW = 3 * (9 + 8) + Text.width(TextRole.CAPTION, "In use") + Text.width(TextRole.CAPTION, "Bound twice") + Text.width(TextRole.CAPTION, "Free");
		boolean hintBelow = ox + legendW + 6 + Text.width(TextRole.CAPTION, hint) <= right;
		if (hintBelow) Text.drawRight(c.g, TextRole.CAPTION, used == 1 ? "1 key in use" : used + " keys in use", right, mid, Tokens.TEXT_MUTED);
		else Text.drawRight(c.g, TextRole.CAPTION, hint, right, mid, hintColor);

		// The mouse's body, under its buttons.
		float bx = ox + bodyX * unit;
		float by = oy + bodyY * unit;
		float bw = 3 * unit;
		float bh = 5 * unit;
		Paint.rect(c.g, bx, by, bw, bh, bw * 0.45f, Theme.withAlpha(0xFFFFFF, 0x06));
		Paint.outline(c.g, bx, by, bw, bh, bw * 0.45f, 1, Tokens.KEYBIND_OUTLINE);

		// What the colours mean.
		float ly = oy + unit * UNITS_H + LEGEND / 2f + 1;
		float lx = ox;
		lx = swatch(c, lx, ly, Tokens.accentDim(), Theme.withAlpha(Tokens.accent(), 0x90), "In use");
		lx = swatch(c, lx, ly, Theme.withAlpha(Tokens.DANGER, 0x55), Tokens.DANGER, "Bound twice");
		swatch(c, lx, ly, Theme.withAlpha(0xFFFFFF, 0x08), Tokens.KEYBIND_OUTLINE, "Free");
		if (hintBelow) Text.drawRight(c.g, TextRole.CAPTION, hint, right, ly, hintColor);
	}

	private float swatch(Ctx c, float x, float midY, int fill, int rim, String label) {
		Paint.rect(c.g, x, midY - 3, 6, 6, 1.5f, fill);
		Paint.outline(c.g, x, midY - 3, 6, 6, 1.5f, 1, rim);
		Text.drawMid(c.g, TextRole.CAPTION, label, x + 9, midY, Tokens.TEXT_MUTED);
		return x + 9 + Text.width(TextRole.CAPTION, label) + 8;
	}

	/** One key or mouse button. */
	private final class Cap extends Node {
		final InputConstants.Key key;
		final String label;
		final float ux;
		final float uy;
		float uw;
		final float uh;
		/** -1, or the arrow drawn on it: 0 up, 1 left, 2 down, 3 right. */
		int arrow = -1;
		/** Mouse buttons: rounder corners. */
		boolean round;

		Cap(InputConstants.Key key, String label, float ux, float uy, float uw, float uh) {
			this.key = key;
			this.label = label;
			this.ux = ux;
			this.uy = uy;
			this.uw = uw;
			this.uh = uh;
		}

		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside && button == 0) onClick.accept(key);
		}

		@Override
		public String tooltip() {
			String name = key.getDisplayName().getString();
			if (listening) return "Use " + name;
			List<String> on = uses.get(key.getName());
			if (on == null || on.isEmpty()) return name + ": free";
			return name + ": " + String.join(", ", on) + (clashing.contains(key.getName()) ? " (bound twice)" : "");
		}

		@Override
		protected void draw(Ctx c) {
			String name = key.getName();
			boolean used = uses.containsKey(name);
			boolean clash = clashing.contains(name);
			float hv = hoverAmount();
			float gap = Math.max(1, unit * 0.09f);
			float bx = x + gap / 2f;
			float by = y + gap / 2f;
			float bw = w - gap;
			float bh = h - gap;
			float r = round ? Math.min(bw, bh) * 0.4f : Math.min(2.5f, unit * 0.16f);
			int fill = clash ? Theme.withAlpha(Tokens.DANGER, 0x55) : used ? Tokens.accentDim() : Theme.withAlpha(0xFFFFFF, 0x08);
			int rim = clash ? Tokens.DANGER : used ? Theme.withAlpha(Tokens.accent(), 0x90) : Tokens.KEYBIND_OUTLINE;
			if (listening) {
				float pulse = 0.5f + 0.5f * (float) Math.sin(c.time * 6);
				rim = Theme.mix(rim, Tokens.accent(), 0.35f * pulse);
			}
			Paint.rect(c.g, bx, by, bw, bh, r, fill);
			if (hv > 0.01f) Paint.rect(c.g, bx, by, bw, bh, r, Theme.withAlpha(0xFFFFFF, Math.round(0x22 * hv)));
			Paint.outline(c.g, bx, by, bw, bh, r, 1, rim);
			if (name.equals(selected)) Paint.outline(c.g, bx - 1, by - 1, bw + 2, bh + 2, r + 1, 1, Tokens.accent());
			if (name.equals(ringed)) Paint.outline(c.g, bx - 1.5f, by - 1.5f, bw + 3, bh + 3, r + 1.5f, 1, Tokens.TEXT);
			int ink = clash || used ? Tokens.TEXT : Theme.mix(Tokens.TEXT_FAINT, Tokens.TEXT_BODY, hv);
			if (arrow >= 0) {
				drawArrow(c, bx + bw / 2f, by + bh / 2f, Math.max(1.5f, unit * 0.2f), ink);
			} else if (!label.isEmpty()) {
				// Long labels (Home, PgUp) shrink to fit a small key while they stay readable on screen (about 9 real
				// pixels tall), then try their short form; ones that still don't fit are left to the tooltip.
				float minFit = Math.min(1f, 9f / (6.5f * Math.max(1, Text.guiScale())));
				String label = this.label;
				float fit = fit(label, bw);
				if (fit < minFit && shortLabel(label) != null) {
					label = shortLabel(label);
					fit = fit(label, bw);
				}
				if (fit >= minFit) {
					float cx = bx + bw / 2f;
					float cy = by + bh / 2f;
					if (fit < 1) {
						c.g.pose().pushMatrix();
						c.g.pose().translate(cx, cy);
						c.g.pose().scale(fit, fit);
						c.g.pose().translate(-cx, -cy);
					}
					Text.drawCentered(c.g, TextRole.CAPTION, label, cx, cy, ink);
					if (fit < 1) c.g.pose().popMatrix();
				}
			}
		}

		private static float fit(String label, float bw) {
			float tw = Text.width(TextRole.CAPTION, label);
			return tw <= bw - 2 ? 1 : (bw - 2.5f) / tw;
		}

		private static String shortLabel(String label) {
			return switch (label) {
				case "Home" -> "Hm";
				case "PgUp" -> "PU";
				case "PgDn" -> "PD";
				case "Num" -> "NL";
				case "Menu" -> "Mn";
				case "Back" -> "Bk";
				case "Caps" -> "Cp";
				default -> null;
			};
		}

		/** A small solid triangle pointing up, left, down or right, drawn one pixel row at a time. */
		private void drawArrow(Ctx c, float cx, float cy, float s, int argb) {
			float step = 1f / Math.max(1, Text.guiScale());
			for (float t = 0; t <= s; t += step) {
				switch (arrow) {
					case 0 -> Paint.rect(c.g, cx - t, cy - s / 2f + t, 2 * t, step, argb);
					case 2 -> Paint.rect(c.g, cx - t, cy + s / 2f - t, 2 * t, step, argb);
					case 1 -> Paint.rect(c.g, cx - s / 2f + t, cy - t, step, 2 * t, argb);
					default -> Paint.rect(c.g, cx + s / 2f - t, cy - t, step, 2 * t, argb);
				}
			}
		}
	}
}
