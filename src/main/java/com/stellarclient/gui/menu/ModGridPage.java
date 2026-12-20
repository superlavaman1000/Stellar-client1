package com.stellarclient.gui.menu;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Module;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.module.Modules;
import com.stellarclient.performance.OptimizationMods;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Label;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.Button;
import com.stellarclient.ui.widgets.Dropdown;
import com.stellarclient.ui.widgets.FilterTabs;
import com.stellarclient.ui.widgets.IconButton;
import com.stellarclient.ui.widgets.ModCard;
import com.stellarclient.ui.widgets.SearchField;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * The mod menu's main page: a filter row (pills or, when narrow, a dropdown; search; favourites; grid/list)
 * over a smoothly scrolling grid of {@link MenuCard}s or a two-column list of {@link ModListRow}s.
 *
 * <p>"All" shows every section under its own heading, with related small mods folded into group cards and
 * rarely used ones behind "Show more". Searching looks through every mod (ranked by {@link MenuSearch}:
 * names, initials, aliases, setting names, descriptions) whatever filter or group is open.
 */
public final class ModGridPage extends Node {
	public enum View { GRID, LIST }

	public static final String ALL = "all";
	public static final String NEW = "new";
	private static final float ROW_GAP = 8;
	private static final float MIN_CARD_W = 118;
	/** The list view goes to two columns only when each row keeps room for a name beside its NEW badge, pill and buttons. */
	private static final float LIST_TWO_COLUMNS = 500;

	// Remembered while the game runs, so the menu reopens the way it was left.
	static String filter = ALL;
	static boolean favoritesOnly;
	static View view = View.GRID;

	private static com.stellarclient.settings.CustomizeModule custom() {
		return Modules.CUSTOMIZE;
	}

	private static boolean compact() {
		return custom().menuDensity.is(com.stellarclient.settings.CustomizeModule.COMPACT);
	}

	private static float cardH() {
		return compact() ? ModCard.COMPACT_HEIGHT : ModCard.HEIGHT;
	}

	private static float rowH() {
		return compact() ? ModListRow.COMPACT_HEIGHT : ModListRow.HEIGHT;
	}

	/** Every mod in the order the Customize page asks for: favourites first, then A to Z or enabled first. */
	private static List<Module> ordered() {
		com.stellarclient.settings.CustomizeModule c = custom();
		boolean az = c.menuSort.is(com.stellarclient.settings.CustomizeModule.SORT_AZ);
		boolean on = c.menuSort.is(com.stellarclient.settings.CustomizeModule.SORT_ENABLED);
		boolean favs = c.favoritesFirst.get();
		if (!az && !on && !favs) return Modules.all();
		List<Module> list = new ArrayList<>(Modules.all());
		Comparator<Module> order = Comparator.comparingInt(m -> favs && m.favorite ? 0 : 1);
		if (on) order = order.thenComparingInt(m -> m.enabled && m.hasToggle() ? 0 : 1);
		if (az) order = order.thenComparing(m -> m.name().toLowerCase(Locale.ROOT));
		list.sort(order); // stable: the usual menu order breaks ties
		return list;
	}

	/** What decides the layout, so a change on the Customize page rebuilds the page. */
	private static String layoutKey() {
		com.stellarclient.settings.CustomizeModule c = custom();
		return c.menuView.get() + c.menuDensity.get() + c.menuSort.get() + c.favoritesFirst.get();
	}

	private String builtFor = "";

	private final BiConsumer<Module, String> openSettings;
	private final Consumer<Module> openPage;
	private final Map<String, String> filterNames = new LinkedHashMap<>();
	private final FilterTabs tabs;
	private final Dropdown filterDrop;
	public final SearchField search;
	private final IconButton favorites;
	private final ViewToggle viewToggle;
	private final ScrollPanel scroll;
	private final Content content;
	private final Empty empty;
	private ModuleGroups.Group openGroup;
	private boolean dirty = true;
	private boolean keepScroll;
	private int favoriteCount = -1;

