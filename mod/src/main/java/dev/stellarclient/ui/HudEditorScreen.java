package dev.stellarclient.ui;

import dev.stellarclient.StellarClient;
import dev.stellarclient.core.History;
import dev.stellarclient.core.Rect;
import dev.stellarclient.core.Snapping;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.hud.HudRenderer;
import dev.stellarclient.module.HudModule;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Edits widget positions on a working copy. Nothing touches the saved config until Save; Cancel and
 * Escape discard. Widgets without live data render clearly tagged sample content.
 */
public class HudEditorScreen extends Screen {
	private static final int SNAP_THRESHOLD = 3;
	private static final int HANDLE = 5;
	private static final int BAR_H = 20;

	private final Screen parent;
	private final Map<String, WidgetLayout> working = new LinkedHashMap<>();
	private final History<Map<String, WidgetLayout>> history = new History<>(100);
	private final Set<String> selected = new LinkedHashSet<>();
	private final Map<String, Placed> placed = new LinkedHashMap<>();
	private final List<Snapping.Guide> guides = new ArrayList<>();
	private final List<Btn> buttons = new ArrayList<>();

	private boolean grid = true;
	private Drag drag;

	private record Placed(Rect rect, int baseW, int baseH, boolean sample) {
	}

	private record Btn(int x, int y, int w, int h, Runnable action) {
	}

	private static final class Drag {
		final String primary;
		final boolean resize;
		final double startX;
		final double startY;
		final Map<String, Rect> startRects = new LinkedHashMap<>();
		final float startScale;
		boolean recorded;

		Drag(String primary, boolean resize, double startX, double startY, float startScale) {
			this.primary = primary;
			this.resize = resize;
			this.startX = startX;
			this.startY = startY;
			this.startScale = startScale;
		}
	}

	public HudEditorScreen(Screen parent) {
		super(Component.literal("Stellar HUD Editor"));
		this.parent = parent;
		for (HudModule m : StellarClient.modules().all()) {
			working.put(m.id, m.config().layout.copy());
		}
	}

