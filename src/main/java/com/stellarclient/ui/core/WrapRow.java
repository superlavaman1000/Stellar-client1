package com.stellarclient.ui.core;

/**
 * Lays its visible children left to right at their preferred sizes, vertically centred in a line, and
 * wraps to a new line when the next child would run past the right edge. Its preferred height follows the
 * wrapped content, so it works inside a {@link Stack}.
 */
public class WrapRow extends Node {
	public float gap;
	public float lineGap;
	/** Height of one line; children shorter than this are centred in it. */
	public float lineHeight;

	public WrapRow(float gap, float lineHeight) {
		this.gap = gap;
		this.lineGap = gap;
		this.lineHeight = lineHeight;
	}

	@Override
	public float prefHeight() {
		return place(false);
	}

	@Override
	protected void layout() {
		place(true);
	}

	private float place(boolean apply) {
		float cx = x;
		float cy = y;
		boolean any = false;
		for (Node n : children) {
			if (!n.visible) continue;
			float nw = n.prefWidth();
			float nh = n.prefHeight();
			if (any && cx + nw > x + w + 0.5f) {
				cx = x;
				cy += lineHeight + lineGap;
			}
			if (apply) n.bounds(cx, cy + (lineHeight - nh) / 2f, nw, nh);
			cx += nw + gap;
			any = true;
		}
		return any ? cy - y + lineHeight : 0;
	}
}
