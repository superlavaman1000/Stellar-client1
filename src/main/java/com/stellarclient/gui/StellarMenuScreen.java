package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.menu.MenuAnim;
import com.stellarclient.gui.menu.MenuDraw;
import com.stellarclient.gui.menu.MenuSearch;
import com.stellarclient.gui.menu.MenuSounds;
import com.stellarclient.hud.HudModule;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybinds;
import com.stellarclient.hud.Theme;
import com.stellarclient.social.SocialClient;
import com.stellarclient.social.SocialScreen;
import com.stellarclient.module.Module;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.Setting;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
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
 * against the areas from the last frame. All motion is time-based (gui/menu/MenuAnim) and switches off
 * with "Menu animations" in Stellar Settings; sounds go through StellarSounds and honour its switch.
 *
 * Keyboard: type to search, arrows move between cards, Enter switches the focused card (or opens it),
 * Shift+Enter opens its settings, Esc steps back one layer (settings, group, search) before closing.
 */
public class StellarMenuScreen extends Screen {
	private static final Identifier LOGO = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/logo.png");
	private static final int LOGO_SIZE = 128;
	private static final int SIDEBAR = 104;
	private static final int CARD_H = 50;
	private static final int GAP = 6;
	private static final int ROW_H = 20;

	private static final float OPEN_MS = 240f;
	private static final float CLOSE_MS = 110f;

	private static final String ALL = "all";
	private static final String FAVORITES = "favorites";

	private record Hit(int x, int y, int w, int h, Runnable action) {
		boolean contains(double mx, double my) {
			return Ui.inside(mx, my, x, y, w, h);
		}
	}

	/** One card in the grid: a module, or a group of modules that opens to list them. */
	private record Entry(Module module, ModuleGroups.Group group) {
		Object key() {
			return module != null ? module : group;
		}
	}

	/** Where a card is drawn (it glides to new slots when search reorders the grid) and when it appeared. */
	private static final class CardAnim {
		float x;
		float y;
		long appearAt;
		long seen;
	}

	private final List<Hit> hits = new ArrayList<>();
	private ModuleGroups.Group openGroup;
	private String section = ALL;
	private String query = "";
	private Module settingsFor;
	/** Shown scroll position, which eases toward scrollTarget. */
	private double scroll;
	private double scrollTarget;
	private double sidebarScroll;
	private int sidebarMaxScroll;
	private int listTop;
	private int listBottom;
	private int maxScroll;
	private long openedAt = System.currentTimeMillis();
	private long closingAt;
	private boolean closed;
	private boolean opened;
	private int hoveredHit = -1;
	private int hoverMouseX = Integer.MIN_VALUE;
	private int hoverMouseY = Integer.MIN_VALUE;
	/** Where the selected sidebar section was drawn last frame, for the sliding highlight. */
	private int selectedY = Integer.MIN_VALUE;
	private float pillTop = Float.NaN;
	private float pillBottom = Float.NaN;

	// Frame timing for glides.
	private long frame;
	private long lastFrameNanos = System.nanoTime();
	private float frameMs;

	// Grid motion.
	private final Map<Object, CardAnim> cardAnims = new IdentityHashMap<>();
	private boolean staggerNext = true;
	private String gridKey = "";
	/** Which way the grid slides in: +1 from the right (going down the list / deeper), -1 from the left. */
	private int navDir;
	private final Map<Module, Long> flashAt = new IdentityHashMap<>();

	// Keyboard focus in the grid.
	private int focus = -1;
	private boolean keyboardFocus;
	private List<Entry> shownEntries = List.of();
	private int shownCols = 3;
	private int gridH = 1;
	private int shownCardW = 100;
	private float focusX = Float.NaN;
	private float focusY = Float.NaN;
	private double lastMouseX = -1;
	private double lastMouseY = -1;

	// Settings page motion.
	private long pageAt = System.currentTimeMillis();
	private String highlightSetting;
	private long highlightAt;
	private boolean scrollToHighlight;
	private final Map<ModeSetting, long[]> modeChange = new IdentityHashMap<>();

	// Search results, cached per query.
	private String matchQuery;
	private final Map<Module, MenuSearch.Match> matches = new IdentityHashMap<>();
	private final Map<String, Integer> sideCounts = new HashMap<>();
	private String sideCountsKey = "";
	private long sideCountsAt;

