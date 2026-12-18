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
	private boolean caution;

	public SettingRow(String label, Node control) {
		this.label = new Label(label, TextRole.LABEL);
		this.control = add(control);
		this.h = Tokens.ROW;
	}

	public Node control() {
		return control;
	}

	/**
	 * Marks the option with a small warning sign after its label (for example "may not be allowed on some
	 * servers"); the note goes in the row's tooltip.
	 */
	public SettingRow caution(String note) {
		this.caution = true;
		tooltip(tooltip == null ? note : tooltip + ". " + note);
		return this;
	}

	public boolean hasCaution() {
		return caution;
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
		int col = com.stellarclient.hud.Theme.mix(Tokens.TEXT_LABEL, Tokens.g(0xFFB4B6B9), hv);
		if (!control.enabled) col = Tokens.TEXT_FAINT;
		float room = Math.max(10, w - control.w - 8 - (caution ? 12 : 0));
		label.drawEllipsized(c.g, x, y + h / 2f, room, col);
		if (caution) {
			float ix = x + Math.min(label.width(), room) + 4;
			com.stellarclient.ui.Icons.draw(c.g, com.stellarclient.ui.Icons.WARNING, com.stellarclient.ui.Icons.Weight.FILL, ix, y + h / 2f - 3.5f, 7, Tokens.WARNING);
		}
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
