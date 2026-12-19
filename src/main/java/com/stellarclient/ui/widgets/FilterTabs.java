package com.stellarclient.ui.widgets;

import com.stellarclient.ui.core.Node;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * A row of {@link Pill}s where exactly one is chosen: Feather's "All / New / Favorites / Combat ..."
 * filter bar. Give it a box with {@link #bounds}; pills sit left to right with a 4 px gap (and stop
 * being shown if they run past the box).
 *
 * <pre>{@code
 * FilterTabs tabs = root.tree.add(new FilterTabs(List.of("All", "New", "Favorites"), () -> filter, f -> {
 *     filter = f;
 *     rebuildCards();
 * }));
 * tabs.icon("Favorites", Icons.HEART);
 * tabs.bounds(x, y, width, Tokens.H_CONTROL);
 * }</pre>
 */
public class FilterTabs extends Node {
	public float gap = 4;
	/** When set, tabs that run past the box go on to further rows of this height (see {@link #rows}). */
	public float wrapRowHeight;
	private final List<Pill> pills = new ArrayList<>();

	public FilterTabs(List<String> names, Supplier<String> get, Consumer<String> set) {
		for (String n : names) {
			Pill p = add(new Pill(n, () -> set.accept(n)));
			p.selected(() -> n.equals(get.get()));
			pills.add(p);
		}
	}

	/** Gives one tab an icon. */
	public FilterTabs icon(String tab, String icon) {
		for (Pill p : pills) if (p.text().equals(tab)) p.icon(icon);
		layout();
		return this;
	}

	public List<Pill> pills() {
		return pills;
	}

	@Override
	public float prefWidth() {
		float sum = 0;
		for (Pill p : pills) sum += p.prefWidth() + gap;
		return Math.max(0, sum - gap);
	}

	/** How many rows the tabs take in a box this wide when they wrap. */
	public int rows(float width) {
		int rows = 1;
		float px = 0;
		for (Pill p : pills) {
			float pw = p.prefWidth();
			if (px > 0 && px + pw > width + 0.5f) {
				rows++;
				px = 0;
			}
			px += pw + gap;
		}
		return rows;
	}

	@Override
	protected void layout() {
		float px = x;
		if (wrapRowHeight > 0) {
			float py = y;
			for (Pill p : pills) {
				float pw = p.prefWidth();
				if (px > x && px + pw > x + w + 0.5f) {
					px = x;
					py += wrapRowHeight + gap;
				}
				p.bounds(px, py, pw, wrapRowHeight);
				p.visible = true;
				px += pw + gap;
			}
			return;
		}
		for (Pill p : pills) {
			float pw = p.prefWidth();
			p.bounds(px, y, pw, h);
			p.visible = w <= 0 || px + pw <= x + w + 0.5f;
			px += pw + gap;
		}
	}
}
