package com.stellarclient.hud.editor;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Overlay;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.List;

/**
 * The HUD editor's shortcut card (the "?" button in the bottom-left corner, or the ? key): every mouse
 * and keyboard control in key-chip + description rows. Two columns when the window is short.
 */
public final class ShortcutLegend extends Overlay {
	private record Row(List<String> keys, String what) {
	}

	private static final List<Row> ROWS = List.of(
		new Row(List.of("Drag"), "Move"),
		new Row(List.of("Shift", "Drag"), "Move without snapping"),
		new Row(List.of("Scroll"), "Resize in 5% steps"),
		new Row(List.of("Corner"), "Drag to resize"),
		new Row(List.of("Shift", "Click"), "Add to the selection"),
		new Row(List.of("Drag", "Empty"), "Box-select"),
		new Row(List.of("Ctrl", "A"), "Select all"),
		new Row(List.of("Arrows"), "Nudge (Shift: 5 px)"),
		new Row(List.of("Ctrl", "Z"), "Undo"),
		new Row(List.of("Ctrl", "Y"), "Redo"),
		new Row(List.of("Right-click"), "Quick options"),
		new Row(List.of("R"), "Reset position"),
		new Row(List.of("H"), "Hide"),
		new Row(List.of("L"), "Lock in place"),
		new Row(List.of("G"), "Grid"),
		new Row(List.of("Esc"), "Close"));

	private static final float PAD = 10;
	private static final float TITLE = 18;
	private static final float PITCH = 13;
	private static final float CHIP_H = 10;
	private static final float KEY_COL = 64;
	private static final float COL_W = KEY_COL + 92;
	private static final float COL_GAP = 14;

	/** Where the "?" button is, so the card opens just above it. */
	private float anchorX;
	private float anchorY;
	private int columns = 1;

	public ShortcutLegend() {
		this.dismissOnOutside = true;
	}

	public ShortcutLegend anchor(float x, float bottomY) {
		this.anchorX = x;
		this.anchorY = bottomY;
		return this;
	}

	@Override
	public void relayout(int screenW, int screenH) {
		float oneColH = PAD * 2 + TITLE + ROWS.size() * PITCH;
		columns = oneColH > anchorY - 8 ? 2 : 1;
		int perCol = (ROWS.size() + columns - 1) / columns;
		float h = PAD * 2 + TITLE + perCol * PITCH;
		float w = PAD * 2 + COL_W * columns + COL_GAP * (columns - 1);
		bounds(anchorX, Math.max(6, anchorY - h), Math.min(w, screenW - anchorX - 6), h);
	}

	@Override
	protected void draw(Ctx c) {
		Paint.shadow(c.g, x, y, w, h, Tokens.R_PANEL, 14, 4, Tokens.SHADOW);
		Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, 0xF7111418);
		Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.HAIRLINE);
		Text.drawTracked(c.g, TextRole.STRONG, "SHORTCUTS", x + PAD, y + PAD + 4, 0.6f, Tokens.TEXT);
		int perCol = (ROWS.size() + columns - 1) / columns;
		for (int i = 0; i < ROWS.size(); i++) {
			Row r = ROWS.get(i);
			int col = i / perCol;
			float rx = x + PAD + col * (COL_W + COL_GAP);
			float mid = y + PAD + TITLE + (i % perCol) * PITCH + PITCH / 2f;
			float kx = rx;
			for (int k = 0; k < r.keys().size(); k++) {
				if (k > 0) {
					Text.drawMid(c.g, TextRole.CAPTION, "+", kx + 1, mid, Tokens.TEXT_FAINT);
					kx += 7;
				}
				String key = r.keys().get(k);
				float kw = Text.width(TextRole.CAPTION, key) + 7;
				Paint.rect(c.g, kx, mid - CHIP_H / 2f, kw, CHIP_H, Tokens.R_CONTROL, Tokens.RAISED);
				Paint.outline(c.g, kx, mid - CHIP_H / 2f, kw, CHIP_H, Tokens.R_CONTROL, 1, Tokens.KEYBIND_OUTLINE);
				Text.drawCentered(c.g, TextRole.CAPTION, key, kx + kw / 2f, mid, Tokens.TEXT_BODY);
				kx += kw + 1;
			}
			Text.drawEllipsized(c.g, TextRole.SMALL, r.what(), rx + KEY_COL, mid, COL_W - KEY_COL - 2, Tokens.TEXT_LABEL);
		}
	}

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public CursorType cursor() {
		return CursorTypes.ARROW;
	}

	/** A click on the card closes it. */
	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		close();
		return true;
	}
}
