package dev.stellarclient.ui;

import dev.stellarclient.StellarClient;
import dev.stellarclient.core.History;
import dev.stellarclient.core.StellarConfig;
import dev.stellarclient.module.Category;
import dev.stellarclient.module.HudModule;
import dev.stellarclient.module.Setting;
import dev.stellarclient.module.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * The Right Shift overlay. Sizes are GUI pixels at the GUI-scale-2 reference (half the spec's physical
 * pixels at 1920x1080), capped at 92% of the viewport. Drawn immediate-mode: each frame rebuilds a list of
 * hit areas that mouse clicks are tested against.
 */
public class StellarScreen extends Screen {
	private static final int PANEL_W = 540;
	private static final int PANEL_H = 340;
	private static final int RAIL_W = 92;
	private static final int INSPECTOR_W = 170;
	private static final int CARD_H = 46;
	private static final int CARD_MIN_W = 128;
	private static final int GAP = 6;
	private static final int ROW_H = 20;

	private static final String ALL = "all";
	private static final String FAVORITES = "favorites";

	private final Screen parent;
	private final History<StellarConfig> history = new History<>(50);
	private final List<Hit> hits = new ArrayList<>();

	private EditBox search;
	private String query = "";
	private String category = ALL;
	private HudModule inspected;
	private double scroll;
	private int maxScroll;

	// Layout, recomputed in init()
	private int px;
	private int py;
	private int pw;
	private int ph;

