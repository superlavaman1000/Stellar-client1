package com.stellarclient.gui;

import com.stellarclient.config.Presets;
import com.stellarclient.config.Profiles;
import com.stellarclient.hud.Theme;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.FilterTabs;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toast;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Stellar Profiles and PvP presets, Feather style: save, load, overwrite and auto-link whole client
 * setups to the server you're on, or apply a game-mode preset. Type a name and press Enter to save.
 */
public class ProfilesScreen extends UiScreen {
	private static final String MINE = "My profiles";
	private static final String PRESETS = "PvP presets";

	private final Screen parent;
	private String tab = MINE;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("PROFILES", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final FilterTabs tabs = root.tree.add(new FilterTabs(List.of(MINE, PRESETS), () -> tab, this::switchTab)
		.icon(MINE, Icons.PROFILES).icon(PRESETS, "sword"));
	private final Node divider = root.tree.add(new Divider());
	private final TextField name = root.tree.add(new TextField("Name your current setup").icon(Icons.PROFILES).maxLength(32));
	private final Button save = root.tree.add(Button.primary("Save current setup", this::saveNew).icon(Icons.CHECK));
	private final TextBlock hint = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_LABEL).wrap());
	private final ScrollPanel list = root.tree.add(new ScrollPanel());
	private final Empty empty = root.tree.add(new Empty());
	private final List<Node> rows = new ArrayList<>();

	public ProfilesScreen(Screen parent) {
		super(Component.literal("Stellar Profiles"));
		this.parent = parent;
		name.onEnter(this::saveNew);
		rebuild();
	}

	/** Shows the presets tab (or My profiles); used by the game test. */
	public ProfilesScreen presets(boolean on) {
		switchTab(on ? PRESETS : MINE);
		return this;
	}

	/** Opens the delete confirmation for a profile, as its delete button does; used by the game test. */
	public void confirmDeleteForTest(String profile) {
		for (Node r : rows) if (r instanceof ProfileRow pr && pr.profile.name().equals(profile)) pr.delete.activate();
	}

	@Override
	protected void onOpened() {
		if (tab.equals(MINE)) root.focus(name);
	}

	private void switchTab(String t) {
		if (t.equals(tab)) return;
		tab = t;
		rebuild();
		if (tab.equals(MINE)) root.focus(name);
		else root.focus(null);
	}

	private void saveNew() {
		String n = name.value().isBlank() ? freeName() : name.value().trim();
		Runnable doSave = () -> {
			Profiles.saveCurrent(n);
			name.setValue("");
			root.toast(Toast.success("Profile saved", n));
			rebuild();
		};
		// A name already in use (or one saved to the same file) asks first instead of writing over that profile.
		Profiles.Profile existing = Profiles.get(n);
		if (existing != null) {
			Modal.confirm(root, "Replace " + existing.name() + "?", "A profile with this name exists. Save your current setup over it?", "Replace", doSave);
		} else {
			doSave.run();
		}
	}

	/** "Profile N" for the first N not taken (after a delete, the count alone can name an existing one). */
	private static String freeName() {
		int i = Profiles.list().size() + 1;
		while (Profiles.get("Profile " + i) != null) i++;
		return "Profile " + i;
	}

	private void rebuild() {
		list.clearChildren();
		rows.clear();
		boolean mine = tab.equals(MINE);
		name.visible = mine;
		save.visible = mine;
		if (mine) {
			List<Profiles.Profile> profiles = Profiles.list();
			for (int i = 0; i < profiles.size(); i++) rows.add(list.add(new ProfileRow(profiles.get(i))).enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS)));
			hint.setText("");
		} else {
			for (int i = 0; i < Presets.ALL.size(); i++) rows.add(list.add(new PresetCard(Presets.ALL.get(i))).enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS)));
			hint.setText("Presets turn on the HUD and PvP features for a game mode. Save a profile first to keep your layout.");
		}
		empty.visible = mine && rows.isEmpty();
		list.scrollTo(0, true);
		if (width > 0) layout(width, height);
	}

	@Override
	public boolean themeAware() {
		return true;
	}

	@Override
	protected void layout(int w, int h) {
		title.color = Tokens.TEXT;
		hint.color = Tokens.TEXT_LABEL;
		float pw = Math.min(w - 20, 500);
		float ph = Math.min(h - 16, 320);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float pad = Tokens.PAD_PANEL;
		float px = panel.x + pad;
		float inner = pw - pad * 2;
		float hy = panel.y + 9;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		float tw = tabs.prefWidth();
		tabs.bounds(panel.right() - pad - tw, hy, tw, Tokens.H_CONTROL);
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);

		float top = divider.y + 10;
		if (tab.equals(MINE)) {
			float bw = save.prefWidth();
			save.bounds(panel.right() - pad - bw, top, bw, Tokens.H_CONTROL);
			name.bounds(px, top, inner - bw - 6, Tokens.H_CONTROL);
			top += Tokens.H_CONTROL + 10;
		} else {
			hint.bounds(px, top, inner, 1);
			hint.bounds(px, top, inner, hint.prefHeight());
			top = hint.bottom() + 8;
		}
		float bottom = panel.bottom() - pad + 4;
		list.bounds(px - 2, top, inner + 4, bottom - top);
		float y = top;
		if (tab.equals(MINE)) {
			for (Node r : rows) {
				r.bounds(px, y, inner - 6, ProfileRow.H);
				y += ProfileRow.H + 6;
			}
		} else {
			int cols = inner >= 300 ? 2 : 1;
			float cw = (inner - 6 - 6 * (cols - 1)) / cols;
			for (int i = 0; i < rows.size(); i++) {
				rows.get(i).bounds(px + (i % cols) * (cw + 6), top + (i / cols) * (PresetCard.H + 6), cw, PresetCard.H);
			}
		}
		list.fitContent();
		empty.bounds(px, top, inner, bottom - top - 10);
	}

	@Override
	public void onClose() {
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	/** The empty list: an icon, a title and what to do, centred. */
	private static final class Empty extends Node {
		@Override
		protected void draw(Ctx c) {
			float cx = x + w / 2f;
			float cy = y + h / 2f - 14;
			Paint.circle(c.g, cx, cy - 14, 14, Tokens.RAISED);
			Icons.drawCentered(c.g, Icons.PROFILES, Icons.Weight.FILL, cx, cy - 14, 14, Tokens.TEXT_MUTED);
			Text.drawCentered(c.g, TextRole.SUBTITLE, "No profiles yet", cx, cy + 10, Tokens.TEXT_BODY);
			float ly = cy + 20;
			for (var line : Text.wrap(TextRole.SMALL, "Name your current setup and save it. Link a profile to a server and it switches on when you join.", Math.min(w - 40, 250))) {
				Text.drawMid(c.g, TextRole.SMALL, line, cx - Text.width(line) / 2f, ly + TextRole.SMALL.lineHeight() / 2f, Tokens.TEXT_LABEL);
				ly += TextRole.SMALL.lineHeight();
			}
		}
	}

	private static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** One saved profile: name, what it's linked to, and Load / Save / Link here / delete. */
	private final class ProfileRow extends Node {
		static final float H = 34;
		private final Profiles.Profile profile;
		private final Button load;
		private final Button overwrite;
		private final Button link;
		private final IconButton delete;

		ProfileRow(Profiles.Profile p) {
			this.profile = p;
			load = add(Button.secondary("Load", () -> {
				Profiles.load(p.name());
				Sfx.success();
				root.toast(Toast.info("Profile loaded", p.name()));
				rebuild();
			}));
			overwrite = add(Button.ghost("Save", () -> {
				Profiles.saveCurrent(p.name());
				root.toast(Toast.success("Profile updated", p.name() + " now has your current setup"));
				rebuild();
			}));
			overwrite.tooltip("Overwrite with your current setup");
			String here = Profiles.currentKey(minecraft);
			link = add(Button.ghost(here != null && p.linkedTo(here) ? "Unlink here" : "Link here", () -> {
				String key = Profiles.currentKey(minecraft);
				if (key == null) return;
				boolean linked = p.linkedTo(key);
				Profiles.toggleLink(p.name(), key);
				String label = key.equals(Profiles.SINGLEPLAYER) ? "singleplayer" : key;
				root.toast(Toast.info(linked ? "Unlinked" : "Linked", (linked ? p.name() + " no longer loads on " : p.name() + " loads when you join ") + label));
				rebuild();
			}).icon("map-pin"));
			link.visible = here != null;
			link.tooltip("Switch to this profile automatically when you join this " + (Profiles.SINGLEPLAYER.equals(here) ? "world type" : "server"));
			delete = add(new IconButton(Icons.CLOSE, () -> Modal.confirmDanger(root, "Delete " + p.name() + "?",
				"The profile is removed. Your current settings stay as they are.", "Delete", () -> {
					Profiles.delete(p.name());
					root.toast(Toast.info("Profile deleted", p.name()));
					rebuild();
				})).style(IconButton.Style.GHOST).tooltip("Delete"));
			load.visible = !active();
		}

		private boolean active() {
			return profile.name().equals(Profiles.active());
		}

		@Override
		protected void layout() {
			float by = y + (h - Tokens.H_CONTROL) / 2f;
			float bx = x + w - 8 - Tokens.H_CONTROL;
			delete.bounds(bx, by, Tokens.H_CONTROL, Tokens.H_CONTROL);
			bx -= 4;
			if (link.visible) {
				// Sized for "Unlink here" either way, so Save and Load line up from row to row.
				float lw = link.prefWidth() + Math.max(0, Text.width(TextRole.LABEL, "Unlink here") - Text.width(TextRole.LABEL, link.text()));
				link.bounds(bx - lw, by, lw, Tokens.H_CONTROL);
				bx -= lw + 4;
			}
			float ow = overwrite.prefWidth();
			overwrite.bounds(bx - ow, by, ow, Tokens.H_CONTROL);
			bx -= ow + 4;
			float lw = Math.max(48, load.prefWidth());
			load.bounds(bx - lw, by, lw, Tokens.H_CONTROL);
		}

		private float textRight() {
			return (load.visible ? load.x : overwrite.x) - 8;
		}

		@Override
		protected void draw(Ctx c) {
			boolean active = active();
			float r = Tokens.R_PANEL;
			int bg = active ? Theme.mix(Tokens.SURFACE, Tokens.accent(), 0.10f) : Tokens.SURFACE;
			Paint.rect(c.g, x, y, w, h, r, bg);
			Paint.outline(c.g, x, y, w, h, r, 1, active ? Theme.withAlpha(Tokens.accent(), 0x90) : Tokens.CARD_OUTLINE);
			// Icon tile.
			float is = h - 12;
			Paint.rect(c.g, x + 6, y + 6, is, is, Tokens.R_CONTROL, active ? Tokens.accentDim() : Tokens.RAISED);
			Icons.drawCentered(c.g, Icons.PROFILES, Icons.Weight.FILL, x + 6 + is / 2f, y + h / 2f, 12, active ? Tokens.TEXT : Tokens.TEXT_MUTED);
			float tx = x + 6 + is + 8;
			float maxW = textRight() - tx;
			float nameMid = y + h / 2f - 4.5f;
			Text.drawEllipsized(c.g, TextRole.STRONG, profile.name(), tx, nameMid, maxW - (active ? 40 : 0), Tokens.TEXT);
			if (active) {
				float nw = Math.min(Text.width(TextRole.STRONG, profile.name()), maxW - 40);
				float cx = tx + nw + 6;
				float cw = Text.width(TextRole.CAPTION, "ACTIVE") + 8;
				Paint.pill(c.g, cx, nameMid - 5, cw, 10, Tokens.ENABLED_FILL);
				Text.drawCentered(c.g, TextRole.CAPTION, "ACTIVE", cx + cw / 2f, nameMid, Tokens.ENABLED_TEXT);
			}
			String sub = profile.servers().isEmpty() ? "Not linked to a server" : "Loads on " + String.join(", ", profile.servers());
			Text.drawEllipsized(c.g, TextRole.SMALL, sub, tx, y + h / 2f + 5, maxW, Tokens.TEXT_LABEL);
		}
	}

	/** A preset card: click to apply. */
	private final class PresetCard extends Node {
		static final float H = 46;
		private final Presets.Preset preset;

		PresetCard(Presets.Preset preset) {
			this.preset = preset;
			tooltip(preset.description());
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
			Profiles.applyPreset(preset);
			Sfx.success();
			root.toast(Toast.success(preset.name() + " applied", "HUD and PvP features switched for this mode"));
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			float r = Tokens.R_PANEL;
			Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, hv));
			Paint.outline(c.g, x, y, w, h, r, 1, hv > 0.02f ? Tokens.CARD_OUTLINE_HOVER : Tokens.CARD_OUTLINE);
			float is = h - 14;
			Paint.rect(c.g, x + 7, y + 7, is, is, Tokens.R_CONTROL, Theme.mix(Tokens.RAISED, Tokens.accentDim(), hv));
			Icons.drawCentered(c.g, icon(), Icons.Weight.FILL, x + 7 + is / 2f, y + h / 2f, 12, Theme.mix(Tokens.TEXT_MUTED, Tokens.TEXT, hv));
			float tx = x + 7 + is + 8;
			float maxW = x + w - 8 - tx - (hv > 0.02f ? 36 : 0);
			var desc = Text.wrap(TextRole.SMALL, preset.description(), x + w - 8 - tx);
			float lh = TextRole.SMALL.lineHeight();
			int n = Math.min(2, desc.size());
			float blockH = TextRole.STRONG.lineHeight() + n * lh;
			float top = y + (h - blockH) / 2f;
			Text.drawEllipsized(c.g, TextRole.STRONG, preset.name(), tx, top + TextRole.STRONG.lineHeight() / 2f, maxW, Tokens.TEXT);
			for (int i = 0; i < n; i++) {
				String more = i == 1 && desc.size() > 2 ? "" : null;
				if (more != null) {
					// Third line and beyond: cut the second line short with an ellipsis.
					String rest = preset.description();
					Text.drawEllipsized(c.g, TextRole.SMALL, rest.substring(Math.min(rest.length(), approxCut(rest, desc.get(0)))), tx,
						top + TextRole.STRONG.lineHeight() + lh * i + lh / 2f, x + w - 8 - tx, Tokens.TEXT_LABEL);
				} else {
					Text.drawMid(c.g, TextRole.SMALL, desc.get(i), tx, top + TextRole.STRONG.lineHeight() + lh * i + lh / 2f, Tokens.TEXT_LABEL);
				}
			}
			if (hv > 0.02f) {
				Paint.pushAlpha(hv);
				Text.drawRight(c.g, TextRole.LABEL, "Apply", x + w - 8, top + TextRole.STRONG.lineHeight() / 2f, Tokens.accent());
				Paint.popAlpha();
			}
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		}

		/** Where the first wrapped line ends in the full text (by its visible length). */
		private int approxCut(String text, net.minecraft.util.FormattedCharSequence first) {
			StringBuilder b = new StringBuilder();
			first.accept((i, style, cp) -> {
				b.appendCodePoint(cp);
				return true;
			});
			int cut = b.length();
			while (cut < text.length() && text.charAt(cut) == ' ') cut++;
			return cut;
		}

		private String icon() {
			String n = preset.name().toLowerCase(java.util.Locale.ROOT);
			if (n.contains("crystal")) return "sparkle";
			if (n.contains("axe")) return "shield";
			if (n.contains("mace")) return "hand-fist";
			if (n.contains("spear")) return "target";
			if (n.contains("netherite")) return "fire";
			if (n.contains("uhc")) return "heart";
			if (n.contains("smp")) return "tree-evergreen";
			if (n.contains("bed")) return "shield-plus";
			if (n.contains("bow")) return "crosshair";
			return "sword";
		}
	}
}
