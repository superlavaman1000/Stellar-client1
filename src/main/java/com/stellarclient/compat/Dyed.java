package com.stellarclient.compat;

//? if =1.21.2 {
/*import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

// Newer versions group the 16 colours of an item (Items.BED.red(), STAINED_GLASS_PANE.pick(color)); 1.21.2
// has one field per colour. This finds "<color>_<base>" by id.
public final class Dyed {
	private Dyed() {
	}

	public static Item item(String base, DyeColor color) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(color.getName() + "_" + base)).orElse(Items.AIR);
	}

	public static Item item(String base, String color) {
		return item(base, DyeColor.byName(color.replaceAll("([A-Z])", "_$1").toLowerCase(java.util.Locale.ROOT), DyeColor.WHITE));
	}
}
*///?}
