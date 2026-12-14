package com.stellarclient.inventory;

import java.util.List;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

/** Tooltip data for a shulker box: its 27 slots and the box color. */
public record ShulkerPreview(List<ItemStack> items, int color) implements TooltipComponent {
}