	public ModGridPage(BiConsumer<Module, String> openSettings, Consumer<Module> openPage) {
		com.stellarclient.settings.CustomizeModule cm = custom();
		view = cm.menuView.is(com.stellarclient.settings.CustomizeModule.VIEW_LIST) ? View.LIST : View.GRID;
		if (cm.menuOpenOn.is(com.stellarclient.settings.CustomizeModule.OPEN_ALL)) {
			filter = ALL;
			favoritesOnly = false;
		} else if (cm.menuOpenOn.is(com.stellarclient.settings.CustomizeModule.OPEN_SAVED)) {
			filter = cm.menuLast.get();
		}
		this.openSettings = openSettings;
		this.openPage = openPage;
		filterNames.put("All", ALL);
		filterNames.put("New", NEW);
		for (ModuleGroups.Section s : ModuleGroups.SECTIONS) filterNames.put(s.id().equals("more") ? "More" : s.name(), s.id());
		List<String> names = new ArrayList<>(filterNames.keySet());
		tabs = add(new FilterTabs(names, this::selectedPill, n -> setFilter(filterNames.get(n))));
		tabs.icon("New", Icons.SPARKLE);
		filterDrop = add(new Dropdown(names, this::filterName, n -> setFilter(filterNames.get(n))));
		search = add(new SearchField("Search mods and settings"));
		search.maxLength(40);
		search.onChange(q -> markDirty(false));
		favorites = add(new IconButton(Icons.HEART, () -> {
			favoritesOnly = !favoritesOnly;
			openGroup = null;
			markDirty(false);
		}).selected(() -> favoritesOnly).iconScale(0.55f).tooltip("Favourites only"));
		viewToggle = add(new ViewToggle());
		scroll = add(new ScrollPanel());
		scroll.autoFit = true;
		scroll.bottomPad = 10;
		scroll.step = 32;
		content = scroll.add(new Content());
		empty = add(new Empty());
	}

	/** No pill is lit while the favourites or a search are shown instead of the filter. */
	private String selectedPill() {
		return favoritesOnly || !search.value().isEmpty() ? "" : filterName();
	}

	private String filterName() {
		for (Map.Entry<String, String> e : filterNames.entrySet()) if (e.getValue().equals(filter)) return e.getKey();
		return "All";
	}

	private void setFilter(String id) {
		if (id == null) return;
		filter = id;
		custom().menuLast.set(id);
		favoritesOnly = false;
		search.setValue("");
		openGroup = null;
		markDirty(false);
	}

	/** Shows only the mods of one section ("hud", "pvp"...), "all" or "new". */
	public void filter(String id) {
		setFilter(id);
	}

	/** The section shown ("all", "new", "hud", "performance"...), whatever search or favourites lie over it. */
	public String filterId() {
		return filter;
	}

	/** True while the page shows just this section: no search, favourites or open group over it. */
	public boolean showingSection(String id) {
		return filter.equals(id) && !favoritesOnly && openGroup == null && search.value().trim().isEmpty();
	}

	public void view(View v) {
		custom().menuView.set(v == View.LIST ? com.stellarclient.settings.CustomizeModule.VIEW_LIST : com.stellarclient.settings.CustomizeModule.VIEW_GRID);
		if (view == v) return;
		view = v;
		markDirty(true);
	}

	public void favoritesOnly(boolean on) {
		favoritesOnly = on;
		markDirty(false);
	}

	public void openGroup(ModuleGroups.Group group) {
		openGroup = group;
		markDirty(false);
	}

	public ModuleGroups.Group openGroup() {
		return openGroup;
	}

	public void markDirty(boolean keepScroll) {
		dirty = true;
		this.keepScroll = keepScroll;
	}

	/** Esc on this page: clears the search, then closes an open group. False when there was nothing to undo. */
	public boolean back() {
		if (!search.value().isEmpty()) {
			search.setValue("");
			markDirty(false);
			return true;
		}
		if (openGroup != null) {
			openGroup = null;
			markDirty(false);
			return true;
		}
		return false;
	}

	/** Moves the list one row of cards up or down (arrow keys). */
	public void scrollRows(int dir) {
		float pitch = view == View.GRID ? cardH() + ROW_GAP : rowH() + 6;
		scroll.scrollTo(scroll.scrollY() + dir * pitch, false);
	}

