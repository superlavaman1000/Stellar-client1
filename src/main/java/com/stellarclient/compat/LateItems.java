//? if <1.21.5 && !=1.21.2 {
/*package com.stellarclient.compat;

import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;

// Items and enchantments newer than 1.21.4 (spears, copper gear, coloured eggs, Lunge), looked up by id:
// air (or a key nothing is registered under) where the version doesn't have them. The hub's chests filter
// them with HubVersions; this only keeps the kit code compiling.
public final class LateItems {
	private LateItems() {
	}

	public static Item item(String name) {
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(name.toLowerCase(Locale.ROOT)));
	}

	// BED.pick(color) (26.x colour sets) as the plain coloured bed item.
	public static Item bed(net.minecraft.world.item.DyeColor color) {
		return BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(color.getName() + "_bed"));
	}

	// Blocks.CONCRETE.pick(color) and the other 26.x colour sets: the "<color>_<name>" block.
	public static net.minecraft.world.level.block.Block dyed(String name, net.minecraft.world.item.DyeColor color) {
		return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(color.getName() + "_" + name));
	}

	public static ResourceKey<Enchantment> enchantment(String name) {
		return ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace(name.toLowerCase(Locale.ROOT)));
	}
}
*///?}
