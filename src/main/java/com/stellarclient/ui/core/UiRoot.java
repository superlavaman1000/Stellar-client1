package com.stellarclient.ui.core;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.ui.Sfx;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.widgets.Toast;
import com.stellarclient.ui.widgets.Tooltip;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

/**
 * Owns a node tree plus its overlays, and turns screen events into node events: hover and press state,
 * mouse capture while dragging, keyboard focus (Tab / Shift+Tab, Enter or Space to activate, Esc closes
 * the top overlay), tooltips and toasts. {@link UiScreen} drives one; any Screen can embed one too.
 */
public final class UiRoot {
	/** The main layer: add your page's nodes here. */
	public final Node tree = new Node();
	private final List<Overlay> overlays = new ArrayList<>();
	private final Ctx ctx = new Ctx();
	private final Tooltip tooltip = new Tooltip();
	private final Toast.Host toasts = new Toast.Host();

	private Node hot;
	private Node focused;
	private Node captured;
	private int capturedButton;
	private long hotSince;
	/** True after Tab was used, so focus rings show (they stay hidden for mouse users). */
	boolean keyboardNav;
	private int width;
	private int height;
	/** Set by {@link UiScreen}: the tooltip waits for {@link #renderDeferredTooltip} (above in-game toasts). */
	boolean deferTooltip;
	private boolean tooltipPending;

	public UiRoot() {
		tree.root = this;
		((Node) toasts).root = this;
	}

	public Ctx ctx() {
		return ctx;
	}

	/** Screen size in GUI px (set by {@link UiScreen} on open and resize). */
	public int width() {
		return width;
	}

	public int height() {
		return height;
	}

	/** Tells the root the screen size; open overlays re-place themselves ({@link Overlay#relayout}). */
	public void resize(int width, int height) {
		this.width = width;
		this.height = height;
		for (Overlay o : overlays) o.relayout(width, height);
	}

	// ------------------------------------------------------------------ frame

	/** Draws the tree, the overlays (each in its own stratum), the tooltip and the toasts. */
	public void render(GuiGraphicsExtractor g, float mx, float my, float dt, float time, int width, int height) {
		Paint.resetAlpha();
		if (width != this.width || height != this.height) resize(width, height);
		ctx.root = this;
		ctx.begin(g, mx, my, dt, time, width, height);
		updateHover(mx, my);
		tree.render(ctx);
		boolean toastsDrawn = false;
		for (int i = 0; i < overlays.size(); i++) {
			Overlay o = overlays.get(i);
			if (o.finished()) {
				overlays.remove(i--);
				o.root = null;
				continue;
			}
			// Toasts go under a modal dialog (its scrim dims them), so they never cover its buttons.
			if (o.modal && !toastsDrawn) toastsDrawn = renderToasts(g);
			g.nextStratum();
			o.render(ctx);
		}
		if (!toastsDrawn) renderToasts(g);
		String tip = hot == null ? null : hot.tooltip();
		if (tip != null && captured == null && System.currentTimeMillis() - hotSince > Tokens.TOOLTIP_DELAY_MS) {
			tooltip.show(tip, mx, my, width, height);
			tooltipPending = true;
			if (!deferTooltip) renderDeferredTooltip(g);
		} else {
			tooltip.hide();
			tooltipPending = false;
		}
		if (hot != null && hot.enabled) ctx.cursor(hot.cursor());
	}

	private boolean renderToasts(GuiGraphicsExtractor g) {
		if (!toasts.isEmpty()) {
			g.nextStratum();
			toasts.layoutIn(width, height);
			toasts.render(ctx);
		}
		return true;
	}

	/**
	 * Draws this frame's tooltip in its own stratum. {@link #render} does it itself unless {@link UiScreen}
	 * deferred it, so the tooltip lands above Stellar's in-game toasts too.
	 */
	public void renderDeferredTooltip(GuiGraphicsExtractor g) {
		if (!tooltipPending) return;
		tooltipPending = false;
		Paint.resetAlpha();
		g.nextStratum();
		tooltip.render(ctx);
	}

