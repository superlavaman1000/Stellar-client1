package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.render.Paint;

/**
 * A {@link TextField} with a magnifier and a clear (x) button that appears once something is typed.
 * Pair it with {@code gui/menu/MenuSearch} for ranked results.
 *
 * <pre>{@code
 * SearchField search = new SearchField("Search").onChange(q -> refilter(q));
 * }</pre>
 */
public class SearchField extends TextField {
	public SearchField(String placeholder) {
		super(placeholder);
		icon(Icons.SEARCH);
	}

	@Override
	public SearchField onChange(java.util.function.Consumer<String> onChange) {
		super.onChange(onChange);
		return this;
	}

	private boolean overClear(float lx, float ly) {
		return !value.isEmpty() && lx >= x + w - h && lx < x + w && ly >= y && ly < y + h;
	}

	@Override
	protected float textRight() {
		return x + w - (value.isEmpty() ? 6 : h);
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		if (button == 0 && overClear(lx, ly)) {
			setValue("");
			Sfx.back();
			if (onChange != null) onChange.accept("");
			return true;
		}
		return super.mouseDown(lx, ly, button);
	}

	@Override
	protected void draw(Ctx c) {
		super.draw(c);
		if (!value.isEmpty()) {
			boolean over = overClear(c.mouseX(this), c.mouseY(this));
			float cx = x + w - h / 2f;
			float cy = y + h / 2f;
			if (over) Paint.circle(c.g, cx, cy, 5.5f, Tokens.g(0x22FFFFFF));
			Icons.drawCentered(c.g, Icons.CLOSE, Icons.Weight.BOLD, cx, cy, 7, Theme.mix(Tokens.TEXT_MUTED, Tokens.TEXT, over ? 1 : 0));
		}
	}
}
