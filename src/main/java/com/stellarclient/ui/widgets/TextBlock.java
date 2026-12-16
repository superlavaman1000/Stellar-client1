package com.stellarclient.ui.widgets;

import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.List;
import net.minecraft.util.FormattedCharSequence;

/**
 * Static text in the UI font: one line (ellipsized to the box) or wrapped paragraphs ({@link #wrap()}).
 * Its preferred height follows the text, so it stacks in a {@link com.stellarclient.ui.core.Stack}.
 *
 * <pre>{@code
 * stack.add(new TextBlock("APPEARANCE", TextRole.TITLE, Tokens.TEXT));
 * stack.add(new TextBlock(module.description(), TextRole.BODY, Tokens.TEXT_LABEL).wrap());
 * }</pre>
 */
public class TextBlock extends Node {
	private String text;
	private final TextRole role;
	public int color;
	private boolean wrap;
	private List<FormattedCharSequence> lines = List.of();
	private float linesFor = -1;
	private int linesGen = -1;
	private float tracking;

	public TextBlock(String text, TextRole role, int color) {
		this.text = text;
		this.role = role;
		this.color = color;
		this.h = role.lineHeight();
		this.w = Text.width(role, text);
	}

	public TextBlock(String text, TextRole role) {
		this(text, role, Tokens.TEXT_BODY);
	}

	/** Wraps to the node's width instead of cutting the line. */
	public TextBlock wrap() {
		this.wrap = true;
		return this;
	}

	/** Extra space between letters (for CAPS headings), in px. */
	public TextBlock tracking(float px) {
		this.tracking = px;
		return this;
	}

	public void setText(String text) {
		this.text = text;
		this.linesFor = -1;
	}

	public String text() {
		return text;
	}

	private List<FormattedCharSequence> lines() {
		if (linesFor != w || linesGen != Text.generation()) {
			lines = Text.wrap(role, text, Math.max(10, w));
			linesFor = w;
			linesGen = Text.generation();
		}
		return lines;
	}

	@Override
	public float prefWidth() {
		return tracking != 0 ? Text.widthTracked(role, text, tracking) : Text.width(role, text);
	}

	@Override
	public float prefHeight() {
		return wrap ? Math.max(1, lines().size()) * role.lineHeight() : role.lineHeight();
	}

	@Override
	protected void draw(Ctx c) {
		if (wrap) {
			Text.drawWrapped(c.g, role, lines(), x, y, color);
		} else if (tracking != 0) {
			Text.drawTracked(c.g, role, text, x, y + h / 2f, tracking, color);
		} else {
			Text.drawEllipsized(c.g, role, text, x, y + h / 2f, w + 0.5f, color);
		}
	}
}
