package com.stellarclient.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.Theme;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Drag-and-drop HUD layout editor.
 *
 * Drag to move, scroll to resize, snap to a grid and alignment guides, undo/redo, arrow-key nudging.
 */
public class HudEditorScreen extends Screen {
	private static final int GRID = 4;
	private static final int SNAP = 4;
	private static final int MAX_UNDO = 50;

	private record Pos(int x, int y, boolean right, boolean bottom, double scale, boolean enabled) {
		static Pos of(HudModule m) {
			return new Pos(m.x, m.y, m.anchorRight, m.anchorBottom, m.scale.get(), m.enabled);
		}

		void apply(HudModule m) {
			m.x = x;
			m.y = y;
			m.anchorRight = right;
			m.anchorBottom = bottom;
			m.scale.set(scale);
			m.enabled = enabled;
		}
	}

	private final Screen parent;
	private final Deque<Map<HudModule, Pos>> undo = new ArrayDeque<>();
	private final Deque<Map<HudModule, Pos>> redo = new ArrayDeque<>();

	private HudModule selected;
	private boolean dragging;
	private int grabX;
	private int grabY;
	private Map<HudModule, Pos> pressSnapshot;
	private int guideX = -1;
	private int guideY = -1;
	private HudModule lastScrolled;
	private long lastScrollAt;