	/** Releases held movement and attack keys so nothing stays pressed while editing. */
	@Override
	public void added() {
		net.minecraft.client.KeyMapping.releaseAll();
		super.added();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, width, height, minecraft.level != null ? 0x40000000 : Theme.INK);
	}

	// Rendering -----------------------------------------------------------------------------------

	@Override
	public void render(GuiGraphics g, int mx, int my, float partialTick) {
		renderBackground(g, mx, my, partialTick);
		if (grid) {
			int step = gridStep();
			for (int x = 0; x < width; x += step) {
				for (int y = 0; y < height; y += step) {
					g.fill(x, y, x + 1, y + 1, 0x22FFFFFF);
				}
			}
		}
		List<Zone> zones = zones();
		for (Zone z : zones) {
			g.fill(z.r.x(), z.r.y(), z.r.right(), z.r.bottom(), 0x18FF8495);
			Draw.outline(g, z.r.x(), z.r.y(), z.r.w(), z.r.h(), 0x40FF8495);
			Draw.textScaled(g, font, z.name, z.r.x() + 2, z.r.y() + 2, 0.5f, 0x90FF8495, false);
		}

		placed.clear();
		for (HudModule m : StellarClient.modules().all()) {
			if (!m.config().enabled) {
				continue;
			}
			WidgetLayout l = working.get(m.id);
			HudRenderer.Placed p = HudRenderer.draw(g, minecraft, m, l, true, width, height);
			if (p == null) {
				continue;
			}
			Rect r = p.rect();
			placed.put(m.id, new Placed(r, p.base().w(), p.base().h(), p.sample()));
			boolean sel = selected.contains(m.id);
			if (l.hidden) {
				g.fill(r.x(), r.y(), r.right(), r.bottom(), 0xA0090C14);
				tag(g, r.x(), r.y() - 10, "HIDDEN", Theme.TEXT_2);
			} else if (p.sample()) {
				tag(g, r.x(), r.y() - 10, "SAMPLE", Theme.WARNING);
			}
			boolean hover = r.contains(mx, my);
			int outline = sel ? Theme.CYAN : hover ? Theme.alpha(Theme.CYAN, 0x90) : Theme.alpha(Theme.TEXT_2, 0x60);
			Draw.outline(g, r.x() - 1, r.y() - 1, r.w() + 2, r.h() + 2, outline);
			if (sel) {
				handles(g, r, l.locked);
			}
			if (l.locked) {
				Draw.textScaled(g, font, "LOCKED", r.right() - font.width("LOCKED") * 0.5f - 1, r.y() - 6, 0.5f, Theme.TEXT_2, false);
			}
		}
		for (Snapping.Guide gd : guides) {
			if (gd.vertical()) {
				g.fill(gd.pos(), 0, gd.pos() + 1, height, Theme.alpha(Theme.CYAN, 0xB0));
			} else {
				g.fill(0, gd.pos(), width, gd.pos() + 1, Theme.alpha(Theme.CYAN, 0xB0));
			}
		}
		renderToolbar(g, mx, my, zones);
		super.render(g, mx, my, partialTick);
	}

	private void handles(GuiGraphics g, Rect r, boolean locked) {
		if (locked) {
			return;
		}
		int c = Theme.CYAN;
		g.fill(r.x() - 2, r.y() - 2, r.x() + 1, r.y() + 1, c);
		g.fill(r.right() - 1, r.y() - 2, r.right() + 2, r.y() + 1, c);
		g.fill(r.x() - 2, r.bottom() - 1, r.x() + 1, r.bottom() + 2, c);
		// Resize corner, bottom right, larger
		g.fill(r.right() - HANDLE + 2, r.bottom() - HANDLE + 2, r.right() + 2, r.bottom() + 2, c);
	}

	private void tag(GuiGraphics g, int x, int y, String s, int color) {
		int w = (int) (font.width(s) * 0.5f) + 4;
		y = Math.max(0, y + 3);
		Draw.rect(g, x, y, w, 7, color);
		Draw.textScaled(g, font, s, x + 2, y + 1.5f, 0.5f, Theme.ON_LAVENDER, false);
	}

	private void renderToolbar(GuiGraphics g, int mx, int my, List<Zone> zones) {
		buttons.clear();
		String[] labels = {grid ? "Grid: On" : "Grid: Off", "Undo", "Redo", "Cancel", "Save"};
		int[] widths = {52, 36, 36, 44, 44};
		int total = 0;
		for (int w : widths) {
			total += w + 4;
		}
		total -= 4;
		int x = (width - total) / 2;
		int y = height / 2 - 60;
		// Toolbar sits in the empty centre-top band, clear of default widget spots.
		y = Math.max(30, Math.min(y, height / 3));
		Draw.box(g, x - 6, y - 6, total + 12, BAR_H + 12 + 22, Theme.alpha(Theme.PANEL, 0xE8), Theme.DIVIDER);
		Runnable[] actions = {() -> grid = !grid, this::undo, this::redo, this::cancel, this::save};
		boolean[] enabled = {true, history.canUndo(), history.canRedo(), true, true};
		for (int i = 0; i < labels.length; i++) {
			boolean hover = mx >= x && mx < x + widths[i] && my >= y && my < y + BAR_H;
			Draw.button(g, font, x, y, widths[i], BAR_H, labels[i], i == 4, hover && enabled[i], enabled[i]);
			if (enabled[i]) {
				buttons.add(new Btn(x, y, widths[i], BAR_H, actions[i]));
			}
			x += widths[i] + 4;
		}
		int lineY = y + BAR_H + 6;
		int left = (width - total) / 2;
		String info;
		int color = Theme.TEXT_2;
		if (selected.isEmpty()) {
			info = "Drag to move · corner to resize · Shift+click multi-select · Alt skips snapping";
		} else if (selected.size() > 1) {
			info = selected.size() + " selected · arrows move 1px, Shift+arrows 10px · L lock · H hide";
		} else {
			String id = selected.iterator().next();
			HudModule m = StellarClient.modules().byId(id).orElseThrow();
			WidgetLayout l = working.get(id);
			info = m.name + " · " + l.anchor.label() + " · " + String.format("%.2fx", l.scale)
				+ (l.locked ? " · locked" : "") + (l.hidden ? " · hidden" : "");
			Placed p = placed.get(id);
			if (p != null) {
				for (Zone z : zones) {
					if (p.rect.intersects(z.r)) {
						info += " · overlaps " + z.name.toLowerCase();
						color = Theme.WARNING;
						break;
					}
				}
			}
		}
		Draw.textScaled(g, font, Draw.ellipsize(font, info, (int) ((total) / 0.75f)), left, lineY, 0.75f, color, false);
		if (selected.size() == 1) {
			String id = selected.iterator().next();
			WidgetLayout l = working.get(id);
			int bx = left;
			int by = lineY + 9;
			String[] sl = {l.locked ? "Unlock" : "Lock", l.hidden ? "Show" : "Hide", "Scale -", "Scale +", "Reset"};
			Runnable[] sa = {() -> mutateSelected(w -> w.locked = !w.locked), () -> mutateSelected(w -> w.hidden = !w.hidden),
				() -> scaleSelected(-0.1f), () -> scaleSelected(0.1f), this::resetSelected};
			for (int i = 0; i < sl.length; i++) {
				int w = font.width(sl[i]) / 2 * 2 + 8;
				boolean hover = mx >= bx && mx < bx + w && my >= by && my < by + 10;
				Draw.box(g, bx, by, w, 10, hover ? Theme.brighten(Theme.RAISED, 0.12f) : Theme.RAISED, 0);
				Draw.textScaled(g, font, sl[i], bx + 4, by + 2.5f, 0.75f, Theme.TEXT, false);
				buttons.add(new Btn(bx, by, w, 10, sa[i]));
				bx += w + 3;
			}
		}
	}

	private int gridStep() {
		return 4; // 8 physical px at the GUI-scale-2 reference
	}

	// Reserved vanilla areas (approximate; widgets may overlap them, the editor warns) -------------

	private record Zone(String name, Rect r) {
	}

	private List<Zone> zones() {
		int cx = width / 2;
		List<Zone> z = new ArrayList<>();
		z.add(new Zone("Hotbar", new Rect(cx - 91, height - 39, 182, 39)));
		z.add(new Zone("Boss bar", new Rect(cx - 91, 0, 182, 19)));
		int chatW = Math.min(width / 2, (int) (minecraft.gui.getChat().getWidth() * minecraft.options.chatScale().get()) + 8);
		z.add(new Zone("Chat", new Rect(0, height - 40 - 90, chatW, 88)));
		z.add(new Zone("Scoreboard", new Rect(width - 100, height / 2 - 60, 100, 120)));
		z.add(new Zone("Subtitles", new Rect(width - 150, height - 35 - 60, 150, 58)));
		return z;
	}

	// Mouse ---------------------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		if (button != 0) {
			return false;
		}
		for (Btn b : buttons) {
			if (mx >= b.x && mx < b.x + b.w && my >= b.y && my < b.y + b.h) {
				b.action.run();
				return true;
			}
		}
		// Topmost widget first
		List<String> ids = new ArrayList<>(placed.keySet());
		for (int i = ids.size() - 1; i >= 0; i--) {
			String id = ids.get(i);
			Rect r = placed.get(id).rect;
			boolean onHandle = selected.contains(id) && !working.get(id).locked
				&& mx >= r.right() - HANDLE && mx < r.right() + 3 && my >= r.bottom() - HANDLE && my < r.bottom() + 3;
			if (onHandle || r.contains(mx, my)) {
				if (hasShiftDown() && !onHandle) {
					if (!selected.remove(id)) {
						selected.add(id);
					}
					return true;
				}
				if (!selected.contains(id)) {
					selected.clear();
					selected.add(id);
				}
				startDrag(id, onHandle, mx, my);
				return true;
			}
		}
		if (!hasShiftDown()) {
			selected.clear();
		}
		return true;
	}

	private void startDrag(String id, boolean resize, double mx, double my) {
		drag = new Drag(id, resize, mx, my, working.get(id).scale);
		for (String s : resize ? Set.of(id) : selected) {
			if (!working.get(s).locked && placed.containsKey(s)) {
				drag.startRects.put(s, placed.get(s).rect);
			}
		}
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		if (drag == null || button != 0 || drag.startRects.isEmpty()) {
			return false;
		}
		int ddx = (int) Math.round(mx - drag.startX);
		int ddy = (int) Math.round(my - drag.startY);
		if (!drag.recorded && (ddx != 0 || ddy != 0)) {
			history.push(copy(working));
			drag.recorded = true;
		}
		guides.clear();
		boolean free = hasAltDown();
		if (drag.resize) {
			Rect start = drag.startRects.get(drag.primary);
			if (start == null) {
				return true;
			}
			float scale = drag.startScale * Math.max(8, start.w() + ddx) / (float) start.w();
			if (!free) {
				scale = Math.round(scale * 20) / 20f;
			}
			WidgetLayout l = working.get(drag.primary);
			l.scale = WidgetLayout.clampScale(scale);
			Placed p = placed.get(drag.primary);
			Rect sized = new Rect(start.x(), start.y(), Math.round(p.baseW * l.scale), Math.round(p.baseH * l.scale));
			l.setFromRect(sized, width, height);
			return true;
		}
		Rect start = drag.startRects.get(drag.primary);
		if (start == null) {
			return true;
		}
		Rect moved = start.withPos(start.x() + ddx, start.y() + ddy);
		if (!free) {
			if (grid) {
				moved = moved.withPos(Snapping.toGrid(moved.x(), gridStep()), Snapping.toGrid(moved.y(), gridStep()));
			}
			List<Rect> others = new ArrayList<>();
			placed.forEach((id, p) -> {
				if (!drag.startRects.containsKey(id)) {
					others.add(p.rect);
				}
			});
			Snapping.Result res = Snapping.align(moved, others, width, height, SNAP_THRESHOLD);
			moved = moved.withPos(res.x(), res.y());
			guides.addAll(res.guides());
		}
		int fx = moved.x() - start.x();
		int fy = moved.y() - start.y();
		for (var e : drag.startRects.entrySet()) {
			Rect r = e.getValue();
			working.get(e.getKey()).setFromRect(r.withPos(r.x() + fx, r.y() + fy), width, height);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		drag = null;
		guides.clear();
		return true;
	}

	// Keyboard ------------------------------------------------------------------------------------

	@Override
	public boolean keyPressed(int key, int scancode, int mods) {
		switch (key) {
			case GLFW.GLFW_KEY_ESCAPE -> cancel();
			case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> save();
			case GLFW.GLFW_KEY_G -> grid = !grid;
			case GLFW.GLFW_KEY_L -> mutateSelected(w -> w.locked = !w.locked);
			case GLFW.GLFW_KEY_H -> mutateSelected(w -> w.hidden = !w.hidden);
			case GLFW.GLFW_KEY_Z -> {
				if (hasControlDown()) {
					if (hasShiftDown()) {
						redo();
					} else {
						undo();
					}
				}
			}
			case GLFW.GLFW_KEY_Y -> {
				if (hasControlDown()) {
					redo();
				}
			}
			case GLFW.GLFW_KEY_LEFT -> nudge(-1, 0);
			case GLFW.GLFW_KEY_RIGHT -> nudge(1, 0);
			case GLFW.GLFW_KEY_UP -> nudge(0, -1);
			case GLFW.GLFW_KEY_DOWN -> nudge(0, 1);
			default -> {
				return super.keyPressed(key, scancode, mods);
			}
		}
		return true;
	}

	private void nudge(int dx, int dy) {
		int step = hasShiftDown() ? 10 : 1;
		boolean any = false;
		for (String id : selected) {
			if (!working.get(id).locked && placed.containsKey(id)) {
				if (!any) {
					history.push(copy(working));
					any = true;
				}
				Rect r = placed.get(id).rect;
				working.get(id).setFromRect(r.withPos(r.x() + dx * step, r.y() + dy * step), width, height);
				// Update the cached rect so repeated key presses before the next frame accumulate.
				Placed p = placed.get(id);
				placed.put(id, new Placed(working.get(id).resolve(width, height, r.w(), r.h()), p.baseW, p.baseH, p.sample));
			}
		}
	}

	private void mutateSelected(java.util.function.Consumer<WidgetLayout> f) {
		if (selected.isEmpty()) {
			return;
		}
		history.push(copy(working));
		for (String id : selected) {
			f.accept(working.get(id));
		}
	}

	private void scaleSelected(float delta) {
		mutateSelected(w -> {
			if (!w.locked) {
				w.scale = WidgetLayout.clampScale(Math.round((w.scale + delta) * 20) / 20f);
			}
		});
	}

	private void resetSelected() {
		mutateSelected(w -> { });
		for (String id : selected) {
			StellarClient.modules().byId(id).ifPresent(m -> {
				WidgetLayout d = m.defaultLayout();
				working.put(id, d);
			});
		}
	}

	private void undo() {
		Map<String, WidgetLayout> prev = history.undo(copy(working));
		if (prev != null) {
			working.clear();
			working.putAll(prev);
		}
	}

	private void redo() {
		Map<String, WidgetLayout> next = history.redo(copy(working));
		if (next != null) {
			working.clear();
			working.putAll(next);
		}
	}

	private static Map<String, WidgetLayout> copy(Map<String, WidgetLayout> src) {
		Map<String, WidgetLayout> out = new LinkedHashMap<>();
		src.forEach((k, v) -> out.put(k, v.copy()));
		return out;
	}

	public void save() {
		for (HudModule m : StellarClient.modules().all()) {
			WidgetLayout l = working.get(m.id);
			if (l != null) {
				m.config().layout = l.copy();
			}
		}
		StellarClient.modules().save();
		minecraft.setScreen(parent);
	}

	public void cancel() {
		minecraft.setScreen(parent);
	}

	@Override
	public void onClose() {
		cancel();
	}

	// Test hooks for the dev harness: drive the real mouse handlers. -------------------------------

	public Rect rectOf(String id) {
		Placed p = placed.get(id);
		return p == null ? null : p.rect;
	}

	public WidgetLayout workingLayout(String id) {
		return working.get(id);
	}
}
