package com.stellarclient.inventory;

import com.stellarclient.hud.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

/** Draws a shulker box's contents inside its tooltip: a small 9 by 3 container in the box's colour. */
public class ClientShulkerPreview implements ClientTooltipComponent {
	private static final int SLOT = 18;
	private static final int COLUMNS = 9;
	/** Border plus padding around the slots. */
	private static final int PAD = 3;
	/** Space above and below the panel, between it and the tooltip's text lines. */
	private static final int MARGIN = 2;

	private final ShulkerPreview data;
	private final int panel, border, slot, slotEdge;

	public ClientShulkerPreview(ShulkerPreview data) {
		this.data = data;
		// Lift very dark boxes (black, grey) a little so the panel still reads against the tooltip.
		int tint = Theme.mix(0xFF000000 | data.color(), 0xFF6E6E78, 0.2f);
		this.panel = Theme.withAlpha(Theme.mix(tint, 0xFF000000, 0.45f), 0xF2);
		this.border = Theme.mix(tint, 0xFFFFFFFF, 0.25f);
		this.slot = Theme.withAlpha(Theme.mix(tint, 0xFF000000, 0.72f), 0xF2);
		this.slotEdge = Theme.withAlpha(Theme.mix(tint, 0xFFFFFFFF, 0.1f), 0x50);
	}

	private int rows() {
		return Math.max(1, (data.items().size() + COLUMNS - 1) / COLUMNS);
	}

	//? if <1.21.2 {
	/*@Override
	public int getHeight() {
		return getHeight(null);
	}

	@Override
	public void renderImage(Font font, int x, int y, net.minecraft.client.gui.GuiGraphics raw) {
		extractImage(font, x, y, 0, 0, GuiGraphicsExtractor.of(raw));
	}
	*///?}

	//? if >=1.21.2
	@Override
	public int getHeight(Font font) {
		return rows() * SLOT + 2 * PAD + 2 * MARGIN;
	}

	@Override
	public int getWidth(Font font) {
		return COLUMNS * SLOT + 2 * PAD;
	}

	//? if >=1.21.2
	@Override
	public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
		int rows = rows();
		int top = y + MARGIN;
		int gw = COLUMNS * SLOT + 2 * PAD, gh = rows * SLOT + 2 * PAD;
		g.fill(x, top, x + gw, top + gh, panel);
		g.outline(x, top, gw, gh, border);
		for (int i = 0; i < rows * COLUMNS; i++) {
			int sx = x + PAD + (i % COLUMNS) * SLOT, sy = top + PAD + (i / COLUMNS) * SLOT;
			// An inset slot: dark well with a faint lower-right edge, like a container slot.
			g.fill(sx, sy, sx + SLOT - 1, sy + SLOT - 1, slot);
			g.fill(sx + 1, sy + SLOT - 1, sx + SLOT, sy + SLOT, slotEdge);
			g.fill(sx + SLOT - 1, sy + 1, sx + SLOT, sy + SLOT - 1, slotEdge);
			if (i >= data.items().size()) continue;
			ItemStack stack = data.items().get(i);
			if (stack.isEmpty()) continue;
			g.item(stack, sx + 1, sy + 1);
			g.itemDecorations(font, stack, sx + 1, sy + 1);
		}
	}
}
