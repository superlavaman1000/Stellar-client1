package com.stellarclient.configs;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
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
import com.stellarclient.ui.widgets.Pill;
import com.stellarclient.ui.widgets.TextBlock;
import com.stellarclient.ui.widgets.TextField;
import com.stellarclient.ui.widgets.Toast;
import java.net.URI;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Stellar Configs, Feather style. "My configs" saves the parts of your setup you pick (keybinds, resource
 * packs, Stellar mods, game settings), applies them in one click and shares them as a code. "Public configs"
 * lists setups recreated from what well-known players have shared publicly, to look through and download.
 */
public class ConfigsScreen extends UiScreen {
	private static final String MINE = "My configs";
	private static final String PUBLIC = "Public configs";
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MMM d", Locale.ROOT).withZone(ZoneId.systemDefault());
	private static final int[] AVATAR = {0xFF7C3AED, 0xFF2563EB, 0xFF0891B2, 0xFF059669, 0xFFD97706, 0xFFDC2626, 0xFFDB2777, 0xFF4F46E5};

	private final Screen parent;
	private String tab = MINE;
	/** The public config whose details are open, or null for the list. */
	private PublicConfigs.PublicConfig detail;
	private final Set<Configs.Part> parts = EnumSet.allOf(Configs.Part.class);
	private int seenGeneration = -1;

	private final Panel panel = root.tree.add(new Panel(Panel.Style.GLASS));
	private final IconButton back = root.tree.add(new IconButton(Icons.BACK, this::onClose).tooltip("Back"));
	private final TextBlock title = root.tree.add(new TextBlock("CONFIGS", TextRole.HEADING, Tokens.TEXT).tracking(0.5f));
	private final FilterTabs tabs = root.tree.add(new FilterTabs(List.of(MINE, PUBLIC), () -> tab, this::switchTab)
		.icon(MINE, "floppy-disk").icon(PUBLIC, "globe-hemisphere-west"));
	private final Node divider = root.tree.add(new Divider());
	private final TextField name = root.tree.add(new TextField("Name this config").icon("floppy-disk").maxLength(32));
	private final Button save = root.tree.add(Button.primary("Save current", this::saveNew).icon(Icons.CHECK));
	private final Button importCode = root.tree.add(Button.ghost("Paste code", this::importFromClipboard).icon("copy"));
	private final TextBlock include = root.tree.add(new TextBlock("INCLUDE", TextRole.CAPTION, Tokens.TEXT_LABEL).tracking(0.5f));
	private final List<Pill> partPills = new ArrayList<>();
	private final TextBlock hint = root.tree.add(new TextBlock("", TextRole.SMALL, Tokens.TEXT_LABEL).wrap());
	private final ScrollPanel list = root.tree.add(new ScrollPanel());
	private final Empty empty = root.tree.add(new Empty());
	private final List<Node> rows = new ArrayList<>();

	public ConfigsScreen(Screen parent) {
		super(Component.literal("Stellar Configs"));
		this.parent = parent;
		name.onEnter(this::saveNew);
		importCode.tooltip("Add a config someone shared: copy their code, then press this");
		for (Configs.Part p : Configs.Part.values()) {
			Pill pill = root.tree.add(new Pill(p.label, () -> togglePart(p)).icon(p.icon).selected(() -> parts.contains(p)));
			pill.tooltip(switch (p) {
				case KEYBINDS -> "Every Minecraft and Stellar key, and Hold/Toggle modes";
				case PACKS -> "Which resource packs are on, in their order";
				case MODS -> "Every Stellar mod: on/off, settings, keys and HUD positions";
				case GAME -> "FOV, sensitivity, GUI scale, brightness, render distance, view bobbing and other PvP settings";
			});
			partPills.add(pill);
		}
		PublicConfigs.refresh();
		rebuild();
	}

	/** Opens on the Public configs tab (or one config's details when given an id); used by links and the game test. */
	public ConfigsScreen showPublic(String id) {
		tab = PUBLIC;
		detail = id == null ? null : PublicConfigs.byId(id);
		rebuild();
		return this;
	}

