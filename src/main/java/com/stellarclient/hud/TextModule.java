package com.stellarclient.hud;

import com.stellarclient.module.Category;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** A HUD element that is a single line of text in an accent panel, e.g. "142 FPS". */
public abstract class TextModule extends HudModule {
	private static final int PAD_X = 5;
	private static final int PAD_Y = 3;

	protected TextModule(String id, String name, String description, int x, int y) {
		super(id, name, description, x, y, false, false);
	}

	protected TextModule(String id, String name, String description, Category category, int x, int y, boolean right) {
		super(id, name, description, category, false, x, y, right, false);
	}

	/** The highlighted value, e.g. "142". */
	protected abstract String value(Minecraft mc);

	/** The label after the value, drawn in the accent color, e.g. "FPS". */
	protected abstract String label(Minecraft mc);

	/** The strings of the drawing going on, asked once; null outside of one. */
	private String value, label;
	/** The last strings measured, and how wide the whole line and the value with its space are. */
	private String measuredValue, measuredLabel;
	private int measuredFonts;
	private int lineWidth, valueWidth;

	@Override
	protected void forget() {
		value = null;
		label = null;
	}

	/** Asks for the value and label (once per drawing) and measures them when they changed. */
	private void build(Minecraft mc) {
		if (value == null || !holding()) {
			value = value(mc);
			if (value == null) value = "";
			label = label(mc);
		}
		if (value.equals(measuredValue) && label.equals(measuredLabel) && measuredFonts == HudText.generation()) return;
		measuredValue = value;
		measuredLabel = label;
		measuredFonts = HudText.generation();
		lineWidth = mc.font.width(label.isEmpty() ? value : value + " " + label);
		valueWidth = mc.font.width(value + " ");
	}

	@Override
	public int width(Minecraft mc) {
		build(mc);
		return lineWidth + (PAD_X + extraPadding()) * 2;
	}

	@Override
	public int height(Minecraft mc) {
		return mc.font.lineHeight + (PAD_Y + extraPadding()) * 2 - 1;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		build(mc);
		accentPanel(g, left, top, unscaledWidth(mc), unscaledHeight(mc));
		int px = PAD_X + extraPadding();
		int py = PAD_Y + extraPadding();
		HudText.draw(g, mc.font, value, left + px, top + py, text(), true);
		if (!label.isEmpty()) HudText.draw(g, mc.font, label, left + px + valueWidth, top + py, accent(), true);
	}
}
