package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.function.BooleanSupplier;

/**
 * A square button showing one icon, with a tooltip. Styles: {@link Style#RAISED} (dark fill: gear,
 * heart, header buttons), {@link Style#GHOST} (no box until hovered: toolbar), {@link Style#CLOSE}
 * (Feather's close button: accent border on a dark accent tint). Optional selected state (accent fill)
 * and a red count badge.
 *
 * <pre>{@code
 * IconButton gear = card.add(new IconButton(Icons.GEAR, this::openSettings).tooltip("Settings"));
 * }</pre>
 */
public class IconButton extends Node {
	public enum Style { RAISED, GHOST, CLOSE }

	protected String icon;
	protected String iconOn;
	protected Icons.Weight weight = Icons.Weight.BOLD;
	protected Style style = Style.RAISED;
	protected Runnable onClick;
	protected BooleanSupplier selected = () -> false;
	protected int badge;
	protected int iconColor = 0;
	protected int iconColorOn = 0;
	protected float iconScale = 0.55f;

	public IconButton(String icon, Runnable onClick) {
		this.icon = icon;
		this.onClick = onClick;
		this.w = this.h = Tokens.H_CONTROL;
	}

	public IconButton style(Style style) {
		this.style = style;
		return this;
	}

	public IconButton weight(Icons.Weight weight) {
		this.weight = weight;
		return this;
	}

	/** Accent fill while the supplier is true (a toggled tool, the active view). */
	public IconButton selected(BooleanSupplier selected) {
		this.selected = selected;
		return this;
	}

	/**
	 * A two-state icon such as the favourite heart: {@code iconOn} (drawn fill weight in {@code colorOn})
	 * while {@code on} is true.
	 */
	public IconButton toggleIcon(String iconOn, int colorOn, BooleanSupplier on) {
		this.iconOn = iconOn;
		this.iconColorOn = colorOn;
		this.selected = on;
		return this;
	}

	/** Icon tint (0 = automatic). */
	public IconButton color(int argb) {
		this.iconColor = argb;
		return this;
	}

	/** Icon size as a fraction of the button (default 0.55). */
	public IconButton iconScale(float f) {
		this.iconScale = f;
		return this;
	}

	/** Red count bubble at the top-right (0 hides it). */
	public void setBadge(int count) {
		this.badge = count;
	}

	@Override
	public IconButton tooltip(String text) {
		super.tooltip(text);
		return this;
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
		if (style == Style.CLOSE) Sfx.back();
		else Sfx.click();
		if (onClick != null) onClick.run();
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		float pr = pressAmount();
		boolean on = selected.getAsBoolean();
		float r = Tokens.R_CONTROL;
		if (!enabled) Paint.pushAlpha(0.4f);
		int fg;
		switch (style) {
			case CLOSE -> {
				Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.accentDim(), Theme.mix(Tokens.accentDim(), Tokens.accent(), 0.25f), hv));
				Paint.outline(c.g, x, y, w, h, r, 1, Tokens.accent());
				fg = Theme.mix(Tokens.accentHover(), Tokens.TEXT, hv);
			}
			case GHOST -> {
				if (on && iconOn == null) Paint.rect(c.g, x, y, w, h, r, Tokens.accent());
				else if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, r, Theme.withAlpha(Tokens.TEXT, Math.round(0x1C * hv)));
				fg = Theme.mix(Tokens.g(0xFFC9CBCE), Tokens.TEXT, Math.max(hv, on ? 1 : 0));
			}
			default -> {
				int base = on && iconOn == null ? Tokens.accent() : Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv);
				Paint.rect(c.g, x, y, w, h, r, Theme.mix(base, 0xFF000000, pr * 0.25f));
				fg = on && iconOn == null ? Tokens.TEXT : Theme.mix(Tokens.g(0xFF8E9194), Tokens.TEXT_BODY, hv);
			}
		}
		if (iconColor != 0) fg = iconColor;
		String name = icon;
		Icons.Weight wgt = weight;
		if (on && iconOn != null) {
			name = iconOn;
			wgt = Icons.Weight.FILL;
			fg = iconColorOn;
		}
		float size = Math.round(Math.min(w, h) * iconScale);
		Icons.drawCentered(c.g, name, wgt, x + w / 2f, y + h / 2f, size, fg);
		if (badge > 0) {
			String n = badge > 9 ? "9+" : Integer.toString(badge);
			float bw = Math.max(9, Text.width(TextRole.CAPTION, n) + 5);
			Paint.pill(c.g, x + w - bw + 3, y - 3, bw, 9, Tokens.DANGER);
			Text.drawCentered(c.g, TextRole.CAPTION, n, x + w - bw / 2f + 3, y + 1.5f, Tokens.TEXT);
		}
		if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		if (!enabled) Paint.popAlpha();
	}
}
