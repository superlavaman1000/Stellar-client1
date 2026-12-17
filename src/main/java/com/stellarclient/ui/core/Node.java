package com.stellarclient.ui.core;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.anim.Spring;
import com.stellarclient.ui.anim.Tween;
import com.stellarclient.ui.render.Paint;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;

/**
 * Base of every retained UI component. A node has a box ({@link #x}, {@link #y}, {@link #w}, {@link #h} in
 * GUI px, set by its parent's layout or {@link #bounds}), children, and its own animation state.
 *
 * <p>Lifecycle: build the tree once (screen constructor), lay it out in {@code UiScreen.layout()} (called
 * on open and on every resize), and the root draws it every frame. Subclasses override {@link #draw}
 * (and {@link #drawOver} for things above the children) and the input methods they need.
 *
 * <p>State the root keeps up to date: {@link #hovered} (the mouse is over this node or a descendant),
 * {@link #hot} (this exact node is under the mouse), {@link #pressed}, {@link #focused}. The springs
 * {@link #hoverAmount()} / {@link #pressAmount()} give smooth 0..1 values for colours and lifts.
 */
public class Node {
	public float x;
	public float y;
	public float w;
	public float h;
	public boolean visible = true;
	public boolean enabled = true;
	/** Static opacity of this node and its children (0..1). */
	public float opacity = 1f;
	/** Visual offset that doesn't affect layout or hit testing (slides, lifts). */
	public float offsetX;
	public float offsetY;

	protected boolean hovered;
	protected boolean hot;
	protected boolean pressed;
	protected boolean focused;
	protected String tooltip;

	Node parent;
	final List<Node> children = new ArrayList<>();
	UiRoot root;

	private final Spring hoverSpring = Spring.hover();
	private final Spring pressSpring = Spring.hover();
	private float hoverAmount;
	private float pressAmount;
	private Tween enter;

	// ------------------------------------------------------------------ tree

	public <T extends Node> T add(T child) {
		if (child.parent != null) child.parent.children.remove(child);
		child.parent = this;
		children.add(child);
		return child;
	}

	public void remove(Node child) {
		if (children.remove(child)) child.parent = null;
	}

	public void clearChildren() {
		for (Node c : children) c.parent = null;
		children.clear();
	}

	public List<Node> children() {
		return Collections.unmodifiableList(children);
	}

	public Node parent() {
		return parent;
	}

	/** The root this node is attached to, or null while detached. */
	public UiRoot root() {
		Node n = this;
		while (n.parent != null) n = n.parent;
		return n.root;
	}

	// ------------------------------------------------------------------ layout

