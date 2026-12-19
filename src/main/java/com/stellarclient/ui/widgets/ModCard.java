package com.stellarclient.ui.widgets;

import com.stellarclient.hud.Theme;
import com.stellarclient.module.Module;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Feather v2's mod card (about 150 x 102 GUI px): name top-left, favourite heart top-right, a big
 * centred icon (or a custom preview), and a bottom row with a gear button and a wide green
 * Enabled / grey Disabled button. A disabled mod is dimmed, not hidden. Hover lifts the card fill.
 * Optional green "NEW!" badge on the top-left corner. Clicking the card body opens the settings, like
 * the gear.
 *
 * <pre>{@code
 * ModCard card = grid.add(ModCard.of(module, () -> openSettings(module)));
 * card.markNew(true);
 * // lay cards out with Flow.grid(x, y, w, Flow.columnsFor(w, 140, 8), ModCard.HEIGHT, 8, cards)
 * }</pre>
 */
public class ModCard extends Node {
	public static final float WIDTH = 150;
	public static final float HEIGHT = 102;
	/** Height of a card in the mod menu's Compact density. */
	public static final float COMPACT_HEIGHT = 70;
	protected boolean compact;
	private static final float PAD = 10;

	private final Label name;
	private final String icon;
	private final BooleanSupplier enabledState;
	private final Runnable toggle;
	private final Runnable open;
	private final IconButton heart;
	private final IconButton gear;
	private final StateButton state;
	private boolean isNew;
	private Consumer<PreviewArea> preview;
	private Supplier<String> actionLabel;
	private Runnable action;

	/** Where a custom preview may draw (instead of the icon). */
	public record PreviewArea(Ctx ctx, float x, float y, float w, float h, boolean enabled) {
	}

	/**
	 * @param enabledState whether the mod is on, read every frame
	 * @param toggle       flips it (the card plays the toggle sound)
	 * @param open         opens the mod's settings (gear and card body); null hides the gear
	 */
	public ModCard(String name, String icon, BooleanSupplier enabledState, Runnable toggle, Runnable open) {
		this.name = new Label(name, TextRole.TITLE);
		this.icon = icon;
		this.enabledState = enabledState;
		this.toggle = toggle;
		this.open = open;
		this.heart = add(new IconButton(Icons.HEART, null).weight(Icons.Weight.BOLD).iconScale(0.6f));
		this.heart.color(Tokens.g(0xFF777777));
		this.gear = add(new IconButton(Icons.GEAR, open).iconScale(0.55f)).tooltip("Settings");
		this.gear.visible = open != null;
		this.state = add(new StateButton());
		this.w = WIDTH;
		this.h = HEIGHT;
	}

	public static ModCard of(Module m, Runnable openSettings) {
		ModCard c = new ModCard(m.name(), Icons.module(m), () -> m.enabled, m::toggle, openSettings);
		c.favorite(() -> m.favorite, () -> m.favorite = !m.favorite);
		if (!m.hasToggle()) c.state.visible = false;
		c.tooltip(m.description());
		return c;
	}

	/** Wires the heart: {@code on} read every frame, {@code flip} called on click. */
	public ModCard favorite(BooleanSupplier on, Runnable flip) {
		heart.toggleIcon(Icons.HEART, Tokens.g(0xFFF2F2F2), on);
		heart.onClick = flip;
		return this;
	}

	/** The smaller card of the Compact density: a 20 px icon and a 16 px bottom row. */
	public ModCard compact(boolean on) {
		this.compact = on;
		this.h = on ? COMPACT_HEIGHT : HEIGHT;
		return this;
	}

	/** Hides the heart (cards that can't be favourited, such as a group of mods). */
	public ModCard noFavorite() {
		heart.visible = false;
		return this;
	}

	/** Shows the green "NEW!" badge. */
	public ModCard markNew(boolean on) {
		this.isNew = on;
		return this;
	}

	/**
	 * Turns the wide bottom button into a plain action ("Open", "Open · 3/9 on") for things without an
	 * on/off state: mods that only open a page, and groups of mods. The label is read every frame.
	 */
	public ModCard action(Supplier<String> label, Runnable run) {
		this.actionLabel = label;
		this.action = run;
		this.state.visible = true;
		return this;
	}

