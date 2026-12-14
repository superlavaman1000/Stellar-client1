package dev.stellarclient.modules;

import dev.stellarclient.core.Anchor;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.module.Category;
import dev.stellarclient.module.HudModule;
import dev.stellarclient.module.Size;
import dev.stellarclient.ui.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class FpsModule extends HudModule {
	/** Fixed minimum width so the ping widget beside it doesn't shift as digits change. */
	public static final int MIN_WIDTH = 52;
	private String value = "";

	public FpsModule() {
		super("fps", "FPS", "Frames rendered in the last second.", Category.PVP, "F");
	}

	@Override
	public boolean enabledByDefault() {
		return true;
	}

	@Override
	public WidgetLayout defaultLayout() {
		return new WidgetLayout(Anchor.TOP_LEFT, 8, 8);
	}

	@Override
	public String dataNote() {
		return "Measured locally by the game, updated once per second.";
	}

	@Override
	public Size measure(Minecraft mc, Font font, boolean allowSample) {
		setShowingSample(false);
		value = Integer.toString(mc.getFps());
		return new Size(Math.max(MIN_WIDTH, font.width("FPS " + value) + 6), 13);
	}

	@Override
	public void render(GuiGraphics g, Minecraft mc, Font font, Size size) {
		background(g, size.w(), size.h());
		text(g, font, "FPS", 3, 3, Theme.TEXT_2);
		text(g, font, value, 3 + font.width("FPS "), 3, Theme.TEXT);
	}
}
