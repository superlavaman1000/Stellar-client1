package com.stellarclient.ui.widgets;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

/**
 * A single-line text input drawn in the UI font: caret, selection (mouse drag, Shift+arrows, double-click
 * selects all), Ctrl+arrows by word, Home/End, Ctrl+A/C/X/V, Enter callback. Focus shows an accent
 * outline. Each keystroke plays the quiet "type" sound.
 *
 * <p>Not supported: IME composition (preedit) for CJK input; text is committed as typed characters.
 *
 * <pre>{@code
 * TextField name = new TextField("Profile name").onChange(s -> ...).onEnter(this::create);
 * }</pre>
 */
public class TextField extends Node {
	protected String value = "";
	protected String placeholder;
	protected int cursor;
	protected int anchor;
	protected int maxLength = 128;
	protected String icon;
	protected Consumer<String> onChange;
	protected Runnable onEnter;
	protected final TextRole role = TextRole.LABEL;
	private float scrollX;
	private long blinkFrom = System.currentTimeMillis();
	private long lastClick;
	private boolean selecting;
	private final Spring focusRing = Spring.hover();

	public TextField(String placeholder) {
		this.placeholder = placeholder;
		this.w = 120;
		this.h = Tokens.H_CONTROL;
	}

	public TextField onChange(Consumer<String> onChange) {
		this.onChange = onChange;
		return this;
	}

	public TextField onEnter(Runnable onEnter) {
		this.onEnter = onEnter;
		return this;
	}

	public TextField icon(String icon) {
		this.icon = icon;
		return this;
	}

	public TextField maxLength(int max) {
		this.maxLength = max;
		return this;
	}

	public String value() {
		return value;
	}

	/** Replaces the text (no change callback). */
	public void setValue(String v) {
		value = v == null ? "" : v.length() > maxLength ? v.substring(0, maxLength) : v;
		cursor = anchor = value.length();
	}

	public void setPlaceholder(String p) {
		this.placeholder = p;
	}

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public boolean focusable() {
		return true;
	}

	@Override
	public CursorType cursor() {
		return CursorTypes.IBEAM;
	}

	protected float textX() {
		return x + (icon != null ? 6 + Tokens.ICON_MD + 4 : 6);
	}

	protected float textRight() {
		return x + w - 6;
	}

	private float widthTo(int index) {
		return Text.width(role, value.substring(0, index));
	}

	private int indexAt(float lx) {
		float rel = lx - textX() + scrollX;
		int best = 0;
		float bestD = Float.MAX_VALUE;
		for (int i = 0; i <= value.length(); i++) {
			float d = Math.abs(widthTo(i) - rel);
			if (d < bestD) {
				bestD = d;
				best = i;
			}
		}
		return best;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		if (button != 0) return false;
		long now = System.currentTimeMillis();
		if (now - lastClick < 300) {
			anchor = 0;
			cursor = value.length();
			selecting = false;
		} else {
			cursor = indexAt(lx);
			if (!com.stellarclient.compat.Keys.isDown(InputConstants.KEY_LSHIFT) && !com.stellarclient.compat.Keys.isDown(InputConstants.KEY_RSHIFT)) anchor = cursor;
			selecting = true;
		}
		lastClick = now;
		blinkFrom = now;
		return true;
	}

	@Override
	public void mouseDrag(float lx, float ly, int button, double dx, double dy) {
		if (selecting) cursor = indexAt(lx);
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		selecting = false;
	}

	@Override
	protected void focusChanged(boolean focused) {
		blinkFrom = System.currentTimeMillis();
		if (!focused) anchor = cursor;
		textInput(this, focused);
	}

