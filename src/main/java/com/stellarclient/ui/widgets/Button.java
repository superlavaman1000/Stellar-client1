package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.TextRole;

/**
 * A text button with an optional icon. Variants:
 * <ul>
 * <li>{@link Variant#PRIMARY}: accent fill, white text (one per view: the main action).</li>
 * <li>{@link Variant#SECONDARY}: raised dark fill.</li>
 * <li>{@link Variant#GHOST}: no box until hovered (Feather's title-screen buttons, toolbar actions).</li>
 * <li>{@link Variant#LINK}: accent text only (Quit, "Reset", inline actions).</li>
 * <li>{@link Variant#DANGER}: ghost with red text and a red hover.</li>
 * <li>{@link Variant#DESTRUCTIVE}: red fill, white text (the confirm button of a Delete/Remove/Block dialog).</li>
 * </ul>
 * Hover, press, disabled and keyboard focus states, the click sound and the hand cursor are built in.
 *
 * <pre>{@code
 * Button play = root.tree.add(Button.primary("Play", this::play).icon("play"));
 * Button quit = root.tree.add(Button.link("Quit", minecraft::stop).back());
 * play.bounds(x, y, play.prefWidth(), Tokens.H_CONTROL);
 * }</pre>
 */
public class Button extends Node {
	public enum Variant { PRIMARY, SECONDARY, GHOST, LINK, DANGER, DESTRUCTIVE }

	protected Label label;
	protected Variant variant;
	protected Runnable onClick;
	protected String icon;
	protected Icons.Weight iconWeight = Icons.Weight.BOLD;
	protected float iconSize = Tokens.ICON_MD;
	protected boolean alignLeft;
	protected boolean backSound;
	protected boolean selected;
	protected float padX = 8;

	public Button(String text, Variant variant, Runnable onClick) {
		this(text, TextRole.LABEL, variant, onClick);
	}

	public Button(String text, TextRole role, Variant variant, Runnable onClick) {
		this.label = new Label(text, role);
		this.variant = variant;
		this.onClick = onClick;
		this.h = Tokens.H_CONTROL;
	}

	public static Button primary(String text, Runnable onClick) {
		return new Button(text, Variant.PRIMARY, onClick);
	}

	public static Button secondary(String text, Runnable onClick) {
		return new Button(text, Variant.SECONDARY, onClick);
	}

	public static Button ghost(String text, Runnable onClick) {
		return new Button(text, Variant.GHOST, onClick);
	}

	public static Button link(String text, Runnable onClick) {
		return new Button(text, Variant.LINK, onClick);
	}

	public static Button danger(String text, Runnable onClick) {
		return new Button(text, Variant.DANGER, onClick);
	}

	/** A filled red button: the confirm of a destructive dialog ({@link Modal#confirmDanger}). */
	public static Button destructive(String text, Runnable onClick) {
		return new Button(text, Variant.DESTRUCTIVE, onClick);
	}

	/** Adds a Phosphor icon before the label. */
	public Button icon(String name) {
		this.icon = name;
		return this;
	}

	public Button icon(String name, Icons.Weight weight, float size) {
		this.icon = name;
		this.iconWeight = weight;
		this.iconSize = size;
		return this;
	}

	/** Large title-screen style: taller, bigger text, bigger icon. */
	public Button large() {
		label = new Label(label.text(), TextRole.BUTTON);
		iconWeight = Icons.Weight.REGULAR;
		iconSize = 11;
		h = Tokens.H_LARGE;
		padX = 12;
		return this;
	}

	/** Content starts at the left instead of being centred. */
	public Button alignLeft() {
		this.alignLeft = true;
		return this;
	}

	/** Plays the "back" sound instead of the click (Close, Cancel, Back). */
	public Button back() {
		this.backSound = true;
		return this;
	}

	public Button onClick(Runnable r) {
		this.onClick = r;
		return this;
	}

	public void setText(String text) {
		label.set(text);
	}

	public String text() {
		return label.text();
	}

	/** Shows the button as chosen (ghost and secondary buttons take the accent). */
	public Button selected(boolean on) {
		this.selected = on;
		return this;
	}

