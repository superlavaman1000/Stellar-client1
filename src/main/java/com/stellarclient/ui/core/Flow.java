package com.stellarclient.ui.core;

import java.util.List;

/**
 * Small layout helpers: place nodes in a row, a column or a grid using their preferred sizes.
 * Each returns where the next node would go, so calls chain naturally inside {@code layout()}.
 */
public final class Flow {
	private Flow() {
	}

	/** Left-to-right from (x, y); each node keeps its preferred width; heights become {@code h}. Returns the end x. */
	public static float row(float x, float y, float h, float gap, Node... nodes) {
		for (Node n : nodes) {
			if (!n.visible) continue;
			n.bounds(x, y, n.prefWidth(), h);
			x += n.w + gap;
		}
		return x - gap;
	}

	/** Right-to-left ending at rightX (first node is rightmost). Returns the start x of the last one placed. */
	public static float rowRight(float rightX, float y, float h, float gap, Node... nodes) {
		for (Node n : nodes) {
			if (!n.visible) continue;
			n.bounds(rightX - n.prefWidth(), y, n.prefWidth(), h);
			rightX -= n.w + gap;
		}
		return rightX + gap;
	}

	/** Top-to-bottom from (x, y); widths become {@code w}; each keeps its preferred height. Returns the end y. */
	public static float column(float x, float y, float w, float gap, Node... nodes) {
		for (Node n : nodes) {
			if (!n.visible) continue;
			n.bounds(x, y, w, n.prefHeight());
			y += n.h + gap;
		}
		return y - gap;
	}

	public static float column(float x, float y, float w, float gap, List<? extends Node> nodes) {
		return column(x, y, w, gap, nodes.toArray(new Node[0]));
	}

	/**
	 * A grid of equal cells {@code columns} wide filling width {@code w}; cell height {@code cellH}.
	 * Returns the end y.
	 */
	public static float grid(float x, float y, float w, int columns, float cellH, float gap, List<? extends Node> nodes) {
		float cellW = (w - gap * (columns - 1)) / columns;
		int i = 0;
		float bottom = y;
		for (Node n : nodes) {
			if (!n.visible) continue;
			int col = i % columns;
			int row = i / columns;
			n.bounds(x + col * (cellW + gap), y + row * (cellH + gap), cellW, cellH);
			bottom = n.y + n.h;
			i++;
		}
		return bottom;
	}

	/** Number of columns that fit cells at least {@code minCellW} wide. */
	public static int columnsFor(float w, float minCellW, float gap) {
		return Math.max(1, (int) ((w + gap) / (minCellW + gap)));
	}
}