	/** Draw a live preview instead of the icon (Feather does this for Boss Bar, Attack Indicator...). */
	public ModCard preview(Consumer<PreviewArea> preview) {
		this.preview = preview;
		return this;
	}

	@Override
	protected void layout() {
		float hb = 17;
		heart.bounds(x + w - PAD - hb + 3, y + PAD - 3, hb, hb);
		float bh = compact ? 16 : 20;
		float pad = compact ? 7 : PAD;
		float by = y + h - pad - bh;
		float gx = x + pad;
		if (gear.visible) {
			gear.bounds(gx, by, bh, bh);
			gx += bh + 4;
		}
		state.bounds(gx, by, x + w - pad - gx, bh);
	}

	@Override
	public boolean interactive() {
		return open != null;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		return button == 0 && open != null;
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		if (inside && open != null) {
			Sfx.click();
			open.run();
		}
	}

	@Override
	protected void draw(Ctx c) {
		boolean on = enabledState.getAsBoolean() || !state.visible;
		float hv = hoverAmount();
		float r = Tokens.R_PANEL;
		Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, hv));
		Paint.outline(c.g, x, y, w, h, r, 1, Theme.mix(Tokens.CARD_OUTLINE, Tokens.CARD_OUTLINE_HOVER, hv));
		int nameColor = on ? Tokens.TEXT : Tokens.g(0xFF6F7275);
		name.drawEllipsized(c.g, x + PAD, y + PAD + 4, w - PAD * 2 - 18, nameColor);
		float iy = compact ? y + 33 : y + 47;
		if (preview != null) {
			preview.accept(new PreviewArea(c, x + PAD, y + 24, w - PAD * 2, compact ? 18 : 38, on));
		} else {
			Icons.drawCentered(c.g, icon, Icons.Weight.FILL, x + w / 2f, iy, compact ? 18 : 30, Tokens.g(on ? 0xFFE3E3E3 : 0xFF7A7A7A));
		}
	}

	@Override
	protected void drawOver(Ctx c) {
		if (!isNew) return;
		String t = "NEW!";
		float bw = Text.width(TextRole.CAPTION, t) + 8;
		float bx = x - 4;
		float by = y - 4;
		Paint.pill(c.g, bx, by, bw, 9, Tokens.NEW_BADGE);
		Text.drawCentered(c.g, TextRole.CAPTION, t, bx + bw / 2f, by + 4.5f, 0xFFFFFFFF);
	}

	/** The wide Enabled / Disabled button. */
	private final class StateButton extends Node {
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
			if (action != null) {
				Sfx.click();
				action.run();
				return;
			}
			toggle.run();
			Sfx.toggle(enabledState.getAsBoolean());
		}

		@Override
		protected void draw(Ctx c) {
			boolean on = enabledState.getAsBoolean();
			float hv = hoverAmount();
			float pr = pressAmount();
			if (actionLabel != null) {
				int base = Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv);
				Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.mix(base, 0xFF000000, 0.2f * pr));
				Text.drawCentered(c.g, TextRole.LABEL, actionLabel.get(), x + w / 2f, y + h / 2f, Theme.mix(Tokens.TEXT_MUTED, Tokens.TEXT, hv));
				if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 1.5f, 1, Tokens.accent());
				return;
			}
			int fill = on ? Tokens.ENABLED_FILL : Tokens.g(0xFF181B1E);
			fill = Theme.mix(fill, Tokens.TEXT, 0.06f * hv);
			fill = Theme.mix(fill, 0xFF000000, 0.2f * pr);
			Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, fill);
			int text = on ? Tokens.ENABLED_TEXT : Tokens.g(0xFF5A5C5E);
			Text.drawCentered(c.g, TextRole.LABEL, on ? "Enabled" : "Disabled", x + w / 2f, y + h / 2f, Theme.mix(text, Tokens.TEXT, 0.15f * hv));
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 1.5f, 1, Tokens.accent());
		}
	}
}
