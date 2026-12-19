package com.stellarclient.gui.menu;

import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Module;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.IconButton;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * The list view's row (Feather v2: two columns of rows): icon, name and a short description on the left;
 * on the right a small Enabled / Disabled pill, the settings gear and the favourite heart. Groups show
 * "Open · 3/9 on" instead and open to list their mods. Clicking the row opens the settings like a card.
 */
public final class ModListRow extends Node {
	public static final float HEIGHT = 30;
	/** Row height in the Compact density: the name only, no description line. */
	public static final float COMPACT_HEIGHT = 22;
	private boolean compact;

	public ModListRow compact(boolean on) {
		compact = on;
		h = on ? COMPACT_HEIGHT : HEIGHT;
		return this;
	}
	private static final float PILL_W = 58;

	private final Module module;
	private final ModuleGroups.Group group;
	private final String icon;
	private final Label name;
	private final String detail;
	private final Runnable open;
	private final BooleanSupplier on;
	private final IconButton gear;
	private final IconButton heart;
	private final StatePill state;
	private final boolean isNew;

	private ModListRow(Module m, ModuleGroups.Group g, Runnable open, Runnable action, Supplier<String> actionLabel, String matched) {
		this.module = m;
		this.group = g;
		this.open = open;
		this.icon = m != null ? Icons.module(m) : Icons.group(g.id());
		this.name = new Label(m != null ? m.name() : g.name(), TextRole.STRONG);
		String blocked = m == null ? null : ServerRules.blockedNote(m);
		this.detail = blocked != null ? blocked : matched != null ? "⚙ " + matched
			: m != null && ServerRules.caution(m) ? ServerRules.CAUTION + ". " + m.description() : m != null ? m.description() : g.description();
		this.on = m != null ? () -> m.enabled || !m.hasToggle() : () -> g.enabledCount() > 0;
		boolean anyNew = m != null && ModuleGroups.isNew(m);
		if (g != null) for (Module each : g.members()) anyNew |= ModuleGroups.isNew(each);
		this.isNew = anyNew;
		this.heart = add(new IconButton(Icons.HEART, m == null ? null : () -> m.favorite = !m.favorite).iconScale(0.6f));
		if (m != null) heart.toggleIcon(Icons.HEART, Tokens.g(0xFFF2F2F2), () -> m.favorite).tooltip("Favourite");
		heart.color(Tokens.g(0xFF777777));
		heart.visible = m != null;
		this.gear = add(new IconButton(Icons.GEAR, open).iconScale(0.58f).tooltip("Settings"));
		gear.visible = m != null;
		this.state = add(new StatePill(m, action, actionLabel));
		this.h = HEIGHT;
		tooltip(m != null ? m.description() : g.description());
	}

	public static ModListRow of(Module m, Runnable openSettings, Runnable openPage, String matched) {
		Runnable action = m.hasToggle() ? null : openPage != null ? openPage : openSettings;
		return new ModListRow(m, null, openSettings, action, m.hasToggle() ? null : () -> "Open", matched);
	}

	public static ModListRow group(ModuleGroups.Group g, Runnable open) {
		return new ModListRow(null, g, open, open, () -> g.enabledCount() + "/" + g.members().size() + " on", null);
	}

	public ModuleGroups.Group group() {
		return group;
	}

	@Override
	protected void layout() {
		// Gear and heart keep their column even when hidden, so every row's pill lines up.
		float bs = 16;
		float cy = y + (h - bs) / 2f;
		float rx = x + w - 7;
		heart.bounds(rx - bs, cy, bs, bs);
		rx -= bs + 4;
		gear.bounds(rx - bs, cy, bs, bs);
		rx -= bs + 4;
		state.bounds(rx - PILL_W, y + (h - 14) / 2f, PILL_W, 14);
	}

