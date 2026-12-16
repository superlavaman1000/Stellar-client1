package com.stellarclient.ui.core;

/**
 * Lays its visible children top to bottom at its own width, every frame, using each child's
 * {@link Node#prefHeight()}. Its own height follows the content, so children that change height (a
 * {@link com.stellarclient.ui.widgets.CollapsibleSection} opening) push the ones below smoothly. Put a
 * Stack inside a {@link ScrollPanel} with {@code autoFit = true} for a settings page.
 */
public class Stack extends Node {
	public float gap;

	public Stack(float gap) {
		this.gap = gap;
	}

	@Override
	protected void layout() {
		float cy = y;
		for (Node n : children) {
			if (!n.visible) continue;
			float ph = n.prefHeight();
			n.bounds(x, cy, w, ph);
			cy += ph + gap;
		}
		h = Math.max(0, cy - y - (children.isEmpty() ? 0 : gap));
	}

	@Override
	public float prefHeight() {
		float sum = 0;
		int n = 0;
		for (Node c : children) {
			if (!c.visible) continue;
			sum += c.prefHeight();
			n++;
		}
		return sum + Math.max(0, n - 1) * gap;
	}

	@Override
	public void render(Ctx c) {
		layout();
		super.render(c);
	}
}
