package com.stellarclient.ui.core;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.hud.Theme;

/**
 * A clipped, smoothly scrolling area. Lay its children out in absolute coordinates as if it were not
 * scrolled (starting at this panel's y), then call {@link #fitContent()} (or {@link #setContentHeight}).
 * The wheel (fractional trackpad deltas too) moves a spring; a thin scrollbar appears when there is
 * more to see and can be dragged; soft edge fades show that content continues. Children wholly outside
 * the view are not drawn.
 */
public class ScrollPanel extends Node {
	/** Pixels per wheel notch. */
	public float step = 24;
	/** Colour the top/bottom edges fade into; 0 turns the fades off. */
	public int edgeFade = 0;
	/** Extra space below the last child. */
	public float bottomPad = 6;
	/** Re-measure the children every frame (for content that changes height, like a {@link Stack}). */
	public boolean autoFit;

	private float contentHeight;
	private float target;
	private final Spring pos = Spring.smooth();
	private float scroll;
	private boolean dragging;
	private float dragGrab;
	private final Spring barHover = Spring.hover();

	public void setContentHeight(float height) {
		contentHeight = height;
		target = clamp(target);
	}

	/** Measures the children and sets the content height to fit them. */
	public void fitContent() {
		float bottom = y;
		for (Node n : children) if (n.visible) bottom = Math.max(bottom, n.y + n.h);
		setContentHeight(bottom - y + bottomPad);
	}

	public float maxScroll() {
		return Math.max(0, contentHeight - h);
	}

	public float scrollY() {
		return scroll;
	}

	/** Scrolls to an offset (animated unless {@code instant}). */
	public void scrollTo(float offset, boolean instant) {
		target = clamp(offset);
		if (instant) pos.snap(target);
	}

	/** Scrolls just enough to show the band [top, bottom] of layout space. */
	public void reveal(float top, float bottom) {
		if (top - y < target) scrollTo(top - y - 4, false);
		else if (bottom - y > target + h) scrollTo(bottom - y - h + 4, false);
	}

	private float clamp(float v) {
		return Math.max(0, Math.min(maxScroll(), v));
	}

	@Override
	protected float childOffsetY() {
		return scroll;
	}

	@Override
	protected boolean clipsChildren() {
		return true;
	}

	@Override
	protected void layout() {
		target = clamp(target);
	}

	@Override
	public void render(Ctx c) {
		if (!visible) return;
		if (autoFit) fitContent();
		target = clamp(target);
		scroll = pos.update(target, c.dt);
		draw(c);
		c.g.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + w), (int) Math.ceil(y + h));
		c.g.pose().pushMatrix();
		c.g.pose().translate(0, -scroll);
		float top = y + scroll;
		float bottom = top + h;
		for (int i = 0; i < children.size(); i++) {
			Node n = children.get(i);
			if (n.y + n.h + 12 < top || n.y - 12 > bottom) continue; // off screen
			n.render(c);
		}
		c.g.pose().popMatrix();
		c.g.disableScissor();
		if (edgeFade != 0) {
			int clear = edgeFade & 0x00FFFFFF;
			if (scroll > 0.5f) Paint.gradientV(c.g, x, y, w, Math.min(10, scroll), 0, edgeFade, clear);
			float rest = maxScroll() - scroll;
			if (rest > 0.5f) Paint.gradientV(c.g, x, y + h - Math.min(10, rest), w, Math.min(10, rest), 0, clear, edgeFade);
		}
		drawScrollbar(c);
		drawOver(c);
	}

	private void drawScrollbar(Ctx c) {
		float max = maxScroll();
		if (max <= 0.5f) return;
		boolean over = overBar(c.mouseX(this), c.mouseY(this)) || dragging;
		float t = barHover.update(over ? 1 : 0, c.dt);
		float trackH = h - 4;
		float thumbH = Math.max(14, trackH * h / contentHeight);
		float thumbY = y + 2 + (trackH - thumbH) * (scroll / max);
		float bw = Tokens.SCROLLBAR_W + t;
		Paint.pill(c.g, x + w - bw - 2, thumbY, bw, thumbH, Theme.mix(Tokens.SCROLLBAR, Tokens.SCROLLBAR_HOVER, t));
	}

	private boolean overBar(float mx, float my) {
		return maxScroll() > 0.5f && mx >= x + w - 8 && mx < x + w && my >= y && my < y + h;
	}

	@Override
	public Node pick(float lx, float ly) {
		if (!visible || !hit(lx, ly)) return null;
		if (overBar(lx, ly)) return this;
		return super.pick(lx, ly);
	}

	@Override
	public boolean interactive() {
		return true;
	}

	@Override
	public CursorType cursor() {
		return CursorTypes.ARROW;
	}

	@Override
	public boolean mouseDown(float lx, float ly, int button) {
		// lx/ly arrive in this node's own layout space (its parents' offsets applied, not its own).
		if (button != 0 || !overBar(lx, ly)) return false;
		float max = maxScroll();
		float trackH = h - 4;
		float thumbH = Math.max(14, trackH * h / contentHeight);
		float thumbY = y + 2 + (trackH - thumbH) * (scroll / max);
		dragGrab = ly >= thumbY && ly <= thumbY + thumbH ? ly - thumbY : thumbH / 2;
		dragging = true;
		mouseDrag(lx, ly, button, 0, 0);
		return true;
	}

	@Override
	public void mouseDrag(float lx, float ly, int button, double dx, double dy) {
		if (!dragging) return;
		float trackH = h - 4;
		float thumbH = Math.max(14, trackH * h / contentHeight);
		float f = (ly - dragGrab - y - 2) / Math.max(1, trackH - thumbH);
		scrollTo(f * maxScroll(), true);
	}

	@Override
	public void mouseUp(float lx, float ly, int button, boolean inside) {
		dragging = false;
	}

	@Override
	public boolean scroll(float lx, float ly, double sx, double sy) {
		if (maxScroll() <= 0 || !hit(lx, ly)) return false;
		target = clamp(target - (float) sy * step);
		return true;
	}
}