	@Override
	public void render(Ctx c) {
		offsetY = -1f * hoverAmount();
		super.render(c);
	}

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		return button == 0;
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
		float hv = hoverAmount();
		boolean lit = on.getAsBoolean();
		float r = Tokens.R_PANEL;
		if (hv > 0.01f) Paint.shadow(c.g, x, y, w, h, r, 8, 2, Theme.withAlpha(0x000000, Math.round(0x60 * hv)));
		Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, hv));
		Paint.outline(c.g, x, y, w, h, r, 1, Theme.mix(Tokens.CARD_OUTLINE, Tokens.CARD_OUTLINE_HOVER, hv));
		float iconBox = compact ? 16 : 20;
		float ix = x + 6;
		Paint.rect(c.g, ix, y + (h - iconBox) / 2f, iconBox, iconBox, Tokens.R_CONTROL, Tokens.RAISED);
		Icons.drawCentered(c.g, icon, Icons.Weight.FILL, ix + iconBox / 2f, y + h / 2f, compact ? 10 : 12, Tokens.g(lit ? 0xFFE3E3E3 : 0xFF7A7A7A));
		float tx = ix + iconBox + 7;
		float maxW = state.x - 8 - tx;
		float nameW = Math.min(name.width(), maxW - (isNew ? 26 : 0));
		float ny = compact ? y + h / 2f : y + 10.5f;
		name.drawEllipsized(c.g, tx, ny, maxW - (isNew ? 26 : 0), lit ? Tokens.TEXT : Tokens.g(0xFF8A8D90));
		if (isNew) {
			float bx = tx + nameW + 4;
			float bw = Text.width(TextRole.CAPTION, "NEW") + 7;
			Paint.pill(c.g, bx, ny - 4, bw, 8, Tokens.NEW_BADGE);
			Text.drawCentered(c.g, TextRole.CAPTION, "NEW", bx + bw / 2f, ny, 0xFFFFFFFF);
		}
		if (compact) return;
		boolean warn = module != null && (ServerRules.blockedNote(module) != null || detail.startsWith(ServerRules.CAUTION));
		boolean match = detail.startsWith("⚙ ");
		int detailColor = warn ? Tokens.WARNING : match ? Tokens.accentText() : Tokens.TEXT_FAINT;
		if (match) {
			Icons.draw(c.g, Icons.GEAR, Icons.Weight.BOLD, tx, y + 17, 7, detailColor);
			Text.drawEllipsized(c.g, TextRole.CAPTION, detail.substring(2), tx + 9, y + 20.5f, maxW - 9, detailColor);
		} else {
			Text.drawEllipsized(c.g, TextRole.CAPTION, detail, tx, y + 20.5f, maxW, detailColor);
		}
	}

	/** Small Enabled / Disabled pill (or an action label for groups and page-only mods). */
	private final class StatePill extends Node {
		private final Module m;
		private final Runnable action;
		private final Supplier<String> actionLabel;

		StatePill(Module m, Runnable action, Supplier<String> actionLabel) {
			this.m = m;
			this.action = action;
			this.actionLabel = actionLabel;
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
			if (action != null) {
				Sfx.click();
				action.run();
				return;
			}
			m.toggle();
			Sfx.toggle(m.enabled);
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			float pr = pressAmount();
			int fill;
			int text;
			String label;
			if (action != null) {
				fill = Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv);
				text = Theme.mix(Tokens.TEXT_MUTED, Tokens.TEXT, hv);
				label = actionLabel.get();
			} else {
				boolean en = m.enabled;
				fill = Theme.mix(en ? Tokens.ENABLED_FILL : Tokens.g(0xFF181B1E), Tokens.TEXT, 0.06f * hv);
				text = Theme.mix(en ? Tokens.ENABLED_TEXT : Tokens.g(0xFF6A6D70), Tokens.TEXT, 0.15f * hv);
				label = en ? "Enabled" : "Disabled";
			}
			Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL, Theme.mix(fill, 0xFF000000, 0.2f * pr));
			Text.drawCentered(c.g, TextRole.CAPTION, label, x + w / 2f, y + h / 2f, text);
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 1.5f, 1, Tokens.accent());
		}
	}
}
