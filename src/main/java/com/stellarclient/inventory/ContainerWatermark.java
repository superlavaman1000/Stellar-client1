package com.stellarclient.inventory;

import com.stellarclient.gui.title.LogoLockup;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.render.Paint;
import com.stellarclient.ui.text.Text;
import com.stellarclient.ui.text.TextRole;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;

/** A "Stellar Client" mark centred at the bottom of the screen in every container: inventory, chests, crafting tables. */
public final class ContainerWatermark {
	private static final String LABEL = "Stellar Client";
	private static final float MARK = 10;
	private static final float GAP = 4;
	/** The least space between the panel's bottom edge and the mark. */
	private static final int MARGIN = 4;
	/** The creative screen's bottom row of tabs hangs this far below its panel. */
	private static final int CREATIVE_TABS = 28;
	/** Space between the mark and the bottom of the screen. */
	private static final int BOTTOM = 5;
	private static final int MARK_TINT = 0xD9FFFFFF;
	private static final int TEXT_COLOR = 0xB3FFFFFF;

	private ContainerWatermark() {
	}

	/** The mark's top edge for this screen, or -1 when it's off or there's no room below the panel. */
	public static int top(AbstractContainerScreen<?> screen, int topPos, int imageHeight) {
		if (!Modules.INVENTORY.enabled || !Modules.INVENTORY.watermark.get()) return -1;
		int y = topPos + imageHeight + MARGIN;
		if (screen instanceof CreativeModeInventoryScreen) y += CREATIVE_TABS;
		// Hide it rather than squeeze it against the window edge.
		return y + MARK + 2 <= screen.height ? y : -1;
	}

	/** Draws the mark at the bottom of the screen for a container whose panel is at (left, top) and imageWidth by imageHeight. */
	public static void render(AbstractContainerScreen<?> screen, GuiGraphicsExtractor g, int left, int top, int imageWidth, int imageHeight) {
		int y = top(screen, top, imageHeight);
		if (y < 0) return;
		float width = MARK + GAP + Text.width(TextRole.CAPTION, LABEL);
		if (width > imageWidth) return;
		float x = Math.round(left + (imageWidth - width) / 2f);
		Paint.image(g, LogoLockup.MARK, x, y, MARK, MARK, 0, 0, 0, 1, 1, MARK_TINT);
		Text.drawMid(g, TextRole.BODY, LABEL, x + MARK + GAP, y + MARK / 2f, TEXT_COLOR);
	}
}
