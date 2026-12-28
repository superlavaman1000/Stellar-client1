package com.stellarclient.ui.widgets;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.hud.Theme;
import com.stellarclient.input.Keybind;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.TextRole;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.input.KeyEvent;

/**
 * Feather's key box (66 x 11, outlined): shows the bound key; click to listen ("Press a key...", accent
 * outline pulsing), then press a key or mouse button 3-8. Esc or Backspace clears the binding; clicking
 * elsewhere cancels. Right-click clears too.
 *
 * <pre>{@code
 * row.add(KeybindField.of(module.bind()));
 * }</pre>
 */
public class KeybindField extends Node {
	private final Supplier<InputConstants.Key> get;
	private final Consumer<InputConstants.Key> set;
	private final Label label = new Label("", TextRole.CAPTION);
	private boolean listening;

	public KeybindField(Supplier<InputConstants.Key> get, Consumer<InputConstants.Key> set) {
		this.get = get;
		this.set = set;
		this.w = Tokens.KEYBIND_W;
		this.h = Tokens.KEYBIND_H;
	}

	public static KeybindField of(Keybind bind) {
		return new KeybindField(bind::key, bind::setKey);
	}

	public boolean listening() {
		return listening;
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
	public boolean mouseDown(float lx, float ly, int button) {
		if (listening && button >= 2) {
			// Middle and side buttons bind; left/right are for using the UI.
			bind(InputConstants.Type.MOUSE.getOrCreate(button));
			return true;
		}
		if (button == 1) {
			bind(InputConstants.UNKNOWN);
			return true;
		}
		return button == 0;
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		if (inside && button == 0) activate();
	}

	@Override
	public void activate() {
		listening = !listening;
		Sfx.click();
	}

	@Override
	protected void focusChanged(boolean focused) {
		if (!focused) listening = false;
	}

	private void bind(InputConstants.Key key) {
		set.accept(key);
		listening = false;
		if (key == InputConstants.UNKNOWN) Sfx.back();
		else Sfx.success();
	}

	@Override
	public boolean keyDown(KeyEvent e) {
		if (!listening) return false;
		int k = e.key();
		if (k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_BACKSPACE || k == InputConstants.KEY_DELETE) {
			bind(InputConstants.UNKNOWN);
		} else {
			//? if <1.21.2 || =1.21.6 {
			/*bind(InputConstants.getKey(e.key(), e.scancode()));
			*///?} else if >1.21.2 <1.21.9 && !=1.21.4 {
			/*bind(InputConstants.getKey(e.key(), e.keycode()));
			*///?} else
			bind(InputConstants.getKey(e));
		}
		return true;
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		if (!enabled) Paint.pushAlpha(0.4f);
		float r = Tokens.R_CONTROL;
		InputConstants.Key key = get.get();
		String text;
		int color;
		int rim;
		if (listening) {
			text = "Press a key...";
			color = Tokens.TEXT;
			float pulse = 0.55f + 0.45f * (float) Math.sin(c.time * 6);
			rim = Theme.withAlpha(Tokens.accent(), Math.round(255 * pulse));
			Paint.rect(c.g, x, y, w, h, r, Tokens.accentDim());
		} else {
			boolean none = key == null || key == InputConstants.UNKNOWN;
			text = none ? "None" : key.getDisplayName().getString();
			color = none ? Tokens.TEXT_FAINT : Theme.mix(Tokens.TEXT_BODY, Tokens.TEXT, hv);
			rim = Theme.mix(Tokens.KEYBIND_OUTLINE, Tokens.g(0xFF5A5E62), hv);
			if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, r, Theme.withAlpha(Tokens.TEXT, Math.round(0x0C * hv)));
		}
		Paint.outline(c.g, x, y, w, h, r, 1, rim);
		label.set(text);
		float tw = Math.min(label.width(), w - 6);
		label.drawEllipsized(c.g, x + (w - tw) / 2f, y + h / 2f, w - 6, color);
		if (showFocusRing() && !listening) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		if (!enabled) Paint.popAlpha();
	}
}
