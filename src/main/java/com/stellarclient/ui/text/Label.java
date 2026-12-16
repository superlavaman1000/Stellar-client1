package com.stellarclient.ui.text;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A string in one {@link TextRole}, remembered between frames: width and the ellipsized form are worked
 * out once (again after {@link #set}, a GUI-scale change or a font reload).
 *
 * <pre>{@code
 * Label name = new Label("Toggle Sprint", TextRole.TITLE);
 * name.drawEllipsized(g, x, midY, maxWidth, Tokens.TEXT);
 * }</pre>
 */
public final class Label {
	private final TextRole role;
	private String text;
	private float width = -1;
	private int gen = -1;
	private int scale = -1;
	private float cutFor = -1;
	private String cut;

	public Label(String text, TextRole role) {
		this.text = text == null ? "" : text;
		this.role = role;
	}

	public void set(String text) {
		if (text == null) text = "";
		if (!text.equals(this.text)) {
			this.text = text;
			gen = -1;
		}
	}

	public String text() {
		return text;
	}

	public TextRole role() {
		return role;
	}

	private void ensure() {
		int s = Text.guiScale();
		if (gen != Text.generation() || scale != s) {
			width = Text.width(role, text);
			gen = Text.generation();
			scale = s;
			cutFor = -1;
		}
	}

	public float width() {
		ensure();
		return width;
	}

	public void drawMid(GuiGraphicsExtractor g, float x, float midY, int argb) {
		Text.drawMid(g, role, text, x, midY, argb);
	}

	public void drawCentered(GuiGraphicsExtractor g, float cx, float midY, int argb) {
		ensure();
		Text.drawMid(g, role, text, cx - width / 2f, midY, argb);
	}

	public void drawRight(GuiGraphicsExtractor g, float rightX, float midY, int argb) {
		ensure();
		Text.drawMid(g, role, text, rightX - width, midY, argb);
	}

	/** Draws cut with "…" to fit maxWidth. */
	public void drawEllipsized(GuiGraphicsExtractor g, float x, float midY, float maxWidth, int argb) {
		ensure();
		if (width <= maxWidth + Text.FIT_SLACK) {
			Text.drawMid(g, role, text, x, midY, argb);
			return;
		}
		if (cutFor != maxWidth) {
			cut = Text.ellipsize(role, text, maxWidth);
			cutFor = maxWidth;
		}
		Text.drawMid(g, role, cut, x, midY, argb);
	}
}
