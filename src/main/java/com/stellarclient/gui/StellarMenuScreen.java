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
	private static final Identifier LOGO = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/logo.png");
	private static final int LOGO_SIZE = 128;
	private static final int SIDEBAR = 104;
	private static final int CARD_H = 50;
	private static final int GAP = 6;
	private static final int ROW_H = 20;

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
	private double sidebarScroll;
	private int sidebarMaxScroll;
	private int listTop;
	private int listBottom;
	private int maxScroll;
	private final long openedAt = System.currentTimeMillis();
	private boolean opened;
	private int hoveredHit = -1;
	/** Where the selected sidebar section was drawn last frame, for the sliding highlight. */
	private int selectedY = Integer.MIN_VALUE;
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
		return Math.min(width - 24, 500);
	}

	private int panelH() {
		return Math.min(height - 24, 300);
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
		g.fill(px + SIDEBAR, py + 8, px + SIDEBAR + 1, py + ph - 8, 0x14FFFFFF);

		drawSidebar(g, mouseX, mouseY, px, py, ph);
		int cx = px + SIDEBAR + 10;
		int cw = pw - SIDEBAR - 20;
		if (settingsFor == null) {
			drawGrid(g, mouseX, mouseY, cx, py, cw, ph);
		} else {
			drawSettings(g, mouseX, mouseY, cx, py, cw, ph);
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

	private void drawSidebar(GuiGraphicsExtractor g, int mx, int my, int px, int py, int ph) {
		g.blit(RenderPipelines.GUI_TEXTURED, LOGO, px + 10, py + 10, 0, 0, 22, 22, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE, LOGO_SIZE);
		g.text(font, "Stellar", px + 37, py + 12, Theme.TEXT, true);
		g.text(font, "Client " + StellarClient.VERSION, px + 37, py + 22, Theme.TEXT_FAINT, false);

		// Section list, scrollable when there are more sections than room.
		listTop = py + 40;
		listBottom = py + ph - 32;
		g.enableScissor(px, listTop, px + SIDEBAR, listBottom);
		int y = listTop - (int) sidebarScroll;
		// The selection pill glides to the picked section instead of jumping.
		if (selectedY != Integer.MIN_VALUE && settingsFor == null && openGroup == null) {
			int sy = Math.round(Ui.approach("menu.sidebar", (float) selectedY, 220f));
			Theme.rounded(g, px + 6, sy, SIDEBAR - 12, 16, 2, Theme.withAlpha(Theme.PRIMARY, 0x3D));
			g.fill(px + 6, sy + 3, px + 8, sy + 13, Theme.LAVENDER);
		}
		selectedY = Integer.MIN_VALUE;
		y = sidebarItem(g, mx, my, px, y, ALL, "All modules", entries(ALL, "", false).size());
		y = sidebarItem(g, mx, my, px, y, FAVORITES, "★ Favorites", (int) Modules.all().stream().filter(m -> m.favorite).count());
		y += 4;
		for (ModuleGroups.Section sec : ModuleGroups.SECTIONS) {
			int count = entries(sec.id(), "", false).size();
			if (count > 0) y = sidebarItem(g, mx, my, px, y, sec.id(), sec.name(), count);
		}
		y += 4;
		g.fill(px + 12, y - 3, px + SIDEBAR - 12, y - 2, 0x14FFFFFF);
		int requests = SocialClient.incoming.size() + SocialClient.partyInvites.size();
		y = navItem(g, mx, my, px, y, SocialClient.online() ? "● Friends" : "Friends", requests > 0 ? Integer.toString(requests) : "",
			() -> minecraft.gui.setScreen(new SocialScreen(this)));
		y = navItem(g, mx, my, px, y, "Wardrobe", "", () -> minecraft.gui.setScreen(new WardrobeScreen(this)));
		y = navItem(g, mx, my, px, y, "Profiles", "", () -> minecraft.gui.setScreen(new ProfilesScreen(this)));
		y = navItem(g, mx, my, px, y, "Keybinds", "", () -> minecraft.gui.setScreen(new com.stellarclient.movement.KeybindsScreen(this)));
		if (com.stellarclient.data.Links.hasDiscord()) {
			int dy = y;
			y = navItem(g, mx, my, px, y, "Our Discord", "", () -> com.stellarclient.data.Links.openDiscord(this));
			g.fill(px + 8, dy + 4, px + 10, dy + 12, 0xFF5865F2);
		}
		g.disableScissor();
		int listH = listBottom - listTop;
		int contentH = y + (int) sidebarScroll - listTop;
		sidebarMaxScroll = Math.max(0, contentH - listH);
		sidebarScroll = Math.max(0, Math.min(sidebarMaxScroll, sidebarScroll));
		if (sidebarMaxScroll > 0) {
			// Fade hint that there's more below or above.
			if (sidebarScroll < sidebarMaxScroll) g.fillGradient(px + 4, listBottom - 10, px + SIDEBAR - 4, listBottom, 0, 0xEB0E0E18);
			if (sidebarScroll > 0) g.fillGradient(px + 4, listTop, px + SIDEBAR - 4, listTop + 10, 0xEB0E0E18, 0);
		}

		// "Edit HUD" button at the bottom of the sidebar.
		int bx = px + 8;
		int by = py + ph - 26;
		int bw = SIDEBAR - 16;
		boolean hover = Ui.inside(mx, my, bx, by, bw, 18);
		float bh = Ui.approach("menu.editHud", hover, 140f);
		Theme.rounded(g, bx, by, bw, 18, 2, Theme.mix(Theme.PRIMARY, Theme.PRIMARY_HOVER, bh));
		g.fill(bx + 2, by, bx + bw - 2, by + 1, Theme.withAlpha(0xFFFFFF, 0x30));
		g.centeredText(font, "Edit HUD", bx + bw / 2, by + 5, Theme.TEXT);
		hits.add(new Hit(bx, by, bw, 18, () -> minecraft.gui.setScreen(new HudEditorScreen(this, null))));
	}

	/** A sidebar entry that opens another screen. */
	private int navItem(GuiGraphicsExtractor g, int mx, int my, int px, int y, String label, String badge, Runnable action) {
		int x = px + 6;
		int w = SIDEBAR - 12;
		if (Ui.inside(mx, my, x, y, w, 16) && my >= listTop && my < listBottom) Theme.rounded(g, x, y, w, 16, 2, 0x12FFFFFF);
		g.text(font, label, x + 8, y + 4, Theme.TEXT_DIM, false);
		if (label.startsWith("●")) g.text(font, "●", x + 8, y + 4, Theme.GOOD, false);
		if (!badge.isEmpty()) {
			int bw = font.width(badge) + 6;
			Theme.rounded(g, x + w - 4 - bw, y + 3, bw, 10, 2, Theme.PRIMARY);
			g.text(font, badge, x + w - 1 - bw, y + 4, Theme.TEXT, false);
		}
		g.text(font, "›", x + w - 8, y + 4, badge.isEmpty() ? Theme.TEXT_FAINT : 0, false);
		int top = Math.max(y, listTop);
		int bottom = Math.min(y + 16, listBottom);
		if (bottom > top) hits.add(new Hit(x, top, w, bottom - top, action));
		return y + 18;
	}

	private int sidebarItem(GuiGraphicsExtractor g, int mx, int my, int px, int y, String id, String label, int count) {
		int x = px + 6;
		int w = SIDEBAR - 12;
		boolean selected = section.equals(id) && settingsFor == null && openGroup == null;
		boolean hover = Ui.inside(mx, my, x, y, w, 16);
		if (selected) selectedY = y;
		else if (hover) Theme.rounded(g, x, y, w, 16, 2, 0x12FFFFFF);
		g.text(font, label, x + 8, y + 4, selected ? Theme.TEXT : Theme.TEXT_DIM, false);
		String n = Integer.toString(count);
		g.text(font, n, x + w - 6 - font.width(n), y + 4, Theme.TEXT_FAINT, false);
		int top = Math.max(y, listTop);
		int bottom = Math.min(y + 16, listBottom);
		if (bottom > top) hits.add(new Hit(x, top, w, bottom - top, () -> {
			section = id;
			settingsFor = null;
			openGroup = null;
			scroll = 0;
		}));
		return y + 18;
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

	private void drawGrid(GuiGraphicsExtractor g, int mx, int my, int cx, int py, int cw, int ph) {
		int titleX = cx;
		if (openGroup != null) {
			boolean backHover = Ui.inside(mx, my, cx - 2, py + 11, 40, 14);
			g.text(font, "‹ Back", cx, py + 14, backHover ? Theme.TEXT : Theme.TEXT_DIM, false);
			hits.add(new Hit(cx - 2, py + 11, 40, 14, () -> {
				openGroup = null;
				scroll = 0;
			}));
			titleX = cx + 46;
		}
		g.text(font, sectionTitle(), titleX, py + 14, Theme.TEXT, true);

		// "Show all" pill beside the title, when some modules are tucked away.
		int hidden = hiddenCount();
		if (openGroup == null && query.isEmpty() && !section.equals(FAVORITES) && hidden > 0) {
			String label = StellarConfig.menuShowAll ? "Show fewer" : "Show all (+" + hidden + ")";
			int lx = titleX + font.width(sectionTitle()) + 8;
			int room = cx + cw - Math.min(140, cw / 2) - 6 - lx;
			if (font.width(label) + 10 > room) label = StellarConfig.menuShowAll ? "Fewer" : "+" + hidden;
			int lw = font.width(label) + 10;
			boolean pillHover = Ui.inside(mx, my, lx, py + 11, lw, 14);
			Theme.rounded(g, lx, py + 11, lw, 14, 2, pillHover ? 0x33FFFFFF : 0x14FFFFFF);
			g.text(font, label, lx + 5, py + 14, pillHover ? Theme.TEXT : Theme.TEXT_DIM, false);
			hits.add(new Hit(lx, py + 11, lw, 14, () -> {
				StellarConfig.menuShowAll = !StellarConfig.menuShowAll;
				scroll = 0;
			}));
		}

		// Search box (always focused: just start typing).
		int sw = Math.min(140, cw / 2);
		int sx = cx + cw - sw;
		int sy = py + 9;
		Theme.rounded(g, sx, sy, sw, 16, 2, 0x80000000);
		g.outline(sx, sy, sw, 16, query.isEmpty() ? 0x1FFFFFFF : Theme.withAlpha(Theme.PRIMARY, 0x80));
		boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
		if (query.isEmpty()) {
			g.text(font, "Search modules…", sx + 6, sy + 4, Theme.TEXT_FAINT, false);
		} else {
			String shown = query;
			while (font.width(shown) > sw - 14 && shown.length() > 1) shown = shown.substring(1);
			g.text(font, shown + (caret ? "_" : ""), sx + 6, sy + 4, Theme.TEXT, false);
		}

		int gy = py + 32;
		int gh = py + ph - 8 - gy;
		int cols = cw >= 330 ? 3 : 2;
		int cardW = (cw - GAP * (cols - 1)) / cols;
		List<Entry> modules = entries(section, query, true);
		String key = section + "|" + (openGroup == null ? "" : openGroup.id()) + "|" + query.isEmpty();
		if (!key.equals(gridKey)) {
			gridKey = key;
			gridShownAt = System.currentTimeMillis();
		}
		int rows = (modules.size() + cols - 1) / cols;
		maxScroll = Math.max(0, rows * (CARD_H + GAP) - GAP - gh);
		scroll = Math.max(0, Math.min(maxScroll, scroll));

		if (modules.isEmpty()) {
			String msg = section.equals(FAVORITES) && query.isEmpty() ? "Star a module to add it here." : "No modules match your search.";
			g.centeredText(font, msg, cx + cw / 2, gy + gh / 2 - 4, Theme.TEXT_FAINT);
			return;
		}

		g.enableScissor(cx - 2, gy, cx + cw + 2, gy + gh);
		for (int i = 0; i < modules.size(); i++) {
			int x = cx + (i % cols) * (cardW + GAP);
			int y = gy + (i / cols) * (CARD_H + GAP) - (int) scroll;
			if (y + CARD_H < gy || y > gy + gh) continue;
			// Cards rise into place one after another when the page changes.
			if (Ui.animations()) {
				float t = (System.currentTimeMillis() - gridShownAt - Math.min(i, 12) * 22) / 220f;
				y += Math.round((1 - Ui.ease(t)) * 8);
			}
			Entry e = modules.get(i);
			if (e.group() != null) drawGroupCard(g, mx, my, e.group(), x, y, cardW, gy, gh);
			else drawCard(g, mx, my, e.module(), x, y, cardW, gy, gh);
		}
		g.disableScissor();

		if (maxScroll > 0) {
			int trackH = gh;
			int thumbH = Math.max(16, trackH * gh / (gh + maxScroll));
			int thumbY = gy + (int) ((trackH - thumbH) * (scroll / maxScroll));
			g.fill(cx + cw + 4, thumbY, cx + cw + 6, thumbY + thumbH, 0x40FFFFFF);
		}
	}

	private void drawCard(GuiGraphicsExtractor g, int mx, int my, Module m, int x, int y, int w, int clipTop, int clipH) {
		boolean visibleArea = my >= clipTop && my < clipTop + clipH;
		boolean hover = visibleArea && Ui.inside(mx, my, x, y, w, CARD_H);
		float h = Ui.approach(m, hover, 140f);
		float on = Ui.approach(m.name() + "#on", m.enabled, 180f);
		Theme.rounded(g, x, y, w, CARD_H, 2, Theme.mix(0xE0141421, 0xF0222238, h));
		if (h > 0.01f) g.outline(x, y, w, CARD_H, Theme.withAlpha(0xFFFFFF, Math.round(0x1C * h)));
		// Enabled modules get a glowing accent edge that grows in when switched on.
		if (on > 0.01f) {
			int barH = Math.round((CARD_H - 8) * on);
			int top = y + (CARD_H - barH) / 2;
			g.fillGradient(x, top, x + 2, top + barH, Theme.PRIMARY, Theme.CYAN);
			g.fillGradient(x + 2, top, x + 14, top + barH, Theme.withAlpha(Theme.PRIMARY, Math.round(0x22 * on)), 0);
		}

		g.text(font, Ui.ellipsize(font, m.name(), w - 26), x + 8, y + 7, Theme.TEXT, false);
		String blocked = com.stellarclient.data.ServerRules.blockedNote(m);
		g.text(font, Ui.ellipsize(font, blocked != null ? blocked : m.description(), w - 14), x + 8, y + 19, blocked != null ? 0xFFFACC15 : Theme.TEXT_FAINT, false);

		// Favorite star (top right).
		int starX = x + w - 15;
		int starY = y + 5;
		boolean starHover = visibleArea && Ui.inside(mx, my, starX - 2, starY - 2, 13, 13);
		g.text(font, m.favorite ? "★" : "☆", starX, starY, m.favorite ? Theme.WARN : (starHover ? Theme.TEXT : Theme.TEXT_FAINT), false);

		// Toggle (bottom left) and settings gear (bottom right).
		int ty = y + CARD_H - 15;
		if (m.hasToggle()) {
			Ui.toggle(g, x + 8, ty, on);
			g.text(font, m.enabled ? "On" : "Off", x + 32, ty + 1, m.enabled ? Theme.LAVENDER : Theme.TEXT_FAINT, false);
		} else {
			g.text(font, "Open ›", x + 8, ty + 1, Theme.LAVENDER, false);
		}
		int gearX = x + w - 16;
		boolean gearHover = visibleArea && Ui.inside(mx, my, gearX - 3, ty - 3, 15, 15);
		g.text(font, "⚙", gearX, ty + 1, gearHover ? Theme.TEXT : Theme.TEXT_DIM, false);

		if (!visibleArea) return;
		// Order matters: later hits win, so the star and gear sit on top of the card.
		hits.add(new Hit(Math.max(x, 0), Math.max(y, clipTop), w, Math.min(y + CARD_H, clipTop + clipH) - Math.max(y, clipTop), m.hasToggle() ? m::toggle : () -> {
			Screen own = m.screen(this);
			if (own != null) {
				minecraft.gui.setScreen(own);
				return;
			}
			settingsFor = m;
			scroll = 0;
		}));
		hits.add(new Hit(starX - 2, starY - 2, 13, 13, () -> m.favorite = !m.favorite));
		hits.add(new Hit(gearX - 3, ty - 3, 15, 15, () -> {
			settingsFor = m;
			scroll = 0;
		}));
	}

	/** A card standing for several modules: shows how many are on, and opens to list them. */
	private void drawGroupCard(GuiGraphicsExtractor g, int mx, int my, ModuleGroups.Group group, int x, int y, int w, int clipTop, int clipH) {
		boolean visibleArea = my >= clipTop && my < clipTop + clipH;
		boolean hover = visibleArea && Ui.inside(mx, my, x, y, w, CARD_H);
		// A second card edge peeking out behind, so it reads as a stack.
		Theme.rounded(g, x + 3, y + 2, w - 3, CARD_H - 2, 2, 0x90161624);
		float h = Ui.approach(group, hover, 140f);
		Theme.rounded(g, x, y, w - 3, CARD_H - 2, 2, Theme.mix(0xE0141421, 0xF0222238, h));
		if (h > 0.01f) g.outline(x, y, w - 3, CARD_H - 2, Theme.withAlpha(0xFFFFFF, Math.round(0x1C * h)));
		long on = group.enabledCount();
		int total = group.members().size();
		if (on > 0) g.fill(x, y + 4, x + 1, y + CARD_H - 6, Theme.LAVENDER);
		g.text(font, Ui.ellipsize(font, group.name(), w - 30), x + 8, y + 7, Theme.TEXT, false);
		g.text(font, Ui.ellipsize(font, group.description(), w - 17), x + 8, y + 19, Theme.TEXT_FAINT, false);
		int ty = y + CARD_H - 15;
		g.text(font, "Open ›", x + 8, ty + 1, Theme.LAVENDER, false);
		String count = on + " of " + total + " on";
		g.text(font, count, x + w - 9 - font.width(count), ty + 1, on > 0 ? Theme.TEXT_DIM : Theme.TEXT_FAINT, false);
		if (!visibleArea) return;
		hits.add(new Hit(Math.max(x, 0), Math.max(y, clipTop), w, Math.min(y + CARD_H, clipTop + clipH) - Math.max(y, clipTop), () -> {
			openGroup = group;
			scroll = 0;
		}));
	}

	private void drawSettings(GuiGraphicsExtractor g, int mx, int my, int cx, int py, int cw, int ph) {
		Module m = settingsFor;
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
		g.fill(x, y + ROW_H - 1, x + panelW() - SIDEBAR - 20, y + ROW_H, 0x0DFFFFFF);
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
		if (mouseX < panelX() + SIDEBAR) {
			sidebarScroll = Math.max(0, Math.min(sidebarMaxScroll, sidebarScroll - scrollY * 18));
		} else {
			scroll = Math.max(0, Math.min(maxScroll, scroll - scrollY * 18));
		}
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
