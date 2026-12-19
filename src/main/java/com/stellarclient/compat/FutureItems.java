package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

// Items and enchantments newer than 1.21.5 that the practice code names directly (spears and Lunge from 1.21.11,
// copper tools and armor from 1.21.9). Looked up by id, so they are air here (an empty slot) and the Lunge key
// finds no enchantment; the practice code skips both. The Combat Hub's chests come from its data and
// practice.hub.HubVersions, not from these.
public final class FutureItems {
	private FutureItems() {
	}

	public static final Item WOODEN_SPEAR = item("wooden_spear");
	public static final Item STONE_SPEAR = item("stone_spear");
	public static final Item COPPER_SPEAR = item("copper_spear");
	public static final Item GOLDEN_SPEAR = item("golden_spear");
	public static final Item IRON_SPEAR = item("iron_spear");
	public static final Item DIAMOND_SPEAR = item("diamond_spear");
	public static final Item NETHERITE_SPEAR = item("netherite_spear");
	public static final Item COPPER_SWORD = item("copper_sword");
	public static final Item COPPER_AXE = item("copper_axe");
	public static final Item COPPER_PICKAXE = item("copper_pickaxe");
	public static final Item COPPER_SHOVEL = item("copper_shovel");
	public static final Item COPPER_HOE = item("copper_hoe");
	public static final Item COPPER_HELMET = item("copper_helmet");
	public static final Item COPPER_CHESTPLATE = item("copper_chestplate");
	public static final Item COPPER_LEGGINGS = item("copper_leggings");
	public static final Item COPPER_BOOTS = item("copper_boots");
	public static final Item COPPER_NUGGET = item("copper_nugget");
	public static final Item BLUE_EGG = item("blue_egg");
	public static final Item BROWN_EGG = item("brown_egg");

	public static final ResourceKey<Enchantment> LUNGE = ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.withDefaultNamespace("lunge"));

	// 26.x Items.BED.pick(color): one item per colour before
	public static Item bed(net.minecraft.world.item.DyeColor color) {
		return item(color.getName() + "_bed");
	}

	private static Item item(String id) {
		return BuiltInRegistries.ITEM.getOptional(ResourceLocation.withDefaultNamespace(id)).orElse(Items.AIR);
	}
}
*///?}