	public HudEditorScreen(Screen parent, HudModule select) {
		super(Component.literal("Edit HUD"));
		this.parent = parent;
		this.selected = select;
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

	private void restore(Deque<Map<HudModule, Pos>> from, Deque<Map<HudModule, Pos>> to) {
		if (from.isEmpty()) return;
		to.push(snapshot());
		from.pop().forEach((m, p) -> p.apply(m));
		StellarConfig.save();
	}

	// ---------- rendering ----------

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, width, height, 0x59000000);
		if (StellarConfig.editorGrid) {
			for (int x = 0; x < width; x += GRID * 4) g.fill(x, 0, x + 1, height, 0x0CFFFFFF);
			for (int y = 0; y < height; y += GRID * 4) g.fill(0, y, width, y + 1, 0x0CFFFFFF);
		}
		g.fill(width / 2, 0, width / 2 + 1, height, 0x14FFFFFF);
		g.fill(0, height / 2, width, height / 2 + 1, 0x14FFFFFF);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);

		HudModule hovered = dragging ? selected : moduleAt(mouseX, mouseY);
		for (HudModule m : modules()) {
			int l = left(m);
			int t = top(m);
			m.drawAt(g, minecraft, l, t);
			int w = m.screenWidth(minecraft);
			int h = m.screenHeight(minecraft);
			if (m == selected) {
				g.outline(l - 1, t - 1, w + 2, h + 2, Theme.LAVENDER);
			} else if (m == hovered) {
				g.outline(l - 1, t - 1, w + 2, h + 2, 0x80FFFFFF);
			}
		}

		if (guideX >= 0) g.fill(guideX, 0, guideX + 1, height, Theme.CYAN);
		if (guideY >= 0) g.fill(0, guideY, width, guideY + 1, Theme.CYAN);

		if (selected != null && selected.enabled) {
			String label = selected.name() + "  " + Math.round(selected.scaleFactor() * 100) + "%";
			int l = left(selected);
			int t = top(selected);
			int sw = selected.screenWidth(minecraft);
			int lw = font.width(label) + 8;
			int lx = l;
			int ly;
			if (t - 12 >= 2) {
				ly = t - 12; // above
			} else if (l + sw + 4 + lw <= width) {
				lx = l + sw + 4; // beside, so it never covers the element stacked underneath
				ly = t;
			} else {
				ly = t + selected.screenHeight(minecraft) + 3; // below
			}
			Theme.panel(g, lx, ly, lw, 11, 0xE6161624);
			g.text(font, label, lx + 4, ly + 2, Theme.TEXT, false);
		}

		drawHints(g, mouseY);
	}

	private void drawHints(GuiGraphicsExtractor g, int mouseY) {
		String hints = "Drag move · Scroll size · G grid · R reset · H hide · Ctrl+Z undo · Esc done";
		int w = font.width(hints) + 16;
		int x = (width - w) / 2;
		// Move the bar to the top when the mouse is near the bottom, so it never covers what you're placing.
		int y = mouseY > height - 40 ? 6 : height - 22;
		Theme.rounded(g, x, y, w, 16, 2, 0xE00E0E18);
		g.text(font, hints, x + 8, y + 4, Theme.TEXT_DIM, false);
	}

	// ---------- input ----------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		HudModule hit = moduleAt(event.x(), event.y());
		if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && hit != null) {
			minecraft.gui.setScreen(new StellarMenuScreen(hit));
			return true;
		}
		if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
		selected = hit;
		if (hit != null) {
			dragging = true;
			grabX = (int) event.x() - left(hit);
			grabY = (int) event.y() - top(hit);
			pressSnapshot = snapshot();
		}
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		if (!dragging || selected == null) return super.mouseDragged(event, dx, dy);
		int w = selected.screenWidth(minecraft);
		int h = selected.screenHeight(minecraft);
		int newLeft = (int) event.x() - grabX;
		int newTop = (int) event.y() - grabY;
		guideX = -1;
		guideY = -1;

		if (StellarConfig.editorGrid && !Ui.shift(event)) {
			newLeft = Math.round(newLeft / (float) GRID) * GRID;
			newTop = Math.round(newTop / (float) GRID) * GRID;
		}

		if (!Ui.shift(event)) {
			// Screen center.
			if (Math.abs(newLeft + w / 2 - width / 2) <= SNAP) {
				newLeft = width / 2 - w / 2;
				guideX = width / 2;
			}
			if (Math.abs(newTop + h / 2 - height / 2) <= SNAP) {
				newTop = height / 2 - h / 2;
				guideY = height / 2;
			}
			// Edges of the other elements.
			for (HudModule o : modules()) {
				if (o == selected) continue;
				int ol = left(o);
				int ot = top(o);
				int or = ol + o.screenWidth(minecraft);
				int ob = ot + o.screenHeight(minecraft);
				if (guideX < 0) {
					if (Math.abs(newLeft - ol) <= SNAP) {
						newLeft = ol;
						guideX = ol;
					} else if (Math.abs(newLeft + w - or) <= SNAP) {
						newLeft = or - w;
						guideX = or;
					}
				}
				if (guideY < 0) {
					if (Math.abs(newTop - ot) <= SNAP) {
						newTop = ot;
						guideY = ot;
					} else if (Math.abs(newTop - ob - 2) <= SNAP) {
						newTop = ob + 2; // stack just below, with a small gap
						guideY = ob;
					}
				}
			}
		}

		newLeft = Math.max(0, Math.min(width - w, newLeft));
		newTop = Math.max(0, Math.min(height - h, newTop));
		selected.moveTo(minecraft, newLeft, newTop, width, height);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (dragging) {
			dragging = false;
			guideX = -1;
			guideY = -1;
			if (pressSnapshot != null && !pressSnapshot.equals(snapshot())) pushUndo(pressSnapshot);
			pressSnapshot = null;
			StellarConfig.save();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		HudModule m = moduleAt(mouseX, mouseY);
		if (m == null) m = selected;
		if (m == null || scrollY == 0) return false;
		long now = System.currentTimeMillis();
		// One undo step per burst of scrolling on the same element.
		if (m != lastScrolled || now - lastScrollAt > 600) pushUndo(snapshot());
		lastScrolled = m;
		lastScrollAt = now;

		int l = left(m);
		int t = top(m);
		m.scale.set(m.scale.get() + (scrollY > 0 ? 0.05 : -0.05));
		int w = m.screenWidth(minecraft);
		int h = m.screenHeight(minecraft);
		m.moveTo(minecraft, Math.max(0, Math.min(width - w, l)), Math.max(0, Math.min(height - h, t)), width, height);
		selected = m;
		StellarConfig.save();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (Ui.ctrl(event) && key == InputConstants.KEY_Z) {
			if (Ui.shift(event)) restore(redo, undo);
			else restore(undo, redo);
			return true;
		}
		if (Ui.ctrl(event) && key == InputConstants.KEY_Y) {
			restore(redo, undo);
			return true;
		}
		if (key == InputConstants.KEY_G) {
			StellarConfig.editorGrid = !StellarConfig.editorGrid;
			StellarConfig.save();
			return true;
		}
		if (selected != null) {
			if (key == InputConstants.KEY_R) {
				pushUndo(snapshot());
				selected.resetPosition();
				selected.scale.reset();
				StellarConfig.save();
				return true;
			}
			if (key == InputConstants.KEY_H) {
				pushUndo(snapshot());
				selected.enabled = false;
				selected = null;
				StellarConfig.save();
				return true;
			}
			int step = Ui.shift(event) ? 5 : 1;
			int dx = event.isLeft() ? -step : event.isRight() ? step : 0;
			int dy = event.isUp() ? -step : event.isDown() ? step : 0;
			if (dx != 0 || dy != 0) {
				pushUndo(snapshot());
				int w = selected.screenWidth(minecraft);
				int h = selected.screenHeight(minecraft);
				int l = Math.max(0, Math.min(width - w, left(selected) + dx));
				int t = Math.max(0, Math.min(height - h, top(selected) + dy));
				selected.moveTo(minecraft, l, t, width, height);
				StellarConfig.save();
				return true;
			}
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		StellarConfig.save();
		minecraft.gui.setScreen(parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
