package com.stellarclient.ui.widgets;

import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.TextRole;

/**
 * One settings line: a grey label on the left and a control (toggle, slider, swatch, dropdown, keybind
 * field...) right-aligned at its own size, vertically centred. Hovering the row brightens the label;
 * {@link #tooltip(String)} explains the option. Usually added through
 * {@link CollapsibleSection#row(String, Node)}.
 */
public class SettingRow extends Node {
	private final Label label;
	private final Node control;

	public SettingRow(String label, Node control) {
		this.label = new Label(label, TextRole.LABEL);
		this.control = add(control);
		this.h = Tokens.ROW;
	}

	public Node control() {
		return control;
	}

	/** Width of the label text. */
	public float labelWidth() {
		return label.width();
	}

	@Override
	protected void layout() {
		float cw = control.prefWidth();
		float ch = control.prefHeight();
		control.bounds(x + w - cw, y + (h - ch) / 2f, cw, ch);
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		int col = com.stellarclient.hud.Theme.mix(Tokens.TEXT_LABEL, 0xFFB4B6B9, hv);
		if (!control.enabled) col = Tokens.TEXT_FAINT;
		label.drawEllipsized(c.g, x, y + h / 2f, Math.max(10, w - control.w - 8), col);
	}

	/** The row itself takes hover (for the tooltip and label highlight) but clicks go to the control. */
	@Override
	public boolean interactive() {
		return tooltip != null;
	}

	@Override
	public com.mojang.blaze3d.platform.cursor.CursorType cursor() {
		return com.mojang.blaze3d.platform.cursor.CursorTypes.ARROW;
	}
}