	/** Opens the Apply confirmation for a saved config, as its Apply button does; used by the game test. */
	public void confirmApplyForTest(String config) {
		Configs.Config c = Configs.get(config);
		if (c != null) confirmApply(c);
	}

	/** Presses Download (or Apply now) on a public config's details; used by the game test. */
	public void downloadForTest(String id, boolean apply) {
		PublicConfigs.PublicConfig pc = PublicConfigs.byId(id);
		if (pc != null) download(pc, apply);
	}

	@Override
	protected void onOpened() {
		if (tab.equals(MINE)) root.focus(name);
	}

	@Override
	public void tick() {
		super.tick();
		if (seenGeneration != PublicConfigs.generation && tab.equals(PUBLIC)) {
			if (detail != null) detail = PublicConfigs.byId(detail.id());
			rebuild();
		}
	}

	private void switchTab(String t) {
		if (t.equals(tab)) return;
		tab = t;
		detail = null;
		rebuild();
		root.focus(tab.equals(MINE) ? name : null);
	}

	private void togglePart(Configs.Part p) {
		if (parts.contains(p)) {
			if (parts.size() == 1) {
				root.toast(Toast.info("Pick at least one", "A config needs something in it"));
				return;
			}
			parts.remove(p);
		} else {
			parts.add(p);
		}
	}

	private String partsText(Set<Configs.Part> ps) {
		return ps.stream().map(p -> p.label).collect(Collectors.joining(" · "));
	}

	/** "keybinds, resource packs and Stellar mods": for sentences. */
	private static String partsSentence(Set<Configs.Part> ps) {
		List<String> l = ps.stream().map(p -> p == Configs.Part.MODS ? "Stellar mods" : p.label.toLowerCase(Locale.ROOT)).toList();
		if (l.size() <= 1) return String.join("", l);
		return String.join(", ", l.subList(0, l.size() - 1)) + " and " + l.get(l.size() - 1);
	}

	/** "Flowtives' config", "coldified's config". */
	private static String possessive(String name) {
		return name + (name.toLowerCase(Locale.ROOT).endsWith("s") ? "'" : "'s");
	}

	private void saveNew() {
		String n = name.value().isBlank() ? Configs.freeName("Config " + (Configs.list().size() + 1)) : name.value().trim();
		if (n.equals(Configs.BACKUP)) n = Configs.freeName("My config");
		final String finalName = n;
		Runnable doSave = () -> {
			Configs.saveCurrent(finalName, EnumSet.copyOf(parts));
			name.setValue("");
			Sfx.success();
			root.toast(Toast.success("Config saved", finalName + ": " + partsText(parts)));
			rebuild();
		};
		if (Configs.exists(n)) Modal.confirm(root, "Replace " + n + "?", "A config with this name exists. Save your current setup over it?", "Replace", doSave);
		else doSave.run();
	}

	private void importFromClipboard() {
		Configs.Config c = Configs.importCode(minecraft.keyboardHandler.getClipboard());
		if (c == null) {
			Sfx.error();
			root.toast(Toast.error("No config code", "Copy a Stellar config code first (it starts with " + Configs.CODE_PREFIX + ")"));
			return;
		}
		Sfx.success();
		root.toast(Toast.success("Config added", c.name() + ": " + partsText(c.parts())));
		rebuild();
	}

	private void confirmApply(Configs.Config c) {
		Modal.confirm(root, "Apply " + c.name() + "?",
			"This changes your " + partsSentence(c.parts()) + ". Your current setup is saved as \""
				+ Configs.BACKUP + "\" first, so you can go back.", "Apply", () -> applyNow(c));
	}

	private void applyNow(Configs.Config c) {
		Configs.Result r = Configs.apply(c);
		Sfx.success();
		List<String> bits = new ArrayList<>();
		if (c.parts().contains(Configs.Part.KEYBINDS)) bits.add(r.keys() + (r.keys() == 1 ? " key" : " keys"));
		if (c.parts().contains(Configs.Part.GAME)) bits.add(r.settings() + (r.settings() == 1 ? " setting" : " settings"));
		if (c.parts().contains(Configs.Part.MODS)) bits.add("mods");
		if (c.parts().contains(Configs.Part.PACKS)) bits.add("packs");
		root.toast(Toast.success(c.name() + " applied", "Changed " + String.join(", ", bits)));
		if (!r.missingPacks().isEmpty()) missingPacks(r.missingPacks());
		rebuild();
	}

