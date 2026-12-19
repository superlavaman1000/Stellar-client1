package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.TextRole;
import java.util.function.BooleanSupplier;

/**
 * A rounded chip with a label and optional icon, Feather's filter pill: dark raised fill, muted text;
 * when selected the text turns white and an accent underline-glow fades in. Plays the tab sound.
 * Usually made by {@link FilterTabs}; use alone for toggles like "Favorites".
 */
public class Pill extends Node {
	private final Label label;
	private String icon;
	private BooleanSupplier selected = () -> false;
	private Runnable onClick;
	private final Spring sel = Spring.toggle();

	public Pill(String text, Runnable onClick) {
		this.label = new Label(text, TextRole.LABEL);
		this.onClick = onClick;
		this.h = Tokens.H_CONTROL;
		this.w = prefWidth();
	}

	public Pill icon(String name) {
		this.icon = name;
		this.w = prefWidth();
		return this;
	}

	public Pill selected(BooleanSupplier s) {
		this.selected = s;
		return this;
	}

	public String text() {
		return label.text();
	}

	@Override
	public float prefWidth() {
		return (float) Math.ceil(label.width() + 16 + (icon != null ? Tokens.ICON_SM + 4 : 0));
	}

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public boolean focusable() {
		return true;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		return button == 0;
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		if (inside) activate();
	}

	@Override
	public void activate() {
		if (!selected.getAsBoolean()) Sfx.tab();
		if (onClick != null) onClick.run();
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		float s = sel.update(selected.getAsBoolean() ? 1 : 0, c.dt);
		if (!enabled) Paint.pushAlpha(0.4f);
		float r = h / 2f;
		int fill = Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, Math.max(hv, s * 0.6f));
		Paint.rect(c.g, x, y, w, h, r, fill);
		if (s > 0.01f) {
			Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(Tokens.accent(), Math.round(0xC0 * s)));
		}
		int text = Theme.mix(Theme.mix(Tokens.TEXT_MUTED, Tokens.TEXT_BODY, hv), Tokens.TEXT, s);
		// squeezed narrower than it would like (a crowded tab row): give up side padding before the text
		float pad = Math.max(3, Math.min(8, 8 - (prefWidth() - w) / 2f));
		float cx = x + pad;
		if (icon != null) {
			Icons.draw(c.g, icon, s > 0.5f ? Icons.Weight.FILL : Icons.Weight.BOLD, cx, y + (h - Tokens.ICON_SM) / 2f, Tokens.ICON_SM,
				Theme.mix(text, Tokens.accent(), s));
			cx += Tokens.ICON_SM + 4;
		}
		label.drawEllipsized(c.g, cx, y + h / 2f, x + w - pad - cx + 0.5f, text);
		if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		if (!enabled) Paint.popAlpha();
	}
}
