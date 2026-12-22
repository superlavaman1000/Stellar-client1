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

	private String line(Minecraft mc) {
		String label = label(mc);
		return label.isEmpty() ? value(mc) : value(mc) + " " + label;
	}

	/** The last texts measured and their widths: most frames show the same ones. Asked again now and then (a new font). */
	private String measuredLine = "";
	private String measuredValue = "";
	private int lineWidth;
	private int valueWidth;
	private long measuredAt;

	private int lineWidth(Minecraft mc, String line) {
		long now = System.nanoTime();
		if (!line.equals(measuredLine) || now - measuredAt > 500_000_000L) {
			measuredLine = line;
			lineWidth = mc.font.width(line);
			measuredValue = "";
			measuredAt = now;
		}
		return lineWidth;
	}

	@Override
	public int width(Minecraft mc) {
		return lineWidth(mc, line(mc)) + (PAD_X + extraPadding()) * 2;
	}

	@Override
	public int height(Minecraft mc) {
		return mc.font.lineHeight + (PAD_Y + extraPadding()) * 2 - 1;
	}

	@Override
	public void render(GuiGraphicsExtractor g, Minecraft mc, int left, int top) {
		String value = value(mc);
		String label = label(mc);
		int w = lineWidth(mc, label.isEmpty() ? value : value + " " + label) + (PAD_X + extraPadding()) * 2;
		if (!value.equals(measuredValue)) {
			measuredValue = value;
			valueWidth = mc.font.width(value + " ");
		}
		accentPanel(g, left, top, w, height(mc));
		int px = PAD_X + extraPadding();
		int py = PAD_Y + extraPadding();
		g.text(mc.font, value, left + px, top + py, text(), true);
		if (!label.isEmpty()) g.text(mc.font, label, left + px + valueWidth, top + py, accent(), true);
	}
}