	private void missingPacks(List<PublicConfigs.PackLink> missing) {
		String names = missing.stream().map(PublicConfigs.PackLink::name).collect(Collectors.joining(", "));
		Modal m = new Modal("Pack not installed", "You don't have " + names + " yet. Get it from its official page, put the zip in your"
			+ " resourcepacks folder, then apply the config again.").width(250);
		m.button(Button.secondary("Close", m::close).back());
		//? if >=26.3 {
		m.button(Button.ghost("Open folder", () -> com.mojang.blaze3d.Blaze3D.openPath(minecraft.getResourcePackDirectory())));
		//?} else
		/*m.button(Button.ghost("Open folder", () -> net.minecraft.util.Util.getPlatform().openPath(minecraft.getResourcePackDirectory())));*/
		PublicConfigs.PackLink first = missing.stream().filter(p -> p.url() != null).findFirst().orElse(null);
		if (first != null) m.button(Button.primary("Get " + first.name(), () -> {
			m.close();
			openLink(first.url());
		}).icon(Icons.EXTERNAL));
		root.open(m);
	}

	private void openLink(String url) {
		if (url == null) return;
		ConfirmLinkScreen.confirmLinkNow(this, URI.create(url), false);
	}

	private void download(PublicConfigs.PublicConfig pc, boolean apply) {
		Configs.Config existing = downloaded(pc);
		Configs.Config c = existing != null ? existing : pc.toConfig(Configs.freeName(possessive(pc.name()) + " config"));
		if (existing == null) {
			Configs.write(c);
			Sfx.success();
			if (!apply) root.toast(Toast.success("Downloaded", c.name() + " is in My configs"));
		}
		if (apply) confirmApply(c);
		rebuild();
	}

	/** The saved copy of a public config, if you've downloaded it. */
	private static Configs.Config downloaded(PublicConfigs.PublicConfig pc) {
		for (Configs.Config c : Configs.list()) if (pc.name().equals(c.from())) return c;
		return null;
	}

	// ------------------------------------------------------------------ building

