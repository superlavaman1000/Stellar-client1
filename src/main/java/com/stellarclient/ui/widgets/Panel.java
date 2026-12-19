package com.stellarclient.ui.widgets;

import com.stellarclient.ui.Backdrop;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.core.Ctx;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.render.Paint;
import net.minecraft.client.Minecraft;

/**
 * A plain container box. Styles:
 * <ul>
 * <li>{@link Style#PANEL}: Feather's main panel, #0E1114 at ~92% with a soft shadow.</li>
 * <li>{@link Style#GLASS}: frosted glass: on the title backdrop it shows the pre-blurred image behind
 * it; in a world (already blurred by the screen) it is the normal panel colour.</li>
 * <li>{@link Style#CARD}: opaque surface with the card outline.</li>
 * <li>{@link Style#NONE}: draws nothing (a layout group).</li>
 * </ul>
 */
public class Panel extends Node {
	public enum Style { PANEL, GLASS, CARD, NONE }

	public Style style;
	/** Corner radius; negative (the default) follows {@link Tokens#R_PANEL}. */
	public float radius = -1;
	public boolean shadow = true;
	/**
	 * Fully opaque fill in a world: for panels over content the screen draws itself (a map, a preview),
	 * which the menu blur doesn't soften, so it would show through the usual ~92% panel.
	 */
	public boolean opaque;

	public Panel(Style style) {
		this.style = style;
	}

	@Override
	protected void draw(Ctx c) {
		float radius = this.radius < 0 ? Tokens.R_PANEL : this.radius;
		switch (style) {
			case PANEL -> {
				if (shadow) Paint.shadow(c.g, x, y, w, h, radius, 14, 4, Tokens.SHADOW);
				Paint.rect(c.g, x, y, w, h, radius, fill());
			}
			case GLASS -> {
				if (shadow) Paint.shadow(c.g, x, y, w, h, radius, 14, 4, Tokens.SHADOW);
				if (Minecraft.getInstance().level != null) {
					Paint.rect(c.g, x, y, w, h, radius, fill());
					Paint.outline(c.g, x, y, w, h, radius, 1, Tokens.HAIRLINE);
				} else {
					Backdrop.shared().glass(c.g, x, y, w, h, radius);
				}
			}
			case CARD -> {
				Paint.rect(c.g, x, y, w, h, radius, Tokens.SURFACE);
				Paint.outline(c.g, x, y, w, h, radius, 1, Tokens.CARD_OUTLINE);
			}
			default -> {
			}
		}
	}

	private int fill() {
		return opaque ? Tokens.PANEL | 0xFF000000 : Tokens.PANEL;
	}
}
