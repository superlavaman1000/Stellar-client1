package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.entity.*;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;
import static net.minecraft.world.item.DyeColor.*;
//? if =1.21.6
//import static com.stellarclient.compat.LegacyItems.*;

/**
 * The Orbit Hall's nine extra restocking chests (supplies 16-24), on top of the 15 the map always had. Like the
 * others they live in the world as templates: this only fills them for a freshly built hall. Everything that
 * can break is unbreakable, the same as in the first 15 (Protection).
 */
final class OrbitStock {
 private OrbitStock(){}
 static final String[] NAMES={"Swords + axes","Mace variants","Spears","Tridents","Arrows","Throwables","Explosives","Utility blocks","Shields + sets"};
 static final Item[] ICONS={NETHERITE_AXE,HEAVY_CORE,/*? if >=1.21.11 {*/DIAMOND_SPEAR/*?} else {*//*BARRIER*//*?}*/,TRIDENT,TIPPED_ARROW,WIND_CHARGE,TNT,COBWEB,SHIELD};
 /** The template of extra chest i (0-8): 54 slots, both halves. */
 static ItemStack[] chest(ServerLevel w,int i){
  var b=new Box(w);
  switch(i){
   case 0->b.swords();
   case 1->b.maces();
   case 2->b.spears();
   case 3->b.tridents();
   case 4->b.arrows();
   case 5->b.throwables();
   case 6->b.explosives();
   case 7->b.utility();
   default->b.shields();
  }
  for(var s:b.slots)Protection.protect(s);
  return b.slots;
 }
 private static final class Box {
  final ServerLevel w;
  final ItemStack[] slots=new ItemStack[54];
  int at;
  Box(ServerLevel w){this.w=w;Arrays.fill(slots,ItemStack.EMPTY);}
  void put(ItemStack s){if(at<54)slots[at++]=s;}
  void put(Item item,int count){put(Armory.stack(item,count));}
  /** Moves on to the start of row n (0-5). */
  void row(int n){at=9*n;}
  ItemStack ench(Item item,Object... pairs){
   var s=new ItemStack(item);
   //? if <1.21.2
   /*if(s.isEmpty())return s;*/
   var lookup=w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
   for(int j=0;j<pairs.length;j+=2){
    @SuppressWarnings("unchecked") var key=(ResourceKey<Enchantment>)pairs[j];
    int level=(Integer)pairs[j+1];
    lookup.get(key).ifPresent(h->s.enchant(h,level)); // missing in older versions (Lunge): left off
   }
   return s;
  }
  ItemStack potion(Item item,net.minecraft.core.Holder<Potion> p){return PotionContents.createItemStack(item,p);}
  ItemStack arrow(net.minecraft.core.Holder<Potion> p,int count){var s=PotionContents.createItemStack(TIPPED_ARROW,p);s.setCount(count);return s;}
  /** Every sword and axe material, then the enchanted ones. */
  void swords(){
   for(Item s:new Item[]{WOODEN_SWORD,STONE_SWORD,COPPER_SWORD,GOLDEN_SWORD,IRON_SWORD,DIAMOND_SWORD,NETHERITE_SWORD})put(new ItemStack(s));
   row(1);
   for(Item s:new Item[]{WOODEN_AXE,STONE_AXE,COPPER_AXE,GOLDEN_AXE,IRON_AXE,DIAMOND_AXE,NETHERITE_AXE})put(new ItemStack(s));
   row(2);
   for(Item s:new Item[]{DIAMOND_SWORD,NETHERITE_SWORD}){
    put(ench(s,SHARPNESS,5,FIRE_ASPECT,2));put(ench(s,SHARPNESS,5,SWEEPING_EDGE,3));put(ench(s,SHARPNESS,5,KNOCKBACK,1,FIRE_ASPECT,2));
    put(ench(s,SMITE,5));
   }
   put(ench(NETHERITE_SWORD,SHARPNESS,5,KNOCKBACK,2,FIRE_ASPECT,2,SWEEPING_EDGE,3,LOOTING,3,UNBREAKING,3,MENDING,1));
   row(3);
   for(Item s:new Item[]{DIAMOND_AXE,NETHERITE_AXE}){
    put(ench(s,SHARPNESS,1));put(ench(s,SHARPNESS,3));put(ench(s,SHARPNESS,5,EFFICIENCY,5));put(ench(s,SMITE,5));
   }
   put(ench(NETHERITE_AXE,SHARPNESS,5,EFFICIENCY,5,UNBREAKING,3,MENDING,1));
   row(4);
   for(Item s:new Item[]{IRON_SWORD,IRON_AXE,COPPER_SWORD,COPPER_AXE,STONE_SWORD,STONE_AXE}) put(ench(s,SHARPNESS,5));
   put(ench(GOLDEN_SWORD,SHARPNESS,5,KNOCKBACK,2));put(ench(GOLDEN_AXE,SHARPNESS,5));put(ench(WOODEN_SWORD,KNOCKBACK,2));
  }
  /** The mace with every density, breach and wind burst level, and the cores and charges to go with it. */
  void maces(){
   for(int i=1;i<=5;i++)put(ench(MACE,DENSITY,i));
   for(int i=1;i<=4;i++)put(ench(MACE,BREACH,i));
   row(1);
   for(int i=1;i<=3;i++)put(ench(MACE,WIND_BURST,i));
   for(int i=1;i<=3;i++)put(ench(MACE,DENSITY,5,WIND_BURST,i));
   for(int i=1;i<=3;i++)put(ench(MACE,BREACH,4,WIND_BURST,i));
   row(2);
   for(int i=1;i<=5;i++)put(ench(MACE,SMITE,i));
   put(ench(MACE,FIRE_ASPECT,2));put(ench(MACE,DENSITY,5,FIRE_ASPECT,2,WIND_BURST,3));put(ench(MACE,BREACH,4,FIRE_ASPECT,2,WIND_BURST,3));
   put(ench(MACE,DENSITY,5,WIND_BURST,3,UNBREAKING,3,MENDING,1));
   row(3);
   put(new ItemStack(MACE));put(HEAVY_CORE,64);put(BREEZE_ROD,64);put(WIND_CHARGE,64);put(WIND_CHARGE,64);put(WIND_CHARGE,64);
   put(ench(ELYTRA,UNBREAKING,3,MENDING,1));put(Armory.rocket(1,0));put(Armory.rocket(1,0));
  }
  /** Spears of every material, then lunge, sharpness and knockback combinations. */
  void spears(){
   //? if >=1.21.11 {
   for(Item s:new Item[]{WOODEN_SPEAR,STONE_SPEAR,COPPER_SPEAR,GOLDEN_SPEAR,IRON_SPEAR,DIAMOND_SPEAR,NETHERITE_SPEAR})put(new ItemStack(s));
   row(1);
   for(Item s:new Item[]{DIAMOND_SPEAR,NETHERITE_SPEAR}){
    for(int i=1;i<=3;i++)put(ench(s,LUNGE,i));
    put(ench(s,SHARPNESS,5));
   }
   put(ench(NETHERITE_SPEAR,KNOCKBACK,2));
   row(2);
   for(Item s:new Item[]{DIAMOND_SPEAR,NETHERITE_SPEAR}){
    put(ench(s,SHARPNESS,5,LUNGE,3));put(ench(s,SHARPNESS,5,KNOCKBACK,2));put(ench(s,LUNGE,3,KNOCKBACK,2));put(ench(s,SHARPNESS,5,FIRE_ASPECT,2));
   }
   put(ench(NETHERITE_SPEAR,SHARPNESS,5,KNOCKBACK,2,LUNGE,3,FIRE_ASPECT,2,UNBREAKING,3,MENDING,1));
   row(3);
   for(Item s:new Item[]{IRON_SPEAR,COPPER_SPEAR,GOLDEN_SPEAR,STONE_SPEAR})put(ench(s,LUNGE,3));
   for(Item s:new Item[]{IRON_SPEAR,COPPER_SPEAR,GOLDEN_SPEAR,STONE_SPEAR,WOODEN_SPEAR})put(ench(s,SHARPNESS,5));
   //?}
   // No spears before 1.21.11: the chest stays empty (OrbitHubFilter marks its sign).
  }
  /** Tridents: loyalty, riptide, channeling and impaling, alone and together. */
  void tridents(){
   put(new ItemStack(TRIDENT));
   for(int i=1;i<=3;i++)put(ench(TRIDENT,LOYALTY,i));
   for(int i=1;i<=3;i++)put(ench(TRIDENT,RIPTIDE,i));
   put(ench(TRIDENT,CHANNELING,1));put(ench(TRIDENT,LOYALTY,3,CHANNELING,1));
   row(1);
   for(int i=1;i<=5;i++)put(ench(TRIDENT,IMPALING,i));
   put(ench(TRIDENT,LOYALTY,3,IMPALING,5));put(ench(TRIDENT,RIPTIDE,3,IMPALING,5));put(ench(TRIDENT,LOYALTY,3,CHANNELING,1,IMPALING,5));
   put(ench(TRIDENT,LOYALTY,3,CHANNELING,1,IMPALING,5,UNBREAKING,3,MENDING,1));
   row(2);
   put(WATER_BUCKET,1);put(WATER_BUCKET,1);put(ench(TURTLE_HELMET,RESPIRATION,3,AQUA_AFFINITY,1));
   put(ench(NETHERITE_BOOTS,DEPTH_STRIDER,3,PROTECTION,4));put(potion(POTION,Potions.LONG_WATER_BREATHING));put(potion(SPLASH_POTION,Potions.LONG_WATER_BREATHING));
   put(new ItemStack(CONDUIT));put(new ItemStack(HEART_OF_THE_SEA));put(ench(TRIDENT,RIPTIDE,3,UNBREAKING,3,MENDING,1));
  }
  /** Bows and crossbows, then every arrow: plain, spectral and tipped with each combat effect. */
  void arrows(){
   put(ench(BOW,POWER,5,PUNCH,2,FLAME,1,INFINITY,1));put(ench(BOW,POWER,5,PUNCH,2,FLAME,1,UNBREAKING,3,MENDING,1));
   put(ench(BOW,POWER,4));put(ench(BOW,POWER,2,PUNCH,1));
   put(ench(CROSSBOW,PIERCING,4,QUICK_CHARGE,3));put(ench(CROSSBOW,MULTISHOT,1,QUICK_CHARGE,2));put(ench(CROSSBOW,QUICK_CHARGE,1));
   put(ench(CROSSBOW,MULTISHOT,1,QUICK_CHARGE,3,UNBREAKING,3,MENDING,1));put(ench(CROSSBOW,PIERCING,1));
   row(1);
   put(ARROW,64);put(ARROW,64);put(ARROW,64);put(SPECTRAL_ARROW,64);put(SPECTRAL_ARROW,64);
   put(arrow(Potions.STRONG_HARMING,64));put(arrow(Potions.HARMING,64));put(arrow(Potions.STRONG_POISON,64));put(arrow(Potions.LONG_POISON,64));
   row(2);
   put(arrow(Potions.STRONG_SLOWNESS,64));put(arrow(Potions.LONG_SLOWNESS,64));put(arrow(Potions.LONG_WEAKNESS,64));put(arrow(Potions.STRONG_TURTLE_MASTER,64));
   put(arrow(Potions.WIND_CHARGED,64));put(arrow(Potions.WEAVING,64));put(arrow(Potions.OOZING,64));put(arrow(Potions.INFESTED,64));put(arrow(Potions.LONG_SLOW_FALLING,64));
   row(3);
   put(arrow(Potions.STRONG_HEALING,64));put(arrow(Potions.STRONG_REGENERATION,64));put(arrow(Potions.STRONG_STRENGTH,64));put(arrow(Potions.STRONG_SWIFTNESS,64));
   put(arrow(Potions.STRONG_LEAPING,64));put(arrow(Potions.LONG_INVISIBILITY,64));put(arrow(Potions.LONG_NIGHT_VISION,64));put(arrow(Potions.LONG_FIRE_RESISTANCE,64));
   put(arrow(Potions.LONG_WATER_BREATHING,64));
  }
  /** Things you throw: wind charges, snowballs, eggs, pearls, fire charges and splash and lingering potions. */
  void throwables(){
   put(WIND_CHARGE,64);put(WIND_CHARGE,64);put(SNOWBALL,16);put(SNOWBALL,16);put(EGG,16);put(BLUE_EGG,16);put(BROWN_EGG,16);put(ENDER_PEARL,16);put(ENDER_PEARL,16);
   row(1);
   put(FIRE_CHARGE,64);put(FIRE_CHARGE,64);put(EXPERIENCE_BOTTLE,64);put(new ItemStack(FISHING_ROD));put(ench(FISHING_ROD,UNBREAKING,3,MENDING,1));
   put(ENDER_EYE,64);put(new ItemStack(FLINT_AND_STEEL));put(ench(CROSSBOW,MULTISHOT,1,QUICK_CHARGE,3));put(Armory.rocket(2,3));
   row(2);
   for(var p:List.of(Potions.STRONG_HEALING,Potions.STRONG_HARMING,Potions.STRONG_STRENGTH,Potions.STRONG_SWIFTNESS,Potions.LONG_FIRE_RESISTANCE,
     Potions.STRONG_REGENERATION,Potions.STRONG_POISON,Potions.LONG_WEAKNESS,Potions.STRONG_SLOWNESS))put(potion(SPLASH_POTION,p));
   row(3);
   for(var p:List.of(Potions.STRONG_HEALING,Potions.STRONG_HARMING,Potions.STRONG_POISON,Potions.LONG_WEAKNESS,Potions.STRONG_SLOWNESS,
     Potions.STRONG_REGENERATION,Potions.STRONG_TURTLE_MASTER,Potions.LONG_SLOW_FALLING,Potions.LONG_INVISIBILITY))put(potion(LINGERING_POTION,p));
   row(4);
   for(var p:List.of(Potions.STRONG_HEALING,Potions.STRONG_STRENGTH,Potions.LONG_STRENGTH,Potions.STRONG_SWIFTNESS,Potions.LONG_SWIFTNESS,
     Potions.LONG_FIRE_RESISTANCE,Potions.STRONG_REGENERATION,Potions.STRONG_TURTLE_MASTER,Potions.STRONG_LEAPING))put(potion(POTION,p));
   row(5);
   put(GOLDEN_APPLE,64);put(ENCHANTED_GOLDEN_APPLE,64);put(GOLDEN_CARROT,64);put(COOKED_BEEF,64);put(COOKED_PORKCHOP,64);put(CHORUS_FRUIT,64);
   put(HONEY_BOTTLE,16);put(new ItemStack(MILK_BUCKET));put(DRIED_KELP,64);
  }
  /** TNT and its ways in, crystals, anchors and beds. */
  void explosives(){
   put(TNT,64);put(TNT,64);put(TNT,64);put(TNT_MINECART,1);put(TNT_MINECART,1);put(TNT_MINECART,1);put(RAIL,64);put(POWERED_RAIL,64);put(ACTIVATOR_RAIL,64);
   row(1);
   put(END_CRYSTAL,64);put(END_CRYSTAL,64);put(OBSIDIAN,64);put(OBSIDIAN,64);put(RESPAWN_ANCHOR,64);put(RESPAWN_ANCHOR,64);put(GLOWSTONE,64);put(GLOWSTONE,64);
   put(new ItemStack(FLINT_AND_STEEL));
   row(2);
   //? if !=1.21.4 {
   //? if >=26.2 || <=1.21.2 {
   for(DyeColor bed:new DyeColor[]{RED,WHITE,BLACK,BLUE,LIGHT_BLUE,CYAN,PURPLE,MAGENTA,PINK})put(BED.pick(bed),1);
   //?} else
   /*for(DyeColor bed:new DyeColor[]{RED,WHITE,BLACK,BLUE,LIGHT_BLUE,CYAN,PURPLE,MAGENTA,PINK})put(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(bed.getName()+"_bed")),1);*/
   //?} else {
   /*for(DyeColor bed:new DyeColor[]{RED,WHITE,BLACK,BLUE,LIGHT_BLUE,CYAN,PURPLE,MAGENTA,PINK})put(BED.pick(bed),1);
   *///?}
   row(3);
   put(REDSTONE_BLOCK,64);put(LEVER,64);put(STONE_BUTTON,64);put(STONE_PRESSURE_PLATE,64);put(REDSTONE_TORCH,64);put(REDSTONE,64);put(OBSERVER,64);
   put(FIRE_CHARGE,64);put(ench(BOW,FLAME,1,POWER,5,INFINITY,1));
   row(4);
   put(ARROW,64);put(ench(NETHERITE_PICKAXE,EFFICIENCY,5,UNBREAKING,3));put(ench(DIAMOND_PICKAXE,EFFICIENCY,5));put(GOLDEN_APPLE,64);put(ENCHANTED_GOLDEN_APPLE,16);
   put(potion(POTION,Potions.LONG_FIRE_RESISTANCE));put(new ItemStack(TOTEM_OF_UNDYING));put(new ItemStack(TOTEM_OF_UNDYING));put(new ItemStack(TOTEM_OF_UNDYING));
  }
  /** Blocks and buckets for building, trapping and clutching. */
  void utility(){
   put(COBWEB,64);put(COBWEB,64);put(new ItemStack(WATER_BUCKET));put(new ItemStack(WATER_BUCKET));put(new ItemStack(LAVA_BUCKET));put(new ItemStack(LAVA_BUCKET));
   put(new ItemStack(POWDER_SNOW_BUCKET));put(new ItemStack(POWDER_SNOW_BUCKET));put(new ItemStack(BUCKET));
   row(1);
   put(LADDER,64);put(SCAFFOLDING,64);put(VINE,64);put(TWISTING_VINES,64);put(SLIME_BLOCK,64);put(HONEY_BLOCK,64);put(HAY_BLOCK,64);put(POINTED_DRIPSTONE,64);put(MAGMA_BLOCK,64);
   row(2);
   put(OBSIDIAN,64);put(CRYING_OBSIDIAN,64);put(OAK_PLANKS,64);put(COBBLESTONE,64);put(END_STONE,64);put(DEEPSLATE_TILES,64);put(SAND,64);put(GRAVEL,64);put(ANVIL,64);
   row(3);
   put(OAK_DOOR,64);put(OAK_TRAPDOOR,64);put(OAK_FENCE_GATE,64);put(SOUL_SAND,64);put(ICE,64);put(SNOW_BLOCK,64);put(TORCH,64);put(CAMPFIRE,64);put(LANTERN,64);
   row(4);
   put(ench(NETHERITE_PICKAXE,EFFICIENCY,5,UNBREAKING,3,MENDING,1));put(ench(NETHERITE_AXE,EFFICIENCY,5));put(ench(NETHERITE_SHOVEL,EFFICIENCY,5));
   put(ench(NETHERITE_HOE,EFFICIENCY,5));put(new ItemStack(SHEARS));put(ench(NETHERITE_PICKAXE,SILK_TOUCH,1,EFFICIENCY,5));
   put(new ItemStack(CRAFTING_TABLE));put(new ItemStack(ENDER_CHEST));put(SHULKER_BOX,1);
  }
  /** Shields, plain and with Stellar banner patterns, and full armor sets in every material. */
  void shields(){
   put(new ItemStack(SHIELD));put(ench(SHIELD,UNBREAKING,3,MENDING,1));
   DyeColor[][] looks={{BLACK,LIGHT_BLUE},{BLACK,PURPLE},{CYAN,WHITE},{PURPLE,LIGHT_BLUE},{BLUE,CYAN},{RED,WHITE},{WHITE,BLACK}};
   var patterns=w.registryAccess().lookupOrThrow(Registries.BANNER_PATTERN);
   var shapes=List.of(BannerPatterns.STRIPE_CENTER,BannerPatterns.RHOMBUS_MIDDLE,BannerPatterns.CROSS,BannerPatterns.GRADIENT,BannerPatterns.BORDER,BannerPatterns.STRAIGHT_CROSS,BannerPatterns.CIRCLE_MIDDLE);
   for(int k=0;k<looks.length;k++){
    var s=new ItemStack(SHIELD);s.set(DataComponents.BASE_COLOR,looks[k][0]);
    s.set(DataComponents.BANNER_PATTERNS,new BannerPatternLayers.Builder().add(patterns.getOrThrow(shapes.get(k)),looks[k][1]).build());
    put(s);
   }
   Item[][] sets={{LEATHER_HELMET,LEATHER_CHESTPLATE,LEATHER_LEGGINGS,LEATHER_BOOTS},{CHAINMAIL_HELMET,CHAINMAIL_CHESTPLATE,CHAINMAIL_LEGGINGS,CHAINMAIL_BOOTS},
     {COPPER_HELMET,COPPER_CHESTPLATE,COPPER_LEGGINGS,COPPER_BOOTS},{IRON_HELMET,IRON_CHESTPLATE,IRON_LEGGINGS,IRON_BOOTS},
     {GOLDEN_HELMET,GOLDEN_CHESTPLATE,GOLDEN_LEGGINGS,GOLDEN_BOOTS},Armory.DIAMOND,Armory.NETHER};
   // Two plain sets a row (leather to netherite), then Protection IV diamond and netherite, then special pieces.
   for(int k=0;k<sets.length;k++){
    row(1+k/2);at+=k%2==0?0:5;
    for(Item piece:sets[k])put(new ItemStack(piece));
   }
   row(4);at=41;
   for(Item piece:Armory.DIAMOND)put(ench(piece,PROTECTION,4));
   row(5);
   for(Item piece:Armory.NETHER)put(ench(piece,PROTECTION,4));
   put(ench(NETHERITE_HELMET,BLAST_PROTECTION,4,RESPIRATION,3,AQUA_AFFINITY,1));put(ench(NETHERITE_CHESTPLATE,FIRE_PROTECTION,4,THORNS,3));
   put(ench(NETHERITE_LEGGINGS,PROJECTILE_PROTECTION,4,SWIFT_SNEAK,3));put(ench(NETHERITE_BOOTS,FEATHER_FALLING,4,SOUL_SPEED,3,DEPTH_STRIDER,3));
   put(ench(ELYTRA,UNBREAKING,3,MENDING,1));
  }
 }
}
