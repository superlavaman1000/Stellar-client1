package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

// Items and enchantments the practice code names that Minecraft 1.21 doesn't have. The build adds a static
// import of this class next to Items.* and Enchantments.*. Items newer than 1.21 are AIR here (an empty stack:
// the slot stays empty, like the hub data's version filter leaves it). Colored item families (26.3's BED.red())
// look the item up by its 1.21 name.
public final class LaterItems {
	private LaterItems() {
	}

	// 1.21.11: spears. 1.21.9: copper tools and armor. 1.21.5: blue and brown eggs. 1.21.4: resin.
	public static final Item WOODEN_SPEAR = Items.AIR, STONE_SPEAR = Items.AIR, COPPER_SPEAR = Items.AIR, GOLDEN_SPEAR = Items.AIR,
		IRON_SPEAR = Items.AIR, DIAMOND_SPEAR = Items.AIR, NETHERITE_SPEAR = Items.AIR;
	public static final Item COPPER_SWORD = Items.AIR, COPPER_AXE = Items.AIR, COPPER_HELMET = Items.AIR, COPPER_CHESTPLATE = Items.AIR,
		COPPER_LEGGINGS = Items.AIR, COPPER_BOOTS = Items.AIR;
	public static final Item BLUE_EGG = Items.AIR, BROWN_EGG = Items.AIR, RESIN_BRICK = Items.AIR;
	// 1.21.11: Lunge. Not in 1.21's registry: code that enchants with it checks for that first.
	public static final ResourceKey<Enchantment> LUNGE = ResourceKey.create(Registries.ENCHANTMENT, ResourceLocation.withDefaultNamespace("lunge"));

	public static final Colored BED = new Colored("bed");
	public static final Colored STAINED_GLASS_PANE = new Colored("stained_glass_pane");
	public static final Colored DYED_SHULKER_BOX = new Colored("shulker_box");

	// A colored item family: red() is minecraft:red_bed for BED.
	public static final class Colored {
		private final String suffix;

		Colored(String suffix) {
			this.suffix = suffix;
		}

		public Item pick(DyeColor color) {
			return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(color.getName() + "_" + suffix));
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