	public float scrollY() {
		return scroll.scrollY();
	}

	/** The first card or row shown (for tests). */
	public Node firstItem() {
		for (Block b : content.blocks) if (!b.items.isEmpty()) return b.items.get(0);
		return null;
	}

	/** A card or row for a module (for tests), or null. */
	public Node itemFor(Module m) {
		for (Block b : content.blocks) {
			for (Node n : b.items) {
				if (n instanceof MenuCard c && c.module() == m) return n;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ building

	private static ModuleGroups.Section section(String sectionId) {
		for (ModuleGroups.Section s : ModuleGroups.SECTIONS) if (s.id().equals(sectionId)) return s;
		return null;
	}

	/** alone: the section is shown by itself (its pill), so modules it borrows from other sections count too. */
	private static boolean inSection(Module m, String sectionId, boolean alone) {
		if (sectionId.equals(ALL)) return true;
		ModuleGroups.Section s = section(sectionId);
		return s != null && (s.categories().contains(m.category()) || alone && s.alsoIds().contains(m.id()));
	}

	/** Unfolded sections (Optimizations) show every module as its own card: no groups, nothing behind "Show more". */
	private static boolean unfolded(String sectionId) {
		ModuleGroups.Section s = section(sectionId);
		return s != null && s.unfolded();
	}

	/** Cards of one section: groups fold their members, rarely used mods wait behind "Show more". */
	private List<Node> sectionItems(String sectionId, Set<ModuleGroups.Group> seen) {
		return sectionItems(sectionId, seen, false);
	}

	private List<Node> sectionItems(String sectionId, Set<ModuleGroups.Group> seen, boolean alone) {
		boolean flat = unfolded(sectionId);
		List<Node> items = new ArrayList<>();
		// A to Z: a group sorts by its own name, not by the name of its first member.
		boolean az = custom().menuSort.is(com.stellarclient.settings.CustomizeModule.SORT_AZ);
		boolean favs = custom().favoritesFirst.get();
		List<String> keys = new ArrayList<>();
		for (Module m : ordered()) {
			if (!inSection(m, sectionId, alone)) continue;
			// In "All", a grouped module keeps to its group's card (no doubles); shown alone, it gets its own.
			ModuleGroups.Group g = flat && alone ? null : ModuleGroups.groupOf(m);
			if (g != null) {
				if (seen.add(g)) {
					items.add(groupItem(g));
					keys.add("1" + g.name().toLowerCase(Locale.ROOT));
				}
				continue;
			}
			if (!StellarConfig.menuShowAll && !flat && ModuleGroups.advanced(m)) continue;
			items.add(moduleItem(m, null));
			keys.add((favs && m.favorite ? "0" : "1") + m.name().toLowerCase(Locale.ROOT));
		}
		if (az) {
			List<Integer> idx = new ArrayList<>();
			for (int i = 0; i < items.size(); i++) idx.add(i);
			idx.sort(Comparator.comparing(keys::get));
			List<Node> sorted = new ArrayList<>();
			for (int i : idx) sorted.add(items.get(i));
			return sorted;
		}
		return items;
	}

	private int hiddenCount(String sectionId) {
		int n = 0;
		for (Module m : Modules.all()) {
			if (!inSection(m, sectionId, false) || ModuleGroups.groupOf(m) != null || !ModuleGroups.advanced(m)) continue;
			if (sectionId.equals(ALL) ? unfolded(sectionOf(m)) : unfolded(sectionId)) continue;
			n++;
		}
		return n;
	}

	/** The section a module's category is in, or "" for none. */
	private static String sectionOf(Module m) {
		for (ModuleGroups.Section s : ModuleGroups.SECTIONS) if (s.categories().contains(m.category())) return s.id();
		return "";
	}

	private Node moduleItem(Module m, String matchedSetting) {
		Runnable settings = () -> openSettings.accept(m, matchedSetting);
		Runnable page = () -> openPage.accept(m);
		return view == View.GRID ? MenuCard.of(m, settings, page, matchedSetting).compact(compact())
			: ModListRow.of(m, settings, page, matchedSetting).compact(compact());
	}

	private Node groupItem(ModuleGroups.Group g) {
		Runnable open = () -> openGroup(g);
		return view == View.GRID ? MenuCard.group(g, open).compact(compact()) : ModListRow.group(g, open).compact(compact());
	}

	private void rebuild() {
		dirty = false;
		content.clear();
		String q = search.value().trim();
		String emptyText = null;
		if (!q.isEmpty()) {
			List<Module> found = new ArrayList<>();
			Map<Module, MenuSearch.Match> matches = new java.util.IdentityHashMap<>();
			for (Module m : Modules.all()) {
				MenuSearch.Match match = MenuSearch.match(m, q);
				if (match.hit()) {
					found.add(m);
					matches.put(m, match);
				}
			}
			found.sort(Comparator.comparingInt((Module m) -> -matches.get(m).score()).thenComparing(Module::name));
			List<Node> items = new ArrayList<>();
			for (Module m : found) items.add(moduleItem(m, matches.get(m).setting()));
			if (items.isEmpty()) emptyText = "No mods or settings match \"" + q + "\".";
			else content.add(new Heading(null, found.size() == 1 ? "1 RESULT" : found.size() + " RESULTS", null, null), items);
		} else if (openGroup != null) {
			List<Node> items = new ArrayList<>();
			for (Module m : openGroup.members()) items.add(moduleItem(m, null));
			ModuleGroups.Group g = openGroup;
			content.add(new GroupHeading(g), items);
		} else if (favoritesOnly) {
			List<Node> items = new ArrayList<>();
			for (Module m : ordered()) if (m.favorite) items.add(moduleItem(m, null));
			if (items.isEmpty()) emptyText = "Click the heart on a mod to keep it here.";
			else content.add(new Heading(Icons.HEART, "FAVOURITES", items.size() + (items.size() == 1 ? " mod" : " mods"), null), items);
		} else if (filter.equals(NEW)) {
			List<Node> items = new ArrayList<>();
			for (Module m : ordered()) if (ModuleGroups.isNew(m)) items.add(moduleItem(m, null));
			if (items.isEmpty()) emptyText = "Nothing new right now.";
			else content.add(new Heading(Icons.SPARKLE, "NEW IN STELLAR", items.size() + (items.size() == 1 ? " mod" : " mods"), null), items);
		} else if (filter.equals(ALL)) {
			Set<ModuleGroups.Group> seen = new HashSet<>();
			for (ModuleGroups.Section s : ModuleGroups.SECTIONS) {
				List<Node> items = sectionItems(s.id(), seen);
				if (items.isEmpty()) continue;
				String id = s.id();
				content.add(new Heading(Icons.section(id), s.name().toUpperCase(Locale.ROOT), count(items), () -> setFilter(id)), items);
			}
			addShowMore(hiddenCount(ALL));
		} else {
			List<Node> items = sectionItems(filter, new HashSet<>(), true);
			if (items.isEmpty()) emptyText = "No mods here yet.";
			else if (filter.equals(ModuleGroups.OPTIMIZATIONS)) content.add(new Heading(Icons.section(filter), "OPTIMIZATIONS", OptimizationMods.summary(), null), items);
			else content.add(null, items);
			addShowMore(hiddenCount(filter));
		}
		empty.text = emptyText;
		empty.visible = emptyText != null;
		layoutContent();
		// Staggered entrance: each item fades and rises in a moment after the one before (capped).
		int i = 0;
		for (Block b : content.blocks) {
			if (b.head != null) b.head.enter(Math.min(i * Tokens.STAGGER_MS, Tokens.STAGGER_MAX_MS));
			for (Node n : b.items) {
				if (n.y - content.y > scroll.h + scroll.scrollY() + 40) break;
				n.enter(Math.min(i++ * Tokens.STAGGER_MS * 0.6f, Tokens.STAGGER_MAX_MS));
			}
		}
		if (!keepScroll) scroll.scrollTo(0, true);
		keepScroll = false;
	}

	private static String count(List<Node> items) {
		int n = 0;
		for (Node item : items) {
			if (item instanceof MenuCard c && c.group() != null) n += c.group().members().size();
			else if (item instanceof ModListRow r && r.group() != null) n += r.group().members().size();
			else n++;
		}
		return n + (n == 1 ? " mod" : " mods");
	}

	private void addShowMore(int hidden) {
		if (hidden <= 0) return;
		String text = StellarConfig.menuShowAll ? "Show fewer" : "Show " + hidden + " more " + (hidden == 1 ? "mod" : "mods");
		Button b = Button.ghost(text, () -> {
			StellarConfig.menuShowAll = !StellarConfig.menuShowAll;
			StellarConfig.save();
			markDirty(true);
		}).icon(StellarConfig.menuShowAll ? Icons.SHOW_FEWER : Icons.SHOW_ALL);
		content.showMore = content.add(b);
	}

	private void layoutContent() {
		float cw = Math.max(40, scroll.w - 12);
		content.bounds(scroll.x + 2, scroll.y + 6, cw, content.measure(cw));
	}

	// ------------------------------------------------------------------ frame

	@Override
	protected void layout() {
		float rowH = Tokens.H_CONTROL;
		float rx = x + w;
		viewToggle.bounds(rx - 36, y, 36, rowH);
		rx -= 36 + 4;
		favorites.bounds(rx - rowH, y, rowH, rowH);
		rx -= rowH + 6;
		// Pills when they fit (narrowing the search first), else a dropdown.
		float sw = Math.max(80, Math.min(140, w * 0.27f));
		boolean pills = tabs.prefWidth() <= rx - sw - 10 - x;
		if (!pills && tabs.prefWidth() <= rx - 100 - 10 - x) {
			sw = 100;
			pills = true;
		}
		search.bounds(rx - sw, y, sw, rowH);
		search.setPlaceholder(sw >= 130 ? "Search mods and settings" : "Search");
		float pillsW = search.x - 10 - x;
		tabs.visible = pills;
		filterDrop.visible = !pills;
		if (pills) tabs.bounds(x, y, pillsW, rowH);
		else filterDrop.bounds(x, y, Math.max(filterDrop.prefWidth() + 8, 70), rowH);
		float sy = y + rowH + 6;
		scroll.bounds(x - 2, sy, w + 10, y + h - sy);
		layoutContent();
		empty.bounds(x, sy, w, scroll.h);
	}

	@Override
	public void render(Ctx c) {
		if (favoritesOnly) {
			int n = 0;
			for (Module m : Modules.all()) if (m.favorite) n++;
			if (favoriteCount >= 0 && n != favoriteCount) markDirty(true);
			favoriteCount = n;
		} else {
			favoriteCount = -1;
		}
		String key = layoutKey();
		if (!key.equals(builtFor)) {
			builtFor = key;
			view = custom().menuView.is(com.stellarclient.settings.CustomizeModule.VIEW_LIST) ? View.LIST : View.GRID;
			markDirty(true);
		}
		if (dirty) rebuild();
		super.render(c);
	}

	// ------------------------------------------------------------------ pieces

	private record Block(Node head, List<Node> items) {
	}

	/** Lays out headings, then cards in a grid (or rows in two columns), block after block. */
	private final class Content extends Node {
		final List<Block> blocks = new ArrayList<>();
		Node showMore;

		void clear() {
			clearChildren();
			blocks.clear();
			showMore = null;
		}

		void add(Node head, List<Node> items) {
			if (head != null) add(head);
			for (Node n : items) add(n);
			blocks.add(new Block(head, items));
		}

		float measure(float width) {
			return place(width, false);
		}

		@Override
		protected void renderChildren(Ctx c) {
			// Only what the scroll area shows (the area clips the rest anyway).
			float top = scroll.y + scroll.scrollY() - 12;
			float bottom = top + scroll.h + 24;
			for (Node n : children()) {
				if (n.y + n.h < top || n.y > bottom) continue;
				n.render(c);
			}
		}

		@Override
		protected void layout() {
			place(w, true);
		}

		private float place(float width, boolean apply) {
			float cy = y;
			boolean grid = view == View.GRID;
			boolean tight = compact();
			float gap = grid ? (tight ? 6 : ROW_GAP) : (tight ? 3 : 6);
			// Compact: narrower cards, so up to six fit across.
			int cols = grid ? Math.min(tight ? 6 : 4, Math.max(2, (int) ((width + gap) / ((tight ? 96 : MIN_CARD_W) + gap))))
				: width >= LIST_TWO_COLUMNS ? 2 : 1;
			float cellW = (width - gap * (cols - 1)) / cols;
			float cellH = grid ? cardH() : rowH();
			for (int b = 0; b < blocks.size(); b++) {
				Block block = blocks.get(b);
				if (block.head != null) {
					float hh = block.head.prefHeight();
					if (apply) block.head.bounds(x, cy, width, hh);
					cy += hh + 6;
				}
				// Group cards draw stacked edges above themselves: leave them room.
				cy += grid ? 4 : 0;
				for (int i = 0; i < block.items.size(); i++) {
					int col = i % cols;
					int row = i / cols;
					if (apply) block.items.get(i).bounds(x + col * (cellW + gap), cy + row * (cellH + gap), cellW, cellH);
				}
				int rows = (block.items.size() + cols - 1) / cols;
				cy += rows * (cellH + gap) - gap;
				if (b < blocks.size() - 1) cy += tight ? 9 : 14;
			}
			if (showMore != null) {
				cy += 10;
				float bw = showMore.prefWidth() + 8;
				if (apply) showMore.bounds(x + (width - bw) / 2f, cy, bw, Tokens.H_CONTROL);
				cy += Tokens.H_CONTROL;
			}
			return cy - y;
		}
	}

	/** A section's heading: icon, CAPS name, a hairline and the count; click to show just that section. */
	private static class Heading extends Node {
		private final String icon;
		private final String title;
		private final String count;
		private final Runnable onClick;

		Heading(String icon, String title, String count, Runnable onClick) {
			this.icon = icon;
			this.title = title;
			this.count = count;
			this.onClick = onClick;
			this.h = 14;
		}

		@Override
		public boolean interactive() {
			return onClick != null;
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0 && onClick != null && lx < x + titleRight() + 30;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (inside && onClick != null) {
				Sfx.tab();
				onClick.run();
			}
		}

		private float titleRight() {
			return (icon != null ? 13 : 0) + Text.widthTracked(TextRole.STRONG, title, 0.8f);
		}

		@Override
		protected void draw(Ctx c) {
			float hv = onClick == null ? 0 : hoverAmount();
			float mid = y + h / 2f;
			float tx = x;
			if (icon != null) {
				Icons.draw(c.g, icon, Icons.Weight.FILL, x, mid - 4.5f, 9, Theme.mix(Tokens.accent(), Tokens.accentHover(), hv));
				tx += 13;
			}
			Text.drawTracked(c.g, TextRole.STRONG, title, tx, mid, 0.8f, Theme.mix(Tokens.g(0xFFD5D7DA), Tokens.TEXT, hv));
			float after = x + titleRight() + 8;
			if (hv > 0.02f) {
				Text.drawMid(c.g, TextRole.CAPTION, "See all  ›", after, mid, Theme.withAlpha(Tokens.accentText() & 0xFFFFFF, Math.round(255 * hv)));
				after += Text.width(TextRole.CAPTION, "See all  ›") + 8;
			}
			float right = x + w;
			if (count != null) {
				Text.drawRight(c.g, TextRole.CAPTION, count, right, mid, Tokens.TEXT_FAINT);
				right -= Text.width(TextRole.CAPTION, count) + 8;
			}
			if (right > after) Paint.hline(c.g, after, mid, right - after, 1, Tokens.HAIRLINE);
		}
	}

	/** Heading of an open group: a back button, the group's name and how many of its mods are on. */
	private final class GroupHeading extends Node {
		private final ModuleGroups.Group group;
		private final Label name;

		GroupHeading(ModuleGroups.Group group) {
			this.group = group;
			this.name = new Label(group.name(), TextRole.TITLE);
			add(Button.secondary("Back", () -> {
				openGroup = null;
				markDirty(false);
			}).icon(Icons.BACK).back());
			this.h = Tokens.H_CONTROL;
		}

		@Override
		protected void layout() {
			Node back = children().get(0);
			back.bounds(x, y, back.prefWidth(), h);
		}

		@Override
		protected void draw(Ctx c) {
			float mid = y + h / 2f;
			float tx = x + children().get(0).prefWidth() + 10;
			Icons.draw(c.g, Icons.group(group.id()), Icons.Weight.FILL, tx, mid - 5, 10, Tokens.accentHover());
			name.drawMid(c.g, tx + 14, mid, Tokens.TEXT);
			String count = group.enabledCount() + " of " + group.members().size() + " on";
			Text.drawRight(c.g, TextRole.CAPTION, count, x + w, mid, Tokens.TEXT_FAINT);
			float lx = tx + 14 + name.width() + 8;
			float rx = x + w - Text.width(TextRole.CAPTION, count) - 8;
			if (rx > lx) Paint.hline(c.g, lx, mid, rx - lx, 1, Tokens.HAIRLINE);
		}
	}

	/** Message in the middle of the page when there is nothing to show. */
	private static final class Empty extends Node {
		String text;

		@Override
		protected void draw(Ctx c) {
			if (text == null) return;
			float cx = x + w / 2f;
			float cy = y + Math.min(h / 2f, 70);
			Paint.circle(c.g, cx, cy - 12, 14, Tokens.RAISED);
			Icons.drawCentered(c.g, text.startsWith("Click the heart") ? Icons.HEART : Icons.SEARCH, Icons.Weight.FILL, cx, cy - 12, 13, Tokens.TEXT_MUTED);
			Text.drawCentered(c.g, TextRole.BODY, Text.ellipsize(TextRole.BODY, text, w - 20), cx, cy + 14, Tokens.TEXT_LABEL);
		}
	}

	/** Two joined square buttons: grid view and list view. */
	private final class ViewToggle extends Node {
		@Override
		public boolean interactive() {
			return true;
		}

		@Override
		public boolean focusable() {
			return true;
		}

		@Override
		public String tooltip() {
			return view == View.GRID ? "Switch to the list view" : "Switch to the grid view";
		}

		@Override
		public boolean mouseDown(float lx, float ly, int button) {
			return button == 0;
		}

		@Override
		public void mouseUp(float lx, float ly, int button, boolean inside) {
			if (!inside) return;
			View pick = lx < x + w / 2f ? View.GRID : View.LIST;
			if (pick != view) {
				Sfx.tab();
				view(pick);
			}
		}

		@Override
		public void activate() {
			Sfx.tab();
			view(view == View.GRID ? View.LIST : View.GRID);
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			float r = Tokens.R_CONTROL;
			Paint.rect(c.g, x, y, w, h, r, Theme.mix(Tokens.RAISED, Tokens.RAISED_HOVER, hv * 0.6f));
			float half = w / 2f;
			float selX = view == View.GRID ? x : x + half;
			Paint.rect(c.g, selX + 1, y + 1, half - 2, h - 2, r - 0.5f, Tokens.accent());
			int gridCol = view == View.GRID ? Tokens.onAccent() : Tokens.g(0xFF8E9194);
			int listCol = view == View.LIST ? Tokens.onAccent() : Tokens.g(0xFF8E9194);
			Icons.drawCentered(c.g, Icons.GRID, Icons.Weight.FILL, x + half / 2f, y + h / 2f, 10, gridCol);
			// A list glyph: three rows of a dot and a line.
			float lx = x + half + half / 2f - 4.5f;
			for (int i = 0; i < 3; i++) {
				float ly = y + h / 2f - 3.5f + i * 3.5f;
				Paint.rect(c.g, lx, ly - 0.75f, 1.5f, 1.5f, 0.5f, listCol);
				Paint.rect(c.g, lx + 2.5f, ly - 0.75f, 6.5f, 1.5f, 0.5f, listCol);
			}
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.accent());
		}
	}
}
