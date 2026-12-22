package com.stellarclient.pvpstyles;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.pvpstyles.PvpStyles.BuiltIn;
import com.stellarclient.pvpstyles.PvpStyles.ModPick;
import com.stellarclient.pvpstyles.PvpStyles.StellarPick;
import com.stellarclient.pvpstyles.PvpStyles.Style;
import com.stellarclient.pvpstyles.PvpStyles.Tier;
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
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.Modal;
import com.stellarclient.ui.widgets.Panel;
import com.stellarclient.ui.widgets.SearchField;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.Toast;
import com.stellarclient.ui.widgets.Toggle;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * PvP Styles: pick how you play (Crystal, Sword, Mace...) and see the Stellar modules to turn on (with a
 * switch each and "Turn on all essentials"), tips, the mods top players add (with a Modrinth link) and the
 * popular mods Stellar already does the job of. Laid out like {@link com.stellarclient.configs.ConfigsScreen}.
 */
public class PvpStylesScreen extends UiScreen {
	private static final float GAP = 6;

	private final Screen parent;
	/** The style whose details are open, or null for the list. */
	private Style detail;
	private int seenGeneration = -1;
	private String query = "";

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("PVP STYLES", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final SearchField search = root.tree.add(new SearchField("Search modes: boxing, bedwars..."));
	private final Node divider = root.tree.add(new Divider());
	private final TextBlock hint = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_LABEL).wrap());
	private final ScrollPanel list = root.tree.add(new ScrollPanel());
	private final Empty empty = root.tree.add(new Empty());
	private final List<Node> rows = new ArrayList<>();

	public PvpStylesScreen(Screen parent) {
		super(Component.literal("PvP Styles"));
		this.parent = parent;
		search.onChange(q -> {
			if (q.equals(query)) return;
			query = q;
			rebuild();
		});
		PvpStyles.refresh();
		rebuild();
	}

	/** Opens one style's details (null: the list); used by links and the game test. */
	public PvpStylesScreen show(String id) {
		detail = id == null ? null : PvpStyles.byId(id);
		rebuild();
		return this;
	}

	@Override
	protected void onOpened() {
		if (detail == null) root.focus(search);
	}

	@Override
	public void tick() {
		super.tick();
		if (seenGeneration != PvpStyles.generation) {
			if (detail != null) detail = PvpStyles.byId(detail.id());
			rebuild();
		}
	}

	@Override
	protected boolean typeAnywhere() {
		return detail == null && !root.hasOverlay();
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		// Typing anywhere on the list goes to the search.
		if (detail == null && !root.hasOverlay() && root.focused() != search && event.isAllowedChatCharacter()) {
			root.focus(search);
			return search.charTyped(event);
		}
		return super.charTyped(event);
	}

	// ------------------------------------------------------------------ for the game test

	/** The style shown, or null on the list. */
	public Style detail() {
		return detail;
	}

	/** Ids of the style cards on the list, in order. */
	public List<String> shownStyles() {
		List<String> out = new ArrayList<>();
		for (Node n : rows) if (n instanceof StyleCard c) out.add(c.style.id());
		return out;
	}

	/** A style's card on the list. */
	public Node cardFor(String id) {
		for (Node n : rows) if (n instanceof StyleCard c && c.style.id().equals(id)) return c;
		return null;
	}

	/** A module's on/off switch on the open style. */
	public Node toggleFor(String moduleId) {
		for (Node n : rows) if (n instanceof ModuleRow r && r.module.id().equals(moduleId)) return r.toggle;
		return null;
	}

	/** The built-in chip that opens this module. */
	public Node chipFor(String moduleId) {
		for (Node n : rows) {
			if (n instanceof Chips cs) for (Chip c : cs.chips) if (c.module.id().equals(moduleId)) return c;
		}
		return null;
	}

	/** The "Turn on all essentials" button of the open style. */
	public Node essentialsButton() {
		for (Node n : rows) if (n instanceof Header h) return h.essentials;
		return null;
	}

	/** Scrolls so a section ("modules", "tips", "mods", "shared", "builtin") starts at the top of the list. */
	public void scrollToSection(String id) {
		for (Node n : rows) {
			if (n instanceof Section s && s.id.equals(id)) {
				list.scrollTo(s.y - list.y - 2, true);
				return;
			}
		}
	}

	/** Scrolls so a mod's card (by Modrinth slug) is at the top of the list. */
	public void scrollToMod(String slug) {
		for (Node n : rows) {
			if (n instanceof ModRow r && r.pick.slug().equals(slug)) {
				list.scrollTo(r.y - list.y - 2, true);
				return;
			}
		}
	}

	/** Scrolls to the end of the list. */
	public void scrollToEnd() {
		list.scrollTo(list.maxScroll(), true);
	}

	// ------------------------------------------------------------------ actions

	private void openLink(String url) {
		if (url == null || !url.startsWith("https://")) return;
		ConfirmLinkScreen.confirmLinkNow(this, URI.create(url), false);
	}

	private void setModule(Module m, boolean on) {
		m.setEnabled(on);
		StellarConfig.save();
		if (on && !m.enabled) {
			Sfx.error();
			root.toast(Toast.error(m.name() + " is off here", "This server's rules don't allow it"));
		}
	}

	private void openModule(Module m) {
		Sfx.click();
		minecraft.gui.setScreen(new StellarMenuScreen(this, m));
	}

	/** The essentials of a style that are off right now (and can be switched). */
	private static List<Module> essentialsOff(Style s) {
		List<Module> out = new ArrayList<>();
		for (StellarPick p : s.available()) {
			Module m = p.module();
			if (p.tier() == Tier.ESSENTIAL && m.hasToggle() && !m.enabled && !out.contains(m)) out.add(m);
		}
		return out;
	}

	private void confirmEssentials(Style s) {
		List<Module> off = essentialsOff(s);
		if (off.isEmpty()) {
			root.toast(Toast.info("All essentials are on", "Every essential module for " + s.name() + " is already on"));
			return;
		}
		String names = off.stream().map(Module::name).collect(Collectors.joining(", "));
		Modal m = new Modal("Turn on " + off.size() + (off.size() == 1 ? " essential?" : " essentials?"),
			"Turns on " + names + ". Nothing you already have on is turned off.").width(260);
		m.button(Button.secondary("Cancel", m::close).back());
		m.button(Button.primary("Turn on", () -> {
			m.close();
			int done = 0;
			for (Module mod : off) {
				mod.setEnabled(true);
				if (mod.enabled) done++;
			}
			StellarConfig.save();
			Sfx.success();
			int blocked = off.size() - done;
			root.toast(Toast.success(done + (done == 1 ? " module turned on" : " modules turned on"),
				blocked > 0 ? blocked + " stayed off: this server's rules don't allow them" : s.name() + "'s essentials are all on"));
		}).icon("lightning"));
		root.open(m);
	}

	// ------------------------------------------------------------------ building

	private void rebuild() {
		seenGeneration = PvpStyles.generation;
		list.clearChildren();
		rows.clear();
		boolean listing = detail == null;
		search.visible = listing;
		if (listing) {
			List<Style> found = PvpStyles.search(query);
			for (int i = 0; i < found.size(); i++) rows.add(list.add(new StyleCard(found.get(i))));
			hint.setText("Pick how you play: the Stellar modules to turn on, tips, and the mods top players add.");
		} else {
			Style s = detail;
			rows.add(list.add(new Header(s)));
			List<StellarPick> picks = s.available();
			if (!picks.isEmpty()) {
				rows.add(list.add(new Section("modules", "STELLAR MODULES FOR " + s.name().toUpperCase(Locale.ROOT), null)));
				List<Module> seen = new ArrayList<>();
				for (StellarPick p : picks) {
					if (seen.contains(p.module())) continue;
					seen.add(p.module());
					rows.add(list.add(new ModuleRow(p)));
				}
			}
			if (!s.tips().isEmpty()) {
				rows.add(list.add(new Section("tips", "TIPS", null)));
				rows.add(list.add(new Tips(s.tips())));
			}
			if (!s.mods().isEmpty()) {
				// What is made for exactly this style first; mods every style uses after it.
				String name = s.name().toUpperCase(Locale.ROOT);
				List<ModPick> made = s.mods().stream().filter(ModPick::specific).toList();
				List<ModPick> shared = s.mods().stream().filter(m -> !m.specific()).toList();
				String install = "The Stellar Launcher installs these in one click: Browse > PvP Styles.";
				if (!made.isEmpty()) {
					rows.add(list.add(new Section("mods", "MADE FOR " + name + " · " + made.size(), install)));
					for (ModPick p : made) rows.add(list.add(new ModRow(p)));
				}
				if (!shared.isEmpty()) {
					rows.add(list.add(new Section(made.isEmpty() ? "mods" : "shared", "ALSO GOOD FOR " + name + " · " + shared.size(),
						made.isEmpty() ? install : "Not made for " + s.name() + ", but its players run them too.")));
					for (ModPick p : shared) rows.add(list.add(new ModRow(p)));
				}
			}
			Chips chips = new Chips(s.builtin());
			if (!chips.chips.isEmpty()) {
				rows.add(list.add(new Section("builtin", "ALREADY BUILT INTO STELLAR",
					"Skip these mods: a Stellar module already does their job. Click one to open it.")));
				rows.add(list.add(chips));
			}
			rows.add(list.add(new Credit(PvpStyles.about())));
			hint.setText("");
		}
		// Stagger in what the first screen shows; rows further down would otherwise fade in as you scroll to them.
		for (int i = 0; i < Math.min(rows.size(), 9); i++) rows.get(i).enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
		empty.visible = listing && rows.isEmpty();
		list.scrollTo(0, true);
		if (width > 0) layout(width, height);
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 560);
		float ph = Math.min(h - 16, 360);
		panel.bounds(Math.round((w - pw) / 2f), Math.round((h - ph) / 2f), pw, ph);
		float pad = Tokens.PAD_PANEL;
		float px = panel.x + pad;
		float inner = pw - pad * 2;
		float hy = panel.y + 9;
		back.bounds(px, hy, Tokens.H_CONTROL, Tokens.H_CONTROL);
		title.bounds(back.right() + 8, hy + (Tokens.H_CONTROL - TextRole.HEADING.lineHeight()) / 2f, title.prefWidth(), TextRole.HEADING.lineHeight());
		float sw = Math.min(170, panel.right() - pad - title.right() - 12);
		search.bounds(panel.right() - pad - sw, hy, sw, Tokens.H_CONTROL);
		divider.bounds(panel.x, hy + Tokens.H_CONTROL + 8, pw, 1);

		float top = divider.y + 10;
		if (detail == null) {
			hint.bounds(px, top, inner, 1);
			hint.bounds(px, top, inner, hint.prefHeight());
			top = hint.bottom() + 8;
		}
		float bottom = panel.bottom() - pad + 4;
		list.bounds(px - 2, top, inner + 4, bottom - top);
		float cw0 = inner - 6;
		if (detail == null) {
			int cols = inner >= 420 ? 3 : 2;
			float cw = (cw0 - GAP * (cols - 1)) / cols;
			for (int i = 0; i < rows.size(); i++) {
				rows.get(i).bounds(px + (i % cols) * (cw + GAP), top + (i / cols) * (StyleCard.H + GAP), cw, StyleCard.H);
			}
		} else {
			float y = top;
			for (Node r : rows) {
				Block b = (Block) r;
				float bh = b.measure(cw0);
				r.bounds(px, y, cw0, bh);
				y += bh + b.gapAfter();
			}
		}
		list.fitContent();
		empty.bounds(px, top, inner, bottom - top - 10);
	}

	@Override
	public void onClose() {
		if (root.hasOverlay()) return;
		if (detail != null) {
			detail = null;
			Sfx.close();
			rebuild();
			root.focus(search);
			return;
		}
		if (!query.isEmpty()) {
			Sfx.back();
			search.setValue("");
			query = "";
			rebuild();
			return;
		}
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		StellarConfig.save();
		super.removed();
	}

	// ------------------------------------------------------------------ pieces

	/** A rounded square with the style's icon (its pixel art, else a glyph), tinted with the accent. */
	private static void styleIcon(Ctx c, Style s, float x, float y, float size) {
		Paint.rect(c.g, x, y, size, size, Tokens.R_PANEL, Theme.mix(Tokens.RAISED, Tokens.accent(), 0.28f));
		Paint.outline(c.g, x, y, size, size, Tokens.R_PANEL, 1, Theme.withAlpha(0xFFFFFF, 0x14));
		net.minecraft.world.item.ItemStack item = PvpStyles.iconItem(s);
		if (item != null) {
			// The real item, through the game's item renderer: 16 units, a little bigger in a large square.
			float k = Math.max(1f, (size - 6f) / 16f);
			c.g.pose().pushMatrix();
			c.g.pose().translate(x + (size - 16 * k) / 2f, y + (size - 16 * k) / 2f);
			c.g.pose().scale(k, k);
			c.g.item(item, 0, 0);
			c.g.pose().popMatrix();
			return;
		}
		net.minecraft.resources.Identifier art = PvpStyles.iconArt(s);
		if (art == null) {
			Icons.drawCentered(c.g, PvpStyles.icon(s), Icons.Weight.FILL, x + size / 2f, y + size / 2f, size * 0.55f, Tokens.TEXT);
			return;
		}
		// 16 UI units, snapped to whole screen pixels, so each art pixel is a whole number of screen pixels at any scale.
		int scale = Text.guiScale();
		float ax = x + (size - 16) / 2f;
		float ay = y + (size - 16) / 2f;
		var m = c.g.pose();
		if (m.m00() == 1f && m.m11() == 1f && m.m01() == 0f && m.m10() == 0f) {
			ax = Math.round((m.m20() + ax) * scale) / (float) scale - m.m20();
			ay = Math.round((m.m21() + ay) * scale) / (float) scale - m.m21();
		}
		c.g.pose().pushMatrix();
		c.g.pose().translate(ax, ay);
		c.g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, art, 0, 0, 0, 0, 16, 16, 16, 16, com.stellarclient.ui.render.Paint.fade(0xFFFFFFFF));
		c.g.pose().popMatrix();
	}

	/** A small rounded tag ("ESSENTIAL", "INSTALLED"); returns its width. */
	private static float badge(Ctx c, String text, float x, float midY, int fill, int fg) {
		float bw = badgeWidth(text);
		Paint.pill(c.g, x, midY - 5, bw, 10, fill);
		Text.drawCentered(c.g, TextRole.CAPTION, text, x + bw / 2f, midY, fg);
		return bw;
	}

	private static float badgeWidth(String text) {
		return Text.width(TextRole.CAPTION, text) + 8;
	}

	private static int tierFill(Tier t) {
		return switch (t) {
			case ESSENTIAL -> Theme.mix(Tokens.RAISED, Tokens.accent(), 0.55f);
			case RECOMMENDED -> Tokens.ENABLED_FILL;
			case OPTIONAL -> Tokens.DISABLED_FILL;
		};
	}

	private static int tierText(Tier t) {
		return switch (t) {
			case ESSENTIAL -> Tokens.TEXT;
			case RECOMMENDED -> 0xFF5BC15B;
			case OPTIONAL -> Tokens.DISABLED_TEXT;
		};
	}

	private static float drawLines(Ctx c, TextRole role, List<FormattedCharSequence> lines, float x, float top, int argb) {
		float y = top;
		for (FormattedCharSequence line : lines) {
			Text.drawMid(c.g, role, line, x, y + role.lineHeight() / 2f, argb);
			y += role.lineHeight();
		}
		return y;
	}

	private static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** Nothing matches the search. */
	private final class Empty extends Node {
		@Override
		protected void draw(Ctx c) {
			float cx = x + w / 2f;
			float cy = y + h / 2f - 14;
			Paint.circle(c.g, cx, cy - 14, 14, Tokens.RAISED);
			Icons.drawCentered(c.g, Icons.SEARCH, Icons.Weight.FILL, cx, cy - 14, 14, Tokens.TEXT_MUTED);
			Text.drawCentered(c.g, TextRole.SUBTITLE, "No style matches \"" + Text.ellipsize(TextRole.SUBTITLE, query, 160) + "\"", cx, cy + 10, Tokens.TEXT_BODY);
			Text.drawCentered(c.g, TextRole.SMALL, "Try a mode or server: crystal, mace, boxing, bedwars", cx, cy + 24, Tokens.TEXT_LABEL);
		}
	}

	/** A style on the list: icon, name, blurb, what's inside. Click for everything. */
	private final class StyleCard extends Node {
		static final float H = 54;
		private final Style style;
		private List<FormattedCharSequence> blurb = List.of();
		private float wrappedFor = -1;

		StyleCard(Style style) {
			this.style = style;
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
			Sfx.click();
			show(style.id());
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			float r = Tokens.R_PANEL;
			Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, hv));
			Paint.outline(c.g, x, y, w, h, r, 1, hv > 0.02f ? Tokens.CARD_OUTLINE_HOVER : Tokens.CARD_OUTLINE);
			float is = 24;
			styleIcon(c, style, x + 8, y + 8, is);
			float tx = x + 8 + is + 8;
			float maxW = x + w - 8 - tx;
			if (wrappedFor != maxW) {
				blurb = Text.wrap(TextRole.SMALL, style.blurb(), maxW);
				if (blurb.size() > 2) blurb = List.of(blurb.get(0), Text.seq(TextRole.SMALL, Text.ellipsize(TextRole.SMALL, style.blurb(), maxW)));
				wrappedFor = maxW;
			}
			Text.drawEllipsized(c.g, TextRole.STRONG, style.name(), tx, y + 13, maxW, Tokens.TEXT);
			drawLines(c, TextRole.SMALL, blurb.size() > 2 ? blurb.subList(0, 2) : blurb, tx, y + 19, Tokens.TEXT_MUTED);
			long on = style.available().stream().filter(p -> p.module().enabled).count();
			String stats = style.available().size() + " modules · " + style.mods().size() + (style.mods().size() == 1 ? " mod" : " mods");
			if (on > 0) stats += " · " + on + " on";
			Text.drawEllipsized(c.g, TextRole.CAPTION, stats, x + 8, y + h - 8, w - 16, Theme.mix(Tokens.TEXT_LABEL, Tokens.accent(), 0.45f));
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		}
	}

	/** A part of the details: measured for a width, then stacked. */
	private abstract static class Block extends Node {
		/** Works out the lines for this width and returns the height. */
		abstract float measure(float width);

		float gapAfter() {
			return 4;
		}
	}

	/** "All styles", then the style's icon, name and blurb, and "Turn on all essentials". */
	private final class Header extends Block {
		private static final float HEAD = 40;
		private final Style style;
		private final Button allStyles;
		private final Button essentials;

		Header(Style s) {
			this.style = s;
			allStyles = add(Button.ghost("All styles", () -> show(null)).icon(Icons.BACK));
			essentials = add(Button.primary("Turn on all essentials", () -> confirmEssentials(s)).icon("lightning"));
			essentials.tooltip("Turns on this style's essential modules; nothing you have on is turned off");
		}

		@Override
		float measure(float width) {
			return Tokens.H_CONTROL + 6 + HEAD;
		}

		@Override
		float gapAfter() {
			return 8;
		}

		@Override
		protected void layout() {
			allStyles.bounds(x, y, allStyles.prefWidth(), Tokens.H_CONTROL);
			float hy = y + Tokens.H_CONTROL + 6;
			float bw = essentials.prefWidth();
			essentials.bounds(x + w - 8 - bw, hy + (HEAD - Tokens.H_CONTROL) / 2f, bw, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			float hy = y + Tokens.H_CONTROL + 6;
			Paint.rect(c.g, x, hy, w, HEAD, Tokens.R_PANEL, Theme.mix(Tokens.SURFACE, Tokens.accent(), 0.10f));
			Paint.outline(c.g, x, hy, w, HEAD, Tokens.R_PANEL, 1, Tokens.CARD_OUTLINE);
			styleIcon(c, style, x + 8, hy + 7, 26);
			float tx = x + 8 + 26 + 8;
			float maxW = essentials.x - 8 - tx;
			Text.drawEllipsized(c.g, TextRole.TITLE, style.name(), tx, hy + HEAD / 2f - 6, maxW, Tokens.TEXT);
			Text.drawEllipsized(c.g, TextRole.SMALL, style.blurb(), tx, hy + HEAD / 2f + 7, maxW, Tokens.TEXT_MUTED);
		}
	}

	/** A section title, with an optional line under it. */
	private static final class Section extends Block {
		private final String id;
		private final String label;
		private final String sub;
		private List<FormattedCharSequence> subLines = List.of();

		Section(String id, String label, String sub) {
			this.id = id;
			this.label = label;
			this.sub = sub;
		}

		@Override
		float measure(float width) {
			subLines = sub == null ? List.of() : Text.wrap(TextRole.SMALL, sub, width - 8);
			return 14 + subLines.size() * TextRole.SMALL.lineHeight() + (subLines.isEmpty() ? 0 : 3);
		}

		@Override
		protected void draw(Ctx c) {
			Text.drawTracked(c.g, TextRole.CAPTION, label, x + 2, y + 8, 0.5f, Tokens.TEXT_LABEL);
			drawLines(c, TextRole.SMALL, subLines, x + 2, y + 14, Tokens.TEXT_MUTED);
		}
	}

	/** One Stellar module: icon, name, tier, why, and its switch. */
	private final class ModuleRow extends Block {
		private final StellarPick pick;
		private final Module module;
		private final Node toggle;
		private List<FormattedCharSequence> why = List.of();

		ModuleRow(StellarPick p) {
			this.pick = p;
			this.module = p.module();
			if (module.hasToggle()) {
				toggle = add(new Toggle(() -> module.enabled, on -> setModule(module, on)));
				toggle.tooltip("Turn " + module.name() + " on or off");
			} else {
				toggle = add(Button.ghost("Open", () -> openModule(module)).icon(Icons.GEAR));
			}
		}

		private float controlW() {
			return toggle instanceof Button b ? b.prefWidth() : Tokens.TOGGLE_W + 8;
		}

		@Override
		float measure(float width) {
			why = Text.wrap(TextRole.SMALL, PvpStyles.readable(pick.why()), width - 34 - controlW() - 12);
			return 8 + 10 + why.size() * TextRole.SMALL.lineHeight() + 6;
		}

		@Override
		protected void layout() {
			float cw = controlW();
			toggle.bounds(x + w - 8 - cw, y + (h - Tokens.H_CONTROL) / 2f, cw, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.SURFACE);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.CARD_OUTLINE);
			Paint.rect(c.g, x + 6, y + 6, 20, 20, Tokens.R_CONTROL, Tokens.RAISED);
			Icons.drawCentered(c.g, Icons.module(module), Icons.Weight.FILL, x + 16, y + 16, 11, module.enabled ? Tokens.TEXT : Tokens.TEXT_MUTED);
			float tx = x + 34;
			float maxName = toggle.x - 8 - tx - badgeWidth(pick.tier().label.toUpperCase(Locale.ROOT)) - 6;
			float nameMid = y + 8 + 4;
			Text.drawEllipsized(c.g, TextRole.STRONG, module.name(), tx, nameMid, maxName, Tokens.TEXT);
			float nw = Math.min(Text.width(TextRole.STRONG, module.name()), maxName);
			badge(c, pick.tier().label.toUpperCase(Locale.ROOT), tx + nw + 6, nameMid, tierFill(pick.tier()), tierText(pick.tier()));
			drawLines(c, TextRole.SMALL, why, tx, y + 18, Tokens.TEXT_MUTED);
		}
	}

	/** The tips, as a bulleted list. */
	private static final class Tips extends Block {
		private final List<String> tips;
		private final List<List<FormattedCharSequence>> lines = new ArrayList<>();

		Tips(List<String> tips) {
			this.tips = tips;
		}

		@Override
		float measure(float width) {
			lines.clear();
			float hh = 6;
			for (String t : tips) {
				List<FormattedCharSequence> l = Text.wrap(TextRole.SMALL, PvpStyles.readable(t), width - 26);
				lines.add(l);
				hh += l.size() * TextRole.SMALL.lineHeight() + 3;
			}
			return hh + 3;
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.SURFACE);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Tokens.CARD_OUTLINE);
			float ty = y + 6;
			for (List<FormattedCharSequence> l : lines) {
				Paint.circle(c.g, x + 11, ty + TextRole.SMALL.lineHeight() / 2f, 1.5f, Tokens.accent());
				ty = drawLines(c, TextRole.SMALL, l, x + 18, ty, Tokens.TEXT_BODY) + 3;
			}
		}
	}

	/** A mod top players use: name, badges, what it does and why, the server-rules note, and a Modrinth link. */
	private final class ModRow extends Block {
		private final ModPick pick;
		private final Button modrinth;
		private final boolean installed;
		private List<String> badges = List.of();
		private boolean badgesBelow;
		private List<FormattedCharSequence> what = List.of();
		private List<FormattedCharSequence> why = List.of();
		private List<FormattedCharSequence> note = List.of();

		ModRow(ModPick p) {
			this.pick = p;
			this.installed = p.resourcePack() ? PvpStyles.packInstalled(p) : PvpStyles.installed(p);
			modrinth = add(Button.secondary("Modrinth", () -> openLink(p.modrinthUrl())).icon(Icons.EXTERNAL));
			modrinth.tooltip("Open " + p.name() + " on Modrinth");
		}

		private float textW(float width) {
			return width - 34 - modrinth.prefWidth() - 16;
		}

		@Override
		float measure(float width) {
			List<String> b = new ArrayList<>();
			b.add(pick.tier().label.toUpperCase(Locale.ROOT));
			if (pick.bundled()) b.add("INCLUDED WITH STELLAR");
			else if (installed) b.add("INSTALLED");
			if (pick.grey()) b.add("CHECK SERVER RULES");
			badges = b;
			float tw = textW(width);
			float bw = 0;
			for (String s : badges) bw += badgeWidth(s) + 4;
			badgesBelow = Text.width(TextRole.STRONG, pick.name()) + 6 + bw > tw;
			what = Text.wrap(TextRole.SMALL, PvpStyles.readable(pick.what()), tw);
			why = pick.why().isBlank() ? List.of() : Text.wrap(TextRole.SMALL, PvpStyles.readable(pick.why()), tw);
			note = pick.note().isBlank() ? List.of() : Text.wrap(TextRole.SMALL, PvpStyles.readable(pick.note()), tw - 12);
			float hh = 8 + 10 + (badgesBelow ? 13 : 0);
			hh += (what.size() + why.size()) * TextRole.SMALL.lineHeight();
			if (!note.isEmpty()) hh += 3 + note.size() * TextRole.SMALL.lineHeight();
			hh += 4 + TextRole.CAPTION.lineHeight() + 5;
			return Math.max(hh, 8 + Tokens.H_CONTROL + 8);
		}

		@Override
		protected void layout() {
			float bw = modrinth.prefWidth();
			modrinth.bounds(x + w - 8 - bw, y + 7, bw, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Tokens.SURFACE);
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, pick.grey() ? Theme.withAlpha(Tokens.WARNING, 0x40) : Tokens.CARD_OUTLINE);
			Paint.rect(c.g, x + 6, y + 6, 20, 20, Tokens.R_CONTROL, Tokens.RAISED);
			Icons.drawCentered(c.g, pick.resourcePack() ? "images" : "puzzle-piece", Icons.Weight.FILL, x + 16, y + 16, 11,
				pick.bundled() || installed ? Tokens.SUCCESS : Tokens.TEXT_MUTED);
			float tx = x + 34;
			float tw = modrinth.x - 8 - tx;
			float nameMid = y + 8 + 4;
			Text.drawEllipsized(c.g, TextRole.STRONG, pick.name(), tx, nameMid, tw, Tokens.TEXT);
			float bx = badgesBelow ? tx : tx + Text.width(TextRole.STRONG, pick.name()) + 6;
			float by = badgesBelow ? nameMid + 13 : nameMid;
			for (int i = 0; i < badges.size(); i++) {
				String s = badges.get(i);
				int fill;
				int fg;
				if (i == 0) {
					fill = tierFill(pick.tier());
					fg = tierText(pick.tier());
				} else if (s.startsWith("CHECK")) {
					fill = Theme.mix(Tokens.RAISED, Tokens.WARNING, 0.85f);
					fg = 0xFF1A1300;
				} else {
					fill = Tokens.ENABLED_FILL;
					fg = 0xFF5BC15B;
				}
				bx += badge(c, s, bx, by, fill, fg) + 4;
			}
			float ty = y + 18 + (badgesBelow ? 13 : 0);
			ty = drawLines(c, TextRole.SMALL, what, tx, ty, Tokens.TEXT_BODY);
			ty = drawLines(c, TextRole.SMALL, why, tx, ty, Tokens.TEXT_MUTED);
			if (!note.isEmpty()) {
				ty += 3;
				Icons.drawCentered(c.g, Icons.WARNING, Icons.Weight.FILL, tx + 4, ty + TextRole.SMALL.lineHeight() / 2f, 8, Tokens.WARNING);
				ty = drawLines(c, TextRole.SMALL, note, tx + 12, ty, Tokens.WARNING);
			}
			String meta = (pick.resourcePack() ? "Resource pack" : "Mod")
				+ (pick.downloads() > 0 ? " · " + PvpStyles.downloads(pick.downloads()) + " downloads" : "")
				+ (pick.bundled() ? " · the Stellar Launcher installs it" : installed ? " · in this game" : "");
			Text.drawEllipsized(c.g, TextRole.CAPTION, meta, tx, ty + 4 + TextRole.CAPTION.lineHeight() / 2f, w - 34 - 8, Tokens.TEXT_LABEL);
		}
	}

	/** "TotemCounter → Nametag Pops" chips; each opens that module's settings. */
	private final class Chips extends Block {
		static final float CH = 16;
		final List<Chip> chips = new ArrayList<>();

		Chips(List<BuiltIn> builtin) {
			for (BuiltIn b : builtin) {
				for (String id : b.moduleIds()) {
					Module m = Modules.byId(id);
					if (m != null) chips.add(add(new Chip(b.name(), m)));
				}
			}
		}

		@Override
		float measure(float width) {
			float cx = 0;
			float cy = 0;
			for (Chip c : chips) {
				float cw = Math.min(c.prefWidth(), width);
				if (cx > 0 && cx + cw > width) {
					cx = 0;
					cy += CH + 4;
				}
				c.ox = cx;
				c.oy = cy;
				c.cw = cw;
				cx += cw + 4;
			}
			return chips.isEmpty() ? 0 : cy + CH;
		}

		@Override
		float gapAfter() {
			return 8;
		}

		@Override
		protected void layout() {
			for (Chip c : chips) c.bounds(x + c.ox, y + c.oy, c.cw, CH);
		}
	}

	private final class Chip extends Node {
		private final String mod;
		private final Module module;
		float ox;
		float oy;
		float cw;

		Chip(String mod, Module module) {
			this.mod = mod;
			this.module = module;
			tooltip("Open " + module.name() + "'s settings");
		}

		private String target() {
			return "→ " + module.name();
		}

		@Override
		public float prefWidth() {
			return (float) Math.ceil(6 + Tokens.ICON_SM + 4 + Text.width(TextRole.SMALL, mod) + 4 + Text.width(TextRole.LABEL, target()) + 8);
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
			openModule(module);
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			Paint.rect(c.g, x, y, w, h, Tokens.R_CONTROL + 1, Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv));
			Paint.outline(c.g, x, y, w, h, Tokens.R_CONTROL + 1, 1, hv > 0.02f ? Tokens.CARD_OUTLINE_HOVER : Tokens.CARD_OUTLINE);
			Icons.drawCentered(c.g, Icons.module(module), Icons.Weight.FILL, x + 6 + Tokens.ICON_SM / 2f, y + h / 2f, Tokens.ICON_SM, Tokens.TEXT_MUTED);
			float tx = x + 6 + Tokens.ICON_SM + 4;
			float room = x + w - 8 - tx;
			String t = target();
			float targetW = Text.width(TextRole.LABEL, t);
			float modW = Math.min(Text.width(TextRole.SMALL, mod), Math.max(0, room - targetW - 4));
			Text.drawEllipsized(c.g, TextRole.SMALL, mod, tx, y + h / 2f, modW, Tokens.TEXT_MUTED);
			Text.drawEllipsized(c.g, TextRole.LABEL, t, tx + modW + 4, y + h / 2f, room - modW - 4, Theme.mix(Tokens.TEXT, Tokens.accent(), 0.25f * (1 - hv)));
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_CONTROL + 2.5f, 1, Tokens.accent());
		}
	}

	/** Where the catalogue comes from, in small print. */
	private static final class Credit extends Block {
		private final String text;
		private List<FormattedCharSequence> lines = List.of();

		Credit(String about) {
			this.text = (about == null || about.isBlank() ? "" : about + " ")
				+ "Mods open their Modrinth pages; Stellar never copies them.";
		}

		@Override
		float measure(float width) {
			lines = Text.wrap(TextRole.CAPTION, text, width - 8);
			return lines.size() * TextRole.CAPTION.lineHeight() + 4;
		}

		@Override
		protected void draw(Ctx c) {
			drawLines(c, TextRole.CAPTION, lines, x + 2, y + 2, Tokens.TEXT_FAINT);
		}
	}
}
