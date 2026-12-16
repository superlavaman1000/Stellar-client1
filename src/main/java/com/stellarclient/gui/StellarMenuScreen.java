package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.HudModule;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybinds;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.SocialClient;
import com.stellarclient.social.SocialScreen;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.Setting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The Right Shift menu: a searchable grid of modules by category, with a settings page per module.
 *
 * It is drawn immediate-mode: every frame records clickable areas ("hits"), and clicks are matched
 * against the areas from the last frame.
 */
public class StellarMenuScreen extends Screen {
	private static final int TOP_BAR = 32;
	private static final int CARD_H = 76;
	private static final int GAP = 6;
	private static final int ROW_H = 20;
	/** Height of a category heading in the "All" view. */
	private static final int HEAD_H = 18;
	private static final String[] ICON_CHEVRON_UP = {"...#...", "..###..", ".##.##.", "##...##"};
	private static final String[] ICON_CHEVRON_DOWN = {"##...##", ".##.##.", "..###..", "...#..."};

	private static final String ALL = "all";
	private static final String FAVORITES = "favorites";

	private record Hit(int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return Ui.inside(mx, my, x, y, w, h);
		}
	}

	/** One card in the grid: a module, or a group of modules that opens to list them. */
	private record Entry(Module module, ModuleGroups.Group group) {
	}

	private final List<Hit> hits = new ArrayList<>();
	private ModuleGroups.Group openGroup;
	private String section = ALL;
	private String query = "";
	private Module settingsFor;
	private double scroll;
	/** Where an arrow click is gliding the cards to, or -1. */
	private double scrollGoal = -1;
	/** A tooltip to draw last, on top: text, x, y. */
	private String[] tooltip;
	private int maxScroll;
	private final long openedAt = System.currentTimeMillis();
	private boolean opened;
	private int hoveredHit = -1;
	/** When the visible cards last changed (section, group, search), for the staggered entrance. */
	private long gridShownAt = System.currentTimeMillis();
	private String gridKey = "";

	/** Waiting for a key press to set the open module's keybind. */
	private boolean binding;
	private NumberSetting dragging;
	private int dragX;
	private int dragW;

	/** Opens the module grid, or straight into one module's settings when given. */
	public StellarMenuScreen(Module openSettingsFor) {
		super(Component.literal("Stellar Client"));
		this.settingsFor = openSettingsFor;
	}

	/** Opens with a group's card already open (e.g. "info"). */
	public StellarMenuScreen openGroup(String groupId) {
		for (ModuleGroups.Group group : ModuleGroups.GROUPS) if (group.id().equals(groupId)) openGroup = group;
		return this;
	}

	// ---------- layout ----------

	private int panelW() {
		return Math.min(width - 16, 660);
	}

	private int panelH() {
		return Math.min(height - 16, 400);
	}

	private int panelX() {
		return (width - panelW()) / 2;
	}

	private int panelY() {
		float t = Modules.SETTINGS.animations.get() ? Math.min(1f, (System.currentTimeMillis() - openedAt) / 180f) : 1f;
		float ease = 1 - (1 - t) * (1 - t) * (1 - t);
		return (height - panelH()) / 2 + Math.round((1 - ease) * 10);
	}

	// ---------- rendering ----------

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		hits.clear();
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f);

		int px = panelX();
		int py = panelY();
		int pw = panelW();
		int ph = panelH();

		Ui.shadow(g, px, py, pw, ph);
		Theme.rounded(g, px, py, pw, ph, 3, 0xF00C0C15);
		// A faint wash of the theme colour behind the title, like light from the top-left.
		g.fillGradient(px + 3, py + 1, px + pw - 3, py + 34, Theme.withAlpha(Theme.PRIMARY, 0x12), 0);
		Ui.hGradient(g, px + 3, py, pw - 6, 1, Theme.withAlpha(Theme.PRIMARY, 0xB0), Theme.withAlpha(Theme.SECONDARY, 0xB0), Theme.withAlpha(Theme.CYAN, 0x70));
		g.fill(px + 8, py + TOP_BAR, px + pw - 8, py + TOP_BAR + 1, 0x14FFFFFF);
		tooltip = null;

		drawTopBar(g, mouseX, mouseY, px, py, pw);
		int cx = px + 10;
		int cw = pw - 20;
		if (settingsFor == null) {
			drawGrid(g, mouseX, mouseY, cx, py + TOP_BAR + 7, cw, ph - TOP_BAR - 7);
		} else {
			drawSettings(g, mouseX, mouseY, cx, py + TOP_BAR - 4, cw, ph - TOP_BAR + 4);
		}
		if (tooltip != null) {
			int tw = font.width(tooltip[0]) + 8;
			int tx = Math.max(2, Integer.parseInt(tooltip[1]) - tw / 2);
			int ty = Integer.parseInt(tooltip[2]);
			Theme.rounded(g, tx, ty, tw, 12, 2, 0xF00B0A14);
			g.outline(tx, ty, tw, 12, 0x30FFFFFF);
			g.text(font, tooltip[0], tx + 4, ty + 2, Theme.TEXT, false);
		}

		// A quiet tick when the pointer moves onto something new.
		int over = -1;
		for (int i = hits.size() - 1; i >= 0; i--) {
			if (hits.get(i).contains(mouseX, mouseY)) {
				over = hits.get(i).x() * 31 + hits.get(i).y();
				break;
			}
		}
		if (over != -1 && over != hoveredHit) StellarSounds.hover();
		hoveredHit = over;
		ClickFx.draw(g);
	}

	@Override
	protected void init() {
		super.init();
		if (!opened) {
			opened = true;
			StellarSounds.play(StellarSounds.OPEN, 1.0f, 0.6f);
		}
	}

	@Override
	public void onClose() {
		StellarSounds.play(StellarSounds.CLOSE, 1.0f, 0.5f);
		super.onClose();
	}

	/** How many modules and on/off options are switched on: a change after a click means a toggle. */
	private static int switchedOn() {
		int on = 0;
		for (Module m : Modules.all()) {
			if (m.enabled) on++;
			for (Setting<?> s : m.settings()) if (s instanceof BooleanSetting b && b.get()) on++;
		}
		return on;
	}

	private static ModuleGroups.Section sectionById(String id) {
		for (ModuleGroups.Section sec : ModuleGroups.SECTIONS) if (sec.id().equals(id)) return sec;
		return null;
	}

	private static boolean inSection(Module m, String sectionId) {
		if (sectionId.equals(ALL)) return true;
		if (sectionId.equals(FAVORITES)) return m.favorite;
		ModuleGroups.Section sec = sectionById(sectionId);
		return sec != null && sec.categories().contains(m.category());
	}

	/**
	 * The cards to show. Searching and favorites list modules one by one; otherwise related modules
	 * fold into their group's card and rarely used ones wait behind "Show all".
	 */
	private List<Entry> entries(String sectionId, String rawQuery, boolean grid) {
		String q = rawQuery.toLowerCase(Locale.ROOT).trim();
		List<Entry> list = new ArrayList<>();
		if (!q.isEmpty()) {
			// Searching looks everywhere, whatever section or group is open: names first, then descriptions and settings.
			List<Module> found = new ArrayList<>();
			for (Module m : Modules.all()) if (searchScore(m, q) > 0) found.add(m);
			found.sort(java.util.Comparator.comparingInt((Module m) -> -searchScore(m, q)).thenComparing(Module::name));
			for (Module m : found) list.add(new Entry(m, null));
			return list;
		}
		if (grid && openGroup != null) {
			for (Module m : openGroup.members()) list.add(new Entry(m, null));
			return list;
		}
		boolean flat = !q.isEmpty() || sectionId.equals(FAVORITES);
		java.util.Set<ModuleGroups.Group> added = new java.util.HashSet<>();
		for (Module m : Modules.all()) {
			if (!inSection(m, sectionId)) continue;
			if (flat) {
				if (q.isEmpty() || m.name().toLowerCase(Locale.ROOT).contains(q) || m.description().toLowerCase(Locale.ROOT).contains(q)) {
					list.add(new Entry(m, null));
				}
				continue;
			}
			ModuleGroups.Group group = ModuleGroups.groupOf(m);
			if (group != null) {
				if (added.add(group)) list.add(new Entry(null, group));
				continue;
			}
			if (!StellarConfig.menuShowAll && ModuleGroups.advanced(m)) continue;
			list.add(new Entry(m, null));
		}
		return list;
	}

	/**
	 * How well a module matches a search: every word has to appear in its name, description, group or one of its
	 * settings (so "slime" finds the Minimap and "totem" finds PvP Optimizer). Name matches rank highest.
	 */
	private static int searchScore(Module m, String q) {
		String name = m.name().toLowerCase(Locale.ROOT);
		StringBuilder all = new StringBuilder(name).append(' ').append(m.description().toLowerCase(Locale.ROOT)).append(' ').append(m.id());
		ModuleGroups.Group group = ModuleGroups.groupOf(m);
		if (group != null) all.append(' ').append(group.name().toLowerCase(Locale.ROOT));
		for (com.stellarclient.setting.Setting<?> s : m.settings()) all.append(' ').append(s.name().toLowerCase(Locale.ROOT));
		String haystack = all.toString();
		for (String word : q.split("\\s+")) if (!haystack.contains(word)) return 0;
		if (name.startsWith(q)) return 4;
		if (name.contains(q)) return 3;
		return m.description().toLowerCase(Locale.ROOT).contains(q) ? 2 : 1;
	}

	private int hiddenCount() {
		int n = 0;
		for (Module m : Modules.all()) if (inSection(m, section) && ModuleGroups.advanced(m)) n++;
		return n;
	}

	private String sectionTitle() {
		if (openGroup != null) return openGroup.name();
		if (section.equals(ALL)) return "All modules";
		if (section.equals(FAVORITES)) return "Favorites";
		ModuleGroups.Section sec = sectionById(section);
		return sec == null ? "Modules" : sec.name();
	}

	// ---------- top bar ----------

	private record Tab(String id, String tip, String[] icon, Runnable action, int badge) {}

	/** Tabs along the top: the mod menu itself, then quick ways into the other Stellar screens, search and close. */
	private void drawTopBar(GuiGraphicsExtractor g, int mx, int my, int px, int py, int pw) {
		int y = py + 7;
		int x = px + 8;
		String label = "MOD MENU";
		int tw = font.width(label) + 28;
		boolean onGrid = settingsFor == null && openGroup == null;
		float a = Ui.approach("menu.tab.mods", Ui.inside(mx, my, x, y, tw, 20), 140f);
		Theme.rounded(g, x - 1, y - 1, tw + 2, 22, 4, Theme.withAlpha(Theme.SECONDARY, 0x30 + Math.round(a * 0x30)));
		Theme.rounded(g, x, y, tw, 20, 3, Theme.mix(Theme.PRIMARY, Theme.PRIMARY_HOVER, a));
		g.fill(x + 2, y, x + tw - 2, y + 1, 0x40FFFFFF);
		icon(g, ICON_GRID, x + 8, y + 7, 0xFFFFFFFF, 1);
		g.text(font, label, x + 20, y + 6, 0xFFFFFFFF, true);
		hits.add(new Hit(x, y, tw, 20, () -> {
			settingsFor = null;
			openGroup = null;
			binding = false;
			if (onGrid) section = ALL;
			scroll = 0;
		}));
		x += tw + 5;

		int closeX = px + pw - 8 - 20;
		List<Tab> tabs = new ArrayList<>();
		tabs.add(new Tab("hud", "Edit HUD", ICON_LAYOUT, () -> minecraft.gui.setScreen(new HudEditorScreen(this, null)), 0));
		tabs.add(new Tab("friends", "Friends", ICON_CHAT, () -> minecraft.gui.setScreen(new SocialScreen(this)),
			SocialClient.incoming.size() + SocialClient.partyInvites.size()));
		tabs.add(new Tab("store", "Store", ICON_SHIRT, () -> minecraft.gui.setScreen(new ShopScreen(this)), 0));
		tabs.add(new Tab("wardrobe", "Wardrobe", ICON_SHIRT, () -> minecraft.gui.setScreen(new WardrobeScreen(this)), 0));
		tabs.add(new Tab("profiles", "Profiles", ICON_PERSON, () -> minecraft.gui.setScreen(new ProfilesScreen(this)), 0));
		tabs.add(new Tab("keybinds", "Keybinds", ICON_KEYS, () -> minecraft.gui.setScreen(new com.stellarclient.movement.KeybindsScreen(this)), 0));
		if (com.stellarclient.data.Links.hasDiscord()) {
			tabs.add(new Tab("discord", "Our Discord", ICON_DISCORD, () -> com.stellarclient.data.Links.openDiscord(this), 0));
		}
		// Leave room for the search box; drop tabs from the end on narrow windows.
		int searchMin = settingsFor == null ? 90 : 0;
		int fit = Math.max(0, (closeX - 6 - searchMin - x) / 24);
		for (int i = 0; i < Math.min(fit, tabs.size()); i++) {
			Tab tab = tabs.get(i);
			boolean over = Ui.inside(mx, my, x, y, 20, 20);
			float h = Ui.approach("menu.tab." + tab.id(), over, 140f);
			Theme.rounded(g, x, y, 20, 20, 3, Theme.mix(0x26FFFFFF, Theme.withAlpha(Theme.LAVENDER, 0xB0), h));
			Theme.rounded(g, x + 1, y + 1, 18, 18, 2, Theme.mix(0xF0101019, 0xF01C1A30, h));
			int iw = tab.icon()[0].length();
			int color = tab.id().equals("discord") ? 0xFF8891F7 : Theme.mix(0xFFC8C8D4, 0xFFFFFFFF, h);
			icon(g, tab.icon(), x + (20 - iw) / 2, y + (20 - tab.icon().length) / 2, color, 1);
			if (tab.badge() > 0) {
				g.fill(x + 14, y + 2, x + 18, y + 6, Theme.BAD);
			}
			if (over) tooltip = new String[] {tab.tip(), Integer.toString(x + 10), Integer.toString(y + 24)};
			hits.add(new Hit(x, y, 20, 20, tab.action()));
			x += 24;
		}

		// Search box (always focused: just start typing).
		if (settingsFor == null) {
			int sw = Math.min(160, closeX - 6 - x);
			int sx = closeX - 6 - sw;
			Theme.rounded(g, sx, y, sw, 20, 3, query.isEmpty() ? 0xC0101019 : 0xE0141428);
			g.outline(sx, y, sw, 20, query.isEmpty() ? 0x1FFFFFFF : Theme.withAlpha(Theme.PRIMARY, 0xA0));
			icon(g, ICON_SEARCH, sx + 6, y + 7, query.isEmpty() ? Theme.TEXT_FAINT : Theme.LAVENDER, 1);
			boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
			if (query.isEmpty()) {
				g.text(font, "Search", sx + 18, y + 6, Theme.TEXT_FAINT, false);
			} else {
				String shown = query;
				while (font.width(shown) > sw - 26 && shown.length() > 1) shown = shown.substring(1);
				g.text(font, shown + (caret ? "_" : ""), sx + 18, y + 6, Theme.TEXT, false);
			}
		}

		// Close.
		boolean overClose = Ui.inside(mx, my, closeX, y, 20, 20);
		float c = Ui.approach("menu.close", overClose, 140f);
		Theme.rounded(g, closeX, y, 20, 20, 3, Theme.mix(0x80F87171, 0xFFF87171, c));
		Theme.rounded(g, closeX + 1, y + 1, 18, 18, 2, Theme.mix(0xF0180C12, 0xF0461620, c));
		icon(g, ICON_CLOSE, closeX + 7, y + 7, Theme.mix(0xFFF87171, 0xFFFFFFFF, c), 1);
		hits.add(new Hit(closeX, y, 20, 20, this::onClose));
	}

	/** A pill in the category row. Returns the x after it. */
	private int chip(GuiGraphicsExtractor g, int mx, int my, String id, String label, int x, int y, boolean selected, Runnable action) {
		int w = font.width(label) + 14;
		boolean over = Ui.inside(mx, my, x, y, w, 16);
		float h = Ui.approach("menu.chip." + id, over, 120f);
		if (selected) {
			Theme.rounded(g, x, y, w, 16, 3, Theme.mix(Theme.PRIMARY, Theme.PRIMARY_HOVER, h));
			g.fill(x + 2, y, x + w - 2, y + 1, 0x40FFFFFF);
		} else {
			Theme.rounded(g, x, y, w, 16, 3, Theme.mix(0xC0181826, 0xE0262638, h));
		}
		g.text(font, label, x + 7, y + 4, selected ? 0xFFFFFFFF : Theme.mix(Theme.TEXT_DIM, Theme.TEXT, h), selected);
		hits.add(new Hit(x, y, w, 16, action));
		return x + w + 4;
	}

	private int chipWidth(String label) {
		return font.width(label) + 18;
	}

	// ---------- grid ----------

	private void drawGrid(GuiGraphicsExtractor g, int mx, int my, int cx, int py, int cw, int ph) {
		int rowY = py;
		if (openGroup != null) {
			int x = chip(g, mx, my, "back", "‹ Back", cx, rowY, false, () -> {
				openGroup = null;
				scroll = 0;
			});
			g.text(font, openGroup.name(), x + 4, rowY + 4, Theme.TEXT, true);
			String count = openGroup.enabledCount() + " of " + openGroup.members().size() + " on";
			g.text(font, count, cx + cw - font.width(count), rowY + 4, Theme.TEXT_FAINT, false);
		} else if (!query.isEmpty()) {
			String label = "Results for \"" + Ui.ellipsize(font, query, cw / 2) + "\"";
			g.text(font, label, cx + 2, rowY + 4, Theme.TEXT, true);
			String clear = "Clear ✕";
			chip(g, mx, my, "clear", clear, cx + cw - chipWidth(clear) + 4, rowY, false, () -> {
				query = "";
				scroll = 0;
			});
		} else {
			// All, Favorites and each section, with "Show all" at the far right when modules are tucked away.
			List<String[]> chips = new ArrayList<>();
			chips.add(new String[] {ALL, "All"});
			chips.add(new String[] {FAVORITES, "★ Favorites"});
			for (ModuleGroups.Section sec : ModuleGroups.SECTIONS) {
				if (!entries(sec.id(), "", false).isEmpty()) chips.add(new String[] {sec.id(), sec.name()});
			}
			int hidden = hiddenCount();
			String more = !section.equals(FAVORITES) && hidden > 0 ? (StellarConfig.menuShowAll ? "Fewer" : "+" + hidden) : null;
			int total = more == null ? 0 : chipWidth(more) + 6;
			for (String[] c : chips) total += chipWidth(c[1]);
			if (total > cw) {
				// Tight: shorten the long labels rather than dropping chips.
				chips.get(1)[1] = "★";
				for (String[] c : chips) if (c[1].equals("Social & more")) c[1] = "More";
			}
			int x = cx;
			for (String[] c : chips) {
				String id = c[0];
				if (x + chipWidth(c[1]) - 4 > cx + cw - (more == null ? 0 : chipWidth(more) + 2)) break;
				x = chip(g, mx, my, "s_" + id, c[1], x, rowY, section.equals(id), () -> {
					section = id;
					scroll = 0;
				});
			}
			if (more != null) {
				chip(g, mx, my, "more", more, cx + cw - chipWidth(more) + 4, rowY, StellarConfig.menuShowAll, () -> {
					StellarConfig.menuShowAll = !StellarConfig.menuShowAll;
					scroll = 0;
				});
			}
		}

		int gy = py + 24;
		int gh = py + ph - 6 - gy;
		int cols = cw >= 470 ? 4 : cw >= 300 ? 3 : 2;
		int cardW = (cw - GAP * (cols - 1)) / cols;
		String key = section + "|" + (openGroup == null ? "" : openGroup.id()) + "|" + query.isEmpty();
		if (!key.equals(gridKey)) {
			gridKey = key;
			gridShownAt = System.currentTimeMillis();
			scrollGoal = -1;
		}

		// "All" is split into one block per category, each under its own heading; other views are one block.
		List<ModuleGroups.Section> heads = new ArrayList<>();
		List<List<Entry>> blocks = new ArrayList<>();
		if (section.equals(ALL) && query.isEmpty() && openGroup == null) {
			java.util.Set<ModuleGroups.Group> seen = new java.util.HashSet<>();
			for (ModuleGroups.Section sec : ModuleGroups.SECTIONS) {
				List<Entry> block = new ArrayList<>();
				for (Entry e : entries(sec.id(), "", true)) if (e.group() == null || seen.add(e.group())) block.add(e);
				if (block.isEmpty()) continue;
				heads.add(sec);
				blocks.add(block);
			}
		} else {
			heads.add(null);
			blocks.add(entries(section, query, true));
		}

		int contentH = 0;
		int count = 0;
		for (int b = 0; b < blocks.size(); b++) {
			if (heads.get(b) != null) contentH += HEAD_H;
			contentH += (blocks.get(b).size() + cols - 1) / cols * (CARD_H + GAP);
			count += blocks.get(b).size();
		}
		maxScroll = Math.max(0, contentH - GAP - gh);
		if (scrollGoal >= 0) {
			// Arrow clicks glide to their target instead of jumping.
			scrollGoal = Math.max(0, Math.min(maxScroll, scrollGoal));
			scroll += (scrollGoal - scroll) * (Ui.animations() ? 0.3 : 1.0);
			if (Math.abs(scrollGoal - scroll) < 0.5) {
				scroll = scrollGoal;
				scrollGoal = -1;
			}
		}
		scroll = Math.max(0, Math.min(maxScroll, scroll));

		if (count == 0) {
			String msg = section.equals(FAVORITES) && query.isEmpty() ? "Tap the ★ on a module to add it here." : "No modules match your search.";
			g.centeredText(font, msg, cx + cw / 2, gy + gh / 2 - 4, Theme.TEXT_FAINT);
			return;
		}

		g.enableScissor(cx - 2, gy, cx + cw + 2, gy + gh);
		int top = gy - (int) scroll;
		int index = 0;
		for (int b = 0; b < blocks.size(); b++) {
			ModuleGroups.Section head = heads.get(b);
			List<Entry> block = blocks.get(b);
			if (head != null) {
				if (top + HEAD_H > gy && top < gy + gh) drawCategoryHeading(g, mx, my, head, block, cx, top, cw, gy, gy + gh);
				top += HEAD_H;
			}
			for (int i = 0; i < block.size(); i++, index++) {
				int x = cx + (i % cols) * (cardW + GAP);
				int y = top + (i / cols) * (CARD_H + GAP);
				if (y + CARD_H < gy || y > gy + gh) continue;
				// Cards rise into place one after another when the page changes.
				if (Ui.animations()) {
					float t = (System.currentTimeMillis() - gridShownAt - Math.min(index, 12) * 22) / 220f;
					y += Math.round((1 - Ui.ease(t)) * 8);
				}
				Entry e = block.get(i);
				if (e.group() != null) drawGroupCard(g, mx, my, e.group(), x, y, cardW, gy, gh);
				else drawCard(g, mx, my, e.module(), x, y, cardW, gy, gh);
			}
			top += (block.size() + cols - 1) / cols * (CARD_H + GAP);
		}
		g.disableScissor();

		if (maxScroll > 0) {
			int thumbH = Math.max(16, gh * gh / (gh + maxScroll));
			int thumbY = gy + (int) ((gh - thumbH) * (scroll / maxScroll));
			g.fill(cx + cw + 3, thumbY, cx + cw + 5, thumbY + thumbH, 0x40FFFFFF);
			// Arrows above and below the cards: each click moves one row, to find more modules.
			if (scroll > 0.5) scrollArrow(g, mx, my, cx, gy, cw, true);
			if (scroll < maxScroll - 0.5) scrollArrow(g, mx, my, cx, gy + gh, cw, false);
		}
	}

	/** A category's heading in "All": its name (click to open just that category), a rule and how many modules. */
	private void drawCategoryHeading(GuiGraphicsExtractor g, int mx, int my, ModuleGroups.Section sec, List<Entry> block, int x, int y, int w, int clipTop, int clipBottom) {
		int modules = 0;
		for (Entry e : block) modules += e.group() != null ? e.group().members().size() : 1;
		String label = sec.name();
		String more = "See all ›";
		int labelW = font.width(label);
		boolean over = my >= clipTop && my < clipBottom && Ui.inside(mx, my, x, y + 1, labelW + 14 + font.width(more), 14);
		float h = Ui.approach("menu.head." + sec.id(), over, 120f);
		Theme.rounded(g, x, y + 4, 2, 9, 1, Theme.mix(Theme.PRIMARY, Theme.LAVENDER, h));
		g.text(font, label, x + 6, y + 5, Theme.mix(Theme.TEXT, 0xFFFFFFFF, h), true);
		int after = x + 6 + labelW + 6;
		if (h > 0.05f) g.text(font, more, after, y + 5, Theme.withAlpha(Theme.LAVENDER, (int) (0xFF * h)), false);
		String n = modules + (modules == 1 ? " module" : " modules");
		int nx = x + w - font.width(n);
		g.text(font, n, nx, y + 5, Theme.TEXT_FAINT, false);
		int lineFrom = after + (h > 0.05f ? font.width(more) + 6 : 0);
		if (nx - 6 > lineFrom) g.fill(lineFrom, y + 9, nx - 6, y + 10, 0x14FFFFFF);
		addRowHit(x, y + 1, labelW + 14 + font.width(more), 14, clipTop, clipBottom, () -> {
			section = sec.id();
			scroll = 0;
		});
	}

	/** A round arrow button on the top or bottom edge of the cards, over a fade so it reads clearly. */
	private void scrollArrow(GuiGraphicsExtractor g, int mx, int my, int cx, int edgeY, int cw, boolean up) {
		int fade = 16;
		if (up) g.fillGradient(cx - 2, edgeY, cx + cw + 2, edgeY + fade, 0xF00C0C15, 0);
		else g.fillGradient(cx - 2, edgeY - fade, cx + cw + 2, edgeY, 0, 0xF00C0C15);
		int w = 34;
		int h = 13;
		int x = cx + (cw - w) / 2;
		int y = up ? edgeY + 1 : edgeY - h - 1;
		boolean over = Ui.inside(mx, my, x, y, w, h);
		float t = Ui.approach("menu.arrow." + up, over, 120f);
		Theme.rounded(g, x, y, w, h, 3, Theme.mix(Theme.withAlpha(Theme.LAVENDER, 0x70), Theme.LAVENDER, t));
		Theme.rounded(g, x + 1, y + 1, w - 2, h - 2, 2, Theme.mix(0xF01A1A2C, Theme.PRIMARY, t));
		icon(g, up ? ICON_CHEVRON_UP : ICON_CHEVRON_DOWN, x + (w - 7) / 2, y + (h - 4) / 2, 0xFFF2F0FF, 1);
		hits.add(new Hit(x, y, w, h, () -> scrollRow(up ? -1 : 1)));
		if (over) tooltip = new String[] {up ? "Scroll up" : "More modules", String.valueOf(x + w / 2), String.valueOf(up ? y + h + 3 : y - 15)};
	}

	/** Moves the cards one row up or down, smoothly. */
	private void scrollRow(int dir) {
		double from = scrollGoal >= 0 ? scrollGoal : scroll;
		scrollGoal = Math.max(0, Math.min(maxScroll, from + dir * (CARD_H + GAP)));
	}

	/** Card frame shared by modules and groups. */
	private void cardFrame(GuiGraphicsExtractor g, int x, int y, int w, float hover, boolean lit) {
		Theme.rounded(g, x, y, w, CARD_H, 3, Theme.mix(0x1CFFFFFF, Theme.withAlpha(Theme.LAVENDER, 0x90), hover));
		Theme.rounded(g, x + 1, y + 1, w - 2, CARD_H - 2, 2, Theme.mix(0xF0121220, 0xF01A1A2C, hover));
		if (lit) g.fillGradient(x + 1, y + 1, x + w - 1, y + 30, Theme.withAlpha(Theme.PRIMARY, 0x18), 0);
	}

	/** The middle of a card: the module's icon, or its description while hovered. */
	private void cardMiddle(GuiGraphicsExtractor g, String[] icon, String description, int x, int y, int w, float hover, boolean lit, int descColor) {
		int top = y + 19;
		int h = CARD_H - 19 - 25;
		if (hover > 0.6f) {
			List<String> lines = wrap(description, w - 14, Math.max(1, h / 9));
			int ly = top + (h - lines.size() * 9) / 2;
			for (String line : lines) {
				g.text(font, line, x + (w - font.width(line)) / 2, ly, descColor, false);
				ly += 9;
			}
			return;
		}
		int scale = h >= 24 ? 3 : 2;
		int iw = icon[0].length() * scale;
		int ih = icon.length * scale;
		int ix = x + (w - iw) / 2;
		int iy = top + (h - ih) / 2;
		if (lit) Ui.glow(g, x + w / 2, iy + ih / 2, iw, ih / 2 + 4, Theme.PRIMARY, 0x40);
		icon(g, icon, ix, iy, lit ? 0xFFF2F0FF : 0xFF6E6E80, scale);
	}

	private void drawCard(GuiGraphicsExtractor g, int mx, int my, Module m, int x, int y, int w, int clipTop, int clipH) {
		boolean visibleArea = my >= clipTop && my < clipTop + clipH;
		boolean hover = visibleArea && Ui.inside(mx, my, x, y, w, CARD_H);
		float h = Ui.approach(m, hover, 140f);
		float on = Ui.approach(m.name() + "#on", m.enabled, 180f);
		boolean lit = !m.hasToggle() || m.enabled;
		cardFrame(g, x, y, w, h, lit);

		g.text(font, Ui.ellipsize(font, m.name(), w - 30), x + 7, y + 7, lit ? Theme.TEXT : Theme.TEXT_DIM, lit);

		// Favorite (top right).
		int starX = x + w - 18;
		int starY = y + 4;
		boolean starHover = visibleArea && Ui.inside(mx, my, starX, starY, 13, 13);
		Theme.rounded(g, starX, starY, 13, 13, 2, starHover ? 0x40FFFFFF : 0x1CFFFFFF);
		g.text(font, "★", starX + 3, starY + 3, m.favorite ? Theme.WARN : (starHover ? Theme.TEXT : 0xFF5A5A6A), false);

		String blocked = com.stellarclient.data.ServerRules.blockedNote(m);
		cardMiddle(g, iconFor(m), blocked != null ? blocked : m.description(), x, y, w, h, lit, blocked != null ? 0xFFFACC15 : Theme.TEXT_DIM);

		// Settings gear and the big on/off button along the bottom.
		int by = y + CARD_H - 21;
		int gearX = x + 6;
		boolean gearHover = visibleArea && Ui.inside(mx, my, gearX, by, 16, 16);
		Theme.rounded(g, gearX, by, 16, 16, 2, gearHover ? 0x40FFFFFF : 0x1CFFFFFF);
		icon(g, ICON_GEAR, gearX + 4, by + 4, gearHover ? Theme.TEXT : Theme.TEXT_DIM, 1);
		int bx = gearX + 20;
		int bw = x + w - 6 - bx;
		boolean btnHover = visibleArea && Ui.inside(mx, my, bx, by, bw, 16);
		String label;
		int textColor;
		if (!m.hasToggle()) {
			Theme.rounded(g, bx, by, bw, 16, 2, Theme.mix(Theme.withAlpha(Theme.PRIMARY, 0xC0), Theme.PRIMARY_HOVER, btnHover ? 1f : 0f));
			label = "Open";
			textColor = 0xFFFFFFFF;
		} else {
			int offColor = btnHover ? 0xFF2C2C3E : 0xFF20202E;
			int onColor = btnHover ? 0xFF6BE89A : Theme.GOOD;
			Theme.rounded(g, bx, by, bw, 16, 2, Theme.mix(offColor, onColor, on));
			label = m.enabled ? "Enabled" : "Disabled";
			textColor = Theme.mix(0xFF9A9AAA, 0xFF0B2A16, on);
		}
		g.text(font, label, bx + (bw - font.width(label)) / 2, by + 4, textColor, false);

		if (!visibleArea) return;
		// Order matters: later hits win, so the star, gear and button sit on top of the card.
		Runnable open = () -> {
			Screen own = m.screen(this);
			if (own != null) {
				minecraft.gui.setScreen(own);
				return;
			}
			settingsFor = m;
			scroll = 0;
		};
		hits.add(new Hit(Math.max(x, 0), Math.max(y, clipTop), w, Math.min(y + CARD_H, clipTop + clipH) - Math.max(y, clipTop), m.hasToggle() ? () -> {
			settingsFor = m;
			scroll = 0;
		} : open));
		hits.add(new Hit(starX, starY, 13, 13, () -> m.favorite = !m.favorite));
		hits.add(new Hit(gearX, by, 16, 16, () -> {
			settingsFor = m;
			scroll = 0;
		}));
		hits.add(new Hit(bx, by, bw, 16, m.hasToggle() ? m::toggle : open));
	}

	/** A card standing for several modules: shows how many are on, and opens to list them. */
	private void drawGroupCard(GuiGraphicsExtractor g, int mx, int my, ModuleGroups.Group group, int x, int y, int w, int clipTop, int clipH) {
		boolean visibleArea = my >= clipTop && my < clipTop + clipH;
		boolean hover = visibleArea && Ui.inside(mx, my, x, y, w, CARD_H);
		float h = Ui.approach(group, hover, 140f);
		long on = group.enabledCount();
		int total = group.members().size();
		// A second card edge peeking out behind, so it reads as a stack.
		Theme.rounded(g, x + 3, y - 2, w - 6, 4, 2, 0x50FFFFFF);
		cardFrame(g, x, y, w, h, on > 0);
		g.text(font, Ui.ellipsize(font, group.name(), w - 14), x + 7, y + 7, on > 0 ? Theme.TEXT : Theme.TEXT_DIM, on > 0);
		String[] icon = group.members().isEmpty() ? ICON_GRID : iconFor(group.members().get(0));
		cardMiddle(g, icon, group.description(), x, y, w, h, on > 0, Theme.TEXT_DIM);
		int by = y + CARD_H - 21;
		int bx = x + 6;
		int bw = w - 12;
		boolean btnHover = visibleArea && Ui.inside(mx, my, bx, by, bw, 16);
		Theme.rounded(g, bx, by, bw, 16, 2, btnHover ? 0xFF2C2C3E : 0xFF20202E);
		String label = "Open  ·  " + on + "/" + total + " on";
		g.text(font, label, bx + (bw - font.width(label)) / 2, by + 4, on > 0 ? Theme.LAVENDER : 0xFF9A9AAA, false);
		if (!visibleArea) return;
		hits.add(new Hit(Math.max(x, 0), Math.max(y, clipTop), w, Math.min(y + CARD_H, clipTop + clipH) - Math.max(y, clipTop), () -> {
			openGroup = group;
			scroll = 0;
		}));
	}

	private List<String> wrap(String text, int w, int maxLines) {
		List<String> lines = new ArrayList<>();
		String cur = "";
		String[] words = text.split(" ");
		for (int i = 0; i < words.length; i++) {
			String next = cur.isEmpty() ? words[i] : cur + " " + words[i];
			if (font.width(next) <= w || cur.isEmpty()) {
				cur = next;
				continue;
			}
			if (lines.size() == maxLines - 1) {
				StringBuilder rest = new StringBuilder(cur);
				for (int j = i; j < words.length; j++) rest.append(' ').append(words[j]);
				lines.add(Ui.ellipsize(font, rest.toString(), w));
				return lines;
			}
			lines.add(cur);
			cur = words[i];
		}
		if (!cur.isEmpty()) lines.add(Ui.ellipsize(font, cur, w));
		return lines;
	}

	// ---------- icons ----------

	private static final String[] ICON_GRID = {"###.###", "###.###", "###.###", ".......", "###.###", "###.###", "###.###"};
	private static final String[] ICON_GEAR = {"#.###.#", ".#####.", "##...##", "##...##", "##...##", ".#####.", "#.###.#"};
	private static final String[] ICON_LAYOUT = {"###.###", "#.#.#.#", "###.###", ".......", "#######", "#.....#", "#######"};
	private static final String[] ICON_CHAT = {"#######", "#.....#", "#.###.#", "#.....#", "#######", ".##....", "#......"};
	private static final String[] ICON_SHIRT = {"##...##", "#######", "#######", ".#####.", ".#####.", ".#####.", ".#####."};
	private static final String[] ICON_PERSON = {"..###..", "..###..", "..###..", ".......", ".#####.", "#######", "#######"};
	private static final String[] ICON_KEYS = {"..###..", "..#.#..", "..###..", ".......", "###.###", "#.#.#.#", "###.###"};
	private static final String[] ICON_DISCORD = {".##...##.", "#########", "##.###.##", "##.###.##", "#########", ".##...##."};
	private static final String[] ICON_SEARCH = {".###...", "#...#..", "#...#..", "#...#..", ".###...", "....##.", ".....##"};
	private static final String[] ICON_CLOSE = {"#.....#", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#.....#"};
	private static final String[] ICON_MONITOR = {"#######", "#.....#", "#.....#", "#.....#", "#######", "..###..", ".#####."};
	private static final String[] ICON_SWORD = {"......#", ".....#.", "#...#..", ".#.#...", "..#....", ".#.#...", "#......"};
	private static final String[] ICON_EYE = {".......", "..###..", ".#...#.", "#..#..#", ".#...#.", "..###..", "......."};
	private static final String[] ICON_BOLT = {"...##..", "..##...", ".##....", "#####..", "...##..", "..##...", ".##...."};
	private static final String[] ICON_TARGET = {"..###..", ".#...#.", "#..#..#", "#.###.#", "#..#..#", ".#...#.", "..###.."};
	private static final String[] ICON_ARROW = {"...#...", "..###..", ".#.#.#.", "...#...", "...#...", "...#...", "...#..."};
	private static final String[] ICON_CHEST = {"#######", "#.....#", "###.###", "#..#..#", "#.....#", "#.....#", "#######"};
	private static final String[] ICON_GLOBE = {"..###..", ".#.#.#.", "#..#..#", "#######", "#..#..#", ".#.#.#.", "..###.."};
	private static final String[] ICON_PEOPLE = {".#...#.", "###.###", ".#...#.", ".......", "###.###", "#######", "#######"};
	private static final String[] ICON_PLAY = {".#.....", ".##....", ".###...", ".####..", ".###...", ".##....", ".#....."};
	private static final String[] ICON_BARS = {"......#", "....#.#", "....#.#", "..#.#.#", "..#.#.#", "#.#.#.#", "#######"};
	private static final String[] ICON_CROSSHAIR = {"...#...", "...#...", ".......", "##.#.##", ".......", "...#...", "...#..."};
	private static final String[] ICON_PIN = {"..###..", ".#####.", ".##.##.", ".#####.", "..###..", "...#...", "...#..."};
	private static final String[] ICON_CLOCK = {"..###..", ".#.#.#.", "#..#..#", "#..##.#", "#.....#", ".#...#.", "..###.."};
	private static final String[] ICON_SUN = {"#..#..#", ".#...#.", "..###..", "####.##", "..###..", ".#...#.", "#..#..#"};
	private static final String[] ICON_HEART = {".##.##.", "#######", "#######", "#######", ".#####.", "..###..", "...#..."};

	/** A picture for the card: from what the module is about, else from its category. */
	private static String[] iconFor(Module m) {
		String id = m.id();
		if (id.contains("crosshair")) return ICON_CROSSHAIR;
		if (id.contains("zoom")) return ICON_SEARCH;
		if (id.contains("keystroke") || id.contains("keybind") || id.contains("cps")) return ICON_KEYS;
		if (id.contains("armor") || id.contains("cosmetic") || id.contains("wardrobe")) return ICON_SHIRT;
		if (id.contains("map") || id.contains("waypoint") || id.contains("coord") || id.contains("biome") || id.contains("direction")) return ICON_PIN;
		if (id.contains("clock") || id.contains("time") || id.contains("timer") || id.contains("session")) return ICON_CLOCK;
		if (id.contains("speed")) return ICON_ARROW;
		if (id.contains("bright") || id.contains("fullbright") || id.contains("fog") || id.contains("weather")) return ICON_SUN;
		if (id.contains("health") || id.contains("hit") || id.contains("kill")) return ICON_HEART;
		if (id.contains("fps") || id.contains("ping") || id.contains("stat")) return ICON_BARS;
		if (id.contains("chat")) return ICON_CHAT;
		if (id.contains("sprint") || id.contains("sneak")) return ICON_ARROW;
		return switch (m.category()) {
			case HUD -> ICON_MONITOR;
			case PVP -> ICON_SWORD;
			case PRACTICE -> ICON_TARGET;
			case PERFORMANCE -> ICON_BOLT;
			case VISUALS, ACCESSIBILITY -> ICON_EYE;
			case MOVEMENT -> ICON_ARROW;
			case INVENTORY -> ICON_CHEST;
			case CHAT -> ICON_CHAT;
			case WORLD -> ICON_GLOBE;
			case MULTIPLAYER -> ICON_PEOPLE;
			case COSMETICS -> ICON_SHIRT;
			case RECORDING -> ICON_PLAY;
			case STATISTICS -> ICON_BARS;
			case PROFILES -> ICON_PERSON;
			case SETTINGS -> ICON_GEAR;
		};
	}

	private static void icon(GuiGraphicsExtractor g, String[] rows, int x, int y, int color, int scale) {
		for (int r = 0; r < rows.length; r++) {
			String row = rows[r];
			for (int c = 0; c < row.length(); c++) {
				if (row.charAt(c) == '#') g.fill(x + c * scale, y + r * scale, x + (c + 1) * scale, y + (r + 1) * scale, color);
			}
		}
	}

	private void drawSettings(GuiGraphicsExtractor g, int mx, int my, int cx, int py, int cw, int ph) {
		Module m = settingsFor;
		scrollGoal = -1;
		boolean backHover = Ui.inside(mx, my, cx - 2, py + 9, 40, 14);
		g.text(font, "‹ Back", cx, py + 12, backHover ? Theme.TEXT : Theme.TEXT_DIM, false);
		hits.add(new Hit(cx - 2, py + 9, 40, 14, () -> {
			settingsFor = null;
			binding = false;
			scroll = 0;
		}));

		int titleX = cx + 46;
		g.text(font, m.name(), titleX, py + 12, Theme.TEXT, true);
		String blockedHere = com.stellarclient.data.ServerRules.blockedNote(m);
		g.text(font, Ui.ellipsize(font, blockedHere != null ? blockedHere : m.description(), cw - 46), cx, py + 28, blockedHere != null ? 0xFFFACC15 : Theme.TEXT_FAINT, false);

		// Scrolling area between the header and the bottom buttons.
		int areaTop = py + 42;
		int areaBottom = py + ph - 32;
		int areaH = areaBottom - areaTop;
		int controlRight = cx + cw;

		int previewH = m.previewHeight();
		int contentH = (previewH > 0 ? previewH + 6 : 0) + ROW_H * ((m.hasToggle() ? 2 : 1) + m.settings().size());
		maxScroll = Math.max(0, contentH - areaH);
		scroll = Math.max(0, Math.min(maxScroll, scroll));

		g.enableScissor(cx - 2, areaTop, cx + cw + 2, areaBottom);
		int y = areaTop - (int) scroll;

		if (previewH > 0) {
			Theme.rounded(g, cx, y, cw, previewH, 2, 0xFF0B0B14);
			m.drawPreview(g, minecraft, cx + 1, y + 1, cw - 2, previewH - 2);
			y += previewH + 6;
		}

		// Enabled row.
		if (m.hasToggle()) {
			drawRowLabel(g, cx, y, "Enabled");
			Ui.toggle(g, controlRight - Ui.TOGGLE_W, y + 5, m.name() + "#on", m.enabled);
			addRowHit(cx, y, cw, ROW_H, areaTop, areaBottom, m::toggle);
			y += ROW_H;
		}

		// Keybind row: the key (click, then press a key or mouse button; Backspace clears, Esc cancels),
		// how it acts (Hold / Toggle), and a warning when something else uses the same key.
		Keybind bind = m.bind();
		drawRowLabel(g, cx, y, "Keybind");
		String keyText = binding ? "Press a key…" : bind.label();
		java.util.List<String> clash = binding ? java.util.List.of() : Keybinds.conflicts(minecraft, bind.mapping);
		int kw = Math.max(50, font.width(keyText) + 12);
		int kx = controlRight - kw;
		boolean keyHover = Ui.inside(mx, my, kx, y + 3, kw, 14);
		Theme.rounded(g, kx, y + 3, kw, 14, 2, binding ? Theme.withAlpha(Theme.PRIMARY, 0x66) : keyHover ? 0x33FFFFFF : 0x1AFFFFFF);
		if (!clash.isEmpty()) g.outline(kx, y + 3, kw, 14, 0xFFF87171);
		g.centeredText(font, keyText, kx + kw / 2, y + 6, binding ? Theme.TEXT : clash.isEmpty() ? Theme.TEXT_DIM : 0xFFF87171);
		addRowHit(kx, y + 3, kw, 14, areaTop, areaBottom, () -> binding = !binding);
		int chipsLeft = kx;
		if (bind.modes().size() > 1) {
			for (int i = bind.modes().size() - 1; i >= 0; i--) {
				Keybind.Mode mode = bind.modes().get(i);
				int chipW = font.width(mode.label) + 10;
				chipsLeft -= chipW + 3;
				int chipX = chipsLeft;
				boolean on = bind.is(mode);
				boolean chipHover = Ui.inside(mx, my, chipX, y + 3, chipW, 14);
				Theme.rounded(g, chipX, y + 3, chipW, 14, 2, on ? Theme.withAlpha(Theme.PRIMARY, 0xCC) : chipHover ? 0x33FFFFFF : 0x14FFFFFF);
				g.centeredText(font, mode.label, chipX + chipW / 2, y + 6, on ? Theme.TEXT : Theme.TEXT_FAINT);
				addRowHit(chipX, y + 3, chipW, 14, areaTop, areaBottom, () -> bind.setMode(mode));
			}
		}
		int hintX = cx + font.width("Keybind") + 8;
		String hint = binding ? "Backspace clears · Esc cancels"
			: !clash.isEmpty() ? "Also: " + clash.getFirst() + (clash.size() > 1 ? " +" + (clash.size() - 1) : "")
			: bind.unbound() ? "" : bind.hint();
		g.text(font, Ui.ellipsize(font, hint, Math.max(0, chipsLeft - hintX - 6)), hintX, y + 6, clash.isEmpty() ? Theme.TEXT_FAINT : 0xFFF87171, false);
		y += ROW_H;

		for (Setting<?> setting : m.settings()) {
			drawRowLabel(g, cx, y, setting.name());
			if (setting instanceof BooleanSetting b) {
				Ui.toggle(g, controlRight - Ui.TOGGLE_W, y + 5, b, b.get());
				addRowHit(cx, y, cw, ROW_H, areaTop, areaBottom, b::toggle);
			} else if (setting instanceof NumberSetting n) {
				int sw = 110;
				int sx = controlRight - sw;
				int trackY = y + ROW_H / 2;
				g.fill(sx, trackY - 1, sx + sw, trackY + 1, 0x33FFFFFF);
				int fill = (int) Math.round(sw * n.fraction());
				g.fill(sx, trackY - 1, sx + fill, trackY + 1, Theme.PRIMARY);
				Theme.rounded(g, sx + fill - 2, trackY - 4, 5, 8, 2, Theme.TEXT);
				String value = n.format();
				g.text(font, value, sx - 8 - font.width(value), y + 6, Theme.TEXT_DIM, false);
				addRowHit(sx - 3, y, sw + 6, ROW_H, areaTop, areaBottom, () -> {
					dragging = n;
					dragX = sx;
					dragW = sw;
				});
			} else if (setting instanceof ModeSetting mode) {
				int mw = 0;
				for (String option : mode.options()) mw = Math.max(mw, font.width(option));
				mw += 28;
				int mx0 = controlRight - mw;
				Theme.rounded(g, mx0, y + 3, mw, 14, 2, 0x1AFFFFFF);
				g.text(font, "‹", mx0 + 4, y + 6, Theme.TEXT_FAINT, false);
				g.text(font, "›", mx0 + mw - 8, y + 6, Theme.TEXT_FAINT, false);
				g.centeredText(font, mode.get(), mx0 + mw / 2, y + 6, Theme.TEXT);
				addRowHit(mx0, y + 3, mw / 2, 14, areaTop, areaBottom, () -> mode.cycle(-1));
				addRowHit(mx0 + mw / 2, y + 3, mw - mw / 2, 14, areaTop, areaBottom, () -> mode.cycle(1));
			} else if (setting instanceof ColorSetting c) {
				int count = ColorSetting.PALETTE.length;
				int size = 9;
				int gap = 2;
				int sx = controlRight - count * (size + gap) + gap;
				for (int i = 0; i < count; i++) {
					int color = ColorSetting.PALETTE[i];
					int x = sx + i * (size + gap);
					if (c.get() == color) g.outline(x - 1, y + 5 - 1, size + 2, size + 2, Theme.TEXT);
					g.fill(x, y + 5, x + size, y + 5 + size, color);
					addRowHit(x, y + 4, size, size + 2, areaTop, areaBottom, () -> c.set(color));
				}
			}
			y += ROW_H;
		}
		g.disableScissor();

		if (maxScroll > 0) {
			int thumbH = Math.max(16, areaH * areaH / (areaH + maxScroll));
			int thumbY = areaTop + (int) ((areaH - thumbH) * (scroll / maxScroll));
			g.fill(cx + cw + 4, thumbY, cx + cw + 6, thumbY + thumbH, 0x40FFFFFF);
		}

		// Bottom buttons.
		int by = py + ph - 26;
		int resetW = font.width("Reset to default") + 16;
		boolean resetHover = Ui.inside(mx, my, cx, by, resetW, 18);
		Theme.rounded(g, cx, by, resetW, 18, 2, resetHover ? 0x33FFFFFF : 0x1AFFFFFF);
		g.centeredText(font, "Reset to default", cx + resetW / 2, by + 5, Theme.TEXT_DIM);
		hits.add(new Hit(cx, by, resetW, 18, m::resetToDefaults));

		if (m instanceof HudModule hud) {
			int ew = font.width("Edit position") + 16;
			int ex = controlRight - ew;
			boolean editHover = Ui.inside(mx, my, ex, by, ew, 18);
			Theme.rounded(g, ex, by, ew, 18, 2, editHover ? Theme.PRIMARY_HOVER : Theme.PRIMARY);
			g.centeredText(font, "Edit position", ex + ew / 2, by + 5, Theme.TEXT);
			hits.add(new Hit(ex, by, ew, 18, () -> minecraft.gui.setScreen(new HudEditorScreen(this, hud))));
		}
	}

	/** Adds a click target, clipped to the scrolling area so hidden rows can't be clicked. */
	private void addRowHit(int x, int y, int w, int h, int clipTop, int clipBottom, Runnable action) {
		int top = Math.max(y, clipTop);
		int bottom = Math.min(y + h, clipBottom);
		if (bottom > top) hits.add(new Hit(x, top, w, bottom - top, action));
	}

	private void drawRowLabel(GuiGraphicsExtractor g, int x, int y, String label) {
		g.text(font, label, x, y + 6, Theme.TEXT, false);
		g.fill(x, y + ROW_H - 1, x + panelW() - 20, y + ROW_H, 0x0DFFFFFF);
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		// Waiting for a key: a side or middle mouse button becomes the key; a left click cancels.
		if (binding && settingsFor != null) {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) settingsFor.bind().setKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			binding = false;
			StellarConfig.save();
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (hit.contains(event.x(), event.y())) {
				int before = switchedOn();
				hit.action().run();
				if (dragging != null) dragging.setFraction((event.x() - dragX) / dragW);
				int after = switchedOn();
				if (after != before) {
					StellarSounds.toggle(after > before);
					ClickFx.spawn(event.x(), event.y(), after > before ? 1.2f : 0.7f);
				} else {
					StellarSounds.click();
					ClickFx.spawn(event.x(), event.y(), 1f);
				}
				StellarConfig.save();
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging != null) {
			dragging.setFraction((event.x() - dragX) / dragW);
			return true;
		}
		return super.mouseDragged(event, dx, dy);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging != null) {
			dragging = null;
			StellarConfig.save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		scrollGoal = -1;
		scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * 18));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (binding && settingsFor != null) {
			if (event.key() == InputConstants.KEY_BACKSPACE || event.key() == InputConstants.KEY_DELETE) {
				settingsFor.bind().setKey(InputConstants.UNKNOWN);
			} else if (!event.isEscape()) {
				settingsFor.bind().setKey(InputConstants.getKey(event));
			}
			binding = false;
			StellarConfig.save();
			return true;
		}
		if (KeyMappingHelper.isActiveAndMatches(StellarClient.OPEN_MENU, event)) {
			onClose();
			return true;
		}
		if (event.isEscape() && settingsFor != null) {
			settingsFor = null;
			return true;
		}
		if (event.isEscape() && openGroup != null) {
			openGroup = null;
			scroll = 0;
			return true;
		}
		if (settingsFor == null && (event.key() == InputConstants.KEY_UP || event.key() == InputConstants.KEY_DOWN)) {
			scrollRow(event.key() == InputConstants.KEY_UP ? -1 : 1);
			return true;
		}
		if (event.key() == InputConstants.KEY_BACKSPACE && settingsFor == null && !query.isEmpty()) {
			query = Ui.ctrl(event) ? "" : query.substring(0, query.length() - 1);
			scroll = 0;
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (settingsFor == null && event.isAllowedChatCharacter() && query.length() < 32) {
			query += event.codepointAsString();
			scroll = 0;
			return true;
		}
		return super.charTyped(event);
	}

	@Override
	public void removed() {
		StellarConfig.save();
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