	@Override
	public float prefWidth() {
		float content = label.width() + (icon != null ? iconSize + (label.text().isEmpty() ? 0 : 5) : 0);
		return (float) Math.ceil(content + padX * 2);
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
		if (inside) fire();
	}

	@Override
	public void activate() {
		fire();
	}

	protected void fire() {
		if (backSound) Sfx.back();
		else Sfx.click();
		if (onClick != null) onClick.run();
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		float pr = pressAmount();
		if (!enabled) Paint.pushAlpha(0.4f);
		int text;
		float r = Tokens.R_CONTROL;
		switch (variant) {
			case PRIMARY -> {
				int base = Theme.mix(Tokens.accent(), Tokens.accentHover(), hv);
				base = Theme.mix(base, Tokens.accentPressed(), pr);
				if (hv > 0.01f) Paint.glow(c.g, x + w / 2f, y + h / 2f, w * 0.55f, h, Theme.withAlpha(Tokens.accent(), Math.round(0x30 * hv)));
				Paint.gradientV(c.g, x, y, w, h, r, Theme.mix(base, 0xFFFFFFFF, 0.08f), base);
				text = 0xFFFFFFFF; // on an accent or danger fill
			}
			case SECONDARY -> {
				int base = selected ? Tokens.accentDim() : Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv);
				Paint.rect(c.g, x, y, w, h, r, Theme.mix(base, 0xFF000000, pr * 0.25f));
				if (selected) Paint.outline(c.g, x, y, w, h, r, 1, Tokens.accent());
				text = Theme.mix(Tokens.TEXT_BODY, Tokens.TEXT, hv);
			}
			case GHOST -> {
				float a = Math.max(hv, selected ? 1 : 0);
				if (a > 0.01f) {
					// Feather's hover fill: white, a little stronger at the top.
					Paint.gradientV(c.g, x, y, w, h, r, Theme.withAlpha(Tokens.TEXT, Math.round(0x2E * a)),
						Theme.withAlpha(Tokens.TEXT, Math.round(0x12 * a)));
				}
				if (pr > 0.01f) Paint.rect(c.g, x, y, w, h, r, Theme.withAlpha(0x000000, Math.round(0x30 * pr)));
				text = Theme.mix(Tokens.g(0xFFD8DADD), Tokens.TEXT, hv);
			}
			case LINK -> {
				text = Theme.mix(Tokens.accent(), Tokens.accentHover(), hv);
				text = Theme.mix(text, Tokens.accentPressed(), pr);
			}
			case DESTRUCTIVE -> {
				int base = Theme.mix(Tokens.DANGER, 0xFFF06A6E, hv);
				base = Theme.mix(base, 0xFFC03539, pr);
				if (hv > 0.01f) Paint.glow(c.g, x + w / 2f, y + h / 2f, w * 0.55f, h, Theme.withAlpha(Tokens.DANGER, Math.round(0x30 * hv)));
				Paint.gradientV(c.g, x, y, w, h, r, Theme.mix(base, 0xFFFFFFFF, 0.08f), base);
				text = 0xFFFFFFFF; // on an accent or danger fill
			}
			default -> { // DANGER
				if (hv > 0.01f) Paint.rect(c.g, x, y, w, h, r, Theme.withAlpha(Tokens.DANGER, Math.round(0x26 * hv)));
				text = Theme.mix(0xFFF07A7D, Tokens.DANGER, pr);
			}
		}
		drawContent(c, text);
		if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		if (!enabled) Paint.popAlpha();
	}

	protected void drawContent(Ctx c, int color) {
		boolean hasText = !label.text().isEmpty();
		float iconW = icon != null ? iconSize + (hasText ? 5 : 0) : 0;
		float contentW = Math.min(w - padX * 2, iconW + label.width());
		float cx = alignLeft ? x + padX : x + (w - contentW) / 2f;
		float midY = y + h / 2f;
		if (icon != null) {
			Icons.draw(c.g, icon, iconWeight, cx, midY - iconSize / 2f, iconSize, color);
			cx += iconW;
		}
		if (hasText) label.drawEllipsized(c.g, cx, midY, Math.max(4, x + w - padX - cx), color);
	}
}
