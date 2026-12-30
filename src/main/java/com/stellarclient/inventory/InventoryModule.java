package com.stellarclient.inventory;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;

/** Inventory tools: durability numbers, shulker box contents and protection against dropping your best gear. */
public class InventoryModule extends Module {
	public final BooleanSetting durability = add(new BooleanSetting("durability", "Durability percentage in tooltips", true));
	public final BooleanSetting shulkerPreview = add(new BooleanSetting("shulker_preview", "Shulker box contents in tooltips (hold Shift to see inside)", true));
	public final BooleanSetting enchantDescriptions = add(new BooleanSetting("enchant_descriptions", "Enchantment descriptions (books, or hold Shift)", true));
	public final BooleanSetting potionDescriptions = add(new BooleanSetting("potion_descriptions", "Potion effect descriptions", true));
	public final BooleanSetting anvilCost = add(new BooleanSetting("anvil_cost", "Extra levels an anvil asks for (after earlier repairs)", true));
	public final BooleanSetting itemInfo = add(new BooleanSetting("item_info", "Item info: id, stack size and food values", false));
	public final BooleanSetting search = add(new BooleanSetting("search", "Inventory search (Ctrl+F in any container)", true));
	public final BooleanSetting dropProtection = add(new BooleanSetting("drop_protection", "Confirm before dropping valuable items", true));
	public final BooleanSetting brewingGuide = add(new BooleanSetting("brewing_guide", "Brewing guide beside brewing stands", true));
	public final BooleanSetting watermark = add(new BooleanSetting("watermark", "Stellar Client mark at the bottom of the screen in inventories, chests and crafting tables", false));

	public InventoryModule() {
		super("inventory_tools", "Inventory Tools",
			"Search (Ctrl+F in any container), durability percentages, shulker box contents, enchantment and potion descriptions, and a second press to drop rare items.", Category.INVENTORY, true);
	}
}