	private record Hit(int x, int y, int w, int h, Runnable action, int button) {
		boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	public StellarScreen(Screen parent) {
		super(Component.literal("Stellar Client"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		pw = Math.min(PANEL_W, (int) (width * 0.92));
		ph = Math.min(PANEL_H, (int) (height * 0.92));
		px = (width - pw) / 2;
		py = (height - ph) / 2;

		int sx = px + RAIL_W + 8;
		int sw = Math.max(60, searchWidth());
		search = new EditBox(font, sx + 6, py + 14, sw - 12, 10, Component.literal("Search modules"));
		search.setBordered(false);
		search.setMaxLength(48);
		search.setTextColor(Theme.TEXT);
		search.setHint(Component.literal("Search modules"));
		search.setValue(query);
		search.setResponder(v -> {
			query = v;
			scroll = 0;
		});
		addRenderableWidget(search);
	}

	private int searchWidth() {
		// Top row: [search ...][profile][Undo][HUD Editor]
		return pw - RAIL_W - 16 - topRightButtonsWidth() - 8;
	}

	private int topRightButtonsWidth() {
		return profileWidth() + GAP + 40 + GAP + 64;
	}

	private int profileWidth() {
		return Math.min(110, font.width("Profile: " + StellarClient.instanceName()) + 12);
	}

	/** Releases held movement and attack keys so nothing stays pressed while editing. */
	@Override
	public void added() {
		net.minecraft.client.KeyMapping.releaseAll();
		super.added();
	}

	@Override
	public boolean isPauseScreen() {
		return false; // the world, and any multiplayer session, keeps running
	}

	/** World dim only. Vanilla's menu blur is deliberately off so combat stays readable. */
	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		if (minecraft.level != null) {
			g.fill(0, 0, width, height, Theme.WORLD_DIM);
		} else {
			g.fill(0, 0, width, height, Theme.INK);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		hits.clear();
		renderBackground(g, mouseX, mouseY, partialTick);
		Draw.box(g, px, py, pw, ph, Theme.PANEL, Theme.DIVIDER);
		renderRail(g, mouseX, mouseY);
		renderTopRow(g, mouseX, mouseY);

		boolean narrow = pw - RAIL_W < CARD_MIN_W + INSPECTOR_W + 24;
		if (inspected != null && narrow) {
			renderInspector(g, mouseX, mouseY, px + RAIL_W + 1, py + 36, pw - RAIL_W - 2, ph - 37);
		} else {
			int gx = px + RAIL_W + 8;
			int gw = pw - RAIL_W - 16;
			if (inspected != null) {
				gw -= INSPECTOR_W + 8;
				renderInspector(g, mouseX, mouseY, px + pw - INSPECTOR_W - 1, py + 36, INSPECTOR_W, ph - 37);
			}
			renderGrid(g, mouseX, mouseY, gx, py + 40, gw, ph - 48);
		}
		renderConflictWarning(g);
		super.render(g, mouseX, mouseY, partialTick); // search box
	}

	// Rail ----------------------------------------------------------------------------------------

	private void renderRail(GuiGraphics g, int mx, int my) {
		g.fill(px + 1, py + 1, px + RAIL_W, py + ph - 1, Theme.NAV);
		g.fill(px + RAIL_W, py + 1, px + RAIL_W + 1, py + ph - 1, Theme.DIVIDER);
		Draw.star(g, px + 14, py + 15, 5, Theme.TEXT);
		Draw.textScaled(g, font, "S T E L L A R", px + 24, py + 12, 0.75f, Theme.TEXT, false);

		int y = py + 36;
		y = railRow(g, mx, my, y, ALL, "All modules", count(null, false));
		y = railRow(g, mx, my, y, FAVORITES, "Favorites", count(null, true));
		g.fill(px + 8, y + 3, px + RAIL_W - 8, y + 4, Theme.DIVIDER);
		y += 8;
		for (Category c : Category.values()) {
			int n = count(c, false);
			if (n > 0) { // unfinished categories stay hidden until they have modules
				y = railRow(g, mx, my, y, c.name(), c.label, n);
			}
		}
	}

	private int railRow(GuiGraphics g, int mx, int my, int y, String id, String label, int count) {
		boolean active = category.equals(id);
		boolean hover = mx >= px + 1 && mx < px + RAIL_W && my >= y && my < y + 16;
		if (active) {
			g.fill(px + 1, y, px + RAIL_W, y + 16, Theme.alpha(Theme.LAVENDER, 0x26));
			g.fill(px + 1, y, px + 3, y + 16, Theme.LAVENDER); // left marker
		} else if (hover) {
			g.fill(px + 1, y, px + RAIL_W, y + 16, Theme.alpha(Theme.TEXT, 0x0C));
		}
		g.drawString(font, label, px + 10, y + 4, active ? Theme.TEXT : Theme.TEXT_2, false);
		String n = Integer.toString(count);
		g.drawString(font, n, px + RAIL_W - 8 - font.width(n), y + 4, Theme.alpha(Theme.TEXT_2, 0xA0), false);
		hits.add(new Hit(px + 1, y, RAIL_W - 1, 16, () -> {
			category = id;
			scroll = 0;
		}, 0));
		return y + 17;
	}

	private int count(Category c, boolean favoritesOnly) {
		int n = 0;
		for (HudModule m : StellarClient.modules().all()) {
			if ((c == null || m.category == c) && (!favoritesOnly || m.config().favorite)) {
				n++;
			}
		}
		return n;
	}

	// Top row -------------------------------------------------------------------------------------

	private void renderTopRow(GuiGraphics g, int mx, int my) {
		int sx = px + RAIL_W + 8;
		int y = py + 8;
		Draw.box(g, sx, y, searchWidth(), ROW_H, Theme.INK, search.isFocused() ? Theme.CYAN : Theme.DIVIDER);

		int x = px + pw - 8 - topRightButtonsWidth();
		int profW = profileWidth();
		Draw.box(g, x, y, profW, ROW_H, Theme.NAV, Theme.DIVIDER);
		String prof = Draw.ellipsize(font, "Profile: " + StellarClient.instanceName(), profW - 10);
		g.drawString(font, prof, x + 6, y + 6, Theme.TEXT_2, false);
		x += profW + GAP;

		boolean canUndo = history.canUndo();
		Draw.button(g, font, x, y, 40, ROW_H, "Undo", false, canUndo && in(mx, my, x, y, 40, ROW_H), canUndo);
		if (canUndo) {
			hits.add(new Hit(x, y, 40, ROW_H, this::undo, 0));
		}
		x += 40 + GAP;
		Draw.button(g, font, x, y, 64, ROW_H, "HUD Editor", true, in(mx, my, x, y, 64, ROW_H), true);
		hits.add(new Hit(x, y, 64, ROW_H, this::openEditor, 0));
	}

	// Grid ----------------------------------------------------------------------------------------

	private List<HudModule> visibleModules() {
		String q = query.trim().toLowerCase(Locale.ROOT);
		List<HudModule> out = new ArrayList<>();
		for (HudModule m : StellarClient.modules().all()) {
			if (category.equals(FAVORITES) && !m.config().favorite) {
				continue;
			}
			if (!category.equals(ALL) && !category.equals(FAVORITES) && !m.category.name().equals(category)) {
				continue;
			}
			if (!q.isEmpty() && !(m.name.toLowerCase(Locale.ROOT).contains(q)
					|| m.description.toLowerCase(Locale.ROOT).contains(q) || m.id.contains(q))) {
				continue;
			}
			out.add(m);
		}
		out.sort((a, b) -> Boolean.compare(b.config().favorite, a.config().favorite));
		return out;
	}

	private void renderGrid(GuiGraphics g, int mx, int my, int x, int y, int w, int h) {
		List<HudModule> mods = visibleModules();
		if (mods.isEmpty()) {
			String msg = category.equals(FAVORITES) && query.isBlank()
				? "No favorites yet. Star a module to pin it here."
				: "No modules match \"" + query.trim() + "\".";
			g.drawString(font, msg, x + (w - font.width(msg)) / 2, y + 30, Theme.TEXT_2, false);
			return;
		}
		int cols = Math.max(1, Math.min(3, (w + GAP) / (CARD_MIN_W + GAP)));
		int cardW = (w - GAP * (cols - 1)) / cols;
		int rows = (mods.size() + cols - 1) / cols;
		int contentH = rows * CARD_H + (rows - 1) * GAP;
		maxScroll = Math.max(0, contentH - h);
		scroll = Math.max(0, Math.min(maxScroll, scroll));

		g.enableScissor(x, y, x + w, y + h);
		for (int i = 0; i < mods.size(); i++) {
			int cx = x + (i % cols) * (cardW + GAP);
			int cy = y + (i / cols) * (CARD_H + GAP) - (int) scroll;
			if (cy + CARD_H < y || cy > y + h) {
				continue;
			}
			renderCard(g, mods.get(i), cx, cy, cardW, mx, my, y, y + h);
		}
		g.disableScissor();
		if (maxScroll > 0) {
			int barH = Math.max(12, h * h / contentH);
			int barY = y + (int) ((h - barH) * (scroll / maxScroll));
			g.fill(x + w + 2, barY, x + w + 4, barY + barH, Theme.DIVIDER);
		}
	}

	private void renderCard(GuiGraphics g, HudModule m, int x, int y, int w, int mx, int my, int clipTop, int clipBottom) {
		boolean selected = m == inspected;
		boolean hover = in(mx, my, x, y, w, CARD_H) && my >= clipTop && my < clipBottom;
		int fill = selected ? Theme.alpha(Theme.LAVENDER, 0x1F) : hover ? Theme.brighten(Theme.RAISED, 0.04f) : Theme.RAISED;
		Draw.box(g, x, y, w, CARD_H, fill, selected ? Theme.LAVENDER : Theme.DIVIDER);

		// Icon tile
		Draw.box(g, x + 7, y + 7, 16, 16, Theme.NAV, Theme.DIVIDER);
		g.drawString(font, m.monogram, x + 15 - font.width(m.monogram) / 2, y + 11, Theme.LAVENDER, false);

		int textX = x + 29;
		g.drawString(font, Draw.ellipsize(font, m.name, w - 29 - 22), textX, y + 7, Theme.TEXT, false);
		Draw.textScaled(g, font, Draw.ellipsize(font, m.description, (int) ((w - 36) / 0.75f)), textX, y + 18, 0.75f,
			Theme.TEXT_2, false);

		// Favourite star, top right
		boolean fav = m.config().favorite;
		int starX = x + w - 14;
		boolean starHover = in(mx, my, starX - 6, y + 3, 14, 14);
		Draw.star(g, starX, y + 9, 4, fav ? Theme.WARNING : starHover ? Theme.TEXT : Theme.alpha(Theme.TEXT_2, 0x80));

		// Bottom row: state label, gear, switch
		boolean on = m.config().enabled;
		int swX = x + w - 27;
		int swY = y + CARD_H - 15;
		boolean swHover = in(mx, my, swX - 2, swY - 2, 24, 14);
		String state = on ? "On" : "Off";
		Draw.textScaled(g, font, state, swX - 4 - font.width(state) * 0.75f, swY + 2, 0.75f,
			on ? Theme.SUCCESS : Theme.TEXT_2, false);
		Draw.toggle(g, font, swX, swY, on, swHover);
		int gearX = textX;
		boolean gearHover = in(mx, my, gearX - 2, swY - 2, 40, 14);
		Draw.textScaled(g, font, "⚙ Settings", gearX, swY + 2, 0.75f, gearHover ? Theme.CYAN : Theme.TEXT_2, false);

		boolean clickable = my >= clipTop && my < clipBottom;
		if (clickable) {
			// Order matters: later hits win, so the card body goes first.
			hits.add(new Hit(x, Math.max(y, clipTop), w, Math.min(y + CARD_H, clipBottom) - Math.max(y, clipTop),
				() -> inspect(m), 0));
			hits.add(new Hit(gearX - 2, swY - 2, 40, 14, () -> inspect(m), 0));
			hits.add(new Hit(starX - 6, y + 3, 14, 14, () -> change(() -> m.config().favorite = !fav), 0));
			hits.add(new Hit(swX - 2, swY - 2, 24, 14, () -> change(() -> m.config().enabled = !on), 0));
		}
	}

	// Inspector -----------------------------------------------------------------------------------

	private void renderInspector(GuiGraphics g, int mx, int my, int x, int y, int w, int h) {
		HudModule m = inspected;
		g.fill(x, y, x + w, y + h, Theme.NAV);
		g.fill(x, y, x + 1, y + h, Theme.DIVIDER);
		int ix = x + 8;
		int iw = w - 16;
		int cy = y + 8;

		// Header with close
		g.drawString(font, Draw.ellipsize(font, m.name, iw - 16), ix, cy, Theme.TEXT, false);
		boolean closeHover = in(mx, my, x + w - 18, cy - 3, 14, 14);
		g.drawString(font, "×", x + w - 14, cy, closeHover ? Theme.CYAN : Theme.TEXT_2, false);
		hits.add(new Hit(x + w - 18, cy - 3, 14, 14, () -> inspected = null, 0));
		cy += 12;
		for (var line : font.split(Component.literal(m.description), iw)) {
			g.drawString(font, line, ix, cy, Theme.TEXT_2, false);
			cy += 10;
		}
		String why = m.availability(minecraft);
		if (why != null) {
			cy += 2;
			for (var line : font.split(Component.literal("ⓘ " + why), iw)) {
				g.drawString(font, line, ix, cy, Theme.WARNING, false);
				cy += 10;
			}
		}

		// Preview
		cy += 4;
		int prevH = 52;
		Draw.box(g, ix, cy, iw, prevH, Theme.INK, Theme.DIVIDER);
		Size base = m.measure(minecraft, font, true);
		if (base != null) {
			float s = Math.min(1f, Math.min((iw - 8) / (float) base.w(), (prevH - 8) / (float) base.h()));
			g.enableScissor(ix + 1, cy + 1, ix + iw - 1, cy + prevH - 1);
			g.pose().pushPose();
			g.pose().translate(ix + (iw - base.w() * s) / 2f, cy + (prevH - base.h() * s) / 2f, 0);
			g.pose().scale(s, s, 1);
			m.render(g, minecraft, font, base);
			g.pose().popPose();
			g.disableScissor();
			if (m.isShowingSample()) {
				sampleTag(g, ix + 3, cy + 3);
			}
		}
		cy += prevH + 8;

		// Enabled + settings
		cy = settingRow(g, mx, my, ix, cy, iw, "Enabled", m.config().enabled ? "On" : "Off", true,
			m.config().enabled, () -> change(() -> m.config().enabled = !m.config().enabled), null);
		for (Setting s : m.settings()) {
			String v = m.get(s);
			Runnable next = () -> change(() -> m.config().settings.put(s.id, s.step(v, 1)));
			Runnable prev = s.type == Setting.Type.BOOL ? null : () -> change(() -> m.config().settings.put(s.id, s.step(v, -1)));
			cy = settingRow(g, mx, my, ix, cy, iw, s.label, s.display(v), s.type == Setting.Type.BOOL, v.equals("true"), next, prev);
			if (cy > y + h - 40) {
				break;
			}
		}

		String note = m.dataNote();
		if (note != null && cy < y + h - 52) {
			cy += 4;
			for (var line : font.split(Component.literal(note), (int) (iw / 0.75f))) {
				g.pose().pushPose();
				g.pose().translate(ix, cy, 0);
				g.pose().scale(0.75f, 0.75f, 1);
				g.drawString(font, line, 0, 0, Theme.alpha(Theme.TEXT_2, 0xC0), false);
				g.pose().popPose();
				cy += 8;
			}
		}

		int by = y + h - 8 - ROW_H;
		boolean resetHover = in(mx, my, ix, by, iw, ROW_H);
		Draw.button(g, font, ix, by, iw, ROW_H, "Reset to defaults", false, resetHover, true);
		hits.add(new Hit(ix, by, iw, ROW_H, () -> change(() -> StellarClient.modules().reset(m)), 0));
	}

	private int settingRow(GuiGraphics g, int mx, int my, int x, int y, int w, String label, String value, boolean isBool,
			boolean on, Runnable next, Runnable prev) {
		boolean hover = in(mx, my, x, y, w, 16);
		if (hover) {
			g.fill(x - 4, y, x + w + 4, y + 16, Theme.alpha(Theme.TEXT, 0x0A));
		}
		g.drawString(font, Draw.ellipsize(font, label, w - 70), x, y + 4, Theme.TEXT, false);
		if (isBool) {
			String st = on ? "On" : "Off";
			Draw.textScaled(g, font, st, x + w - 24 - font.width(st) * 0.75f, y + 5, 0.75f, on ? Theme.SUCCESS : Theme.TEXT_2,
				false);
			Draw.toggle(g, font, x + w - 20, y + 3, on, hover);
			hits.add(new Hit(x, y, w, 16, next, 0));
		} else {
			String v = "< " + value + " >";
			g.drawString(font, v, x + w - font.width(v), y + 4, hover ? Theme.CYAN : Theme.LAVENDER, false);
			hits.add(new Hit(x, y, w, 16, next, 0));
			hits.add(new Hit(x, y, w, 16, prev, 1)); // right click steps back
		}
		return y + 17;
	}

	private void sampleTag(GuiGraphics g, int x, int y) {
		String s = "SAMPLE";
		int w = (int) (font.width(s) * 0.75f) + 6;
		Draw.box(g, x, y, w, 9, Theme.WARNING, 0);
		Draw.textScaled(g, font, s, x + 3, y + 2, 0.75f, Theme.ON_LAVENDER, false);
	}

	// Keybind conflicts ---------------------------------------------------------------------------

	private void renderConflictWarning(GuiGraphics g) {
		KeyMapping overlay = StellarClient.overlayKey();
		List<String> clashes = new ArrayList<>();
		for (KeyMapping km : minecraft.options.keyMappings) {
			if (km != overlay && !km.isUnbound() && km.same(overlay)) {
				clashes.add(Component.translatable(km.getName()).getString());
			}
		}
		if (!clashes.isEmpty()) {
			String msg = "⚠ " + overlay.getTranslatedKeyMessage().getString() + " also triggers: "
				+ String.join(", ", clashes) + ". Change it in Controls.";
			msg = Draw.ellipsize(font, msg, pw - 16);
			g.drawString(font, msg, px + 8, py + ph + 4, Theme.WARNING, true);
		}
	}

	// Actions -------------------------------------------------------------------------------------

	private void inspect(HudModule m) {
		inspected = m;
	}

	/** Applies a config change with an undo point and saves in the background. */
	private void change(Runnable mutation) {
		history.push(StellarClient.modules().snapshot());
		mutation.run();
		StellarClient.modules().save();
	}

	private void undo() {
		StellarConfig before = history.undo(StellarClient.modules().snapshot());
		if (before != null) {
			String inspectedId = inspected == null ? null : inspected.id;
			StellarClient.modules().restore(before);
			inspected = inspectedId == null ? null : StellarClient.modules().byId(inspectedId).orElse(null);
			StellarClient.modules().save();
		}
	}

	public void openEditor() {
		minecraft.setScreen(new HudEditorScreen(this));
	}

	/** Test hook for the dev harness. */
	public void setQuery(String q) {
		search.setValue(q);
	}

	public void inspectForTest(String id) {
		inspected = StellarClient.modules().byId(id).orElse(null);
	}

	// Input ---------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (super.mouseClicked(mx, my, button)) {
			return true;
		}
		search.setFocused(false);
		for (int i = hits.size() - 1; i >= 0; i--) {
			Hit h = hits.get(i);
			if (h.button == button && h.action != null && h.contains(mx, my)) {
				h.action.run();
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		scroll -= scrollY * 20;
		scroll = Math.max(0, Math.min(maxScroll, scroll));
		return true;
	}

	@Override
	public boolean keyPressed(int key, int scancode, int mods) {
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			if (inspected != null) {
				inspected = null; // back out one level
			} else {
				onClose();
			}
			return true;
		}
		if (key == GLFW.GLFW_KEY_Z && hasControlDown() && !search.isFocused()) {
			undo();
			return true;
		}
		if (!search.isFocused() && StellarClient.overlayKey().matches(key, scancode)) {
			onClose();
			return true;
		}
		if (!search.isFocused() && key == GLFW.GLFW_KEY_SLASH) {
			setFocused(search);
			search.setFocused(true);
			return true;
		}
		return super.keyPressed(key, scancode, mods);
	}

	@Override
	public void onClose() {
		minecraft.setScreen(parent);
	}

	private static boolean in(double mx, double my, int x, int y, int w, int h) {
		return mx >= x && mx < x + w && my >= y && my < y + h;
	}
}
