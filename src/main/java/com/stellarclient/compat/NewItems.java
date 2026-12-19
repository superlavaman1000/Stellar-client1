package com.stellarclient.compat;

//? if =1.21.2 {
/*import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

// Items and enchantments the kit code names that 1.21.2 doesn't have (spears and Lunge are 1.21.11, copper
// gear 1.21.9, blue and brown eggs 1.21.5, resin 1.21.4). Each is looked up by id and is AIR when missing, so a
// kit list just gets an empty slot; an enchantment that isn't registered is skipped by the kit code.
// Only names 1.21.2 lacks may be here: the kit files import both this and Items with "*".
public final class NewItems {
	public static final Item WOODEN_SPEAR = item("wooden_spear");
	public static final Item STONE_SPEAR = item("stone_spear");
	public static final Item COPPER_SPEAR = item("copper_spear");
	public static final Item GOLDEN_SPEAR = item("golden_spear");
	public static final Item IRON_SPEAR = item("iron_spear");
	public static final Item DIAMOND_SPEAR = item("diamond_spear");
	public static final Item NETHERITE_SPEAR = item("netherite_spear");
	public static final Item COPPER_SWORD = item("copper_sword");
	public static final Item COPPER_AXE = item("copper_axe");
	public static final Item COPPER_HELMET = item("copper_helmet");
	public static final Item COPPER_CHESTPLATE = item("copper_chestplate");
	public static final Item COPPER_LEGGINGS = item("copper_leggings");
	public static final Item COPPER_BOOTS = item("copper_boots");
	public static final Item BLUE_EGG = item("blue_egg");
	public static final Item BROWN_EGG = item("brown_egg");
	public static final Item RESIN_BRICK = item("resin_brick");
	public static final ResourceKey<Enchantment> LUNGE = ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace("lunge"));

	private NewItems() {
	}

	private static Item item(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(id)).orElse(Items.AIR);
	}
}
*///?}
