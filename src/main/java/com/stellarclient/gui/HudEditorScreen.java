package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.Theme;
import com.stellarclient.hud.editor.EditorFx;
import com.stellarclient.hud.editor.ElementPopover;
import com.stellarclient.hud.editor.SnapEngine;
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
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Drag-and-drop HUD layout editor.
 *
 * Drag to move (snapping to the screen, its centre and the other elements, with guides), drag a corner
 * or scroll to resize, right-click for the element's quick settings, undo/redo, arrow-key nudging.
 * Shift+click or drag a box on empty space to select several elements and move them together;
 * L locks the selection in place. Hold Shift while dragging to place freely.
 */
public class HudEditorScreen extends Screen {
	private static final int GRID = 4;
	private static final int MAX_UNDO = 50;
	private static final int HANDLE = 4;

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

	private final Screen parent;
	private final Deque<Map<HudModule, Pos>> undo = new ArrayDeque<>();
	private final Deque<Map<HudModule, Pos>> redo = new ArrayDeque<>();
	private final EditorFx fx = new EditorFx();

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
	private long lastSnapSound;
	private HudModule lastHovered;

	/** Corner resize: which corner (0 TL, 1 TR, 2 BL, 3 BR) and the opposite corner that stays put. */
	private HudModule resizing;
	private int resizeCorner;
	private int fixedX, fixedY;
	private double lastResizeScale;

	private ElementPopover popover;
	/** The little "settings" dots on the selected element's name tag. */
	private int dotsX = -100, dotsY = -100;

	private boolean opened;
	private long openedAt;

	public HudEditorScreen(Screen parent, HudModule select) {
		super(Component.literal("Edit HUD"));
		this.parent = parent;
		this.selected = select;
		if (select != null) selection.add(select);
	}

	@Override
	protected void init() {
		super.init();
		if (!opened) {
			opened = true;
			openedAt = System.currentTimeMillis();
			StellarSounds.play(StellarSounds.OPEN, 1.15f, 0.5f);
		}
		if (popover != null) layoutPopover();
	}

	private void select(HudModule m) {
		selection.clear();
		selected = m;
		if (m != null) selection.add(m);
	}

	private void showFlash(String text) {
		fx.flash(text, Theme.LAVENDER);
	}

	/** The selected elements that can move. */
	private List<HudModule> movable() {
		return selection.stream().filter(m -> m.enabled && !m.locked.get()).toList();
	}

	private List<HudModule> modules() {
		return StellarHud.MODULES.stream().filter(m -> m.enabled).toList();
	}

	private int left(HudModule m) {
		return m.screenLeft(minecraft, width);
	}

	private int top(HudModule m) {
		return m.screenTop(minecraft, height);
	}

	private HudModule moduleAt(double mx, double my) {
		List<HudModule> list = modules();
		for (int i = list.size() - 1; i >= 0; i--) {
			HudModule m = list.get(i);
			if (Ui.inside(mx, my, left(m), top(m), m.screenWidth(minecraft), m.screenHeight(minecraft))) return m;
		}
		return null;
	}

