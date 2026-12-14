package com.stellarclient.hud;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * One piece of the Stellar HUD (FPS, CPS, keystrokes, ...).
 *
 * Positions are in GUI pixels. A negative x is measured from the right edge of the screen
 * and a negative y from the bottom edge, so elements stay anchored when the window resizes.
 */
public abstract class HudModule {
	private final String id;
	private final String name;
	public boolean enabled = true;
	public int x;
	public int y;

	protected HudModule(String id, String name, int defaultX, int defaultY) {
		this.id = id;
		this.name = name;
		this.x = defaultX;
		this.y = defaultY;
	}

	public String id() {
		return id;
	}

	public String name() {
		return name;
	}

	/** Width of the element this frame, used to anchor it to the right edge. */
	public abstract int width(Minecraft mc);

	/** Height of the element this frame, used to anchor it to the bottom edge. */
	public abstract int height(Minecraft mc);

	/** Whether there is anything to draw right now (e.g. no armor means no armor panel). */
	public boolean shouldRender(Minecraft mc) {
		return true;
	}

	/** Draws the element with its top-left corner at (left, top). */
	public abstract void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top);

	/** Resolves the configured position into a top-left screen coordinate and draws. */
	public final void draw(GuiGraphicsExtractor g, Minecraft mc) {
		int left = x >= 0 ? x : g.guiWidth() + x - width(mc);
		int top = y >= 0 ? y : g.guiHeight() + y - height(mc);
		render(g, mc, left, top);
	}
}