	/**
	 * Turns the window's text input on or off for {@code owner}. Since Minecraft 26.x (SDL) typed characters
	 * only arrive while text input is on, as vanilla's EditBox does when focused; without this a field gets
	 * key presses (backspace, arrows) but never letters. Off only takes effect when {@code owner} turned it on.
	 */
	public static void textInput(Object owner, boolean on) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getWindow() == null) return;
		com.stellarclient.compat.Keys.textInput(mc, owner, on);
	}

	private boolean hasSelection() {
		return anchor != cursor;
	}

	private String selected() {
		return value.substring(Math.min(anchor, cursor), Math.max(anchor, cursor));
	}

	private void replaceSelection(String text) {
		int a = Math.min(anchor, cursor);
		int b = Math.max(anchor, cursor);
		String next = value.substring(0, a) + text + value.substring(b);
		if (next.length() > maxLength) {
			text = text.substring(0, Math.max(0, text.length() - (next.length() - maxLength)));
			next = value.substring(0, a) + text + value.substring(b);
		}
		value = next;
		cursor = anchor = a + text.length();
		changed();
	}

	private void changed() {
		blinkFrom = System.currentTimeMillis();
		if (onChange != null) onChange.accept(value);
	}

	private int wordLeft(int from) {
		int i = from;
		while (i > 0 && value.charAt(i - 1) == ' ') i--;
		while (i > 0 && value.charAt(i - 1) != ' ') i--;
		return i;
	}

	private int wordRight(int from) {
		int i = from;
		while (i < value.length() && value.charAt(i) != ' ') i++;
		while (i < value.length() && value.charAt(i) == ' ') i++;
		return i;
	}

	@Override
	public boolean keyDown(KeyEvent e) {
		boolean shift = e.hasShiftDown();
		// 1.21.9 and 1.21.10 have no hasControlDownWithQuirk.
		boolean ctrl = /*? if <=1.21.4 || >=1.21.11 {*/e.hasControlDownWithQuirk()/*?} else {*//*e.hasControlDown()*//*?}*/;
		int k = e.key();
		blinkFrom = System.currentTimeMillis();
		if (e.isSelectAll()) {
			anchor = 0;
			cursor = value.length();
			return true;
		}
		if (e.isCopy()) {
			if (hasSelection()) Minecraft.getInstance().keyboardHandler.setClipboard(selected());
			return true;
		}
		if (e.isCut()) {
			if (hasSelection()) {
				Minecraft.getInstance().keyboardHandler.setClipboard(selected());
				replaceSelection("");
			}
			return true;
		}
		if (e.isPaste()) {
			String clip = Minecraft.getInstance().keyboardHandler.getClipboard().replaceAll("[\\r\\n\\t]", " ");
			replaceSelection(clip);
			return true;
		}
		switch (k) {
			case InputConstants.KEY_LEFT -> {
				if (hasSelection() && !shift) cursor = Math.min(anchor, cursor);
				else cursor = ctrl ? wordLeft(cursor) : Math.max(0, cursor - 1);
				if (!shift) anchor = cursor;
				return true;
			}
			case InputConstants.KEY_RIGHT -> {
				if (hasSelection() && !shift) cursor = Math.max(anchor, cursor);
				else cursor = ctrl ? wordRight(cursor) : Math.min(value.length(), cursor + 1);
				if (!shift) anchor = cursor;
				return true;
			}
			case InputConstants.KEY_HOME -> {
				cursor = 0;
				if (!shift) anchor = cursor;
				return true;
			}
			case InputConstants.KEY_END -> {
				cursor = value.length();
				if (!shift) anchor = cursor;
				return true;
			}
			case InputConstants.KEY_BACKSPACE -> {
				if (!hasSelection()) anchor = ctrl ? wordLeft(cursor) : Math.max(0, cursor - 1);
				if (hasSelection()) {
					replaceSelection("");
					Sfx.type();
				}
				return true;
			}
			case InputConstants.KEY_DELETE -> {
				if (!hasSelection()) anchor = ctrl ? wordRight(cursor) : Math.min(value.length(), cursor + 1);
				if (hasSelection()) {
					replaceSelection("");
					Sfx.type();
				}
				return true;
			}
			case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
				if (onEnter != null) onEnter.run();
				return true;
			}
			default -> {
				// Swallow keys that would otherwise trigger screen shortcuts while typing (letters come as chars).
				return k != InputConstants.KEY_ESCAPE && k != InputConstants.KEY_TAB && k >= InputConstants.KEY_SPACE
					&& k <= InputConstants.KEY_GRAVE;
			}
		}
	}

	@Override
	public boolean charTyped(CharacterEvent e) {
		if (!e.isAllowedChatCharacter()) return false;
		replaceSelection(e.codepointAsString());
		Sfx.type();
		return true;
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		float f = focusRing.update(focused ? 1 : 0, c.dt);
		float r = Tokens.R_CONTROL;
		Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv * (1 - f)));
		if (f > 0.01f) Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(Tokens.accent(), Math.round(255 * f)));
		float midY = y + h / 2f;
		if (icon != null) Icons.draw(c.g, icon, Icons.Weight.BOLD, x + 6, midY - Tokens.ICON_MD / 2f, Tokens.ICON_MD,
			Theme.mix(Tokens.TEXT_MUTED, Tokens.TEXT_BODY, f));
		drawText(c, midY);
	}

	protected void drawText(Ctx c, float midY) {
		float tx = textX();
		float avail = textRight() - tx;
		if (value.isEmpty()) {
			if (placeholder != null) Text.drawEllipsized(c.g, role, placeholder, tx, midY, avail, Tokens.TEXT_MUTED);
		} else {
			// Keep the caret visible: scroll the text horizontally inside the field.
			float caretX = widthTo(cursor);
			if (caretX - scrollX > avail) scrollX = caretX - avail;
			if (caretX - scrollX < 0) scrollX = caretX;
			scrollX = Math.max(0, Math.min(scrollX, Math.max(0, Text.width(role, value) - avail)));
			c.g.enableScissor((int) Math.floor(tx - 1), (int) Math.floor(y), (int) Math.ceil(textRight() + 1), (int) Math.ceil(y + h));
			if (focused && hasSelection()) {
				float a = widthTo(Math.min(anchor, cursor)) - scrollX;
				float b = widthTo(Math.max(anchor, cursor)) - scrollX;
				Paint.rect(c.g, tx + a, midY - 5, b - a, 10, 0, Theme.withAlpha(Tokens.accent(), 0x70));
			}
			Text.drawMid(c.g, role, value, tx - scrollX, midY, Tokens.TEXT_BODY);
			c.g.disableScissor();
		}
		if (!focused) return;
		float cx = tx + widthTo(Math.min(cursor, value.length())) - scrollX;
		// Keep text input on while focused (a screen change turns it off) and put IME pop-ups at the caret.
		Minecraft mc = Minecraft.getInstance();
		//? if =1.21.4 {
		/*mc.textInputManager().setTextInputArea(Math.round(cx), Math.round(midY - 5), Math.round(cx) + 1, Math.round(midY + 5));
		*///?}
		//? if >=26.1 || =1.21.2
		mc.textInputManager().setTextInputArea(Math.round(cx), Math.round(midY - 5), Math.round(cx) + 1, Math.round(midY + 5));
		textInput(this, true);
		if (((System.currentTimeMillis() - blinkFrom) / 530) % 2 == 0) {
			Paint.rect(c.g, cx, midY - 4.5f, 0.75f, 9, Tokens.TEXT);
		}
	}
}