	private void updateHover(float mx, float my) {
		Node target = captured != null ? captured : pick(mx, my);
		if (target != hot) {
			if (target != null && captured == null && target.cursor() == CursorTypes.POINTING_HAND) Sfx.hover();
			setHovered(hot, false);
			hot = target;
			hotSince = System.currentTimeMillis();
			setHovered(hot, true);
		}
		// Keep the ancestor chain marked (it can change when nodes move under a still mouse).
		if (hot != null) setHovered(hot, true);
	}

	private void setHovered(Node n, boolean on) {
		if (n == null) return;
		n.hot = on;
		for (Node p = n; p != null; p = p.parent) p.hovered = on;
	}

	/** Top-most interactive node under a screen point (overlays first). */
	public Node pick(float mx, float my) {
		for (int i = overlays.size() - 1; i >= 0; i--) {
			Overlay o = overlays.get(i);
			if (o.closing()) continue;
			Node n = o.pick(mx, my);
			if (n != null) return n;
			if (o.modal || o.contains(mx, my)) return null;
		}
		return tree.pick(mx, my);
	}

	// ------------------------------------------------------------------ overlays and toasts

	/** Opens an overlay on top of everything. */
	public <T extends Overlay> T open(T overlay) {
		overlays.remove(overlay);
		overlay.root = this;
		overlay.opened();
		overlays.add(overlay);
		if (width > 0) overlay.relayout(width, height);
		return overlay;
	}

	public boolean hasOverlay() {
		for (Overlay o : overlays) if (!o.closing()) return true;
		return false;
	}

	/** True while a modal dialog is open (in-game toasts wait until it closes). */
	public boolean hasModal() {
		for (Overlay o : overlays) if (o.modal && !o.closing()) return true;
		return false;
	}

	/**
	 * True when an open overlay is modal or overlaps the screen box (x, y, w, h). Things vanilla draws
	 * on top of every layer (entity previews) hide themselves then.
	 */
	public boolean overlayCovers(float x, float y, float w, float h) {
		for (Overlay o : overlays) {
			if (o.modal) return true;
			if (o.x < x + w && o.x + o.w > x && o.y < y + h && o.y + o.h > y) return true;
		}
		return false;
	}

	/** Shows a toast in the bottom-right corner. */
	public void toast(Toast toast) {
		toasts.push(toast);
	}

	// ------------------------------------------------------------------ focus

	public void focus(Node node) {
		if (node == focused) return;
		if (focused != null) {
			focused.focused = false;
			focused.focusChanged(false);
		}
		focused = node;
		if (node != null) {
			node.focused = true;
			node.focusChanged(true);
		}
	}

	public Node focused() {
		return focused;
	}

	private void collectFocusable(Node n, List<Node> out) {
		if (!n.visible || !n.enabled) return;
		if (n.focusable()) out.add(n);
		for (Node c : n.children) if (n.showsChild(c)) collectFocusable(c, out);
	}

	private void cycleFocus(boolean back) {
		List<Node> list = new ArrayList<>();
		Overlay top = topOverlay();
		collectFocusable(top != null ? top : tree, list);
		if (list.isEmpty()) return;
		int i = list.indexOf(focused);
		i = i < 0 ? (back ? list.size() - 1 : 0) : Math.floorMod(i + (back ? -1 : 1), list.size());
		keyboardNav = true;
		focus(list.get(i));
		reveal(list.get(i));
	}

	/** Scrolls the scroll areas around a node (innermost first) so the node is in view, as Tab moves the focus. */
	private static void reveal(Node n) {
		float top = n.y;
		float bottom = n.y + n.h;
		for (Node p = n.parent; p != null; p = p.parent) {
			if (p instanceof ScrollPanel sp) {
				sp.reveal(top, bottom);
				top = sp.y;
				bottom = sp.y + sp.h;
			}
		}
	}

	private Overlay topOverlay() {
		for (int i = overlays.size() - 1; i >= 0; i--) if (!overlays.get(i).closing()) return overlays.get(i);
		return null;
	}

	// ------------------------------------------------------------------ events (screen space)

