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

	@Override
	protected void layout() {
		float px = x;
		// too many tabs for the width: close the gaps, then narrow every tab a little, down to three quarters
		// (the wardrobe has eight slots); whatever still doesn't fit is hidden as before
		float want = prefWidth(), gap = this.gap, squeeze = 1;
		if (w > 0 && want > w + 0.5f && !pills.isEmpty()) {
			float tabs = want - this.gap * (pills.size() - 1);
			gap = Math.max(1, Math.min(this.gap, (w - tabs) / Math.max(1, pills.size() - 1)));
			squeeze = Math.max(0.75f, Math.min(1, (w - gap * (pills.size() - 1)) / tabs));
		}
		for (Pill p : pills) {
			float pw = p.prefWidth() * squeeze;
			p.bounds(px, y, pw, h);
			p.visible = w <= 0 || px + pw <= x + w + 0.5f;
			px += pw + gap;
		}
	}
}
