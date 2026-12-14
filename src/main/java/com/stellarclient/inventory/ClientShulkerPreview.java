package com.stellarclient.inventory;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

/** Draws a shulker box's contents as a 9 by 3 grid inside its tooltip. */
public class ClientShulkerPreview implements ClientTooltipComponent {
	private static final int SLOT = 18;
	private static final int COLUMNS = 9;

	private final ShulkerPreview data;

	public ClientShulkerPreview(ShulkerPreview data) {
		this.data = data;
	}

	private int rows() {
		return Math.max(1, (data.items().size() + COLUMNS - 1) / COLUMNS);
	}

	@Override
	public int getHeight(Font font) {
		return rows() * SLOT + 6;
	}

	@Override
	public int getWidth(Font font) {
		return COLUMNS * SLOT + 2;
	}

	@Override
	public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
		int tint = data.color();
		int rows = rows();
		int gw = COLUMNS * SLOT + 2, gh = rows * SLOT + 2;
		g.fill(x, y + 2, x + gw, y + 2 + gh, 0xC0000000 | (tint & 0xFFFFFF) >> 2 & 0x3F3F3F);
		g.outline(x, y + 2, gw, gh, 0xFF000000 | tint);
		for (int i = 0; i < rows * COLUMNS; i++) {
			int sx = x + 1 + (i % COLUMNS) * SLOT, sy = y + 3 + (i / COLUMNS) * SLOT;
			g.fill(sx + 1, sy + 1, sx + SLOT - 1, sy + SLOT - 1, 0x40FFFFFF);
			if (i >= data.items().size()) continue;
			ItemStack stack = data.items().get(i);
			if (stack.isEmpty()) continue;
			g.item(stack, sx + 1, sy + 1);
			g.itemDecorations(font, stack, sx + 1, sy + 1);
		}
	}
}