	private void rebuild() {
		seenGeneration = PublicConfigs.generation;
		list.clearChildren();
		rows.clear();
		boolean mine = tab.equals(MINE);
		name.visible = mine;
		save.visible = mine;
		importCode.visible = mine;
		include.visible = mine;
		for (Pill p : partPills) p.visible = mine;
		if (mine) {
			List<Configs.Config> configs = Configs.list();
			for (int i = 0; i < configs.size(); i++) rows.add(list.add(new ConfigRow(configs.get(i))).enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS)));
			hint.setText("");
		} else if (detail != null) {
			rows.add(list.add(new Detail(detail)).enter(0));
			hint.setText("");
		} else {
			List<PublicConfigs.PublicConfig> all = PublicConfigs.all();
			for (int i = 0; i < all.size(); i++) rows.add(list.add(new PublicCard(all.get(i))).enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS)));
			hint.setText("Recreated from settings these players have shared publicly. Not made or endorsed by them; their setups change over time.");
		}
		empty.visible = mine && rows.isEmpty();
		list.scrollTo(0, true);
		if (width > 0) layout(width, height);
	}

	@Override
	protected void layout(int w, int h) {
		float pw = Math.min(w - 20, 540);
		float ph = Math.min(h - 16, 340);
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
		boolean mine = tab.equals(MINE);
		if (mine) {
			float iw = importCode.prefWidth();
			importCode.bounds(panel.right() - pad - iw, top, iw, Tokens.H_CONTROL);
			float bw = save.prefWidth();
			save.bounds(importCode.x - 6 - bw, top, bw, Tokens.H_CONTROL);
			name.bounds(px, top, save.x - 6 - px, Tokens.H_CONTROL);
			top += Tokens.H_CONTROL + 7;
			include.bounds(px, top + (Tokens.H_SMALL - TextRole.CAPTION.lineHeight()) / 2f, include.prefWidth(), TextRole.CAPTION.lineHeight());
			float x = include.right() + 8;
			for (Pill p : partPills) {
				float pwid = p.prefWidth();
				p.bounds(x, top, pwid, Tokens.H_SMALL);
				x += pwid + 4;
			}
			top += Tokens.H_SMALL + 9;
		} else if (detail == null) {
			hint.bounds(px, top, inner, 1);
			hint.bounds(px, top, inner, hint.prefHeight());
			top = hint.bottom() + 8;
		}
		float bottom = panel.bottom() - pad + 4;
		list.bounds(px - 2, top, inner + 4, bottom - top);
		if (mine) {
			float y = top;
			for (Node r : rows) {
				r.bounds(px, y, inner - 6, ConfigRow.H);
				y += ConfigRow.H + 6;
			}
		} else if (detail != null) {
			Detail d = (Detail) rows.get(0);
			d.bounds(px, top, inner - 6, d.measure(inner - 6));
		} else {
			int cols = inner >= 320 ? 2 : 1;
			float cw = (inner - 6 - 6 * (cols - 1)) / cols;
			for (int i = 0; i < rows.size(); i++) {
				rows.get(i).bounds(px + (i % cols) * (cw + 6), top + (i / cols) * (PublicCard.H + 6), cw, PublicCard.H);
			}
		}
		list.fitContent();
		empty.bounds(px, top, inner, bottom - top - 10);
	}

	@Override
	public void onClose() {
		if (detail != null) {
			detail = null;
			Sfx.close();
			rebuild();
			return;
		}
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	// ------------------------------------------------------------------ pieces

	private static int avatarColor(String name) {
		return AVATAR[Math.floorMod(name.toLowerCase(Locale.ROOT).hashCode(), AVATAR.length)];
	}

	private static void avatar(Ctx c, String name, float cx, float cy, float r) {
		Paint.circle(c.g, cx, cy, r, avatarColor(name));
		Paint.ring(c.g, cx, cy, r, 1, 0x33FFFFFF);
		String initial = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(Locale.ROOT);
		Text.drawCentered(c.g, r >= 12 ? TextRole.TITLE : TextRole.STRONG, initial, cx, cy, Tokens.TEXT);
	}

	/** "FOV 90 · Sens 100% · GUI 2": the settings people look at first. */
	private static String quickStats(JsonObject game) {
		List<String> bits = new ArrayList<>();
		if (game.has("fov")) bits.add("FOV " + game.get("fov").getAsInt());
		if (game.has("sensitivity")) bits.add("Sens " + PublicConfigs.display("sensitivity", game.get("sensitivity")));
		if (game.has("guiScale")) bits.add("GUI " + PublicConfigs.display("guiScale", game.get("guiScale")));
		if (bits.isEmpty() && game.has("renderDistance")) bits.add(PublicConfigs.display("renderDistance", game.get("renderDistance")));
		return String.join(" · ", bits);
	}

	private static final class Divider extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.hline(c.g, x, y, w, 1, Tokens.HAIRLINE);
		}
	}

	/** The empty list: an icon, a title and what to do, centred. */
	private static final class Empty extends Node {
		@Override
		protected void draw(Ctx c) {
			float cx = x + w / 2f;
			float cy = y + h / 2f - 14;
			Paint.circle(c.g, cx, cy - 14, 14, Tokens.RAISED);
			Icons.drawCentered(c.g, "floppy-disk", Icons.Weight.FILL, cx, cy - 14, 14, Tokens.TEXT_MUTED);
			Text.drawCentered(c.g, TextRole.SUBTITLE, "No configs yet", cx, cy + 10, Tokens.TEXT_BODY);
			float ly = cy + 20;
			for (var line : Text.wrap(TextRole.SMALL, "Pick what to include, name it and save. Or download one from Public configs.", Math.min(w - 40, 260))) {
				Text.drawMid(c.g, TextRole.SMALL, line, cx - Text.width(line) / 2f, ly + TextRole.SMALL.lineHeight() / 2f, Tokens.TEXT_LABEL);
				ly += TextRole.SMALL.lineHeight();
			}
		}
	}

	/** One saved config: name, what it covers, and Apply / Share / Save over / delete. */
	private final class ConfigRow extends Node {
		static final float H = 36;
		private final Configs.Config config;
		private final Button apply;
		private final IconButton share;
		private final IconButton overwrite;
		private final IconButton delete;

		ConfigRow(Configs.Config c) {
			this.config = c;
			apply = add(Button.secondary("Apply", () -> confirmApply(c)));
			share = add(new IconButton("share-network", () -> {
				minecraft.keyboardHandler.setClipboard(Configs.exportCode(c));
				Sfx.success();
				root.toast(Toast.success("Code copied", "Send it to a friend; they press Paste code"));
			}).style(IconButton.Style.GHOST).tooltip("Copy a share code"));
			overwrite = add(new IconButton("floppy-disk", () -> Modal.confirm(root, "Save over " + c.name() + "?",
				"Its " + partsSentence(c.parts()) + " are replaced with your current ones.", "Save", () -> {
					Configs.write(new Configs.Config(c.name(), System.currentTimeMillis(), c.from(), Configs.capture(minecraft, c.parts())));
					root.toast(Toast.success("Config updated", c.name()));
					rebuild();
				})).style(IconButton.Style.GHOST).tooltip("Save your current setup into this config"));
			delete = add(new IconButton(Icons.CLOSE, () -> Modal.confirmDanger(root, "Delete " + c.name() + "?",
				"The config is removed. Your current settings stay as they are.", "Delete", () -> {
					Configs.delete(c.name());
					root.toast(Toast.info("Config deleted", c.name()));
					rebuild();
				})).style(IconButton.Style.GHOST).tooltip("Delete"));
		}

		@Override
		protected void layout() {
			float by = y + (h - Tokens.H_CONTROL) / 2f;
			float bx = x + w - 8 - Tokens.H_CONTROL;
			delete.bounds(bx, by, Tokens.H_CONTROL, Tokens.H_CONTROL);
			bx -= Tokens.H_CONTROL + 2;
			overwrite.bounds(bx, by, Tokens.H_CONTROL, Tokens.H_CONTROL);
			bx -= Tokens.H_CONTROL + 2;
			share.bounds(bx, by, Tokens.H_CONTROL, Tokens.H_CONTROL);
			float aw = Math.max(52, apply.prefWidth());
			apply.bounds(bx - 6 - aw, by, aw, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			boolean backup = config.name().equals(Configs.BACKUP);
			float r = Tokens.R_PANEL;
			Paint.rect(c.g, x, y, w, h, r, Tokens.SURFACE);
			Paint.outline(c.g, x, y, w, h, r, 1, Tokens.CARD_OUTLINE);
			float is = h - 12;
			if (config.from() != null) {
				avatar(c, config.from(), x + 6 + is / 2f, y + h / 2f, is / 2f);
			} else {
				Paint.rect(c.g, x + 6, y + 6, is, is, Tokens.R_CONTROL, Tokens.RAISED);
				Icons.drawCentered(c.g, backup ? Icons.RESET : "floppy-disk", Icons.Weight.FILL, x + 6 + is / 2f, y + h / 2f, 12, Tokens.TEXT_MUTED);
			}
			float tx = x + 6 + is + 8;
			float maxW = apply.x - 8 - tx;
			float nameMid = y + h / 2f - 5;
			Text.drawEllipsized(c.g, TextRole.STRONG, config.name(), tx, nameMid, maxW, backup ? Tokens.TEXT_MUTED : Tokens.TEXT);
			String sub = config.parts().stream().map(p -> p.shortLabel).collect(Collectors.joining(" · "));
			if (config.from() != null) sub = "From " + config.from() + "  ·  " + sub;
			if (config.saved() > 0) sub += "  ·  " + DATE.format(Instant.ofEpochMilli(config.saved()));
			Text.drawEllipsized(c.g, TextRole.SMALL, sub, tx, y + h / 2f + 6, maxW, Tokens.TEXT_LABEL);
		}
	}

	/** A public config in the list: who, what they play, their key settings. Click for everything. */
	private final class PublicCard extends Node {
		static final float H = 52;
		private final PublicConfigs.PublicConfig pc;
		private final IconButton get;

		PublicCard(PublicConfigs.PublicConfig pc) {
			this.pc = pc;
			boolean have = downloaded(pc) != null;
			get = add(new IconButton(have ? Icons.CHECK : "download-simple", () -> download(pc, false)).style(IconButton.Style.GHOST)
				.tooltip(have ? "Downloaded: it's in My configs" : "Download to My configs"));
			if (have) get.color(Tokens.SUCCESS);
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
			showPublic(pc.id());
		}

		@Override
		protected void layout() {
			get.bounds(x + w - 6 - Tokens.H_CONTROL, y + 6, Tokens.H_CONTROL, Tokens.H_CONTROL);
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			float r = Tokens.R_PANEL;
			Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.SURFACE, Tokens.CARD_HOVER, hv));
			Paint.outline(c.g, x, y, w, h, r, 1, hv > 0.02f ? Tokens.CARD_OUTLINE_HOVER : Tokens.CARD_OUTLINE);
			float ar = 14;
			avatar(c, pc.name(), x + 8 + ar, y + h / 2f, ar);
			float tx = x + 8 + ar * 2 + 8;
			float maxW = get.x - 6 - tx;
			Text.drawEllipsized(c.g, TextRole.STRONG, pc.name(), tx, y + 13, maxW, Tokens.TEXT);
			// The mode line sits level with the bottom of the Download button: keep it clear of the button too.
			Text.drawEllipsized(c.g, TextRole.SMALL, pc.mode(), tx, y + 24, maxW, Tokens.TEXT_MUTED);
			String stats = quickStats(pc.game());
			if (!pc.packs().isEmpty()) stats += (stats.isEmpty() ? "" : " · ") + pc.packs().get(0).name();
			Text.drawEllipsized(c.g, TextRole.CAPTION, stats, tx, y + 36, x + w - 8 - tx, Theme.mix(Tokens.TEXT_LABEL, Tokens.accent(), 0.45f));
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		}
	}

	/** Everything about one public config: settings, keybinds, packs, sources, and Download / Apply. */
	private final class Detail extends Node {
		private static final float HEAD = 40;
		private static final float LINE = 12;
		private final PublicConfigs.PublicConfig pc;
		private final Button allConfigs;
		private final Button get;
		private final Button apply;
		private final Button channel;
		private final List<Button> packButtons = new ArrayList<>();
		private final List<Button> sourceButtons = new ArrayList<>();
		private List<net.minecraft.util.FormattedCharSequence> noteLines = List.of();
		private List<net.minecraft.util.FormattedCharSequence> creditLines = List.of();
		/** Section tops, worked out in measure(). */
		private float settingsY, keysY, packsY, sourcesY, creditY;

		Detail(PublicConfigs.PublicConfig pc) {
			this.pc = pc;
			allConfigs = add(Button.ghost("All public configs", () -> showPublic(null)).icon(Icons.BACK));
			boolean have = downloaded(pc) != null;
			get = add((have ? Button.secondary("Downloaded", () -> download(pc, false)).icon(Icons.CHECK)
				: Button.primary("Download", () -> download(pc, false)).icon("download-simple")));
			get.tooltip(have ? "It's in My configs" : "Save it to My configs");
			apply = add(Button.secondary("Apply now", () -> download(pc, true)));
			apply.tooltip("Download it and switch to it (your setup is backed up first)");
			channel = add(Button.ghost("Channel", () -> openLink(pc.channel())).icon("youtube-logo"));
			channel.visible = pc.channel() != null;
			for (PublicConfigs.PackLink p : pc.packs()) {
				Button b = add(Button.ghost(p.url() != null ? "Get pack" : "No link", () -> openLink(p.url())).icon(Icons.EXTERNAL));
				b.enabled = p.url() != null;
				packButtons.add(b);
			}
			for (PublicConfigs.Source s : pc.sources()) sourceButtons.add(add(Button.link(s.label(), () -> openLink(s.url()))));
		}

		/** Lays the detail out for a width and returns its height. */
		float measure(float width) {
			float y0 = 0;
			y0 += Tokens.H_CONTROL + 8; // "All public configs"
			y0 += HEAD + 6;
			String note = (pc.client() != null ? "Plays on " + pc.client() + ". " : "") + (pc.note() == null ? "" : pc.note());
			noteLines = note.isBlank() ? List.of() : Text.wrap(TextRole.SMALL, note, width - 16);
			y0 += noteLines.size() * TextRole.SMALL.lineHeight() + (noteLines.isEmpty() ? 0 : 8);
			settingsY = y0;
			int settingRows = (pc.game().size() + 1) / 2;
			if (settingRows > 0) y0 += 14 + settingRows * LINE + 8;
			keysY = y0;
			int keyRows = (pc.keybinds().size() + 1) / 2;
			if (keyRows > 0) y0 += 14 + keyRows * LINE + 8;
			packsY = y0;
			if (!pc.packs().isEmpty()) y0 += 14 + pc.packs().size() * (Tokens.H_CONTROL + 4) + 6;
			sourcesY = y0;
			if (!pc.sources().isEmpty()) y0 += 14 + pc.sources().size() * LINE + 8;
			creditY = y0;
			String checked = pc.checked() == null ? "" : " Last checked " + pc.checked() + ".";
			creditLines = Text.wrap(TextRole.CAPTION, "Recreated from settings " + pc.name() + " has shared publicly." + checked + " Not made, endorsed or"
				+ " checked by " + pc.name() + ". Resource packs open their official pages; Stellar never copies them.", width - 16);
			y0 += creditLines.size() * TextRole.CAPTION.lineHeight() + 6;
			return y0;
		}

		@Override
		protected void layout() {
			allConfigs.bounds(x, y, allConfigs.prefWidth(), Tokens.H_CONTROL);
			float hy = y + Tokens.H_CONTROL + 8;
			float by = hy + (HEAD - Tokens.H_CONTROL) / 2f;
			float gw = Math.max(70, get.prefWidth());
			get.bounds(x + w - 8 - gw, by, gw, Tokens.H_CONTROL);
			float aw = apply.prefWidth();
			apply.bounds(get.x - 6 - aw, by, aw, Tokens.H_CONTROL);
			float cw = channel.prefWidth();
			channel.bounds(apply.x - 6 - cw, by, cw, Tokens.H_CONTROL);
			for (int i = 0; i < packButtons.size(); i++) {
				Button b = packButtons.get(i);
				float bw = b.prefWidth();
				b.bounds(x + w - 8 - bw, y + packsY + 14 + i * (Tokens.H_CONTROL + 4), bw, Tokens.H_CONTROL);
			}
			for (int i = 0; i < sourceButtons.size(); i++) {
				Button b = sourceButtons.get(i);
				float bw = Math.min(b.prefWidth(), w - 16);
				b.bounds(x + 8, y + sourcesY + 14 + i * LINE - 3, bw, LINE);
			}
		}

		private void section(Ctx c, String label, float sy) {
			Text.drawTracked(c.g, TextRole.CAPTION, label, x + 8, y + sy + 5, 0.5f, Tokens.TEXT_LABEL);
		}

		@Override
		protected void draw(Ctx c) {
			float hy = y + Tokens.H_CONTROL + 8;
			Paint.rect(c.g, x, hy, w, HEAD, Tokens.R_PANEL, Theme.mix(Tokens.SURFACE, avatarColor(pc.name()), 0.12f));
			Paint.outline(c.g, x, hy, w, HEAD, Tokens.R_PANEL, 1, Tokens.CARD_OUTLINE);
			avatar(c, pc.name(), x + 8 + 13, hy + HEAD / 2f, 13);
			float tx = x + 8 + 26 + 8;
			float maxW = (channel.visible ? channel.x : apply.x) - 8 - tx;
			Text.drawEllipsized(c.g, TextRole.TITLE, pc.name(), tx, hy + HEAD / 2f - 6, maxW, Tokens.TEXT);
			Text.drawEllipsized(c.g, TextRole.SMALL, pc.mode(), tx, hy + HEAD / 2f + 7, maxW, Tokens.TEXT_MUTED);
			float ny = hy + HEAD + 6;
			for (var line : noteLines) {
				Text.drawMid(c.g, TextRole.SMALL, line, x + 8, ny + TextRole.SMALL.lineHeight() / 2f, Tokens.TEXT_BODY);
				ny += TextRole.SMALL.lineHeight();
			}
			float colW = (w - 16) / 2f;
			if (pc.game().size() > 0) {
				section(c, "GAME SETTINGS", settingsY);
				int i = 0;
				for (Map.Entry<String, JsonElement> e : pc.game().entrySet()) {
					float cx = x + 8 + (i % 2) * colW;
					float cy = y + settingsY + 14 + (i / 2) * LINE + LINE / 2f;
					Text.drawMid(c.g, TextRole.SMALL, PublicConfigs.settingName(e.getKey()), cx, cy, Tokens.TEXT_MUTED);
					Text.drawRight(c.g, TextRole.STRONG, PublicConfigs.display(e.getKey(), e.getValue()), cx + colW - 12, cy, Tokens.TEXT);
					i++;
				}
			}
			if (pc.keybinds().size() > 0) {
				section(c, "KEYBINDS", keysY);
				int i = 0;
				for (Map.Entry<String, JsonElement> e : pc.keybinds().entrySet()) {
					float cx = x + 8 + (i % 2) * colW;
					float cy = y + keysY + 14 + (i / 2) * LINE + LINE / 2f;
					Text.drawEllipsized(c.g, TextRole.SMALL, PublicConfigs.actionName(e.getKey()), cx, cy, colW - 70, Tokens.TEXT_MUTED);
					String key = PublicConfigs.keyName(e.getValue().getAsString());
					float kw = Text.width(TextRole.CAPTION, key) + 8;
					Paint.rect(c.g, cx + colW - 12 - kw, cy - 5, kw, 10, Tokens.R_CONTROL, Tokens.RAISED);
					Paint.outline(c.g, cx + colW - 12 - kw, cy - 5, kw, 10, Tokens.R_CONTROL, 1, Tokens.KEYBIND_OUTLINE);
					Text.drawCentered(c.g, TextRole.CAPTION, key, cx + colW - 12 - kw / 2f, cy, Tokens.TEXT);
					i++;
				}
			}
			if (!pc.packs().isEmpty()) {
				section(c, "RESOURCE PACKS", packsY);
				for (int i = 0; i < pc.packs().size(); i++) {
					PublicConfigs.PackLink p = pc.packs().get(i);
					float py = y + packsY + 14 + i * (Tokens.H_CONTROL + 4) + Tokens.H_CONTROL / 2f;
					Icons.drawCentered(c.g, "images", Icons.Weight.FILL, x + 14, py, 9, Tokens.TEXT_MUTED);
					boolean installed = Configs.findPack(minecraft.getResourcePackRepository(), p.name()) != null;
					Text.drawEllipsized(c.g, TextRole.STRONG, p.name(), x + 24, py, packButtons.get(i).x - 8 - 24 - x - 56, Tokens.TEXT);
					float nw = Math.min(Text.width(TextRole.STRONG, p.name()), packButtons.get(i).x - 8 - 24 - x - 56);
					String tag = installed ? "INSTALLED" : "NOT INSTALLED";
					float tw = Text.width(TextRole.CAPTION, tag) + 8;
					Paint.pill(c.g, x + 24 + nw + 6, py - 5, tw, 10, installed ? Tokens.ENABLED_FILL : Tokens.DISABLED_FILL);
					Text.drawCentered(c.g, TextRole.CAPTION, tag, x + 24 + nw + 6 + tw / 2f, py, installed ? Tokens.ENABLED_TEXT : Tokens.DISABLED_TEXT);
				}
			}
			if (!pc.sources().isEmpty()) section(c, "SOURCES", sourcesY);
			float ly = y + creditY;
			for (var line : creditLines) {
				Text.drawMid(c.g, TextRole.CAPTION, line, x + 8, ly + TextRole.CAPTION.lineHeight() / 2f, Tokens.TEXT_FAINT);
				ly += TextRole.CAPTION.lineHeight();
			}
		}
	}
}
