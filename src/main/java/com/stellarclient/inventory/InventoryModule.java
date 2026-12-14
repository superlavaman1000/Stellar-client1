package com.stellarclient.inventory;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;

/** Inventory tools: durability numbers, shulker box previews and protection against dropping your best gear. */
public class InventoryModule extends Module {
	public final BooleanSetting durability = add(new BooleanSetting("durability", "Durability percentage in tooltips", true));
	public final BooleanSetting shulkerPreview = add(new BooleanSetting("shulker_preview", "Shulker box previews", true));
	public final BooleanSetting enchantDescriptions = add(new BooleanSetting("enchant_descriptions", "Enchantment descriptions (books, or hold Shift)", true));
	public final BooleanSetting potionDescriptions = add(new BooleanSetting("potion_descriptions", "Potion effect descriptions", true));
	public final BooleanSetting itemInfo = add(new BooleanSetting("item_info", "Item info: id, stack size and food values", false));
	public final BooleanSetting dropProtection = add(new BooleanSetting("drop_protection", "Confirm before dropping valuable items", true));

	public InventoryModule() {
		super("inventory_tools", "Inventory Tools",
			"Durability percentages, shulker box previews in tooltips, and a second press to drop enchanted or rare items.", Category.INVENTORY, true);
	}
}
