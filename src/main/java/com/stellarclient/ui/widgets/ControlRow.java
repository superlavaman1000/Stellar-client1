package com.stellarclient.ui.widgets;

import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Node;

/**
 * Several controls side by side at their own sizes, for a settings row that needs more than one (a switch,
 * a dropdown and a Preview button, say): {@code section.row("Hit sound", new ControlRow(dropdown, preview))}.
 */
public class ControlRow extends Node {
	private final float gap;

	public ControlRow(Node... controls) {
		this(4, controls);
	}

	public ControlRow(float gap, Node... controls) {
		this.gap = gap;
		for (Node n : controls) add(n);
		this.h = Tokens.H_SMALL;
		this.w = prefWidth();
	}

	@Override
	public float prefWidth() {
		float sum = 0;
		int n = 0;
		for (Node c : children()) {
			if (!c.visible) continue;
			sum += c.prefWidth();
			n++;
		}
		return sum + Math.max(0, n - 1) * gap;
	}

	@Override
	public float prefHeight() {
		return Tokens.H_SMALL;
	}

	@Override
	protected void layout() {
		float cx = x;
		for (Node c : children()) {
			if (!c.visible) continue;
			float cw = c.prefWidth();
			float ch = Math.min(h, c.prefHeight());
			c.bounds(cx, y + (h - ch) / 2f, cw, ch);
			cx += cw + gap;
		}
	}
}
