package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.StellarClient;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.Theme;
import com.stellarclient.hud.editor.EditorFx;
import com.stellarclient.hud.editor.ElementPopover;
import com.stellarclient.hud.editor.ShortcutLegend;
import com.stellarclient.hud.editor.SnapEngine;
import com.stellarclient.social.SocialScreen;
import com.stellarclient.ui.Icons;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import com.stellarclient.ui.widgets.IconButton;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The HUD editor, and the first thing Right Shift opens (Feather-style): the world stays visible behind a
 * blur, every HUD element sits in a labelled translucent box with a gear (its settings page) and a hide
 * button, and the centre holds the Stellar wordmark, the STELLAR SETTINGS button (the mod menu) and
 * shortcut buttons.
 *
 * <p>Editing: drag to move (snapping to the screen edges, its centre and the other elements within a
 * 6 px magnet radius, with guide lines; Shift or Alt places freely), drag a corner handle or scroll to
 * resize (5% steps), right-click for quick options, Shift+click or drag a box on empty space to select
 * several, arrows to nudge, Ctrl+Z / Ctrl+Y, R reset, H hide, L lock, G grid, ? shortcuts.
 * Positions are stored exactly as before ({@link HudModule#x}, {@link HudModule#y}, anchors, scale).
 */
public class HudEditorScreen extends UiScreen {
	/** "Grid size" on the Customize page (4 by default). */
	private static int grid() {
		return Math.max(2, (int) Math.round(com.stellarclient.module.Modules.CUSTOMIZE.editorGrid.get()));
	}

	/** The editor shows the HUD at its real size, so it stays in Minecraft's own GUI pixels. */
	@Override
	public boolean usesUiScale() {
		return false;
	}
	private static final int MAX_UNDO = 50;
	/** Scrolls / nudges closer together than this are one undo step. */
	private static final long BURST_MS = 600;
	/** The box drawn around each element is this much bigger than the element. */
	private static final int PAD = 2;
	private static final int TAG_H = 10;
	private static final int BTN = 9;
	private static final int BTN_GAP = 2;
	private static final long SCALE_CHIP_MS = 1200;
	private static final Identifier WORDMARK = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "textures/gui/editor/wordmark.png");
	private static final float WORDMARK_ASPECT = 256f / 73f;

	private record Pos(int x, int y, boolean right, boolean bottom, double scale, boolean enabled, boolean locked,
		boolean background, double opacity) {
		static Pos of(HudModule m) {
			return new Pos(m.x, m.y, m.anchorRight, m.anchorBottom, m.scale.get(), m.enabled, m.locked.get(),
				m.background.get(), m.backgroundOpacity.get());
		}

		void apply(HudModule m) {
			m.x = x;
			m.y = y;
			m.anchorRight = right;
			m.anchorBottom = bottom;
			m.scale.set(scale);
			m.enabled = enabled;
			m.locked.set(locked);
			m.background.set(background);
			m.backgroundOpacity.set(opacity);
		}
	}

	/** Per-element animation state and this frame's name-tag layout. */
	private static final class Elem {
		final Spring hover = Spring.hover();
		final Spring active = Spring.hover();
		final Spring select = Spring.hover();
		final Spring gearHover = Spring.hover();
		final Spring hideHover = Spring.hover();
		/** Drawn box this frame (glide position, padded). */
		float bx, by, bw, bh;
		boolean tagShown;
		float tagX, tagY, tagW, textX, btnX;
	}

	private final Screen parent;
	private final Deque<Map<HudModule, Pos>> undo = new ArrayDeque<>();
	private final Deque<Map<HudModule, Pos>> redo = new ArrayDeque<>();
	private final EditorFx fx = new EditorFx();
	private final Map<HudModule, Elem> elems = new HashMap<>();

	/** The element being dragged or last clicked; always part of the selection when not null. */
	private HudModule selected;
	private final Set<HudModule> selection = new LinkedHashSet<>();
	/** Where each selected element started when the drag began. */
	private final Map<HudModule, int[]> dragStart = new LinkedHashMap<>();
	private boolean dragging;
	private boolean snappedNow;
	private boolean boxing;
	private int boxX0, boxY0, boxX1, boxY1;
	private int grabX;
	private int grabY;
	private Map<HudModule, Pos> pressSnapshot;
	private HudModule lastScrolled;
	private long lastScrollAt;
	private long lastNudgeAt;

	/** The element under the mouse (box, or its name tag) and which tag button: 0 none, 1 gear, 2 hide. */
	private HudModule hot;
	private int hotButton;
	private int hotHandle = -1;

	/** Corner resize: which corner (0 TL, 1 TR, 2 BL, 3 BR) and the opposite corner that stays put. */
	private HudModule resizing;
	private int resizeCorner;
	private int fixedX, fixedY;
	private double lastResizeScale;

	private HudModule scaleChipFor;
	private long scaleChipAt;

	private ElementPopover popover;
	private ShortcutLegend legend;
	private long openedAt = System.currentTimeMillis();

	// ---- centre cluster and help button (toolkit nodes)
	private final Spring clusterFade = Spring.hover();
	private final Cluster cluster = root.tree.add(new Cluster());
	private final Wordmark wordmark = cluster.add(new Wordmark());
	private final SettingsButton settings = cluster.add(new SettingsButton(this::openSettings));
	private final IconButton cosmetics = cluster.add(shortcut(Icons.COSMETICS, "Cosmetics", () -> open(new WardrobeScreen(this))));
	private final IconButton friends = cluster.add(shortcut(Icons.FRIENDS, "Friends", () -> open(new SocialScreen(this))));
	private final IconButton profiles = cluster.add(shortcut(Icons.PROFILES, "Profiles", () -> open(new ProfilesScreen(this))));
	private final IconButton options = cluster.add(shortcut("sliders-horizontal", "Minecraft options",
		//? if >=26.3 {
		() -> open(new OptionsScreen(this, minecraft.options))));
		//?} else
		/*() -> open(new OptionsScreen(this, minecraft.options, minecraft.level != null))));*/
	private final HelpButton help = root.tree.add(new HelpButton(this::toggleLegend));

	public HudEditorScreen(Screen parent, HudModule select) {
		super(Component.literal("Edit HUD"));
		this.parent = parent;
		this.selected = select;
		if (select != null) selection.add(select);
	}

	private static IconButton shortcut(String icon, String tip, Runnable r) {
		IconButton b = new IconButton(icon, r).weight(Icons.Weight.REGULAR).iconScale(0.5f);
		b.tooltip(tip);
		return b;
	}

	private void open(Screen screen) {
		StellarConfig.save();
		minecraft.gui.setScreen(screen);
	}

	/** STELLAR SETTINGS: the mod menu (back to it when the editor was opened from there). */
	public void openSettings() {
		StellarConfig.save();
		com.stellarclient.hud.HudLayouts.rememberForSize(minecraft);
		if (parent instanceof StellarMenuScreen) minecraft.gui.setScreen(parent);
		else minecraft.gui.setScreen(new StellarMenuScreen(null));
	}

	@Override
	protected void onOpened() {
		openedAt = System.currentTimeMillis();
	}

	@Override
	protected void layout(int w, int h) {
		float wmH = 24;
		float wmW = wmH * WORDMARK_ASPECT;
		float bw = 128, bh = 26;
		float icon = 22, gap = 8;
		float total = wmH + 10 + bh + 8 + icon + 12 + 8;
		float top = Math.round(h / 2f - total / 2f);
		cluster.bounds(w / 2f - 110, top, 220, total);
		wordmark.bounds(Math.round(w / 2f - wmW / 2f), top, wmW, wmH);
		settings.bounds(Math.round(w / 2f - bw / 2f), top + wmH + 10, bw, bh);
		IconButton[] row = {cosmetics, friends, profiles, options};
		float rowW = row.length * icon + (row.length - 1) * gap;
		float rx = Math.round(w / 2f - rowW / 2f);
		for (int i = 0; i < row.length; i++) row[i].bounds(rx + i * (icon + gap), top + wmH + 10 + bh + 8, icon, icon);
		cluster.captionY = top + wmH + 10 + bh + 8 + icon + 12;
		help.bounds(8, h - 8 - 22, 22, 22);
		if (legend != null) legend.anchor(8, h - 8 - 22 - 6);
	}

	// ---------- selection ----------

	private void select(HudModule m) {
		selection.clear();
		selected = m;
		if (m != null) selection.add(m);
	}

	/** The selected elements that can move. */
	private List<HudModule> movable() {
		return selection.stream().filter(m -> m.enabled && !m.locked.get()).toList();
	}

	private List<HudModule> modules() {
		return StellarHud.MODULES.stream().filter(m -> m.enabled).toList();
	}

	private Elem elem(HudModule m) {
		return elems.computeIfAbsent(m, k -> new Elem());
	}

	private int left(HudModule m) {
		return m.screenLeft(minecraft, width);
	}

	private int top(HudModule m) {
		return m.screenTop(minecraft, height);
	}

	private int[] box(HudModule m) {
		return new int[] {left(m), top(m), m.screenWidth(minecraft), m.screenHeight(minecraft)};
	}

	/** Top-most element whose (padded) box is under the point. */
	private HudModule moduleAt(double mx, double my) {
		List<HudModule> list = modules();
		for (int i = list.size() - 1; i >= 0; i--) {
			HudModule m = list.get(i);
			if (Ui.inside(mx, my, left(m) - PAD, top(m) - PAD, m.screenWidth(minecraft) + PAD * 2, m.screenHeight(minecraft) + PAD * 2)) return m;
		}
		return null;
	}

	private void pulse(HudModule m, int color) {
		fx.pulse(left(m) - PAD, top(m) - PAD, m.screenWidth(minecraft) + PAD * 2, m.screenHeight(minecraft) + PAD * 2, color);
	}

	// ---------- undo ----------

	private Map<HudModule, Pos> snapshot() {
		Map<HudModule, Pos> map = new HashMap<>();
		for (HudModule m : StellarHud.MODULES) map.put(m, Pos.of(m));
		return map;
	}

	private void pushUndo(Map<HudModule, Pos> state) {
		undo.push(state);
		while (undo.size() > MAX_UNDO) undo.removeLast();
		redo.clear();
	}

	private void restore(Deque<Map<HudModule, Pos>> from, Deque<Map<HudModule, Pos>> to, boolean isUndo) {
		if (from.isEmpty()) {
			fx.flash(isUndo ? "Nothing to undo" : "Nothing to redo", Tokens.TEXT_FAINT);
			Sfx.play(Sfx.Event.HOVER, 0.7f);
			return;
		}
		Map<HudModule, Pos> before = snapshot();
		to.push(before);
		from.pop().forEach((m, p) -> p.apply(m));
		StellarConfig.save();
		closePopover();
		// Light up what changed; the elements glide back on their own.
		List<HudModule> changed = new ArrayList<>();
		for (HudModule m : StellarHud.MODULES) {
			if (!Pos.of(m).equals(before.get(m))) changed.add(m);
		}
		selection.removeIf(m -> !m.enabled);
		if (selected != null && !selected.enabled) selected = selection.isEmpty() ? null : selection.iterator().next();
		for (HudModule m : changed) if (m.enabled) pulse(m, Tokens.accent2());
		String what = changed.size() == 1 ? changed.get(0).name() : changed.size() + " elements";
		fx.flash((isUndo ? "Undo · " : "Redo · ") + what, Tokens.accent2());
		if (isUndo) Sfx.back();
		else Sfx.click();
	}

	// ---------- frame ----------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		// Feather keeps the world clear: blur and only a light tint (a little more without blur).
		worldDim = Tokens.menuBlur() ? 0.08f : 0.22f;
		super.extractBackground(g, mouseX, mouseY, partialTick);
		float grid = Ui.approach("hudedit.grid", StellarConfig.editorGrid, 180f) * EditorFx.progress(openedAt + 60, 260);
		if (grid > 0.01f) {
			int line = Theme.withAlpha(0xFFFFFF, Math.round(0x0A * grid));
			int major = Theme.withAlpha(0xFFFFFF, Math.round(0x16 * grid));
			for (int x = 0, i = 0; x < width; x += grid() * 4, i++) g.fill(x, 0, x + 1, height, i % 4 == 0 ? major : line);
			for (int y = 0, i = 0; y < height; y += grid() * 4, i++) g.fill(0, y, width, y + 1, i % 4 == 0 ? major : line);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		float dt = clock.dt;
		boolean overUi = root.pick(mouseX, mouseY) != null;
		HudModule prevHot = hot;
		updateHot(mouseX, mouseY, overUi);
		if (hot != prevHot && hot != null && !dragging && resizing == null) Sfx.hover();

		List<HudModule> list = modules();
		List<Object> targets = fx.guideTargets();
		boolean editing = dragging || resizing != null;

		// Layer 1: each element's translucent box, then the element itself.
		Paint.resetAlpha();
		for (int i = 0; i < list.size(); i++) {
			HudModule m = list.get(i);
			Elem e = elem(m);
			boolean held = (dragging && dragStart.containsKey(m)) || resizing == m;
			float[] d = fx.glide(m, left(m), top(m), m.scaleFactor(), held ? 45f : 110f);
			int dl = Math.round(d[0]);
			int dtp = Math.round(d[1]);
			int w = Math.round(m.unscaledWidth(minecraft) * d[2]);
			int h = Math.round(m.unscaledHeight(minecraft) * d[2]);
			e.bx = dl - PAD;
			e.by = dtp - PAD;
			e.bw = w + PAD * 2;
			e.bh = h + PAD * 2;
			boolean sel = selection.contains(m);
			float hv = e.hover.update(m == hot && !editing ? 1 : 0, dt);
			float sv = e.select.update(sel ? 1 : 0, dt);
			e.active.update(m == hot && !editing || sel && !editing ? 1 : 0, dt);

			float in = EditorFx.progress(openedAt + Math.min(i * 12L, 180L), 240);
			Paint.pushAlpha(in);
			if (held) Paint.shadow(g, e.bx, e.by, e.bw, e.bh, 3, 10, 3, 0x70000000);
			Paint.rect(g, e.bx, e.by, e.bw, e.bh, 2, Theme.withAlpha(0x000000, Math.round(0x40 + 0x1C * hv)));
			if (sv > 0.01f) Paint.rect(g, e.bx, e.by, e.bw, e.bh, 2, Theme.withAlpha(Tokens.accent(), Math.round(0x26 * sv)));
			Paint.popAlpha();
			m.drawAt(g, minecraft, dl, dtp, d[2]);
		}

		// Layer 2: outlines, name tags, handles, guides and the selection box, above every element.
		g.nextStratum();
		layoutTags(list);
		for (int i = 0; i < list.size(); i++) {
			HudModule m = list.get(i);
			Elem e = elem(m);
			float in = EditorFx.progress(openedAt + Math.min(i * 12L, 180L), 240);
			Paint.pushAlpha(in);
			float hv = e.hover.value();
			float sv = e.select.value();
			int outline = Theme.mix(0x40FFFFFF, 0xA0FFFFFF, hv);
			if (targets.contains(m)) outline = Theme.withAlpha(Tokens.accent2(), 0xE0);
			outline = Theme.mix(outline, m == selected ? Tokens.accent() : Theme.withAlpha(Tokens.accent(), 0xC0), sv);
			Paint.outline(g, e.bx, e.by, e.bw, e.bh, 2, 1, outline);
			if (m.locked.get()) {
				float lx = e.bx + e.bw - 1, ly = e.by + 1;
				Paint.circle(g, lx, ly, 4, 0xE0111418);
				Icons.drawCentered(g, Icons.LOCK, Icons.Weight.BOLD, lx, ly, 5, Tokens.TEXT_BODY);
			}
			if (com.stellarclient.module.Modules.CUSTOMIZE.editorTags.get()) drawTag(g, m, e, in);
			Paint.popAlpha();
		}

		if (selection.size() > 1 && !boxing) drawGroup(g, dt);

		if (boxing) {
			int x0 = Math.min(boxX0, boxX1), y0 = Math.min(boxY0, boxY1);
			int bw = Math.abs(boxX1 - boxX0), bh = Math.abs(boxY1 - boxY0);
			Paint.rect(g, x0, y0, bw, bh, 1, Theme.withAlpha(Tokens.accent(), 0x22));
			Paint.outline(g, x0, y0, bw, bh, 1, 1, Theme.withAlpha(Tokens.accent(), 0xD0));
		}

		fx.drawGuides(g, width, height);
		fx.drawPulses(g);

		HudModule owner = handleOwner();
		if (owner != null && !dragging) drawHandles(g, owner);
		drawScaleChip(g);
		fx.drawFlash(g, width, 8);

		// Layer 3: the centre cluster, help button, popovers and toasts (toolkit nodes).
		g.nextStratum();
		// The cluster steps aside while you work: gone while dragging, see-through while an element is hovered
		// (so elements placed near the centre stay readable).
		float c = clusterFade.update(editing || boxing ? 0 : hot != null ? 0.3f : 1, dt);
		cluster.opacity = c;
		help.opacity = Math.max(c, editing || boxing ? 0 : 1);
		cluster.visible = help.visible = c > 0.02f;
		super.extractRenderState(g, mouseX, mouseY, partialTick);

		if (!overUi) {
			CursorType cursor = null;
			if (resizing != null || hotHandle >= 0) cursor = CursorTypes.CROSSHAIR;
			else if (dragging) cursor = CursorTypes.RESIZE_ALL;
			else if (hotButton != 0) cursor = CursorTypes.POINTING_HAND;
			else if (hot != null) cursor = hot.locked.get() ? CursorTypes.NOT_ALLOWED : CursorTypes.RESIZE_ALL;
			if (cursor != null) g.requestCursor(cursor);
		}
	}

	/** Works out which element (and which of its tag buttons or handles) is under the mouse. */
	private void updateHot(double mx, double my, boolean overUi) {
		hotButton = 0;
		hotHandle = -1;
		if (dragging) {
			hot = selected;
			return;
		}
		if (resizing != null) {
			hot = resizing;
			return;
		}
		if (overUi) {
			hot = null;
			return;
		}
		HudModule owner = handleOwner();
		if (owner != null) {
			hotHandle = handleAt(owner, mx, my);
			if (hotHandle >= 0) {
				hot = owner;
				return;
			}
		}
		List<HudModule> list = modules();
		for (int i = list.size() - 1; i >= 0; i--) {
			HudModule m = list.get(i);
			Elem e = elems.get(m);
			if (e == null || !e.tagShown || e.active.value() < 0.5f) continue;
			int b = tagButtonAt(e, mx, my);
			if (b != 0) {
				hot = m;
				hotButton = b;
				return;
			}
		}
		HudModule at = moduleAt(mx, my);
		if (at != null) {
			hot = at;
			return;
		}
		// Moving from an element onto its name tag keeps it hovered, so its buttons stay reachable.
		if (hot != null) {
			Elem e = elems.get(hot);
			if (hot.enabled && e != null && e.tagShown && Ui.inside(mx, my, (int) e.tagX - 2, (int) e.tagY - 2, (int) e.tagW + 4, TAG_H + 4)) return;
		}
		hot = null;
	}

	private int tagButtonAt(Elem e, double mx, double my) {
		float y = e.tagY + (TAG_H - BTN) / 2f;
		if (mx >= e.btnX - 1 && mx < e.btnX + BTN + 1 && my >= y - 1 && my < y + BTN + 1) return 1;
		float hx = e.btnX + BTN + BTN_GAP;
		if (mx >= hx - 1 && mx < hx + BTN + 1 && my >= y - 1 && my < y + BTN + 1) return 2;
		return 0;
	}

	// ---------- name tags ----------

	/**
	 * Places every element's name tag (name + gear + hide): above the box when that spot is free, else below,
	 * else beside it on the inner side. An idle element with no free spot shows no tag (so stacked elements
	 * don't drown in labels); a hovered or selected one always gets one.
	 */
	private void layoutTags(List<HudModule> list) {
		for (HudModule m : list) {
			Elem e = elem(m);
			// An element with nothing to show already has its name inside its placeholder: no idle tag.
			if (!m.shouldRender(minecraft) && e.active.value() < 0.01f) {
				e.tagShown = false;
				continue;
			}
			int textW = font.width(m.name());
			float btns = BTN * 2 + BTN_GAP;
			float full = textW + 4 + btns;
			boolean right = m.anchorRight;
			float bl = e.bx, bt = e.by, br = e.bx + e.bw, bb = e.by + e.bh;
			float ax = right ? br - full : bl;
			float[][] spots = {
				{ax, bt - TAG_H - 1},
				{ax, bb + 1},
				{right ? bl - 4 - full : br + 4, bt + e.bh / 2f - TAG_H / 2f},
			};
			float[] pick = null;
			for (float[] s : spots) {
				if (onScreen(s[0], s[1], full) && free(m, s[0], s[1], full)) {
					pick = s;
					break;
				}
			}
			if (pick == null && e.active.value() > 0.01f) {
				for (float[] s : spots) {
					if (onScreen(s[0], s[1], full)) {
						pick = s;
						break;
					}
				}
				if (pick == null) pick = new float[] {Math.max(1, Math.min(width - full - 1, ax)), Math.max(1, bt - TAG_H - 1)};
			}
			e.tagShown = pick != null;
			if (pick == null) continue;
			e.tagX = Math.round(pick[0]);
			e.tagY = Math.round(pick[1]);
			e.tagW = full;
			if (right) {
				e.btnX = e.tagX;
				e.textX = e.tagX + btns + 4;
			} else {
				e.textX = e.tagX;
				e.btnX = e.tagX + textW + 4;
			}
		}
	}

	private boolean onScreen(float x, float y, float w) {
		return x >= 1 && y >= 1 && x + w <= width - 1 && y + TAG_H <= height - 1;
	}

	private boolean free(HudModule self, float x, float y, float w) {
		for (HudModule o : modules()) {
			if (o == self) continue;
			Elem e = elems.get(o);
			if (e == null) continue;
			if (x < e.bx + e.bw && x + w > e.bx && y < e.by + e.bh && y + TAG_H > e.by) return false;
		}
		return true;
	}

	private void drawTag(GuiGraphicsExtractor g, HudModule m, Elem e, float in) {
		if (!e.tagShown) return;
		float act = e.active.value();
		int alpha = Math.round((0xB4 + 0x4B * act) * in);
		if (alpha < 8) return;
		g.text(font, m.name(), Math.round(e.textX), Math.round(e.tagY + 1), Theme.withAlpha(0xFFFFFF, alpha), true);
		if (act < 0.02f) return;
		float gh = e.gearHover.update(m == hot && hotButton == 1 ? 1 : 0, clock.dt);
		float hh = e.hideHover.update(m == hot && hotButton == 2 ? 1 : 0, clock.dt);
		float by = e.tagY + (TAG_H - BTN) / 2f;
		Paint.pushAlpha(act);
		tagButton(g, e.btnX, by, Icons.GEAR, Tokens.accent2(), gh);
		tagButton(g, e.btnX + BTN + BTN_GAP, by, "eye-slash", Tokens.DANGER, hh);
		Paint.popAlpha();
	}

	private static void tagButton(GuiGraphicsExtractor g, float x, float y, String icon, int color, float hover) {
		Paint.rect(g, x, y, BTN, BTN, 2, Theme.mix(0xE6111418, Theme.withAlpha(color, 0xF0), hover));
		Paint.outline(g, x, y, BTN, BTN, 2, 1, Theme.withAlpha(color, Math.round(0x50 + 0x60 * hover)));
		Icons.drawCentered(g, icon, Icons.Weight.BOLD, x + BTN / 2f, y + BTN / 2f, 6, Theme.mix(color, Tokens.TEXT, hover));
	}

	// ---------- selection group, handles, scale chip ----------

	private void drawGroup(GuiGraphicsExtractor g, float dt) {
		float x0 = Float.MAX_VALUE, y0 = Float.MAX_VALUE, x1 = -Float.MAX_VALUE, y1 = -Float.MAX_VALUE;
		for (HudModule m : selection) {
			if (!m.enabled) continue;
			Elem e = elem(m);
			x0 = Math.min(x0, e.bx);
			y0 = Math.min(y0, e.by);
			x1 = Math.max(x1, e.bx + e.bw);
			y1 = Math.max(y1, e.by + e.bh);
		}
		if (x0 > x1) return;
		Paint.outline(g, x0 - 3, y0 - 3, x1 - x0 + 6, y1 - y0 + 6, 3, 1, Theme.withAlpha(Tokens.accent(), 0x60));
		String label = selection.size() + " selected";
		float cw = Text.width(TextRole.CAPTION, label) + 10;
		float cy = y1 + 6 + 10 <= height ? y1 + 6 : y0 - 6 - 10;
		float cx = Math.max(2, Math.min(width - cw - 2, x0 - 3));
		Paint.pill(g, cx, cy, cw, 10, Tokens.accent());
		Text.drawCentered(g, TextRole.CAPTION, label, cx + cw / 2f, cy + 5, Tokens.TEXT);
	}

	/** The element showing resize handles: the one selected element, when it can move. */
	private HudModule handleOwner() {
		if (resizing != null) return resizing;
		if (selection.size() != 1 || selected == null || !selected.enabled || selected.locked.get() || boxing) return null;
		return selected;
	}

	/** Corner c of an element's padded box (0 TL, 1 TR, 2 BL, 3 BR). */
	private int[] corner(HudModule m, int c) {
		int l = left(m) - PAD, t = top(m) - PAD;
		int w = m.screenWidth(minecraft) + PAD * 2, h = m.screenHeight(minecraft) + PAD * 2;
		return new int[] {(c & 1) == 0 ? l : l + w, (c & 2) == 0 ? t : t + h};
	}

	private int handleAt(HudModule m, double mx, double my) {
		for (int c = 3; c >= 0; c--) {
			int[] p = corner(m, c);
			if (Math.abs(mx - p[0]) <= 3.5 && Math.abs(my - p[1]) <= 3.5) return c;
		}
		return -1;
	}

	private void drawHandles(GuiGraphicsExtractor g, HudModule m) {
		Elem e = elem(m);
		float show = e.select.value();
		if (show < 0.02f) return;
		Paint.pushAlpha(show);
		for (int c = 0; c < 4; c++) {
			float px = (c & 1) == 0 ? e.bx : e.bx + e.bw;
			float py = (c & 2) == 0 ? e.by : e.by + e.bh;
			boolean active = c == hotHandle && hot == m || resizing == m && c == resizeCorner;
			float s = active ? 6.5f : 5f;
			Paint.rect(g, px - s / 2f, py - s / 2f, s, s, 1.5f, Tokens.accent());
			Paint.rect(g, px - s / 2f + 1, py - s / 2f + 1, s - 2, s - 2, 1, active ? Tokens.TEXT : 0xFFF2F0FF);
		}
		Paint.popAlpha();
	}

	/** "125%" under an element for a moment after it was scaled (and all the time while resizing). */
	private void drawScaleChip(GuiGraphicsExtractor g) {
		HudModule m = resizing != null ? resizing : scaleChipFor;
		if (m == null || !m.enabled) return;
		long age = System.currentTimeMillis() - scaleChipAt;
		float vis = resizing != null ? 1f : age > SCALE_CHIP_MS ? 0f : Math.min(1f, (SCALE_CHIP_MS - age) / 250f);
		if (vis <= 0.02f) {
			scaleChipFor = null;
			return;
		}
		Elem e = elem(m);
		String text = Math.round(m.scaleFactor() * 100) + "%";
		float cw = Text.width(TextRole.CAPTION, text) + 10;
		float cx = Math.max(2, Math.min(width - cw - 2, e.bx + e.bw - cw));
		float cy = e.by + e.bh + 3 + 10 <= height - 2 ? e.by + e.bh + 3 : e.by - 13;
		Paint.pushAlpha(vis);
		Paint.pill(g, cx, cy, cw, 10, 0xF2111418);
		Paint.outline(g, cx, cy, cw, 10, 5, 1, Theme.withAlpha(Tokens.accent(), 0xA0));
		Text.drawCentered(g, TextRole.CAPTION, text, cx + cw / 2f, cy + 5, Tokens.TEXT);
		Paint.popAlpha();
	}

	// ---------- popover and legend ----------

	private final ElementPopover.Host host = new ElementPopover.Host() {
		@Override
		public void beforeChange() {
			pushUndo(snapshot());
		}

		@Override
		public void changed() {
			StellarConfig.save();
		}

		@Override
		public void setScale(HudModule m, double scale) {
			applyScale(m, scale);
			scaleChipFor = m;
			scaleChipAt = System.currentTimeMillis();
		}

		@Override
		public void reset(HudModule m) {
			pushUndo(snapshot());
			m.resetPosition();
			m.scale.reset();
			StellarConfig.save();
			pulse(m, Tokens.accent2());
			fx.flash("Reset " + m.name() + " · Ctrl+Z to undo", Tokens.accent2());
			Sfx.transition();
			if (popover != null) popover.relayout(width, height);
		}

		@Override
		public void hide(HudModule m) {
			hideElements(List.of(m));
		}

		@Override
		public void openFullSettings(HudModule m) {
			StellarConfig.save();
			minecraft.gui.setScreen(new StellarMenuScreen(m));
		}

		@Override
		public int[] box(HudModule m) {
			return HudEditorScreen.this.box(m);
		}
	};

	private void openPopover(HudModule m) {
		select(m);
		closePopover();
		popover = root.open(new ElementPopover(m, host));
		Sfx.play(Sfx.Event.OPEN, 1.25f);
	}

	private void closePopover() {
		if (popover != null) popover.close();
		popover = null;
	}

	private boolean popoverOpen() {
		return popover != null && !popover.closing();
	}

	/** Shows or hides the shortcut card (the "?" button and the ? key). */
	public void toggleLegend() {
		if (legendOpen()) {
			legend.close();
			Sfx.close();
			return;
		}
		legend = new ShortcutLegend().anchor(8, height - 8 - 22 - 6);
		root.open(legend);
		Sfx.open();
	}

	public boolean legendOpen() {
		return legend != null && !legend.closing();
	}

	/** Centre of the STELLAR SETTINGS button (for the game test). */
	public float[] settingsButtonCentre() {
		return new float[] {settings.x + settings.w / 2f, settings.y + settings.h / 2f};
	}

	/** The status pill's text right now (for the game test). */
	public String statusText() {
		return fx.flashText();
	}

	// ---------- actions ----------

	/** Resizes an element around its top-left corner, keeping it on screen. */
	private void applyScale(HudModule m, double scale) {
		int l = left(m);
		int t = top(m);
		m.scale.set(scale);
		int w = m.screenWidth(minecraft);
		int h = m.screenHeight(minecraft);
		m.moveTo(minecraft, Math.max(0, Math.min(width - w, l)), Math.max(0, Math.min(height - h, t)), width, height);
	}

	private void hideElements(List<HudModule> list) {
		if (list.isEmpty()) return;
		pushUndo(snapshot());
		for (HudModule m : list) {
			pulse(m, Tokens.DANGER);
			m.enabled = false;
		}
		String name = list.size() == 1 ? list.get(0).name() : list.size() + " elements";
		select(null);
		closePopover();
		StellarConfig.save();
		fx.flash("Hid " + name + " · Ctrl+Z brings it back", Tokens.DANGER);
		Sfx.toggle(false);
	}

	private void resetElements(List<HudModule> list) {
		if (list.isEmpty()) return;
		pushUndo(snapshot());
		for (HudModule m : list) {
			m.resetPosition();
			m.scale.reset();
			pulse(m, Tokens.accent2());
		}
		fx.flash("Reset " + (list.size() == 1 ? list.get(0).name() : list.size() + " elements") + " · Ctrl+Z to undo", Tokens.accent2());
		Sfx.transition();
		StellarConfig.save();
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		boolean overUi = root.pick((float) mx, (float) my) != null;
		// A click anywhere off the quick-options card closes it, then does its usual job.
		if (popoverOpen() && !overUi) closePopover();
		if (super.mouseClicked(event, doubleClick)) return true;
		updateHot(mx, my, false);

		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
			HudModule hit = hot != null ? hot : moduleAt(mx, my);
			if (hit != null) {
				openPopover(hit);
				return true;
			}
			return false;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;

		if (hot != null && hotButton != 0) {
			if (hotButton == 1) {
				Sfx.click();
				host.openFullSettings(hot);
			} else {
				hideElements(List.of(hot));
			}
			return true;
		}

		HudModule owner = handleOwner();
		int c = owner != null ? handleAt(owner, mx, my) : -1;
		if (c >= 0) {
			resizing = owner;
			resizeCorner = c;
			int l = left(owner), t = top(owner), w = owner.screenWidth(minecraft), h = owner.screenHeight(minecraft);
			fixedX = (c & 1) == 0 ? l + w : l;
			fixedY = (c & 2) == 0 ? t + h : t;
			lastResizeScale = owner.scale.get();
			pressSnapshot = snapshot();
			Sfx.play(Sfx.Event.TAB, 1.1f);
			return true;
		}

		HudModule hit = hot;
		boolean multi = Ui.shift(event) || Ui.ctrl(event);
		if (hit == null) {
			if (!multi) select(null);
			boxing = true;
			boxX0 = boxX1 = (int) mx;
			boxY0 = boxY1 = (int) my;
			return true;
		}
		if (multi) {
			if (selection.remove(hit)) {
				if (selected == hit) selected = selection.isEmpty() ? null : selection.iterator().next();
				Sfx.play(Sfx.Event.TAB, 0.9f);
				return true;
			}
			selection.add(hit);
			selected = hit;
		} else if (!selection.contains(hit)) {
			select(hit);
		} else {
			selected = hit; // keep the group, drag from this one
		}
		Sfx.play(Sfx.Event.TAB, 1.05f);
		if (hit.locked.get()) {
			fx.flash(hit.name() + " is locked · press L to unlock", Tokens.accent2());
			pulse(hit, Tokens.accent2());
			return true;
		}
		dragging = true;
		snappedNow = false;
		grabX = (int) mx - left(hit);
		grabY = (int) my - top(hit);
		dragStart.clear();
		for (HudModule m : movable()) dragStart.put(m, new int[] {left(m), top(m)});
		pressSnapshot = snapshot();
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (super.mouseDragged(event, dx, dy)) return true;
		if (boxing) {
			boxX1 = (int) event.x();
			boxY1 = (int) event.y();
			return true;
		}
		if (resizing != null) {
			resize(event);
			return true;
		}
		if (!dragging || selected == null) return false;
		int w = selected.screenWidth(minecraft);
		int h = selected.screenHeight(minecraft);
		int newLeft = (int) event.x() - grabX;
		int newTop = (int) event.y() - grabY;
		boolean free = Ui.shift(event) || event.hasAltDown();

		if (StellarConfig.editorGrid && !free) {
			newLeft = Math.round(newLeft / (float) grid()) * grid();
			newTop = Math.round(newTop / (float) grid()) * grid();
		}

		if (!free && com.stellarclient.module.Modules.CUSTOMIZE.editorSnap.get()) {
			SnapEngine.reach = (int) Math.round(com.stellarclient.module.Modules.CUSTOMIZE.editorReach.get());
			List<SnapEngine.Box> others = new ArrayList<>();
			for (HudModule o : modules()) {
				if (selection.contains(o)) continue;
				others.add(new SnapEngine.Box(left(o), top(o), o.screenWidth(minecraft), o.screenHeight(minecraft), o));
			}
			SnapEngine.Result r = SnapEngine.snap(newLeft, newTop, w, h, width, height, others);
			newLeft = r.x();
			newTop = r.y();
			if (fx.setGuides(com.stellarclient.module.Modules.CUSTOMIZE.editorGuides.get() ? r.guides() : List.of())) Sfx.play(Sfx.Event.SLIDER_TICK, 1.3f);
			snappedNow = r.snapped();
		} else {
			fx.clearGuides();
			snappedNow = false;
		}

		int[] start = dragStart.get(selected);
		if (start == null) return true;
		// Move the whole group by the same amount, kept so that every member stays on screen.
		int ddx = newLeft - start[0], ddy = newTop - start[1];
		for (Map.Entry<HudModule, int[]> e : dragStart.entrySet()) {
			HudModule m = e.getKey();
			int[] p = e.getValue();
			ddx = Math.max(-p[0], Math.min(width - m.screenWidth(minecraft) - p[0], ddx));
			ddy = Math.max(-p[1], Math.min(height - m.screenHeight(minecraft) - p[1], ddy));
		}
		for (Map.Entry<HudModule, int[]> e : dragStart.entrySet()) {
			e.getKey().moveTo(minecraft, e.getValue()[0] + ddx, e.getValue()[1] + ddy, width, height);
		}
		return true;
	}

	/** Corner drag: the opposite corner stays where it is and the element grows toward the pointer. */
	private void resize(MouseButtonEvent event) {
		HudModule m = resizing;
		boolean rightSide = (resizeCorner & 1) == 1;
		boolean bottomSide = (resizeCorner & 2) == 2;
		double wantW = Math.max(4, (rightSide ? event.x() - fixedX : fixedX - event.x()) - PAD);
		double wantH = Math.max(4, (bottomSide ? event.y() - fixedY : fixedY - event.y()) - PAD);
		// The element's own scale: the global HUD size is applied on top of it.
		double scale = Math.max(wantW / m.unscaledWidth(minecraft), wantH / m.unscaledHeight(minecraft)) / com.stellarclient.hud.HudStyle.scale();
		m.scale.set(scale);
		int w = m.screenWidth(minecraft);
		int h = m.screenHeight(minecraft);
		int l = rightSide ? fixedX : fixedX - w;
		int t = bottomSide ? fixedY : fixedY - h;
		m.moveTo(minecraft, Math.max(0, Math.min(width - w, l)), Math.max(0, Math.min(height - h, t)), width, height);
		double now = m.scale.get();
		if (now != lastResizeScale) {
			Sfx.sliderTick((now - m.scale.min()) / (m.scale.max() - m.scale.min()));
			lastResizeScale = now;
		}
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (super.mouseReleased(event)) return true;
		if (boxing) {
			boxing = false;
			int x0 = Math.min(boxX0, boxX1), y0 = Math.min(boxY0, boxY1);
			int x1 = Math.max(boxX0, boxX1), y1 = Math.max(boxY0, boxY1);
			if (x1 - x0 >= 3 || y1 - y0 >= 3) {
				int before = selection.size();
				for (HudModule m : modules()) {
					int l = left(m), t = top(m);
					if (l < x1 && l + m.screenWidth(minecraft) > x0 && t < y1 && t + m.screenHeight(minecraft) > y0) {
						selection.add(m);
						if (selected == null) selected = m;
					}
				}
				if (selection.size() > before) Sfx.play(Sfx.Event.TAB, 1.15f);
			}
			return true;
		}
		if (resizing != null) {
			HudModule m = resizing;
			resizing = null;
			if (pressSnapshot != null && !pressSnapshot.equals(snapshot())) {
				pushUndo(pressSnapshot);
				pulse(m, Tokens.accent());
				Sfx.click();
				scaleChipFor = m;
				scaleChipAt = System.currentTimeMillis();
			}
			pressSnapshot = null;
			StellarConfig.save();
			return true;
		}
		if (dragging) {
			dragging = false;
			fx.clearGuides();
			boolean moved = pressSnapshot != null && !pressSnapshot.equals(snapshot());
			if (moved) {
				pushUndo(pressSnapshot);
				// Drop: a soft ring around what landed, in the guide colour when it clicked into a snap.
				for (HudModule m : dragStart.keySet()) pulse(m, snappedNow ? Tokens.accent2() : Tokens.accent());
				Sfx.play(Sfx.Event.CLICK, snappedNow ? 1.12f : 0.95f);
			}
			dragStart.clear();
			snappedNow = false;
			pressSnapshot = null;
			StellarConfig.save();
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (root.pick((float) mouseX, (float) mouseY) != null) {
			super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
			return true; // never scale an element hidden under a button or card
		}
		HudModule m = moduleAt(mouseX, mouseY);
		if (m == null) m = selected;
		if (m == null || scrollY == 0) return false;
		if (m.locked.get()) {
			fx.flash(m.name() + " is locked · press L to unlock", Tokens.accent2());
			return true;
		}
		long now = System.currentTimeMillis();
		// One undo step per burst of scrolling on the same element.
		if (m != lastScrolled || now - lastScrollAt > BURST_MS) pushUndo(snapshot());
		lastScrolled = m;
		lastScrollAt = now;

		double before = m.scale.get();
		applyScale(m, before + (scrollY > 0 ? 0.05 : -0.05));
		if (m.scale.get() != before) Sfx.sliderTick((m.scale.get() - m.scale.min()) / (m.scale.max() - m.scale.min()));
		if (!selection.contains(m)) select(m);
		selected = m;
		scaleChipFor = m;
		scaleChipAt = now;
		StellarConfig.save();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		// Focused toolkit widgets (a slider in the quick-options card) and Esc-closes-overlay go first.
		if (root.keyPressed(event)) return true;
		int key = event.key();
		if (Ui.ctrl(event) && key == InputConstants.KEY_Z) {
			if (Ui.shift(event)) restore(redo, undo, false);
			else restore(undo, redo, true);
			return true;
		}
		if (Ui.ctrl(event) && key == InputConstants.KEY_Y) {
			restore(redo, undo, false);
			return true;
		}
		if (key == InputConstants.KEY_SLASH && Ui.shift(event)) {
			toggleLegend();
			return true;
		}
		if (key == InputConstants.KEY_G && !Ui.ctrl(event)) {
			StellarConfig.editorGrid = !StellarConfig.editorGrid;
			StellarConfig.save();
			fx.flash(StellarConfig.editorGrid ? "Grid on" : "Grid off", Tokens.accent());
			Sfx.toggle(StellarConfig.editorGrid);
			return true;
		}
		if (Ui.ctrl(event) && key == InputConstants.KEY_A) {
			selection.clear();
			selection.addAll(modules());
			if (selected == null && !selection.isEmpty()) selected = selection.iterator().next();
			for (HudModule m : selection) pulse(m, Tokens.accent());
			Sfx.play(Sfx.Event.TAB, 1.15f);
			return true;
		}
		if (!selection.isEmpty()) {
			if (key == InputConstants.KEY_L) {
				pushUndo(snapshot());
				boolean lock = selection.stream().anyMatch(m -> !m.locked.get());
				for (HudModule m : selection) {
					m.locked.set(lock);
					pulse(m, Tokens.accent2());
				}
				fx.flash((selection.size() > 1 ? selection.size() + " elements " : selected.name() + " ") + (lock ? "locked" : "unlocked"), Tokens.accent2());
				Sfx.toggle(lock);
				StellarConfig.save();
				return true;
			}
			if (key == InputConstants.KEY_R) {
				resetElements(movable());
				return true;
			}
			if (key == InputConstants.KEY_H || key == InputConstants.KEY_DELETE) {
				hideElements(new ArrayList<>(selection));
				return true;
			}
			int unit = (int) Math.round(com.stellarclient.module.Modules.CUSTOMIZE.editorNudge.get());
			int step = Ui.shift(event) ? unit * 5 : unit;
			int dx = event.isLeft() ? -step : event.isRight() ? step : 0;
			int dy = event.isUp() ? -step : event.isDown() ? step : 0;
			if (dx != 0 || dy != 0) {
				long now = System.currentTimeMillis();
				if (now - lastNudgeAt > BURST_MS) pushUndo(snapshot());
				lastNudgeAt = now;
				for (HudModule m : movable()) {
					int w = m.screenWidth(minecraft);
					int h = m.screenHeight(minecraft);
					int l = Math.max(0, Math.min(width - w, left(m) + dx));
					int t = Math.max(0, Math.min(height - h, top(m) + dy));
					m.moveTo(minecraft, l, t, width, height);
				}
				Sfx.play(Sfx.Event.SLIDER_TICK, 1.0f);
				StellarConfig.save();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		StellarConfig.save();
		com.stellarclient.hud.HudLayouts.rememberForSize(minecraft);
		Sfx.close();
		minecraft.gui.setScreen(parent);
	}

	// ---------- centre cluster nodes ----------

	/** Holds the wordmark, STELLAR SETTINGS and the shortcut row; draws the hint line under them. */
	private static final class Cluster extends Node {
		float captionY;
		private static final String HINT = "Drag to move · Scroll to resize · Right-click for options";

		@Override
		protected void drawOver(Ctx c) {
			float tw = Text.width(TextRole.CAPTION, HINT);
			float cx = x + w / 2f;
			Paint.pill(c.g, cx - tw / 2f - 6, captionY - 5, tw + 12, 10, 0x8C0B0E12);
			Text.drawCentered(c.g, TextRole.CAPTION, HINT, cx, captionY, 0xD9E6E8EB);
		}
	}

	/** The Stellar wordmark above the settings button. */
	private static final class Wordmark extends Node {
		@Override
		protected void draw(Ctx c) {
			Paint.image(c.g, WORDMARK, x, y, w, h, 0, 0, 0, 1, 1, 0xFFFFFFFF);
		}
	}

	/** The accent STELLAR SETTINGS button that opens the mod menu. */
	private static final class SettingsButton extends Node {
		private static final String TEXT = "STELLAR SETTINGS";
		private final Runnable onClick;

		SettingsButton(Runnable onClick) {
			this.onClick = onClick;
			tooltip("Mods and settings");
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
			onClick.run();
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			float pr = pressAmount();
			float r = Tokens.R_PANEL;
			int base = Theme.mix(Tokens.accent(), Tokens.accentHover(), hv);
			base = Theme.mix(base, Tokens.accentPressed(), pr);
			Paint.shadow(c.g, x, y, w, h, r, 10, 3, Tokens.SHADOW);
			Paint.glow(c.g, x + w / 2f, y + h / 2f, w * 0.62f, h * 1.3f, Theme.withAlpha(Tokens.accent(), Math.round(0x22 + 0x30 * hv)));
			Paint.gradientV(c.g, x, y, w, h, r, Theme.mix(base, 0xFFFFFFFF, 0.1f), base);
			Paint.outline(c.g, x, y, w, h, r, 1, Theme.withAlpha(0xFFFFFF, Math.round(0x1C + 0x1C * hv)));
			float tracking = 0.7f;
			float tw = Text.widthTracked(TextRole.STRONG, TEXT, tracking);
			float iw = 10, gap = 6;
			float cx = x + (w - (iw + gap + tw)) / 2f;
			float mid = y + h / 2f;
			Icons.draw(c.g, Icons.SETTINGS, Icons.Weight.BOLD, cx, mid - iw / 2f, iw, Tokens.TEXT);
			Text.drawTracked(c.g, TextRole.STRONG, TEXT, cx + iw + gap, mid, tracking, Tokens.TEXT);
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, r + 1.5f, 1, Tokens.TEXT);
		}
	}

	/** The "?" button in the bottom-left corner. */
	private static final class HelpButton extends Node {
		private final Runnable onClick;

		HelpButton(Runnable onClick) {
			this.onClick = onClick;
			tooltip("Shortcuts (?)");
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
			onClick.run();
		}

		@Override
		protected void draw(Ctx c) {
			float hv = hoverAmount();
			Paint.shadow(c.g, x, y, w, h, Tokens.R_PANEL, 8, 2, Tokens.SHADOW);
			Paint.rect(c.g, x, y, w, h, Tokens.R_PANEL, Theme.mix(0xEB111418, 0xF2191C1F, hv));
			Paint.outline(c.g, x, y, w, h, Tokens.R_PANEL, 1, Theme.mix(Tokens.HAIRLINE, Theme.withAlpha(Tokens.accent(), 0xA0), hv));
			Text.drawCentered(c.g, TextRole.TITLE, "?", x + w / 2f, y + h / 2f, Theme.mix(Tokens.TEXT_BODY, Tokens.TEXT, hv));
			if (showFocusRing()) Paint.outline(c.g, x - 1.5f, y - 1.5f, w + 3, h + 3, Tokens.R_PANEL + 1.5f, 1, Tokens.accent());
		}
	}
}
