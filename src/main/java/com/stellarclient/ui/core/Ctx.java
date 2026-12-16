package com.stellarclient.ui.core;

import com.mojang.blaze3d.platform.cursor.CursorType;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * What a component gets while drawing one frame: the graphics, the mouse (screen space), the frame time
 * and the root it belongs to. Made once per screen and refreshed every frame (no per-frame allocation).
 */
public final class Ctx {
	public GuiGraphicsExtractor g;
	/** Mouse position in screen GUI px. Inside a {@link ScrollPanel}, use {@link #mouseX(Node)}/{@link #mouseY(Node)}. */
	public float mx;
	public float my;
	/** Seconds since the previous frame (0..0.1). */
	public float dt;
	/** Seconds since the screen opened. */
	public float time;
	public int width;
	public int height;
	public UiRoot root;

	void begin(GuiGraphicsExtractor g, float mx, float my, float dt, float time, int width, int height) {
		this.g = g;
		this.mx = mx;
		this.my = my;
		this.dt = dt;
		this.time = time;
		this.width = width;
		this.height = height;
	}

	/** Mouse x in the layout space of {@code node} (accounts for scrolling ancestors). */
	public float mouseX(Node node) {
		return mx + node.scrollOffsetX();
	}

	public float mouseY(Node node) {
		return my + node.scrollOffsetY();
	}

	/** Shows a cursor shape (hand over clickables, I-beam over text fields) for this frame. */
	public void cursor(CursorType type) {
		g.requestCursor(type);
	}
}
