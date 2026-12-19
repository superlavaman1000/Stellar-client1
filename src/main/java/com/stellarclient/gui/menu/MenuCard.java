package com.stellarclient.gui.menu;

import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Module;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.ModCard;

/**
 * The mod menu's card: the toolkit {@link ModCard} plus what the menu needs on top. It lifts a little with
 * a soft shadow while hovered, shows which setting a search matched ("⚙ Text color"), warns when the
 * current server blocks the mod, and has a group variant (a stack of cards that opens to list its mods).
 */
public final class MenuCard extends ModCard {
	private final Module module;
	private final ModuleGroups.Group group;
	private final Runnable openGroup;
	private String matched;

	private MenuCard(Module m, Runnable openSettings) {
		super(m.name(), Icons.module(m), () -> m.enabled, m::toggle, openSettings);
		this.module = m;
		this.group = null;
		this.openGroup = null;
	}

	private MenuCard(ModuleGroups.Group g, Runnable open) {
		super(g.name(), Icons.group(g.id()), () -> g.enabledCount() > 0, () -> { }, null);
		this.module = null;
		this.group = g;
		this.openGroup = open;
	}

	/**
	 * A module's card. {@code openSettings} runs for the gear and the card body; {@code openPage} (or the
	 * settings, when null) for the "Open" button of mods without an on/off switch.
	 */
	public static MenuCard of(Module m, Runnable openSettings, Runnable openPage, String matchedSetting) {
		MenuCard c = new MenuCard(m, openSettings);
		c.favorite(() -> m.favorite, () -> m.favorite = !m.favorite);
		if (!m.hasToggle()) c.action(() -> "Open", openPage != null ? openPage : openSettings);
		c.markNew(ModuleGroups.isNew(m));
		c.matched = matchedSetting;
		String blocked = ServerRules.blockedNote(m);
		String about = ServerRules.caution(m) ? ServerRules.CAUTION + ". " + m.description() : m.description();
		c.tooltip(blocked != null ? blocked : matchedSetting != null ? "Matches the setting \"" + matchedSetting + "\"" : about);
		return c;
	}

	/** A group's card: "Open · 3/9 on", the body opens it too. */
	public static MenuCard group(ModuleGroups.Group g, Runnable open) {
		MenuCard c = new MenuCard(g, open);
		c.noFavorite();
		c.action(() -> "Open  ·  " + g.enabledCount() + "/" + g.members().size() + " on", open);
		boolean anyNew = false;
		for (Module m : g.members()) anyNew |= ModuleGroups.isNew(m);
		c.markNew(anyNew);
		c.tooltip(g.description());
		return c;
	}

	public Module module() {
		return module;
	}

	public ModuleGroups.Group group() {
		return group;
	}

	@Override
	public void render(Ctx c) {
		// Lift toward the pointer (visual only: hit testing keeps the laid-out box).
		offsetY = -1.5f * hoverAmount();
		super.render(c);
	}

	@Override
	public boolean interactive() {
		return group != null || super.interactive();
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		if (group != null) return button == 0;
		return super.mouseDown(lx, ly, button);
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		if (group != null) {
			if (inside && button == 0) {
				Sfx.click();
				openGroup.run();
			}
			return;
		}
		super.mouseUp(lx, ly, button, inside);
	}

	@Override
	protected void draw(Ctx c) {
		float hv = hoverAmount();
		if (hv > 0.01f) Paint.shadow(c.g, x, y, w, h, Tokens.R_PANEL, 10, 3, Theme.withAlpha(0x000000, Math.round(0x70 * hv)));
		if (group != null) {
			// Two card edges peeking out above: this card is a stack of mods.
			Paint.rect(c.g, x + 8, y - 4, w - 16, 6, Tokens.R_PANEL, Theme.mix(Tokens.g(0xFF15181C), Tokens.g(0xFF1E2329), hv));
			Paint.rect(c.g, x + 4, y - 2, w - 8, 6, Tokens.R_PANEL, Theme.mix(Tokens.g(0xFF191C21), Tokens.g(0xFF232931), hv));
		}
		super.draw(c);
	}

	@Override
	protected void drawOver(Ctx c) {
		super.drawOver(c);
		if (matched != null) {
			float ty = compact ? y + 21 : y + 26;
			Icons.draw(c.g, Icons.GEAR, Icons.Weight.BOLD, x + 10, ty - 3.5f, 7, Tokens.accentText());
			Text.drawEllipsized(c.g, TextRole.CAPTION, matched, x + 20, ty, w - 30, Tokens.accentText());
		}
		if (module != null && ServerRules.blockedNote(module) != null) {
			Icons.drawCentered(c.g, Icons.WARNING, Icons.Weight.FILL, x + w - 32, y + (compact ? 12 : 15), 8, Tokens.WARNING);
		} else if (module != null && ServerRules.caution(module)) {
			// May not be allowed on some servers: the same sign, outlined (the tooltip says why).
			Icons.drawCentered(c.g, Icons.WARNING, Icons.Weight.BOLD, x + w - 32, y + (compact ? 12 : 15), 8, Tokens.WARNING);
		}
	}
}