	private void pulse(HudModule m, int color) {
		fx.pulse(left(m), top(m), m.screenWidth(minecraft), m.screenHeight(minecraft), color);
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
			fx.flash(isUndo ? "Nothing to undo" : "Nothing to redo", Theme.TEXT_FAINT);
			StellarSounds.play(StellarSounds.HOVER, 0.6f, 0.4f);
			return;
		}
		Map<HudModule, Pos> before = snapshot();
		to.push(before);
		from.pop().forEach((m, p) -> p.apply(m));
		StellarConfig.save();
		closePopoverNow();
		// Light up what changed; the elements glide back on their own.
		List<HudModule> changed = new ArrayList<>();
		for (HudModule m : StellarHud.MODULES) {
			if (!Pos.of(m).equals(before.get(m))) changed.add(m);
		}
		for (HudModule m : changed) if (m.enabled) pulse(m, Theme.CYAN);
		String what = changed.size() == 1 ? changed.get(0).name() : changed.size() + " elements";
		fx.flash((isUndo ? "Undo · " : "Redo · ") + what, Theme.CYAN);
		StellarSounds.play(StellarSounds.WHOOSH, isUndo ? 1.25f : 1.45f, 0.35f);
	}

	// ---------- rendering ----------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		float open = EditorFx.progress(openedAt, 220);
		g.fill(0, 0, width, height, Theme.withAlpha(0x000000, Math.round(0x59 * open)));
		float grid = Ui.approach("hudedit.grid", StellarConfig.editorGrid, 180f) * EditorFx.progress(openedAt + 60, 260);
		if (grid > 0.01f) {
			int line = Theme.withAlpha(0xFFFFFF, Math.round(0x0C * grid));
			int major = Theme.withAlpha(0xFFFFFF, Math.round(0x16 * grid));
			for (int x = 0, i = 0; x < width; x += GRID * 4, i++) g.fill(x, 0, x + 1, height, i % 4 == 0 ? major : line);
			for (int y = 0, i = 0; y < height; y += GRID * 4, i++) g.fill(0, y, width, y + 1, i % 4 == 0 ? major : line);
		}
		int centre = Theme.withAlpha(0xFFFFFF, Math.round(0x14 * open));
		g.fill(width / 2, 0, width / 2 + 1, height, centre);
		g.fill(0, height / 2, width, height / 2 + 1, centre);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);

		boolean overPopover = popover != null && popover.inside(mouseX, mouseY);
		HudModule hovered = dragging ? selected : resizing != null ? resizing : overPopover ? null : moduleAt(mouseX, mouseY);
		if (hovered != lastHovered && hovered != null && !dragging && resizing == null) StellarSounds.hover();
		lastHovered = hovered;
		List<Object> targets = fx.guideTargets();

		List<HudModule> list = modules();
		for (int i = 0; i < list.size(); i++) {
			HudModule m = list.get(i);
			int l = left(m);
			int t = top(m);
			float scale = m.scaleFactor();
			boolean held = (dragging && dragStart.containsKey(m)) || resizing == m;
			float[] d = fx.glide(m, l, t, scale, held ? 45f : 110f);
			int dl = Math.round(d[0]);
			int dt = Math.round(d[1]);
			int w = Math.round(m.unscaledWidth(minecraft) * d[2]);
			int h = Math.round(m.unscaledHeight(minecraft) * d[2]);
			// Opening: each element "lifts" off the game, a few ms after the one before.
			float lift = EditorFx.progress(openedAt + Math.min(i * 12L, 180L), 240);
			float raised = held ? 1f : 0.55f;
			drawLiftShadow(g, dl, dt, w, h, lift * raised);

			m.drawAt(g, minecraft, dl, dt, d[2]);

			float hover = Ui.approach("hudedit.hover." + m.id(), m == hovered, 120f);
			boolean sel = selection.contains(m);
			int outline;
			if (sel) outline = m == selected ? Theme.LAVENDER : Theme.withAlpha(Theme.LAVENDER, 0xA0);
			else if (targets.contains(m)) outline = Theme.withAlpha(Theme.CYAN, 0xC0);
			else outline = Theme.withAlpha(0xFFFFFF, Math.round((0x22 + 0x60 * hover) * lift));
			g.outline(dl - 1, dt - 1, w + 2, h + 2, outline);
			if (sel && m == selected && held) {
				g.outline(dl - 2, dt - 2, w + 4, h + 4, Theme.withAlpha(Theme.LAVENDER, 0x40));
			}
			if (m.locked.get()) drawLock(g, dl + w - 6, dt - 3);
		}

		if (boxing) {
			int x0 = Math.min(boxX0, boxX1), y0 = Math.min(boxY0, boxY1);
			int bw = Math.abs(boxX1 - boxX0), bh = Math.abs(boxY1 - boxY0);
			g.fill(x0, y0, x0 + bw, y0 + bh, Theme.withAlpha(Theme.LAVENDER, 0x22));
			g.outline(x0, y0, bw, bh, Theme.LAVENDER);
		}

		fx.drawGuides(g, width, height);
		fx.drawPulses(g);

		HudModule handleOwner = handleOwner();
		int overHandle = handleOwner != null && !overPopover ? handleAt(handleOwner, mouseX, mouseY) : -1;
		if (handleOwner != null && !dragging) drawHandles(g, handleOwner, overHandle);

		dotsX = dotsY = -100;
		if (selected != null && selected.enabled && !boxing) drawTag(g, mouseX, mouseY);

		if (popover != null) {
			if (popover.gone()) popover = null;
			else popover.render(g, font, mouseX, mouseY);
		}

		drawHints(g, mouseY);
		fx.drawFlash(g, font, width, 28);
		ClickFx.draw(g);

		// Pointer: grab while moving, a resize arrow on handles, "no" on locked elements.
		if (overPopover) {
			// The card sets its own pointer over its controls.
		} else if (resizing != null || overHandle >= 0) {
			g.requestCursor(CursorTypes.CROSSHAIR);
		} else if (dragging) {
			g.requestCursor(CursorTypes.RESIZE_ALL);
		} else if (Ui.inside(mouseX, mouseY, dotsX, dotsY, 11, 9)) {
			g.requestCursor(CursorTypes.POINTING_HAND);
		} else if (hovered != null) {
			g.requestCursor(hovered.locked.get() ? CursorTypes.NOT_ALLOWED : CursorTypes.RESIZE_ALL);
		}
	}

	/** A soft shadow a couple of pixels below an element, so it reads as lifted off the game. */
	private static void drawLiftShadow(GuiGraphicsExtractor g, int x, int y, int w, int h, float k) {
		if (k <= 0.02f) return;
		for (int i = 1; i <= 3; i++) {
			int a = Math.round((0x1C - i * 5) * k);
			if (a <= 0) continue;
			Theme.rounded(g, x - i, y - i + 2, w + i * 2, h + i * 2, 2, Theme.withAlpha(0x000000, a));
		}
	}

	/** The element showing resize corners: the one selected element, when it can move. */
	private HudModule handleOwner() {
		if (resizing != null) return resizing;
		if (selection.size() != 1 || selected == null || !selected.enabled || selected.locked.get() || boxing) return null;
		return selected;
	}

	private int[] corner(HudModule m, int c) {
		int l = left(m), t = top(m);
		int w = m.screenWidth(minecraft), h = m.screenHeight(minecraft);
		return new int[] {(c & 1) == 0 ? l - 1 : l + w, (c & 2) == 0 ? t - 1 : t + h};
	}

	private int handleAt(HudModule m, double mx, double my) {
		for (int c = 3; c >= 0; c--) {
			int[] p = corner(m, c);
			if (Ui.inside(mx, my, p[0] - 3, p[1] - 3, 6, 6)) return c;
		}
		return -1;
	}

	private void drawHandles(GuiGraphicsExtractor g, HudModule m, int over) {
		float show = EditorFx.progress(openedAt + 120, 200);
		for (int c = 0; c < 4; c++) {
			int[] p = corner(m, c);
			boolean hot = c == over || (resizing == m && c == resizeCorner);
			float k = Ui.approach("hudedit.handle" + c, hot, 100f);
			int s = HANDLE / 2 + Math.round(k);
			g.fill(p[0] - s - 1, p[1] - s - 1, p[0] + s + 1, p[1] + s + 1, Theme.withAlpha(0x09090F, Math.round(0xE0 * show)));
			g.fill(p[0] - s, p[1] - s, p[0] + s, p[1] + s, Theme.withAlpha(Theme.mix(Theme.LAVENDER, Theme.TEXT, k), Math.round(0xFF * show)));
		}
	}

	/** Name tag for the selection, with a "settings" dots button. */
	private void drawTag(GuiGraphicsExtractor g, int mouseX, int mouseY) {
		boolean single = selection.size() <= 1;
		String label = !single ? selection.size() + " selected"
			: selected.name() + "  " + Math.round(selected.scaleFactor() * 100) + "%" + (selected.locked.get() ? "  · locked" : "");
		int l = left(selected);
		int t = top(selected);
		int sw = selected.screenWidth(minecraft);
		int lw = font.width(label) + 8 + (single ? 13 : 0);
		int lx = l;
		int ly;
		if (t - 13 >= 2) {
			ly = t - 13; // above
		} else if (l + sw + 4 + lw <= width) {
			lx = l + sw + 4; // beside, so it never covers the element stacked underneath
			ly = t;
		} else {
			ly = t + selected.screenHeight(minecraft) + 3; // below
		}
		lx = Math.max(1, Math.min(width - lw - 1, lx));
		Theme.panel(g, lx, ly, lw, 11, 0xE6161624);
		g.fill(lx + 1, ly + 10, lx + lw - 1, ly + 11, Theme.withAlpha(Theme.LAVENDER, 0x90));
		g.text(font, label, lx + 4, ly + 2, Theme.TEXT, false);
		if (single) {
			dotsX = lx + lw - 12;
			dotsY = ly + 1;
			boolean over = Ui.inside(mouseX, mouseY, dotsX, dotsY, 11, 9) || popover != null && !popover.closing();
			float k = Ui.approach("hudedit.dots", over, 120f);
			if (k > 0.01f) g.fill(dotsX, dotsY, dotsX + 11, dotsY + 9, Theme.withAlpha(Theme.LAVENDER, Math.round(0x50 * k)));
			int c = Theme.mix(Theme.TEXT_DIM, Theme.TEXT, k);
			for (int i = 0; i < 3; i++) g.fill(dotsX + 2 + i * 3, dotsY + 4, dotsX + 4 + i * 3, dotsY + 6, c);
		}
	}

	/** A small padlock: shackle over a body. */
	private static void drawLock(GuiGraphicsExtractor g, int x, int y) {
		g.fill(x - 1, y - 1, x + 8, y + 9, 0xC0000000);
		g.outline(x + 1, y, 5, 4, Theme.CYAN);
		g.fill(x, y + 3, x + 7, y + 8, Theme.CYAN);
	}

	private void drawHints(GuiGraphicsExtractor g, int mouseY) {
		String hints = "Drag move · Corners size · Right-click settings · Shift free · L lock · G grid · R reset · H hide · Ctrl+Z undo";
		if (font.width(hints) + 24 > width) hints = "Drag move · Right-click settings · Shift free · L lock · G grid · R reset · ^Z undo";
		if (font.width(hints) + 24 > width) hints = "Right-click settings · Shift free · L lock · G grid · ^Z undo";
		if (font.width(hints) + 24 > width) hints = "Right-click settings · ^Z undo";
		int w = font.width(hints) + 16;
		int x = (width - w) / 2;
		float in = EditorFx.progress(openedAt + 100, 260);
		// Move the bar to the top when the mouse is near the bottom, so it never covers what you're placing.
		boolean top = mouseY > height - 40;
		float slide = Ui.approach("hudedit.hintsTop", top, 160f);
		int bottomY = height - 22 + Math.round((1 - in) * 10);
		int y = Math.round(bottomY + (6 - bottomY) * slide);
		Theme.rounded(g, x, y, w, 16, 2, Theme.withAlpha(0x0E0E18, Math.round(0xE0 * in)));
		g.text(font, hints, x + 8, y + 4, Theme.withAlpha(Theme.TEXT_DIM, Math.max(8, Math.round(0xFF * in))), false);
	}

	// ---------- popover ----------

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
		}

		@Override
		public void reset(HudModule m) {
			pushUndo(snapshot());
			m.resetPosition();
			m.scale.reset();
			StellarConfig.save();
			pulse(m, Theme.CYAN);
			fx.flash("Reset " + m.name(), Theme.CYAN);
			StellarSounds.play(StellarSounds.WHOOSH, 1.3f, 0.35f);
			layoutPopover();
		}

		@Override
		public void hide(HudModule m) {
			pushUndo(snapshot());
			pulse(m, Theme.BAD);
			m.enabled = false;
			select(null);
			closePopoverNow();
			StellarConfig.save();
			fx.flash("Hid " + m.name() + " · Ctrl+Z brings it back", Theme.LAVENDER);
			StellarSounds.toggle(false);
		}

		@Override
		public void openFullSettings(HudModule m) {
			StellarConfig.save();
			minecraft.gui.setScreen(new StellarMenuScreen(m));
		}

		@Override
		public void closePopover() {
			if (popover != null) popover.close();
		}
	};

	private void openPopover(HudModule m) {
		select(m);
		popover = new ElementPopover(m, host);
		layoutPopover();
		StellarSounds.play(StellarSounds.OPEN, 1.5f, 0.35f);
	}

	private void layoutPopover() {
		if (popover == null) return;
		HudModule m = popover.module;
		popover.layout(width, height, left(m), top(m), m.screenWidth(minecraft), m.screenHeight(minecraft));
	}

	private void closePopoverNow() {
		if (popover != null) popover.close();
	}

	/** Resizes an element around its top-left corner, keeping it on screen. */
	private void applyScale(HudModule m, double scale) {
		int l = left(m);
		int t = top(m);
		m.scale.set(scale);
		int w = m.screenWidth(minecraft);
		int h = m.screenHeight(minecraft);
		m.moveTo(minecraft, Math.max(0, Math.min(width - w, l)), Math.max(0, Math.min(height - h, t)), width, height);
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		double mx = event.x(), my = event.y();
		boolean onDots = event.button() == InputConstants.MOUSE_BUTTON_LEFT && Ui.inside(mx, my, dotsX, dotsY, 11, 9) && selected != null;
		if (popover != null && !popover.closing()) {
			if (popover.mouseClicked(mx, my)) return true;
			boolean same = popover.module == selected;
			popover.close(); // a click anywhere else closes the card, then does its usual job
			if (onDots && same) {
				StellarSounds.play(StellarSounds.CLOSE, 1.3f, 0.35f);
				return true;
			}
		}
		HudModule hit = moduleAt(mx, my);
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && hit != null) {
			openPopover(hit);
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);

		if (onDots) {
			openPopover(selected);
			return true;
		}

		HudModule owner = handleOwner();
		int c = owner != null ? handleAt(owner, mx, my) : -1;
		if (c >= 0) {
			resizing = owner;
			resizeCorner = c;
			int[] opposite = corner(owner, 3 - c);
			fixedX = (c & 1) == 0 ? opposite[0] : opposite[0] + 1;
			fixedY = (c & 2) == 0 ? opposite[1] : opposite[1] + 1;
			lastResizeScale = owner.scale.get();
			pressSnapshot = snapshot();
			StellarSounds.play(StellarSounds.HOVER, 1.3f, 0.35f);
			return true;
		}

		if (hit == null) {
			if (!Ui.shift(event)) select(null);
			boxing = true;
			boxX0 = boxX1 = (int) mx;
			boxY0 = boxY1 = (int) my;
			return true;
		}
		if (Ui.shift(event)) {
			if (selection.remove(hit)) {
				if (selected == hit) selected = selection.isEmpty() ? null : selection.iterator().next();
				return true;
			}
			selection.add(hit);
			selected = hit;
		} else if (!selection.contains(hit)) {
			select(hit);
		} else {
			selected = hit; // keep the group, drag from this one
		}
		if (hit.locked.get()) {
			fx.flash(hit.name() + " is locked: press L to unlock", Theme.CYAN);
			StellarSounds.play(StellarSounds.HOVER, 0.6f, 0.45f);
			pulse(hit, Theme.CYAN);
			return true;
		}
		dragging = true;
		snappedNow = false;
		grabX = (int) mx - left(hit);
		grabY = (int) my - top(hit);
		dragStart.clear();
		for (HudModule m : movable()) dragStart.put(m, new int[] {left(m), top(m)});
		pressSnapshot = snapshot();
		StellarSounds.play(StellarSounds.HOVER, 1.2f, 0.3f);
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (popover != null && popover.mouseDragged(event.x())) return true;
		if (boxing) {
			boxX1 = (int) event.x();
			boxY1 = (int) event.y();
			return true;
		}
		if (resizing != null) {
			resize(event);
			return true;
		}
		if (!dragging || selected == null) return super.mouseDragged(event, dx, dy);
		int w = selected.screenWidth(minecraft);
		int h = selected.screenHeight(minecraft);
		int newLeft = (int) event.x() - grabX;
		int newTop = (int) event.y() - grabY;
		boolean free = Ui.shift(event);

		if (StellarConfig.editorGrid && !free) {
			newLeft = Math.round(newLeft / (float) GRID) * GRID;
			newTop = Math.round(newTop / (float) GRID) * GRID;
		}

		if (!free) {
			List<SnapEngine.Box> others = new ArrayList<>();
			for (HudModule o : modules()) {
				if (selection.contains(o)) continue;
				others.add(new SnapEngine.Box(left(o), top(o), o.screenWidth(minecraft), o.screenHeight(minecraft), o));
			}
			SnapEngine.Result r = SnapEngine.snap(newLeft, newTop, w, h, width, height, others);
			newLeft = r.x();
			newTop = r.y();
			boolean appeared = fx.setGuides(r.guides());
			long now = System.currentTimeMillis();
			if (appeared && now - lastSnapSound > 70) {
				StellarSounds.play(StellarSounds.HOVER, 1.65f, 0.3f);
				lastSnapSound = now;
			}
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
		double wantW = Math.max(4, rightSide ? event.x() - fixedX : fixedX - event.x());
		double wantH = Math.max(4, bottomSide ? event.y() - fixedY : fixedY - event.y());
		double scale = Math.max(wantW / m.unscaledWidth(minecraft), wantH / m.unscaledHeight(minecraft));
		m.scale.set(scale);
		int w = m.screenWidth(minecraft);
		int h = m.screenHeight(minecraft);
		int l = rightSide ? fixedX : fixedX - w;
		int t = bottomSide ? fixedY : fixedY - h;
		m.moveTo(minecraft, Math.max(0, Math.min(width - w, l)), Math.max(0, Math.min(height - h, t)), width, height);
		double now = m.scale.get();
		if (now != lastResizeScale) {
			StellarSounds.play(StellarSounds.HOVER, 0.7f + (float) ((now - 0.5) / 1.5) * 0.8f, 0.22f);
			lastResizeScale = now;
		}
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (popover != null && popover.mouseReleased()) return true;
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
				if (selection.size() > before) StellarSounds.play(StellarSounds.HOVER, 1.4f, 0.3f);
			}
			return true;
		}
		if (resizing != null) {
			HudModule m = resizing;
			resizing = null;
			if (pressSnapshot != null && !pressSnapshot.equals(snapshot())) {
				pushUndo(pressSnapshot);
				pulse(m, Theme.LAVENDER);
				StellarSounds.play(StellarSounds.CLICK, 1.1f, 0.35f);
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
				// Drop: a soft ring around what landed, brighter and higher when it clicked into a snap.
				for (HudModule m : dragStart.keySet()) pulse(m, snappedNow ? Theme.CYAN : Theme.LAVENDER);
				StellarSounds.play(StellarSounds.CLICK, snappedNow ? 1.25f : 0.95f, 0.4f);
			}
			dragStart.clear();
			snappedNow = false;
			pressSnapshot = null;
			StellarConfig.save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (popover != null && popover.inside(mouseX, mouseY)) return true;
		HudModule m = moduleAt(mouseX, mouseY);
		if (m == null) m = selected;
		if (m == null || scrollY == 0) return false;
		if (m.locked.get()) {
			fx.flash(m.name() + " is locked: press L to unlock", Theme.CYAN);
			return true;
		}
		long now = System.currentTimeMillis();
		// One undo step per burst of scrolling on the same element.
		if (m != lastScrolled || now - lastScrollAt > 600) pushUndo(snapshot());
		lastScrolled = m;
		lastScrollAt = now;

		double before = m.scale.get();
		applyScale(m, before + (scrollY > 0 ? 0.05 : -0.05));
		if (m.scale.get() != before) StellarSounds.play(StellarSounds.HOVER, 0.7f + (float) ((m.scale.get() - 0.5) / 1.5) * 0.8f, 0.22f);
		if (!selection.contains(m)) select(m);
		selected = m;
		StellarConfig.save();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == InputConstants.KEY_ESCAPE && popover != null && !popover.closing()) {
			popover.close();
			StellarSounds.play(StellarSounds.CLOSE, 1.3f, 0.35f);
			return true;
		}
		if (Ui.ctrl(event) && key == InputConstants.KEY_Z) {
			if (Ui.shift(event)) restore(redo, undo, false);
			else restore(undo, redo, true);
			return true;
		}
		if (Ui.ctrl(event) && key == InputConstants.KEY_Y) {
			restore(redo, undo, false);
			return true;
		}
		if (key == InputConstants.KEY_G) {
			StellarConfig.editorGrid = !StellarConfig.editorGrid;
			StellarConfig.save();
			fx.flash(StellarConfig.editorGrid ? "Grid on" : "Grid off", Theme.LAVENDER);
			StellarSounds.toggle(StellarConfig.editorGrid);
			return true;
		}
		if (Ui.ctrl(event) && key == InputConstants.KEY_A) {
			selection.clear();
			selection.addAll(modules());
			if (selected == null && !selection.isEmpty()) selected = selection.iterator().next();
			for (HudModule m : selection) pulse(m, Theme.LAVENDER);
			StellarSounds.play(StellarSounds.HOVER, 1.4f, 0.3f);
			return true;
		}
		if (!selection.isEmpty()) {
			if (key == InputConstants.KEY_L) {
				pushUndo(snapshot());
				boolean lock = selection.stream().anyMatch(m -> !m.locked.get());
				for (HudModule m : selection) {
					m.locked.set(lock);
					pulse(m, Theme.CYAN);
				}
				fx.flash((selection.size() > 1 ? selection.size() + " elements " : selected.name() + " ") + (lock ? "locked" : "unlocked"), Theme.CYAN);
				StellarSounds.toggle(lock);
				StellarConfig.save();
				return true;
			}
			if (key == InputConstants.KEY_R) {
				List<HudModule> list = movable();
				if (list.isEmpty()) return true;
				pushUndo(snapshot());
				for (HudModule m : list) {
					m.resetPosition();
					m.scale.reset();
					pulse(m, Theme.CYAN);
				}
				fx.flash("Reset " + (list.size() == 1 ? list.get(0).name() : list.size() + " elements") + " · Ctrl+Z to undo", Theme.CYAN);
				StellarSounds.play(StellarSounds.WHOOSH, 1.3f, 0.35f);
				StellarConfig.save();
				return true;
			}
			if (key == InputConstants.KEY_H) {
				pushUndo(snapshot());
				int n = selection.size();
				String name = selected != null ? selected.name() : "";
				for (HudModule m : selection) m.enabled = false;
				select(null);
				closePopoverNow();
				fx.flash("Hid " + (n == 1 ? name : n + " elements") + " · Ctrl+Z brings it back", Theme.LAVENDER);
				StellarSounds.toggle(false);
				StellarConfig.save();
				return true;
			}
			int step = Ui.shift(event) ? 5 : 1;
			int dx = event.isLeft() ? -step : event.isRight() ? step : 0;
			int dy = event.isUp() ? -step : event.isDown() ? step : 0;
			if (dx != 0 || dy != 0) {
				pushUndo(snapshot());
				for (HudModule m : movable()) {
					int w = m.screenWidth(minecraft);
					int h = m.screenHeight(minecraft);
					int l = Math.max(0, Math.min(width - w, left(m) + dx));
					int t = Math.max(0, Math.min(height - h, top(m) + dy));
					m.moveTo(minecraft, l, t, width, height);
				}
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
		StellarSounds.play(StellarSounds.CLOSE, 1.15f, 0.45f);
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