	/** Places the node and lays out its children. Returns this for chaining. */
	public Node bounds(float x, float y, float w, float h) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		layout();
		return this;
	}

	/** Moves the node (and its children, by re-running layout) without changing its size. */
	public Node moveTo(float x, float y) {
		return bounds(x, y, w, h);
	}

	/** Sets the size the node would like; parents' layout helpers read {@link #prefWidth}/{@link #prefHeight}. */
	public Node size(float w, float h) {
		this.w = w;
		this.h = h;
		return this;
	}

	public float prefWidth() {
		return w;
	}

	public float prefHeight() {
		return h;
	}

	/** Positions the children inside this node's box. Called by {@link #bounds}. */
	protected void layout() {
	}

	public float right() {
		return x + w;
	}

	public float bottom() {
		return y + h;
	}

	// ------------------------------------------------------------------ drawing

	/** Draws this node and its children. Called by the parent (or root) every frame. */
	public void render(Ctx c) {
		if (!visible) return;
		hoverAmount = hoverSpring.update(hovered && enabled ? 1f : 0f, c.dt);
		pressAmount = pressSpring.update(pressed && enabled ? 1f : 0f, c.dt);
		float a = opacity;
		float dy = offsetY;
		if (enter != null) {
			float t = enter.update(c.dt);
			a *= t;
			dy += (1f - t) * Tokens.RISE;
			if (enter.done()) enter = null;
		}
		if (a <= 0.003f) return;
		boolean fade = a < 1f;
		boolean move = offsetX != 0 || dy != 0;
		if (fade) Paint.pushAlpha(a);
		if (move) {
			c.g.pose().pushMatrix();
			c.g.pose().translate(offsetX, dy);
		}
		draw(c);
		renderChildren(c);
		drawOver(c);
		if (move) c.g.pose().popMatrix();
		if (fade) Paint.popAlpha();
	}

	/** Draws this node's own look (below its children). */
	protected void draw(Ctx c) {
	}

	/** Draws above the children (badges, focus rings). */
	protected void drawOver(Ctx c) {
	}

	protected void renderChildren(Ctx c) {
		for (int i = 0; i < children.size(); i++) children.get(i).render(c);
	}

	/** 0..1, eased: how hovered the node is (follows {@link #hovered}, ~120 ms). */
	public float hoverAmount() {
		return hoverAmount;
	}

	/** 0..1, eased: how pressed the node is. */
	public float pressAmount() {
		return pressAmount;
	}

	/**
	 * Fades the node in and lifts it {@link Tokens#RISE} px into place after {@code delayMs}: use for open
	 * animations and staggered lists ({@code card.enter(i * Tokens.STAGGER_MS)}, capped by the caller).
	 */
	public Node enter(float delayMs) {
		enter = new Tween(0).from(0, 1, Tokens.OPEN_MS, Ease.OUT_CUBIC).delay(delayMs);
		return this;
	}

	// ------------------------------------------------------------------ hit testing and input

	/**
	 * True for nodes that take the mouse themselves (buttons, cards, fields). Plain containers return
	 * false so the mouse passes through them.
	 */
	public boolean interactive() {
		return false;
	}

	/** Keyboard focus (Tab) can land here. */
	public boolean focusable() {
		return false;
	}

	/** The cursor shown while the mouse is over this node. */
	public CursorType cursor() {
		return CursorTypes.POINTING_HAND;
	}

	/** Point (in this node's layout space) inside the node's box. */
	public boolean hit(float lx, float ly) {
		return lx >= x && ly >= y && lx < x + w && ly < y + h;
	}

	/** Top-most interactive node under the point, or null. Point is in this node's layout space. */
	public Node pick(float lx, float ly) {
		if (!visible) return null;
		float cx = lx + childOffsetX();
		float cy = ly + childOffsetY();
		if (clipsChildren() && !hit(lx, ly)) return null;
		for (int i = children.size() - 1; i >= 0; i--) {
			Node r = children.get(i).pick(cx, cy);
			if (r != null) return r;
		}
		return interactive() && enabled && hit(lx, ly) ? this : null;
	}

	/** Scrolling containers shift their children's layout space by this much (see {@link ScrollPanel}). */
	protected float childOffsetX() {
		return 0;
	}

	protected float childOffsetY() {
		return 0;
	}

	/** True when children outside this node's box can't be hit (scroll areas). */
	protected boolean clipsChildren() {
		return false;
	}

	/** False for a child this node hides for now (a folded section's rows): Tab skips it and its children. */
	protected boolean showsChild(Node child) {
		return true;
	}

	/** Total scroll offset of the ancestors: add to a screen-space point to get this node's layout space. */
	public float scrollOffsetX() {
		float s = 0;
		for (Node p = parent; p != null; p = p.parent) s += p.childOffsetX();
		return s;
	}

	public float scrollOffsetY() {
		float s = 0;
		for (Node p = parent; p != null; p = p.parent) s += p.childOffsetY();
		return s;
	}

	/** Mouse pressed on this node (layout space). Return true to take it (and receive drag/up). */
	public boolean mouseDown(float lx, float ly, int button) {
		return false;
	}

	public void mouseDrag(float lx, float ly, int button, double dx, double dy) {
	}

	/** Mouse released after a press this node took; {@code inside} is true when it was let go over the node. */
	public void mouseUp(float lx, float ly, int button, boolean inside) {
	}

	public boolean scroll(float lx, float ly, double sx, double sy) {
		return false;
	}

	/** Key pressed while this node has focus. */
	public boolean keyDown(KeyEvent e) {
		return false;
	}

	public boolean charTyped(CharacterEvent e) {
		return false;
	}

	/** Enter or Space while focused (keyboard "click"). */
	public void activate() {
	}

	/** Called when focus arrives or leaves. */
	protected void focusChanged(boolean focused) {
	}

	public boolean isHovered() {
		return hovered;
	}

	public boolean isFocused() {
		return focused;
	}

	public boolean isPressed() {
		return pressed;
	}

	/** Text shown in a tooltip after the mouse rests on this node. */
	public Node tooltip(String text) {
		this.tooltip = text;
		return this;
	}

	public String tooltip() {
		return tooltip;
	}

	/** Keyboard focus ring (only after keyboard navigation, like browsers' :focus-visible). */
	protected boolean showFocusRing() {
		UiRoot r = root();
		return focused && r != null && r.keyboardNav;
	}
}