	/**
	 * Node mouse methods use 0 = left, 1 = right, 2 = middle (as every widget assumes). Minecraft 26.3's
	 * SDL input numbers them 1 = left, 3 = right, 2 = middle, so screen events are mapped here.
	 */
	static int nodeButton(int button) {
		if (button == InputConstants.MOUSE_BUTTON_LEFT) return 0;
		if (button == InputConstants.MOUSE_BUTTON_RIGHT) return 1;
		return button;
	}

	public boolean mouseClicked(double mx, double my, int button) {
		button = nodeButton(button);
		keyboardNav = false;
		float fx = (float) mx;
		float fy = (float) my;
		if (toasts.mouseDown(fx, fy, button)) return true;
		for (int i = overlays.size() - 1; i >= 0; i--) {
			Overlay o = overlays.get(i);
			if (o.closing()) continue;
			Node n = o.pick(fx, fy);
			if (n != null) return dispatchDown(n, fx, fy, button);
			if (o.contains(fx, fy)) return true;
			if (o.dismissOnOutside) {
				o.close();
				return true;
			}
			if (o.modal) return true;
		}
		Node n = tree.pick(fx, fy);
		if (n != null) return dispatchDown(n, fx, fy, button);
		focus(null);
		return false;
	}

	private boolean dispatchDown(Node target, float mx, float my, int button) {
		for (Node n = target; n != null; n = n.parent) {
			if (!n.enabled) return true;
			if (n.mouseDown(mx + n.scrollOffsetX(), my + n.scrollOffsetY(), button)) {
				captured = n;
				capturedButton = button;
				n.pressed = true;
				focus(n.focusable() ? n : null);
				return true;
			}
		}
		focus(null);
		return true;
	}

	public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
		button = nodeButton(button);
		if (captured == null || button != capturedButton) return false;
		captured.mouseDrag((float) mx + captured.scrollOffsetX(), (float) my + captured.scrollOffsetY(), button, dx, dy);
		return true;
	}

	public boolean mouseReleased(double mx, double my, int button) {
		button = nodeButton(button);
		if (captured == null || button != capturedButton) return false;
		Node n = captured;
		captured = null;
		n.pressed = false;
		float lx = (float) mx + n.scrollOffsetX();
		float ly = (float) my + n.scrollOffsetY();
		n.mouseUp(lx, ly, button, n.hit(lx, ly) && pick((float) mx, (float) my) == n);
		return true;
	}

	public boolean mouseScrolled(double mx, double my, double sx, double sy) {
		Node target = pick((float) mx, (float) my);
		if (target == null) {
			// Scroll areas take the wheel anywhere inside them, even over plain labels.
			target = deepestAt(tree, (float) mx, (float) my);
		}
		for (Node n = target; n != null; n = n.parent) {
			if (n.scroll((float) mx + n.scrollOffsetX(), (float) my + n.scrollOffsetY(), sx, sy)) return true;
		}
		return false;
	}

	private Node deepestAt(Node n, float lx, float ly) {
		if (!n.visible) return null;
		float cx = lx + n.childOffsetX();
		float cy = ly + n.childOffsetY();
		if (n.clipsChildren() && !n.hit(lx, ly)) return null;
		for (int i = n.children.size() - 1; i >= 0; i--) {
			Node r = deepestAt(n.children.get(i), cx, cy);
			if (r != null) return r;
		}
		return n.hit(lx, ly) ? n : null;
	}

	public boolean keyPressed(KeyEvent e) {
		if (focused != null && focused.visible && focused.keyDown(e)) return true;
		if (e.key() == InputConstants.KEY_TAB) {
			cycleFocus(e.hasShiftDown());
			return true;
		}
		if (focused != null && (e.key() == InputConstants.KEY_RETURN || e.key() == InputConstants.KEY_SPACE
			|| e.key() == InputConstants.KEY_NUMPADENTER)) {
			focused.activate();
			return true;
		}
		if (e.isEscape()) {
			Overlay top = topOverlay();
			if (top != null) {
				top.close();
				return true;
			}
			// Drop the focus but leave Esc to the screen, so it still goes back even while a field has focus
			// (several screens focus their text field on open).
			focus(null);
		}
		return false;
	}

	public boolean charTyped(CharacterEvent e) {
		return focused != null && focused.visible && focused.charTyped(e);
	}
}
