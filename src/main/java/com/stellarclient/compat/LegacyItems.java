package com.stellarclient.compat;

// Items and enchantments the Combat Hub's kit code names that Minecraft 1.21.6 to 1.21.8 doesn't have, by id.
// A missing item is AIR (an empty stack) and a missing enchantment is skipped, so kits keep everything else
// (practice/hub/HubVersions and OrbitHubFilter decide what a kit that lost its main item shows).
// The kit files import these statically on those versions only.
//? if =1.21.6 {
/*import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;

public final class LegacyItems {
	private LegacyItems() {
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
	public static final Item COPPER_HELMET = item("copper_helmet");
	public static final Item COPPER_CHESTPLATE = item("copper_chestplate");
	public static final Item COPPER_LEGGINGS = item("copper_leggings");
	public static final Item COPPER_BOOTS = item("copper_boots");
	public static final ResourceKey<Enchantment> LUNGE = ResourceKey.create(Registries.ENCHANTMENT, Identifier.withDefaultNamespace("lunge"));

	// The coloured item sets of 26.x (Items.BED.red() is red_bed).
	public static final Colored BED = new Colored("bed");
	public static final Colored DYED_SHULKER_BOX = new Colored("shulker_box");
	public static final Colored STAINED_GLASS_PANE = new Colored("stained_glass_pane");

	static Item item(String id) {
		return BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(id)).orElse(net.minecraft.world.item.Items.AIR);
	}

	public static final class Colored {
		private final String suffix;

		Colored(String suffix) {
			this.suffix = suffix;
		}

		public Item pick(DyeColor color) {
			return item(color.getName() + "_" + suffix);
		}

		public Item white() { return pick(DyeColor.WHITE); }
		public Item orange() { return pick(DyeColor.ORANGE); }
		public Item magenta() { return pick(DyeColor.MAGENTA); }
		public Item lightBlue() { return pick(DyeColor.LIGHT_BLUE); }
		public Item yellow() { return pick(DyeColor.YELLOW); }
		public Item lime() { return pick(DyeColor.LIME); }
		public Item pink() { return pick(DyeColor.PINK); }
		public Item gray() { return pick(DyeColor.GRAY); }
		public Item lightGray() { return pick(DyeColor.LIGHT_GRAY); }
		public Item cyan() { return pick(DyeColor.CYAN); }
		public Item purple() { return pick(DyeColor.PURPLE); }
		public Item blue() { return pick(DyeColor.BLUE); }
		public Item brown() { return pick(DyeColor.BROWN); }
		public Item green() { return pick(DyeColor.GREEN); }
		public Item red() { return pick(DyeColor.RED); }
		public Item black() { return pick(DyeColor.BLACK); }
	}
}
*///?}