	/** Waiting for a key press to set the open module's keybind. */
	private boolean binding;
	private NumberSetting dragging;
	private int dragX;
	private int dragW;
	private double dragLastValue;
	/** Set by a click action that played its own sound, so the generic click is skipped. */
	private boolean soundHandled;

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
		return (height - panelH()) / 2;
	}

	// ---------- rendering ----------

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		if (closingAt != 0 && MenuAnim.progress(closingAt, CLOSE_MS) >= 1f) {
			finishClose();
			return;
		}
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		hits.clear();
		long nanos = System.nanoTime();
		frameMs = Math.min(100f, (nanos - lastFrameNanos) / 1_000_000f);
		lastFrameNanos = nanos;
		frame++;
		if (Math.abs(mouseX - lastMouseX) + Math.abs(mouseY - lastMouseY) > 3) {
			if (lastMouseX >= 0) keyboardFocus = false;
			lastMouseX = mouseX;
			lastMouseY = mouseY;
		}

		// Open: the panel grows from 94% with a slight overshoot while its contents fade in.
		// Close: it shrinks away quickly while the backdrop clears.
		float scale;
		float veil;
		float backdrop;
		if (closingAt != 0) {
			float t = MenuAnim.progress(closingAt, CLOSE_MS);
			float in = t * t;
			scale = 1f - 0.08f * in;
			veil = MenuAnim.out(t);
			backdrop = 1f - MenuAnim.out(t);
		} else {
			scale = 0.94f + 0.06f * MenuAnim.outBack(MenuAnim.progress(openedAt, OPEN_MS));
			veil = 1f - MenuAnim.out(MenuAnim.progress(openedAt + 40, 170f));
			backdrop = MenuAnim.out(MenuAnim.progress(openedAt, 200f));
		}

		int px = panelX();
		int py = panelY();
		int pw = panelW();
		int ph = panelH();

		// Backdrop: dim the world and tint it towards the theme, behind the stars.
		g.fill(0, 0, width, height, Theme.withAlpha(0x05050A, Math.round(0x50 * backdrop)));
		g.fillGradient(0, 0, width, height / 2, Theme.withAlpha(Theme.PRIMARY, Math.round(0x1A * backdrop)), 0);
		g.fillGradient(0, height / 2, width, height, 0, Theme.withAlpha(Theme.SECONDARY, Math.round(0x10 * backdrop)));
		if (Modules.SETTINGS.starfield.get()) Starfield.draw(g, width, height, 0.9f * backdrop);

		float cxp = px + pw / 2f;
		float cyp = py + ph / 2f;
		boolean scaled = Math.abs(scale - 1f) > 0.001f;
		if (scaled) {
			g.pose().pushMatrix();
			g.pose().translate(cxp, cyp);
			g.pose().scale(scale, scale);
			g.pose().translate(-cxp, -cyp);
		}

		// A faint theme-coloured halo around the panel.
		for (int i = 1; i <= 3; i++) {
			Theme.rounded(g, px - i * 4, py - i * 4, pw + i * 8, ph + i * 8, 3, Theme.withAlpha(Theme.PRIMARY, Math.round((0x07 - i) * backdrop)));
		}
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

		if (veil > 0.01f) Theme.rounded(g, px, py, pw, ph, 3, Theme.withAlpha(MenuDraw.PANEL_RGB, Math.round(0xF8 * veil)));
		if (scaled) g.pose().popMatrix();

		// A quiet tick when the pointer moves onto something new.
		int over = -1;
		for (int i = hits.size() - 1; i >= 0; i--) {
			if (hits.get(i).contains(mouseX, mouseY)) {
				over = hits.get(i).x() * 31 + hits.get(i).y();
				break;
			}
		}
		// Only when the pointer itself moved: cards gliding under a still pointer stay quiet.
		boolean pointerMoved = mouseX != hoverMouseX || mouseY != hoverMouseY;
		if (over != -1 && over != hoveredHit && closingAt == 0 && pointerMoved) StellarSounds.hover();
		if (pointerMoved || over == -1) hoveredHit = over;
		hoverMouseX = mouseX;
		hoverMouseY = mouseY;
		ClickFx.draw(g);
	}

	@Override
	protected void init() {
		super.init();
		if (!opened) {
			opened = true;
			openedAt = System.currentTimeMillis();
			StellarSounds.play(StellarSounds.OPEN, 1.0f, 0.6f);
		}
	}

	@Override
	public void onClose() {
		if (closingAt != 0 || closed) return;
		StellarSounds.play(StellarSounds.CLOSE, 1.0f, 0.5f);
		if (!Ui.animations()) {
			finishClose();
			return;
		}
		closingAt = System.currentTimeMillis();
	}

	/** Really closes, once the closing animation has played. */
	private void finishClose() {
		if (closed) return;
		closed = true;
		super.onClose();
	}

	@Override
	public void tick() {
		super.tick();
		// Safety net: close even if no frame got drawn to finish the animation (e.g. a minimised window).
		if (closingAt != 0 && System.currentTimeMillis() - closingAt > CLOSE_MS + 250) finishClose();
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
		// The selection pill glides to the picked section, stretching toward it like a drop of light:
		// the leading edge moves first and the trailing edge catches up.
		if (selectedY != Integer.MIN_VALUE) {
			float targetTop = selectedY;
			if (Float.isNaN(pillTop) || !Ui.animations()) {
				pillTop = targetTop;
				pillBottom = targetTop + 16;
			}
			boolean down = targetTop > pillTop;
			pillTop += (targetTop - pillTop) * MenuAnim.glide(frameMs, down ? 300f : 150f);
			pillBottom += (targetTop + 16 - pillBottom) * MenuAnim.glide(frameMs, down ? 150f : 300f);
			float pillA = Ui.approach("menu.pillAlpha", settingsFor == null && openGroup == null ? 1f : 0.4f, 200f);
			int top = Math.round(pillTop);
			int h = Math.max(12, Math.round(pillBottom) - top);
			Theme.rounded(g, px + 6, top, SIDEBAR - 12, h, 2, Theme.withAlpha(Theme.PRIMARY, Math.round(0x3D * pillA)));
			g.fillGradient(px + 6, top + 2, px + 26, top + h - 2, Theme.withAlpha(Theme.LAVENDER, Math.round(0x14 * pillA)), Theme.withAlpha(Theme.CYAN, Math.round(0x0A * pillA)));
			g.fill(px + 6, top + 3, px + 8, top + h - 3, Theme.withAlpha(Theme.LAVENDER, Math.round(0xFF * pillA)));
		}
		selectedY = Integer.MIN_VALUE;
		refreshSideCounts();
		y = sidebarItem(g, mx, my, px, y, ALL, "All modules", sideCounts.getOrDefault(ALL, 0));
		y = sidebarItem(g, mx, my, px, y, FAVORITES, "★ Favorites", sideCounts.getOrDefault(FAVORITES, 0));
		y += 4;
		for (ModuleGroups.Section sec : ModuleGroups.SECTIONS) {
			int count = sideCounts.getOrDefault(sec.id(), 0);
			if (count > 0 || !query.isEmpty() && sideCounts.getOrDefault(sec.id() + "#all", 0) > 0) {
				y = sidebarItem(g, mx, my, px, y, sec.id(), sec.name(), count);
			}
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
		if (bh > 0.01f) Theme.rounded(g, bx - 1, by - 1, bw + 2, 20, 2, Theme.withAlpha(Theme.LAVENDER, Math.round(0x40 * bh)));
		Theme.rounded(g, bx, by, bw, 18, 2, Theme.mix(Theme.PRIMARY, Theme.PRIMARY_HOVER, bh));
		g.fill(bx + 2, by, bx + bw - 2, by + 1, Theme.withAlpha(0xFFFFFF, 0x30 + Math.round(0x20 * bh)));
		g.centeredText(font, "Edit HUD", bx + bw / 2, by + 5, Theme.TEXT);
		hits.add(new Hit(bx, by, bw, 18, () -> minecraft.gui.setScreen(new HudEditorScreen(this, null))));
	}

	/** The sidebar numbers: modules per section, or search matches per section while searching. */
	private void refreshSideCounts() {
		long favorites = Modules.all().stream().filter(m -> m.favorite).count();
		String key = query + "|" + favorites + "|" + StellarConfig.menuShowAll;
		long now = System.currentTimeMillis();
		if (key.equals(sideCountsKey) && now - sideCountsAt < 1000) return;
		sideCountsKey = key;
		sideCountsAt = now;
		sideCounts.clear();
		sideCounts.put(ALL, entries(ALL, query, false).size());
		sideCounts.put(FAVORITES, query.isEmpty() ? (int) favorites : entries(FAVORITES, query, false).size());
		for (ModuleGroups.Section sec : ModuleGroups.SECTIONS) {
			sideCounts.put(sec.id(), entries(sec.id(), query, false).size());
			if (!query.isEmpty()) sideCounts.put(sec.id() + "#all", entries(sec.id(), "", false).size());
		}
	}

	/** A sidebar entry that opens another screen. */
	private int navItem(GuiGraphicsExtractor g, int mx, int my, int px, int y, String label, String badge, Runnable action) {
		int x = px + 6;
		int w = SIDEBAR - 12;
		boolean hover = Ui.inside(mx, my, x, y, w, 16) && my >= listTop && my < listBottom;
		float h = Ui.approach("menu.nav." + label, hover, 120f);
		if (h > 0.01f) Theme.rounded(g, x, y, w, 16, 2, Theme.withAlpha(0xFFFFFF, Math.round(0x12 * h)));
		int shift = Math.round(2 * h);
		g.text(font, label, x + 8 + shift, y + 4, Theme.mix(Theme.TEXT_DIM, Theme.TEXT, h), false);
		if (label.startsWith("●")) g.text(font, "●", x + 8 + shift, y + 4, Theme.GOOD, false);
		if (!badge.isEmpty()) {
			int bw = font.width(badge) + 6;
			Theme.rounded(g, x + w - 4 - bw, y + 3, bw, 10, 2, Theme.PRIMARY);
			g.text(font, badge, x + w - 1 - bw, y + 4, Theme.TEXT, false);
		} else {
			g.text(font, "›", x + w - 8 + shift, y + 4, Theme.mix(Theme.TEXT_FAINT, Theme.LAVENDER, h), false);
		}
		int top = Math.max(y, listTop);
		int bottom = Math.min(y + 16, listBottom);
		if (bottom > top) hits.add(new Hit(x, top, w, bottom - top, action));
		return y + 18;
	}

	private static int sectionOrder(String id) {
		if (id.equals(ALL)) return 0;
		if (id.equals(FAVORITES)) return 1;
		for (int i = 0; i < ModuleGroups.SECTIONS.size(); i++) if (ModuleGroups.SECTIONS.get(i).id().equals(id)) return i + 2;
		return 0;
	}

	private int sidebarItem(GuiGraphicsExtractor g, int mx, int my, int px, int y, String id, String label, int count) {
		int x = px + 6;
		int w = SIDEBAR - 12;
		boolean selected = section.equals(id);
		boolean onPage = selected && settingsFor == null && openGroup == null;
		boolean hover = Ui.inside(mx, my, x, y, w, 16) && my >= listTop && my < listBottom;
		if (selected) selectedY = y;
		float h = Ui.approach("menu.side." + id, hover && !onPage, 120f);
		if (h > 0.01f) Theme.rounded(g, x, y, w, 16, 2, Theme.withAlpha(0xFFFFFF, Math.round(0x12 * h)));
		float sel = Ui.approach("menu.sideSel." + id, onPage, 180f);
		int shift = Math.round(2 * Math.max(h, sel));
		boolean empty = !query.isEmpty() && count == 0;
		int color = empty ? 0xFF4A4A55 : Theme.mix(Theme.mix(Theme.TEXT_DIM, Theme.TEXT, h), Theme.TEXT, sel);
		g.text(font, label, x + 8 + shift, y + 4, color, false);
		String n = Integer.toString(count);
		int nColor = !query.isEmpty() && count > 0 ? Theme.LAVENDER : empty ? 0xFF4A4A55 : Theme.TEXT_FAINT;
		g.text(font, n, x + w - 6 - font.width(n), y + 4, nColor, false);
		int top = Math.max(y, listTop);
		int bottom = Math.min(y + 16, listBottom);
		if (bottom > top) hits.add(new Hit(x, top, w, bottom - top, () -> {
			if (!section.equals(id) || settingsFor != null || openGroup != null) {
				navDir = Integer.signum(sectionOrder(id) - sectionOrder(section));
				if (settingsFor != null || openGroup != null) navDir = -1;
				MenuSounds.section();
				soundHandled = true;
			}
			section = id;
			settingsFor = null;
			openGroup = null;
			binding = false;
			resetScroll();
			restartGrid();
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

	/** How a module matches the current search (cached until the search text changes). */
	private MenuSearch.Match matchOf(Module m) {
		if (!query.equals(matchQuery)) {
			matches.clear();
			matchQuery = query;
		}
		return matches.computeIfAbsent(m, k -> MenuSearch.match(k, query));
	}

	/**
	 * The cards to show. Searching and favorites list modules one by one (searches best match first);
	 * otherwise related modules fold into their group's card and rarely used ones wait behind "Show all".
	 */
	private List<Entry> entries(String sectionId, String rawQuery, boolean grid) {
		boolean searching = !rawQuery.isBlank();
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
		boolean flat = searching || sectionId.equals(FAVORITES);
		java.util.Set<ModuleGroups.Group> added = new java.util.HashSet<>();
		for (Module m : Modules.all()) {
			if (!inSection(m, sectionId)) continue;
			if (flat) {
				if (!searching || matchOf(m).hit()) list.add(new Entry(m, null));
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
		if (searching) list.sort(Comparator.comparingInt((Entry e) -> -matchOf(e.module()).score()));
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

	private void resetScroll() {
		scroll = 0;
		scrollTarget = 0;
	}

	/** The grid's cards enter again, one after another (after a page change). */
	private void restartGrid() {
		cardAnims.clear();
		staggerNext = true;
		focus = keyboardFocus ? 0 : -1;
		focusX = Float.NaN;
	}

	/** Eases the shown scroll toward its target, both kept inside 0..maxScroll. */
	private void stepScroll() {
		scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget));
		scroll += (scrollTarget - scroll) * MenuAnim.glide(frameMs, 140f);
		if (Math.abs(scrollTarget - scroll) < 0.25) scroll = scrollTarget;
		scroll = Math.max(0, Math.min(maxScroll, scroll));
	}

	private void drawGrid(GuiGraphicsExtractor g, int mx, int my, int cx, int py, int cw, int ph) {
		long now = System.currentTimeMillis();
		int titleX = cx;
		if (openGroup != null) {
			boolean backHover = Ui.inside(mx, my, cx - 2, py + 11, 40, 14);
			float bh = Ui.approach("menu.back", backHover, 120f);
			g.text(font, "‹ Back", cx - Math.round(2 * bh), py + 14, Theme.mix(Theme.TEXT_DIM, Theme.TEXT, bh), false);
			hits.add(new Hit(cx - 2, py + 11, 40, 14, this::backFromGroup));
			titleX = cx + 46;
		}
		g.text(font, sectionTitle(), titleX, py + 14, Theme.TEXT, true);

		// "Show all" pill beside the title, when some modules are tucked away.
		int hidden = hiddenCount();
		int sw = Math.min(140, cw / 2);
		if (openGroup == null && query.isEmpty() && !section.equals(FAVORITES) && hidden > 0) {
			String label = StellarConfig.menuShowAll ? "Show fewer" : "Show all (+" + hidden + ")";
			int lx = titleX + font.width(sectionTitle()) + 8;
			int room = cx + cw - sw - 6 - lx;
			if (font.width(label) + 10 > room) label = StellarConfig.menuShowAll ? "Fewer" : "+" + hidden;
			int lw = font.width(label) + 10;
			boolean pillHover = Ui.inside(mx, my, lx, py + 11, lw, 14);
			float ph2 = Ui.approach("menu.showAll", pillHover, 120f);
			Theme.rounded(g, lx, py + 11, lw, 14, 2, Theme.withAlpha(0xFFFFFF, 0x14 + Math.round(0x1F * ph2)));
			g.text(font, label, lx + 5, py + 14, Theme.mix(Theme.TEXT_DIM, Theme.TEXT, ph2), false);
			hits.add(new Hit(lx, py + 11, lw, 14, () -> {
				StellarConfig.menuShowAll = !StellarConfig.menuShowAll;
				resetScroll();
			}));
		}

		int gy = py + 32;
		int gh = py + ph - 8 - gy;
		int cols = cw >= 330 ? 3 : 2;
		int cardW = (cw - GAP * (cols - 1)) / cols;
		List<Entry> modules = entries(section, query, true);
		drawSearchBox(g, mx, my, cx + cw - sw, py + 9, sw, modules.size());

		String key = section + "|" + (openGroup == null ? "" : openGroup.id()) + "|" + query.isEmpty() + "|" + StellarConfig.menuShowAll;
		if (!key.equals(gridKey)) {
			if (!gridKey.isEmpty() && !cardAnims.isEmpty()) restartGrid();
			gridKey = key;
		}
		shownEntries = modules;
		shownCols = cols;
		gridH = gh;
		shownCardW = cardW;
		if (focus >= modules.size()) focus = modules.size() - 1;
		int rows = (modules.size() + cols - 1) / cols;
		maxScroll = Math.max(0, rows * (CARD_H + GAP) - GAP - gh);
		stepScroll();

		if (modules.isEmpty()) {
			boolean favEmpty = section.equals(FAVORITES) && query.isEmpty();
			String msg = favEmpty ? "Star a module to add it here." : "Nothing matches \"" + Ui.ellipsize(font, query, cw / 2) + "\"";
			g.centeredText(font, msg, cx + cw / 2, gy + gh / 2 - 8, Theme.TEXT_FAINT);
			if (!favEmpty) g.centeredText(font, "Try part of a name, a setting, or Esc to clear", cx + cw / 2, gy + gh / 2 + 6, 0xFF4A4A55);
			staggerNext = false;
			return;
		}

		g.enableScissor(cx - 2, gy - 2, cx + cw + 2, gy + gh);
		int visibleIndex = 0;
		for (int i = 0; i < modules.size(); i++) {
			Entry e = modules.get(i);
			float tx = cx + (i % cols) * (cardW + GAP);
			float ty = gy + (i / cols) * (CARD_H + GAP);
			CardAnim ca = cardAnims.get(e.key());
			if (ca == null || ca.seen < frame - 1) {
				// New on screen: it fades in where it belongs (staggered after a page change).
				ca = new CardAnim();
				ca.x = tx;
				ca.y = ty;
				boolean onScreen = ty - scroll + CARD_H >= gy && ty - scroll <= gy + gh;
				ca.appearAt = now + (staggerNext && onScreen ? Math.min(visibleIndex, 14) * 24L : 0);
				if (onScreen) visibleIndex++;
				cardAnims.put(e.key(), ca);
			} else {
				// Still here: glide to its new slot when the search reorders the grid.
				float k = MenuAnim.glide(frameMs, 180f);
				ca.x += (tx - ca.x) * k;
				ca.y += (ty - ca.y) * k;
			}
			ca.seen = frame;
			float enter = Ui.animations() ? MenuAnim.out((now - ca.appearAt) / 260f) : 1f;
			int x = Math.round(ca.x + (1 - enter) * navDir * 14);
			int y = Math.round(ca.y - (float) scroll + (1 - enter) * 9);
			if (y + CARD_H < gy || y > gy + gh) continue;
			if (e.group() != null) drawGroupCard(g, mx, my, e.group(), x, y, cardW, gy, gh);
			else drawCard(g, mx, my, e.module(), x, y, cardW, gy, gh);
			MenuDraw.veil(g, x - 1, y - 2, cardW + 2, CARD_H + 4, 1 - enter);
		}
		staggerNext = false;
		if (cardAnims.size() > 400) cardAnims.values().removeIf(a -> a.seen < frame);

		// Keyboard focus ring: glides from card to card.
		if (keyboardFocus && focus >= 0 && focus < modules.size()) {
			float tx = cx + (focus % cols) * (cardW + GAP);
			float ty = gy + (focus / cols) * (CARD_H + GAP) - (float) scroll;
			if (Float.isNaN(focusX)) {
				focusX = tx;
				focusY = ty;
			}
			float k = MenuAnim.glide(frameMs, 120f);
			focusX += (tx - focusX) * k;
			focusY += (ty - focusY) * k;
			int fx = Math.round(focusX);
			int fy = Math.round(focusY);
			float pulse = 0.75f + 0.25f * (float) Math.sin(now / 220.0);
			g.outline(fx - 2, fy - 2, cardW + 4, CARD_H + 4, Theme.withAlpha(Theme.CYAN, Math.round(0x60 * pulse)));
			g.outline(fx - 1, fy - 1, cardW + 2, CARD_H + 2, Theme.withAlpha(Theme.LAVENDER, Math.round(0xE0 * pulse)));
		}
		g.disableScissor();

		// Soft fades where cards scroll under the edges.
		if (scroll > 0.5) g.fillGradient(cx - 2, gy - 2, cx + cw + 2, gy + 6, 0xE00C0C15, 0);
		if (scroll < maxScroll - 0.5) g.fillGradient(cx - 2, gy + gh - 8, cx + cw + 2, gy + gh, 0, 0xE00C0C15);
		drawScrollbar(g, cx + cw + 4, gy, gh);
	}

	private void drawScrollbar(GuiGraphicsExtractor g, int x, int top, int h) {
		if (maxScroll <= 0) return;
		int thumbH = Math.max(16, h * h / (h + maxScroll));
		int thumbY = top + (int) Math.round((h - thumbH) * (scroll / maxScroll));
		boolean moving = Math.abs(scrollTarget - scroll) > 0.5;
		float a = Ui.approach("menu.scrollbar", moving, 260f);
		g.fill(x, thumbY, x + 2, thumbY + thumbH, Theme.mix(0x40FFFFFF, Theme.withAlpha(Theme.LAVENDER, 0xC0), a));
	}

	/** Search box (always focused: just start typing). Glows while searching and shows the result count. */
	private void drawSearchBox(GuiGraphicsExtractor g, int mx, int my, int sx, int sy, int sw, int results) {
		float f = Ui.approach("menu.searchFocus", !query.isEmpty(), 180f);
		if (f > 0.01f) Theme.rounded(g, sx - 1, sy - 1, sw + 2, 18, 2, Theme.withAlpha(Theme.PRIMARY, Math.round(0x30 * f)));
		Theme.rounded(g, sx, sy, sw, 16, 2, 0x80000000);
		g.outline(sx, sy, sw, 16, Theme.mix(0x1FFFFFFF, Theme.withAlpha(Theme.PRIMARY, 0xC0), f));
		MenuDraw.magnifier(g, sx + 5, sy + 4, Theme.mix(Theme.TEXT_FAINT, Theme.LAVENDER, f));
		int tx = sx + 16;
		long now = System.currentTimeMillis();
		if (query.isEmpty()) {
			g.text(font, "Search modules…", tx, sy + 4, Theme.TEXT_FAINT, false);
			return;
		}
		// Clear button and the number of results on the right.
		int clearX = sx + sw - 11;
		boolean clearHover = Ui.inside(mx, my, clearX - 2, sy + 2, 11, 12);
		g.text(font, "×", clearX, sy + 4, clearHover ? Theme.TEXT : Theme.TEXT_FAINT, false);
		hits.add(new Hit(clearX - 2, sy + 2, 11, 12, () -> setQuery("")));
		String count = Integer.toString(results);
		int countX = clearX - 4 - font.width(count);
		g.text(font, count, countX, sy + 4, results > 0 ? Theme.LAVENDER : Theme.BAD, false);

		String shown = query;
		while (font.width(shown) > countX - tx - 6 && shown.length() > 1) shown = shown.substring(1);
		g.text(font, shown, tx, sy + 4, Theme.TEXT, false);
		// Caret that breathes rather than blinks.
		float caret = 0.5f + 0.5f * (float) Math.cos(now / 530.0 * Math.PI);
		int caretX = tx + font.width(shown) + 1;
		g.fill(caretX, sy + 3, caretX + 1, sy + 13, Theme.withAlpha(Theme.LAVENDER, Math.round(255 * caret)));
	}

	private void setQuery(String q) {
		if (q.equals(query)) return;
		boolean wasEmpty = query.isEmpty();
		query = q;
		resetScroll();
		if (query.isEmpty()) {
			keyboardFocus = false;
			focus = -1;
		} else {
			keyboardFocus = true;
			focus = 0;
			if (wasEmpty) focusX = Float.NaN;
		}
		if (wasEmpty != query.isEmpty()) navDir = 0;
	}

	private void backFromGroup() {
		openGroup = null;
		navDir = -1;
		resetScroll();
		restartGrid();
		MenuSounds.page(false);
		soundHandled = true;
	}

	private void openGroupCard(ModuleGroups.Group group) {
		openGroup = group;
		navDir = 1;
		resetScroll();
		restartGrid();
		MenuSounds.page(true);
		soundHandled = true;
	}

	/** Opens a module's settings page (sliding in), optionally pointing at one setting found by search. */
	private void openSettings(Module m, String setting) {
		settingsFor = m;
		binding = false;
		pageAt = System.currentTimeMillis();
		highlightSetting = setting;
		highlightAt = pageAt;
		scrollToHighlight = setting != null;
		resetScroll();
		MenuSounds.page(true);
		soundHandled = true;
	}

	private void backFromSettings() {
		settingsFor = null;
		binding = false;
		dragging = null;
		highlightSetting = null;
		navDir = -1;
		resetScroll();
		restartGrid();
		MenuSounds.page(false);
		soundHandled = true;
	}

	/** What clicking a module card does: switch it, or open its own screen or settings page. */
	private Runnable cardAction(Module m) {
		if (m.hasToggle()) return () -> {
			m.toggle();
			flashAt.put(m, System.currentTimeMillis());
		};
		return () -> {
			Screen own = m.screen(this);
			if (own != null) {
				minecraft.gui.setScreen(own);
				return;
			}
			openSettings(m, null);
		};
	}

	private void drawCard(GuiGraphicsExtractor g, int mx, int my, Module m, int x, int y, int w, int clipTop, int clipH) {
		boolean visibleArea = my >= clipTop && my < clipTop + clipH;
		boolean hover = visibleArea && Ui.inside(mx, my, x, y, w, CARD_H);
		float h = Ui.approach(m, hover, 140f);
		float on = Ui.approach(m.name() + "#on", m.enabled, 180f);

		// Hover lifts the card a little off a soft shadow and lights its edge.
		if (h > 0.01f) g.fillGradient(x + 2, y + CARD_H - 2, x + w - 2, y + CARD_H + 3, Theme.withAlpha(0x000000, Math.round(0x70 * h)), 0);
		g.pose().pushMatrix();
		g.pose().translate(0, -1.5f * h);
		int base = Theme.mix(0xE0141421, 0xF0222238, h);
		if (on > 0.01f) base = Theme.mix(base, Theme.withAlpha(Theme.mix(0xFF141421, Theme.PRIMARY, 0.18f), 0xF0), on * 0.6f);
		Theme.rounded(g, x, y, w, CARD_H, 2, base);
		if (h > 0.01f) {
			g.outline(x - 1, y - 1, w + 2, CARD_H + 2, Theme.withAlpha(Theme.PRIMARY, Math.round(0x30 * h)));
			g.outline(x, y, w, CARD_H, Theme.withAlpha(Theme.LAVENDER, Math.round(0x50 * h)));
		}
		// Enabled modules get a glowing accent edge that grows in when switched on.
		if (on > 0.01f) {
			int barH = Math.round((CARD_H - 8) * on);
			int top = y + (CARD_H - barH) / 2;
			g.fillGradient(x, top, x + 2, top + barH, Theme.PRIMARY, Theme.CYAN);
			g.fillGradient(x + 2, top, x + 14, top + barH, Theme.withAlpha(Theme.PRIMARY, Math.round(0x22 * on)), 0);
		}
		// A quick flash across the card when it is switched.
		Long flashed = flashAt.get(m);
		if (flashed != null) {
			float f = 1f - MenuAnim.progress(flashed, 420f);
			if (f > 0) {
				int sweep = Math.round(w * MenuAnim.out(1 - f));
				g.fillGradient(x + 1, y + 1, x + Math.max(2, sweep), y + CARD_H - 1, Theme.withAlpha(m.enabled ? Theme.PRIMARY : 0xFFFFFF, Math.round(0x38 * f)), Theme.withAlpha(m.enabled ? Theme.CYAN : 0xFFFFFF, Math.round(0x10 * f)));
			} else {
				flashAt.remove(m);
			}
		}

		MenuSearch.Match match = query.isEmpty() ? MenuSearch.NONE : matchOf(m);
		String name = Ui.ellipsize(font, m.name(), w - 26);
		int hlLen = Math.min(match.nameLength(), Math.max(0, (name.equals(m.name()) ? name.length() : name.length() - 1) - match.nameStart()));
		MenuDraw.highlighted(g, font, name, x + 8, y + 7, Theme.TEXT, match.nameStart(), hlLen);
		String blocked = com.stellarclient.data.ServerRules.blockedNote(m);
		if (blocked != null) {
			g.text(font, Ui.ellipsize(font, blocked, w - 14), x + 8, y + 19, 0xFFFACC15, false);
		} else if (match.setting() != null) {
			g.text(font, Ui.ellipsize(font, "⚙ " + match.setting(), w - 14), x + 8, y + 19, Theme.LAVENDER, false);
		} else {
			g.text(font, Ui.ellipsize(font, m.description(), w - 14), x + 8, y + 19, Theme.mix(Theme.TEXT_FAINT, Theme.TEXT_DIM, h), false);
		}

		// Favorite star (top right): pops a little when starred.
		int starX = x + w - 15;
		int starY = y + 5;
		boolean starHover = visibleArea && Ui.inside(mx, my, starX - 2, starY - 2, 13, 13);
		float star = MenuAnim.spring("star:" + m.id(), m.favorite ? 1f : 0f, 420f, 0.35f);
		if (star > 0.02f && Math.abs(star - 1f) > 0.02f) {
			Ui.glow(g, starX + 3, starY + 4, 6, 6, Theme.WARN, Math.round(0x60 * MenuAnim.clamp(star)));
		}
		g.text(font, m.favorite ? "★" : "☆", starX, starY - Math.round(Math.max(0, star - 1f) * 12), m.favorite ? Theme.WARN : (starHover ? Theme.TEXT : Theme.TEXT_FAINT), false);

		// Toggle (bottom left) and settings gear (bottom right).
		int ty = y + CARD_H - 15;
		if (m.hasToggle()) {
			MenuDraw.toggle(g, x + 8, ty, "on:" + m.id(), m.enabled);
			g.text(font, m.enabled ? "On" : "Off", x + 32, ty + 1, Theme.mix(Theme.TEXT_FAINT, Theme.LAVENDER, on), false);
		} else {
			g.text(font, "Open ›", x + 8 + Math.round(2 * h), ty + 1, Theme.LAVENDER, false);
		}
		int gearX = x + w - 16;
		boolean gearHover = visibleArea && Ui.inside(mx, my, gearX - 3, ty - 3, 15, 15);
		float gh = Ui.approach("gear:" + m.id(), gearHover, 120f);
		if (gh > 0.01f) Theme.rounded(g, gearX - 3, ty - 2, 13, 13, 2, Theme.withAlpha(Theme.PRIMARY, Math.round(0x50 * gh)));
		g.text(font, "⚙", gearX, ty + 1, Theme.mix(Theme.TEXT_DIM, Theme.TEXT, gh), false);
		g.pose().popMatrix();

		if (!visibleArea) return;
		// Order matters: later hits win, so the star and gear sit on top of the card.
		hits.add(new Hit(Math.max(x, 0), Math.max(y, clipTop), w, Math.min(y + CARD_H, clipTop + clipH) - Math.max(y, clipTop), cardAction(m)));
		hits.add(new Hit(starX - 2, starY - 2, 13, 13, () -> m.favorite = !m.favorite));
		hits.add(new Hit(gearX - 3, ty - 3, 15, 15, () -> openSettings(m, match.setting())));
	}

	/** A card standing for several modules: shows how many are on, and opens to list them. */
	private void drawGroupCard(GuiGraphicsExtractor g, int mx, int my, ModuleGroups.Group group, int x, int y, int w, int clipTop, int clipH) {
		boolean visibleArea = my >= clipTop && my < clipTop + clipH;
		boolean hover = visibleArea && Ui.inside(mx, my, x, y, w, CARD_H);
		float h = Ui.approach(group, hover, 140f);
		// A second card edge peeking out behind, so it reads as a stack; it fans out a little on hover.
		int fan = Math.round(2 * h);
		Theme.rounded(g, x + 3 + fan, y + 2 + fan, w - 3, CARD_H - 2, 2, 0x90161624);
		if (h > 0.01f) g.fillGradient(x + 2, y + CARD_H - 3, x + w - 4, y + CARD_H + 2, Theme.withAlpha(0x000000, Math.round(0x60 * h)), 0);
		g.pose().pushMatrix();
		g.pose().translate(0, -1.5f * h);
		Theme.rounded(g, x, y, w - 3, CARD_H - 2, 2, Theme.mix(0xE0141421, 0xF0222238, h));
		if (h > 0.01f) {
			g.outline(x - 1, y - 1, w - 1, CARD_H, Theme.withAlpha(Theme.PRIMARY, Math.round(0x30 * h)));
			g.outline(x, y, w - 3, CARD_H - 2, Theme.withAlpha(Theme.LAVENDER, Math.round(0x50 * h)));
		}
		long on = group.enabledCount();
		int total = group.members().size();
		if (on > 0) g.fillGradient(x, y + 4, x + 1, y + CARD_H - 6, Theme.LAVENDER, Theme.CYAN);
		g.text(font, Ui.ellipsize(font, group.name(), w - 30), x + 8, y + 7, Theme.TEXT, false);
		g.text(font, Ui.ellipsize(font, group.description(), w - 17), x + 8, y + 19, Theme.mix(Theme.TEXT_FAINT, Theme.TEXT_DIM, h), false);
		int ty = y + CARD_H - 15;
		g.text(font, "Open ›", x + 8 + Math.round(2 * h), ty + 1, Theme.LAVENDER, false);
		// How many are on, as a row of little dots plus the number.
		String count = on + "/" + total;
		int countX = x + w - 9 - font.width(count);
		g.text(font, count, countX, ty + 1, on > 0 ? Theme.TEXT_DIM : Theme.TEXT_FAINT, false);
		int dots = Math.min(total, 10);
		int dotX = countX - 4 - dots * 3;
		for (int i = 0; i < dots; i++) {
			boolean lit = i < Math.round(on * dots / (float) Math.max(1, total));
			g.fill(dotX + i * 3, ty + 4, dotX + i * 3 + 2, ty + 6, lit ? Theme.LAVENDER : 0x30FFFFFF);
		}
		g.pose().popMatrix();
		if (!visibleArea) return;
		hits.add(new Hit(Math.max(x, 0), Math.max(y, clipTop), w, Math.min(y + CARD_H, clipTop + clipH) - Math.max(y, clipTop), () -> openGroupCard(group)));
	}

	private void drawSettings(GuiGraphicsExtractor g, int mx, int my, int cx0, int py, int cw, int ph) {
		Module m = settingsFor;
		long now = System.currentTimeMillis();
		// The page slides in from the right while its rows fade in one after another.
		float page = MenuAnim.out(MenuAnim.progress(pageAt, 280f));
		int cx = cx0 + Math.round((1 - page) * 26);

		boolean backHover = Ui.inside(mx, my, cx - 2, py + 9, 40, 14);
		float bh = Ui.approach("menu.back", backHover, 120f);
		g.text(font, "‹ Back", cx - Math.round(2 * bh), py + 12, Theme.mix(Theme.TEXT_DIM, Theme.TEXT, bh), false);
		hits.add(new Hit(cx - 2, py + 9, 40, 14, this::backFromSettings));

		int titleX = cx + 46;
		g.text(font, m.name(), titleX, py + 12, Theme.TEXT, true);
		if (m.hasToggle()) {
			// Status chip beside the title.
			float on = Ui.approach(m.name() + "#on", m.enabled, 180f);
			String status = m.enabled ? "ON" : "OFF";
			int chipX = titleX + font.width(m.name()) + 6;
			int chipW = font.width(status) + 8;
			Theme.rounded(g, chipX, py + 10, chipW, 12, 2, Theme.mix(0x26FFFFFF, Theme.withAlpha(Theme.PRIMARY, 0xB0), on));
			g.text(font, status, chipX + 4, py + 12, Theme.mix(Theme.TEXT_FAINT, Theme.TEXT, on), false);
		}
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
		stepScroll();

		g.enableScissor(cx0 - 2, areaTop, cx0 + cw + 2, areaBottom);
		int y = areaTop - (int) Math.round(scroll);
		int row = 0;

		if (previewH > 0) {
			Theme.rounded(g, cx, y, cw, previewH, 2, 0xFF0B0B14);
			m.drawPreview(g, minecraft, cx + 1, y + 1, cw - 2, previewH - 2);
			rowVeil(g, cx, y, cw, previewH, row++);
			y += previewH + 6;
		}

		// Enabled row.
		if (m.hasToggle()) {
			rowHover(g, mx, my, cx, y, cw, areaTop, areaBottom);
			drawRowLabel(g, cx, y, "Enabled");
			MenuDraw.toggle(g, controlRight - Ui.TOGGLE_W, y + 5, "on:" + m.id(), m.enabled);
			addRowHit(cx, y, cw, ROW_H, areaTop, areaBottom, m::toggle);
			rowVeil(g, cx, y, cw, ROW_H, row++);
			y += ROW_H;
		}

		// Keybind row: the key (click, then press a key or mouse button; Backspace clears, Esc cancels),
		// how it acts (Hold / Toggle), and a warning when something else uses the same key.
		Keybind bind = m.bind();
		rowHover(g, mx, my, cx, y, cw, areaTop, areaBottom);
		drawRowLabel(g, cx, y, "Keybind");
		String keyText = binding ? "Press a key…" : bind.label();
		java.util.List<String> clash = binding ? java.util.List.of() : Keybinds.conflicts(minecraft, bind.mapping);
		int kw = Math.max(50, font.width(keyText) + 12);
		int kx = controlRight - kw;
		boolean keyHover = Ui.inside(mx, my, kx, y + 3, kw, 14);
		int keyBg = keyHover ? 0x33FFFFFF : 0x1AFFFFFF;
		if (binding) {
			float pulse = 0.5f + 0.5f * (float) Math.sin(now / 160.0);
			keyBg = Theme.withAlpha(Theme.PRIMARY, 0x50 + Math.round(0x40 * pulse));
		}
		Theme.rounded(g, kx, y + 3, kw, 14, 2, keyBg);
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
		rowVeil(g, cx, y, cw, ROW_H, row++);
		y += ROW_H;

		for (Setting<?> setting : m.settings()) {
			// The setting a search found glows for a moment, and the page scrolls to it.
			if (setting.name().equals(highlightSetting)) {
				if (scrollToHighlight) {
					scrollTarget = Math.max(0, y + scroll - areaTop - ROW_H);
					scrollToHighlight = false;
				}
				float f = 1f - MenuAnim.progress(highlightAt + 250, 1600f);
				if (f > 0) {
					float pulse = 0.6f + 0.4f * (float) Math.sin(now / 140.0);
					Theme.rounded(g, cx - 4, y, cw + 8, ROW_H - 1, 2, Theme.withAlpha(Theme.PRIMARY, Math.round(0x50 * f * pulse)));
				}
			}
			rowHover(g, mx, my, cx, y, cw, areaTop, areaBottom);
			drawRowLabel(g, cx, y, setting.name());
			if (setting instanceof BooleanSetting b) {
				MenuDraw.toggle(g, controlRight - Ui.TOGGLE_W, y + 5, b, b.get());
				addRowHit(cx, y, cw, ROW_H, areaTop, areaBottom, b::toggle);
			} else if (setting instanceof NumberSetting n) {
				drawSlider(g, mx, my, n, controlRight, y, areaTop, areaBottom);
			} else if (setting instanceof ModeSetting mode) {
				drawMode(g, mx, my, mode, controlRight, y, areaTop, areaBottom);
			} else if (setting instanceof ColorSetting c) {
				drawColors(g, mx, my, c, cx, controlRight, y, areaTop, areaBottom);
			}
			rowVeil(g, cx, y, cw, ROW_H, row++);
			y += ROW_H;
		}
		g.disableScissor();
		if (scroll > 0.5) g.fillGradient(cx0 - 2, areaTop, cx0 + cw + 2, areaTop + 6, 0xE00C0C15, 0);
		if (scroll < maxScroll - 0.5) g.fillGradient(cx0 - 2, areaBottom - 8, cx0 + cw + 2, areaBottom, 0, 0xE00C0C15);
		drawScrollbar(g, cx0 + cw + 4, areaTop, areaH);

		// Bottom buttons.
		int by = py + ph - 26;
		int resetW = font.width("Reset to default") + 16;
		boolean resetHover = Ui.inside(mx, my, cx, by, resetW, 18);
		float rh = Ui.approach("menu.reset", resetHover, 120f);
		Theme.rounded(g, cx, by, resetW, 18, 2, Theme.withAlpha(0xFFFFFF, 0x1A + Math.round(0x19 * rh)));
		g.centeredText(font, "Reset to default", cx + resetW / 2, by + 5, Theme.mix(Theme.TEXT_DIM, Theme.TEXT, rh));
		hits.add(new Hit(cx, by, resetW, 18, m::resetToDefaults));

		if (m instanceof HudModule hud) {
			int ew = font.width("Edit position") + 16;
			int ex = controlRight - ew;
			boolean editHover = Ui.inside(mx, my, ex, by, ew, 18);
			float eh = Ui.approach("menu.editPos", editHover, 120f);
			if (eh > 0.01f) Theme.rounded(g, ex - 1, by - 1, ew + 2, 20, 2, Theme.withAlpha(Theme.LAVENDER, Math.round(0x40 * eh)));
			Theme.rounded(g, ex, by, ew, 18, 2, Theme.mix(Theme.PRIMARY, Theme.PRIMARY_HOVER, eh));
			g.centeredText(font, "Edit position", ex + ew / 2, by + 5, Theme.TEXT);
			hits.add(new Hit(ex, by, ew, 18, () -> minecraft.gui.setScreen(new HudEditorScreen(this, hud))));
		}
	}

	/** Fades a settings row in, each row a little after the one above. */
	private void rowVeil(GuiGraphicsExtractor g, int x, int y, int w, int h, int row) {
		if (!Ui.animations()) return;
		float t = MenuAnim.out(MenuAnim.progress(pageAt + 30L + row * 22L, 200f));
		MenuDraw.veil(g, x - 4, y, w + 8, h, 1 - t);
	}

	private void rowHover(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int top, int bottom) {
		if (my >= top && my < bottom && Ui.inside(mx, my, x - 4, y, w + 8, ROW_H)) {
			Theme.rounded(g, x - 4, y, w + 8, ROW_H - 1, 2, 0x0BFFFFFF);
		}
	}

	private void drawSlider(GuiGraphicsExtractor g, int mx, int my, NumberSetting n, int controlRight, int y, int top, int bottom) {
		int sw = 110;
		int sx = controlRight - sw;
		int trackY = y + ROW_H / 2;
		boolean active = dragging == n;
		boolean hover = Ui.inside(mx, my, sx - 3, y, sw + 6, ROW_H) && my >= top && my < bottom;
		float grow = Ui.approach("grow:" + n.id() + "@" + System.identityHashCode(n), hover || active, 120f);
		float shown = Ui.approach(n, (float) n.fraction(), active ? 50f : 160f);
		MenuDraw.slider(g, sx, trackY, sw, shown, grow);
		// The value lights up in a little pill while it is being dragged.
		String value = n.format();
		int vw = font.width(value);
		int vx = sx - 8 - vw;
		float act = Ui.approach("act:" + n.id() + "@" + System.identityHashCode(n), active, 120f);
		if (act > 0.01f) Theme.rounded(g, vx - 4, y + 3, vw + 8, 14, 2, Theme.withAlpha(Theme.PRIMARY, Math.round(0x90 * act)));
		g.text(font, value, vx, y + 6, Theme.mix(Theme.TEXT_DIM, Theme.TEXT, Math.max(act, grow * 0.6f)), false);
		addRowHit(sx - 3, y, sw + 6, ROW_H, top, bottom, () -> {
			dragging = n;
			dragX = sx;
			dragW = sw;
			dragLastValue = n.get();
			soundHandled = true;
		});
	}

	private void drawMode(GuiGraphicsExtractor g, int mx, int my, ModeSetting mode, int controlRight, int y, int top, int bottom) {
		int mw = 0;
		for (String option : mode.options()) mw = Math.max(mw, font.width(option));
		mw += 28;
		int mx0 = controlRight - mw;
		boolean leftHover = Ui.inside(mx, my, mx0, y + 3, mw / 2, 14) && my >= top && my < bottom;
		boolean rightHover = Ui.inside(mx, my, mx0 + mw / 2, y + 3, mw - mw / 2, 14) && my >= top && my < bottom;
		Theme.rounded(g, mx0, y + 3, mw, 14, 2, leftHover || rightHover ? 0x26FFFFFF : 0x1AFFFFFF);
		g.text(font, "‹", mx0 + 4 - (leftHover ? 1 : 0), y + 6, leftHover ? Theme.LAVENDER : Theme.TEXT_FAINT, false);
		g.text(font, "›", mx0 + mw - 8 + (rightHover ? 1 : 0), y + 6, rightHover ? Theme.LAVENDER : Theme.TEXT_FAINT, false);
		// The new value slides in from the side it was cycled toward.
		long[] change = modeChange.get(mode);
		int slide = 0;
		int color = Theme.TEXT;
		if (change != null) {
			float t = MenuAnim.out(MenuAnim.progress(change[0], 200f));
			slide = Math.round((1 - t) * 8 * change[1]);
			color = Theme.mix(Theme.TEXT_FAINT, Theme.TEXT, t);
		}
		g.enableScissor(mx0 + 10, y + 3, mx0 + mw - 10, y + 17);
		g.centeredText(font, mode.get(), mx0 + mw / 2 + slide, y + 6, color);
		g.disableScissor();
		// Which option of how many, as small dots under the value.
		int count = mode.options().size();
		if (count > 1 && count <= 8) {
			int index = mode.options().indexOf(mode.get());
			int dx = mx0 + mw / 2 - (count * 3 - 1) / 2;
			for (int i = 0; i < count; i++) g.fill(dx + i * 3, y + 15, dx + i * 3 + 2, y + 16, i == index ? Theme.LAVENDER : 0x30FFFFFF);
		}
		addRowHit(mx0, y + 3, mw / 2, 14, top, bottom, () -> {
			mode.cycle(-1);
			modeChange.put(mode, new long[] {System.currentTimeMillis(), -1});
		});
		addRowHit(mx0 + mw / 2, y + 3, mw - mw / 2, 14, top, bottom, () -> {
			mode.cycle(1);
			modeChange.put(mode, new long[] {System.currentTimeMillis(), 1});
		});
	}

	private void drawColors(GuiGraphicsExtractor g, int mx, int my, ColorSetting c, int labelX, int controlRight, int y, int top, int bottom) {
		// A chip of the current colour right after the label.
		int chipX = labelX + font.width(c.name()) + 6;
		g.fill(chipX - 1, y + 5, chipX + 8, y + 14, 0x40FFFFFF);
		g.fill(chipX, y + 6, chipX + 7, y + 13, c.get());

		int count = ColorSetting.PALETTE.length;
		int size = 9;
		int gap = 2;
		int sx = controlRight - count * (size + gap) + gap;
		int selected = -1;
		for (int i = 0; i < count; i++) if (ColorSetting.PALETTE[i] == c.get()) selected = i;
		// The selection ring glides from swatch to swatch.
		if (selected >= 0) {
			float ring = Ui.approach(c, (float) selected, 160f);
			int rx = sx + Math.round(ring * (size + gap));
			g.outline(rx - 2, y + 3, size + 4, size + 4, Theme.withAlpha(Theme.LAVENDER, 0x70));
			g.outline(rx - 1, y + 4, size + 2, size + 2, Theme.TEXT);
		}
		for (int i = 0; i < count; i++) {
			int color = ColorSetting.PALETTE[i];
			int x = sx + i * (size + gap);
			boolean hover = Ui.inside(mx, my, x, y + 4, size, size + 2) && my >= top && my < bottom;
			int grow = hover && i != selected ? 1 : 0;
			g.fill(x - grow, y + 5 - grow, x + size + grow, y + 5 + size + grow, color);
			final int index = i;
			addRowHit(x, y + 4, size, size + 2, top, bottom, () -> {
				c.set(color);
				MenuSounds.swatch(index, count);
				soundHandled = true;
			});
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

	/** Runs a click's action with feedback: toggle tones and a bigger burst when something switched. */
	private void runWithFeedback(Runnable action, double x, double y) {
		int before = switchedOn();
		soundHandled = false;
		action.run();
		int after = switchedOn();
		if (after != before) {
			MenuSounds.toggle(after > before);
			ClickFx.spawn(x, y, after > before ? 1.2f : 0.7f);
		} else {
			if (!soundHandled) StellarSounds.click();
			ClickFx.spawn(x, y, 1f);
		}
		soundHandled = false;
		StellarConfig.save();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (closingAt != 0) return true;
		// Waiting for a key: a side or middle mouse button becomes the key; a left click cancels.
		if (binding && settingsFor != null) {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) settingsFor.bind().setKey(InputConstants.Type.MOUSE.getOrCreate(event.button()));
			binding = false;
			StellarConfig.save();
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		keyboardFocus = false;
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit hit = hits.get(i);
			if (hit.contains(event.x(), event.y())) {
				runWithFeedback(() -> {
					hit.action().run();
					if (dragging != null) {
						dragging.setFraction((event.x() - dragX) / dragW);
						if (dragging.get() != dragLastValue) {
							dragLastValue = dragging.get();
							MenuSounds.sliderTick(dragging.fraction());
						} else {
							StellarSounds.click();
						}
					}
				}, event.x(), event.y());
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (dragging != null) {
			dragging.setFraction((event.x() - dragX) / dragW);
			if (dragging.get() != dragLastValue) {
				dragLastValue = dragging.get();
				MenuSounds.sliderTick(dragging.fraction());
			}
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
			scrollTarget = Math.max(0, Math.min(maxScroll, scrollTarget - scrollY * 28));
		}
		return true;
	}

	/** Moves the keyboard focus by delta cards and scrolls so it stays in view. */
	private void moveFocus(int delta) {
		int count = shownEntries.size();
		if (count == 0) return;
		int next = focus < 0 ? 0 : Math.max(0, Math.min(count - 1, focus + delta));
		if (!keyboardFocus) {
			keyboardFocus = true;
			next = Math.max(0, focus);
			focusX = Float.NaN;
		}
		if (next != focus || Float.isNaN(focusX)) MenuSounds.focus();
		focus = next;
		int rowTop = (focus / shownCols) * (CARD_H + GAP);
		if (rowTop < scrollTarget) scrollTarget = rowTop;
		if (rowTop + CARD_H > scrollTarget + gridH) scrollTarget = rowTop + CARD_H - gridH;
	}

	/** Enter on the focused card: switch it or open it; with Shift, open its settings. */
	private void activateFocus(boolean settings) {
		if (focus < 0 || focus >= shownEntries.size()) return;
		Entry e = shownEntries.get(focus);
		double cx = Float.isNaN(focusX) ? width / 2.0 : focusX + shownCardW / 2.0;
		double cy = Float.isNaN(focusY) ? height / 2.0 : focusY + CARD_H / 2.0;
		if (e.group() != null) {
			runWithFeedback(() -> openGroupCard(e.group()), cx, cy);
		} else if (settings) {
			MenuSearch.Match match = query.isEmpty() ? MenuSearch.NONE : matchOf(e.module());
			runWithFeedback(() -> openSettings(e.module(), match.setting()), cx, cy);
		} else {
			runWithFeedback(cardAction(e.module()), cx, cy);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (closingAt != 0) return true;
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
		// Esc steps back one layer at a time: settings page, open group, search text, then the menu.
		if (event.isEscape() && settingsFor != null) {
			backFromSettings();
			return true;
		}
		if (event.isEscape() && openGroup != null) {
			backFromGroup();
			return true;
		}
		if (event.isEscape() && !query.isEmpty()) {
			setQuery("");
			StellarSounds.play(StellarSounds.CLOSE, 1.4f, 0.25f);
			return true;
		}
		if (settingsFor == null) {
			switch (event.key()) {
				case InputConstants.KEY_LEFT -> {
					moveFocus(-1);
					return true;
				}
				case InputConstants.KEY_RIGHT -> {
					moveFocus(1);
					return true;
				}
				case InputConstants.KEY_UP -> {
					moveFocus(-shownCols);
					return true;
				}
				case InputConstants.KEY_DOWN -> {
					moveFocus(shownCols);
					return true;
				}
				case InputConstants.KEY_RETURN, InputConstants.KEY_NUMPADENTER -> {
					if (keyboardFocus) activateFocus(Ui.shift(event));
					return true;
				}
				default -> {
				}
			}
		}
		if (event.key() == InputConstants.KEY_BACKSPACE && settingsFor == null && !query.isEmpty()) {
			setQuery(Ui.ctrl(event) ? "" : query.substring(0, query.length() - 1));
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (closingAt != 0) return true;
		if (settingsFor == null && event.isAllowedChatCharacter() && query.length() < 32) {
			if (query.isEmpty() && event.codepointAsString().isBlank()) return true;
			setQuery(query + event.codepointAsString());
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
