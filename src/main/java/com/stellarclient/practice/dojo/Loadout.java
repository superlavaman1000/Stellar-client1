package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;
import static net.minecraft.world.item.alchemy.Potions.*;
//? if =1.21.6
//import static com.stellarclient.compat.LegacyItems.*;
import static com.stellarclient.practice.dojo.Armory.DIAMOND;
import static com.stellarclient.practice.dojo.Armory.NETHER;

// The armor and offhand are independent of the 36 storage slots.
// Counts are split by the actual vanilla limits, including 16 pearls per slot.
final class Loadout {
 static final Item[] IRON={IRON_HELMET,IRON_CHESTPLATE,IRON_LEGGINGS,IRON_BOOTS};
 static final Item[] LEATHER_SET={LEATHER_HELMET,LEATHER_CHESTPLATE,LEATHER_LEGGINGS,LEATHER_BOOTS};
 static final Item[] CHAIN={CHAINMAIL_HELMET,CHAINMAIL_CHESTPLATE,CHAINMAIL_LEGGINGS,CHAINMAIL_BOOTS};
 static final Item[] GOLD_SET={TURTLE_HELMET,GOLDEN_CHESTPLATE,GOLDEN_LEGGINGS,GOLDEN_BOOTS};
 static final String[] NAMES={"Crystal","Sword","UHC","Pot","Netherite Pot","SMP","Axe","Mace","Minecart","Diamond Vanilla","Debuff","Elytra","Speed","Creeper","Manhunt","Diamond SMP","Bow","Bed","OG Vanilla","Trident","Rod Mace","OG Mace","LT Mace","Rocket Mace","HT Mace","Spear Mace","Crystal HT3","Netherite Pot No Fire","Minecart HT3","Diamond Vanilla HT3","Bed HT3","TNT PvP"};
 static final Item[] ICON={END_CRYSTAL,DIAMOND_SWORD,GOLDEN_APPLE,SPLASH_POTION,NETHERITE_CHESTPLATE,NETHERITE_SWORD,DIAMOND_AXE,MACE,TNT_MINECART,DIAMOND_CHESTPLATE,FERMENTED_SPIDER_EYE,ELYTRA,SUGAR,CREEPER_SPAWN_EGG,COMPASS,DIAMOND_HELMET,BOW,BED.red(),DIAMOND_PICKAXE,TRIDENT,FISHING_ROD,WIND_CHARGE,SHIELD,FIREWORK_ROCKET,NETHERITE_HELMET,/*? if >=1.21.11 {*/NETHERITE_SPEAR/*?} else {*//*BARRIER*//*?}*/,END_CRYSTAL,POTION,TNT_MINECART,DIAMOND_CHESTPLATE,BED.blue(),TNT};
 static String key(int id){return NAMES[id-1].toLowerCase(Locale.ROOT).replace(' ','_');}
 final Armory arm;
 final int id;
 final List<ItemStack> bag=new ArrayList<>();
 final ItemStack[] armor={ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY,ItemStack.EMPTY};
 ItemStack off=ItemStack.EMPTY;
 Loadout(Armory arm,int id){
  this.arm=arm;this.id=id;build();
  if(bag.size()>36||bag.isEmpty())throw new IllegalStateException(key(id)+" slots "+bag.size());
  for(ItemStack s:bag)if(s.getCount()>s.getMaxStackSize())throw new IllegalArgumentException(key(id)+" "+s);
  for(var s:bag)if(!s.isEmpty())Protection.protect(s);for(var s:armor)Protection.protect(s);Protection.protect(off);
 }
 void apply(ServerPlayer p){
  p.stopUsingItem();var inv=p.getInventory();inv.clearContent();
  for(int i=0;i<4;i++)p.setItemSlot(Armory.SLOTS[i],armor[i].copy());
  p.setItemSlot(EquipmentSlot.OFFHAND,off.copy());
  for(int i=0;i<bag.size();i++)inv.setItem(i,bag.get(i).copy());
  inv.setSelectedSlot(0);p.connection.send(new ClientboundSetHeldSlotPacket(0));p.inventoryMenu.broadcastFullState();
 }
 static ItemStack of(Object item){return item instanceof Item i?new ItemStack(i):(ItemStack)item;}
 @SuppressWarnings("unchecked")
 ItemStack e(Object item,Object... ench){
  var s=of(item);
  for(int i=0;i<ench.length;i+=2)arm.ench(s,(ResourceKey<Enchantment>)ench[i],(int)ench[i+1]);
  return s;
 }
 void suit(Item[] set,Object... ench){for(int i=0;i<4;i++)armor[i]=e(set[i],ench);}
 void standard(Item[] set){suit(set,PROTECTION,4,UNBREAKING,3,MENDING,1);}
 void blast(Item[] set){standard(set);armor[2]=e(set[2],BLAST_PROTECTION,4,UNBREAKING,3,MENDING,1);}
 void add(Object... items){for(var item:items)bag.add(of(item));}
 /** Puts an item in an exact inventory slot (0-8 hotbar, 9-35 the rows above), leaving any slots before it empty. */
 void at(int slot,Object item){
  while(bag.size()<=slot)bag.add(ItemStack.EMPTY);
  bag.set(slot,of(item));
 }
 /** The same item in several slots. */
 void at(Object item,int... slots){for(int slot:slots)at(slot,of(item).copy());}
 /** A row slot from the MCTiers layouts (0-26 across the three rows above the hotbar). */
 static int row(int i){return 9+i;}
 static int[] rows(int from,int to){int[] r=new int[to-from+1];for(int i=from;i<=to;i++)r[i-from]=row(i);return r;}
 static int[] slots(int from,int to){int[] r=new int[to-from+1];for(int i=from;i<=to;i++)r[i-from]=i;return r;}
 ItemStack splash(Holder<Potion> potion){return PotionContents.createItemStack(SPLASH_POTION,potion);}
 ItemStack named(Object item,String name){
  var s=of(item);s.set(DataComponents.CUSTOM_NAME,net.minecraft.network.chat.Component.literal(name).withStyle(st->st.withItalic(false)));return s;
 }
 void give(Item item,int n){
  int max=new ItemStack(item).getMaxStackSize();
  while(n>0){int batch=Math.min(max,n);bag.add(new ItemStack(item,batch));n-=batch;}
 }
 void potion(Item item,Holder<Potion> potion,int n){
  for(int i=0;i<n;i++)bag.add(PotionContents.createItemStack(item,potion));
 }
 void splash(Holder<Potion> potion,int n){potion(SPLASH_POTION,potion,n);}
 void pairs(int strength,int speed){splash(STRONG_STRENGTH,strength);splash(STRONG_SWIFTNESS,speed);}
 void drink(Holder<Potion> potion,int n){potion(POTION,potion,n);}
 void tipped(Holder<Potion> potion,int count){add(PotionContents.createItemStack(TIPPED_ARROW,potion).copyWithCount(count));}
 void totems(int total){off=of(TOTEM_OF_UNDYING);give(TOTEM_OF_UNDYING,total-1);}
 void rockets(int count,int duration){add(Armory.rocket(duration,0).copyWithCount(count));}
 ItemStack shield(){return e(SHIELD,UNBREAKING,3,MENDING,1);}
 ItemStack sword(Item item){return e(item,SHARPNESS,5,UNBREAKING,3);}
 ItemStack flame(Item item){return e(sword(item),FIRE_ASPECT,2);}
 ItemStack box(List<ItemStack> contents){
  var s=of(SHULKER_BOX);s.set(DataComponents.CONTAINER,ItemContainerContents.fromItems(contents));return s;
 }
 ItemStack refill(){
  return box(List.of(new ItemStack(END_CRYSTAL,64),new ItemStack(OBSIDIAN,64),new ItemStack(ENDER_PEARL,16),
      new ItemStack(EXPERIENCE_BOTTLE,64),PotionContents.createItemStack(SPLASH_POTION,STRONG_STRENGTH),
      PotionContents.createItemStack(SPLASH_POTION,STRONG_SWIFTNESS)));
 }
 void build(){
  switch(id){
   // Kits 1-8 follow MCTiers' test kits, item for item and slot for slot (MCTiers doesn't publish them; this is the
   // community copy of its default layouts: github.com/HelixCraft/Minecraft-PVP-Kits). OrbitHub.KITS_VERSION puts
   // a change into existing worlds.
   case 1 -> {
    // Vanilla (Crystal).
    suit(NETHER,PROTECTION,4,MENDING,1,UNBREAKING,3);
    armor[2]=e(NETHERITE_LEGGINGS,BLAST_PROTECTION,4,MENDING,1,UNBREAKING,3);
    armor[3]=e(NETHERITE_BOOTS,BLAST_PROTECTION,4,FEATHER_FALLING,4,MENDING,1,UNBREAKING,3);
    off=of(TOTEM_OF_UNDYING);
    at(0,e(NETHERITE_SWORD,KNOCKBACK,1,MENDING,1,SHARPNESS,5,SWEEPING_EDGE,3,UNBREAKING,3));
    at(1,new ItemStack(RESPAWN_ANCHOR,64));at(2,new ItemStack(GLOWSTONE,64));at(3,new ItemStack(END_CRYSTAL,64));
    at(4,new ItemStack(OBSIDIAN,64));at(5,new ItemStack(ENDER_PEARL,16));at(6,new ItemStack(GOLDEN_APPLE,64));
    at(7,TOTEM_OF_UNDYING);at(8,e(SHIELD,MENDING,1,UNBREAKING,3));
    at(TOTEM_OF_UNDYING,rows(0,4));at(TOTEM_OF_UNDYING,rows(9,13));at(TOTEM_OF_UNDYING,rows(18,21));
    at(row(5),e(NETHERITE_AXE,EFFICIENCY,5,MENDING,1,SHARPNESS,5,SILK_TOUCH,1,UNBREAKING,3));
    at(row(6),e(CROSSBOW,MENDING,1,MULTISHOT,1,QUICK_CHARGE,3,UNBREAKING,3));
    at(row(7),new ItemStack(EXPERIENCE_BOTTLE,64));at(row(8),new ItemStack(EXPERIENCE_BOTTLE,64));
    at(row(14),e(ELYTRA,MENDING,1,UNBREAKING,3));at(row(15),Armory.rocket(1,0).copyWithCount(64));
    at(row(16),new ItemStack(ENDER_PEARL,16));at(row(17),new ItemStack(ENDER_PEARL,16));
    at(row(22),PotionContents.createItemStack(TIPPED_ARROW,LONG_SLOW_FALLING).copyWithCount(64));
    at(row(23),e(MACE,DENSITY,5,MENDING,1,UNBREAKING,3,WIND_BURST,3));
    at(row(24),e(NETHERITE_PICKAXE,EFFICIENCY,5,MENDING,1,SILK_TOUCH,1,UNBREAKING,3));
    at(row(25),new ItemStack(END_CRYSTAL,64));at(row(26),new ItemStack(OBSIDIAN,64));
   }
   case 27 -> {
    blast(NETHER);add(e(NETHERITE_SWORD,SHARPNESS,5),e(NETHERITE_PICKAXE,EFFICIENCY,5));
    give(END_CRYSTAL,64);give(OBSIDIAN,64);give(ENDER_PEARL,16);give(RESPAWN_ANCHOR,64);give(GLOWSTONE,64);
    give(GOLDEN_APPLE,64);give(EXPERIENCE_BOTTLE,128);give(END_CRYSTAL,64);give(OBSIDIAN,64);give(ENDER_PEARL,48);
    pairs(3,3);totems(8);add(refill());
   }
   case 2 -> {
    // Sword.
    suit(DIAMOND,PROTECTION,4,UNBREAKING,3);
    armor[2]=e(DIAMOND_LEGGINGS,PROTECTION,3,UNBREAKING,3);armor[3]=e(DIAMOND_BOOTS,PROTECTION,3,UNBREAKING,3);
    at(0,e(DIAMOND_SWORD,UNBREAKING,3));
   }
   case 3 -> {
    // UHC. Golden heads aren't a vanilla item: two named golden apples stand in for them.
    armor[0]=e(DIAMOND_HELMET,PROTECTION,3);armor[1]=e(DIAMOND_CHESTPLATE,PROTECTION,2);
    armor[2]=e(DIAMOND_LEGGINGS,PROTECTION,2);armor[3]=e(DIAMOND_BOOTS,PROTECTION,3);
    off=of(SHIELD);
    at(0,e(DIAMOND_SWORD,SHARPNESS,3));at(1,e(DIAMOND_AXE,EFFICIENCY,3));at(2,new ItemStack(GOLDEN_APPLE,8));
    at(3,named(new ItemStack(GOLDEN_APPLE,2),"Golden Head"));at(4,new ItemStack(OAK_PLANKS,64));
    at(5,WATER_BUCKET);at(6,LAVA_BUCKET);at(7,e(CROSSBOW,PIERCING,1));at(8,new ItemStack(COBWEB,8));
    at(WATER_BUCKET,row(3),row(4),row(5));at(row(8),new ItemStack(ARROW,10));at(row(13),LAVA_BUCKET);
    at(row(17),e(BOW,POWER,1));at(row(22),e(DIAMOND_PICKAXE,EFFICIENCY,3));at(row(26),new ItemStack(OAK_PLANKS,64));
   }
   case 4 -> {
    // Pot.
    suit(DIAMOND,PROTECTION,4,UNBREAKING,3);off=new ItemStack(COOKED_BEEF,5);
    at(0,e(DIAMOND_SWORD,SWEEPING_EDGE,3,SHARPNESS,5,UNBREAKING,3));
    at(splash(STRONG_HEALING),slots(1,8));
    for(int r=0;r<27;r+=9){
     at(splash(STRONG_HEALING),rows(r,r+5));at(row(r+6),splash(STRONG_SWIFTNESS));at(row(r+7),splash(STRONG_STRENGTH));at(row(r+8),splash(LONG_REGENERATION));
    }
   }
   case 5 -> {
    // NethPot (Netherite OP).
    suit(NETHER,MENDING,1,PROTECTION,4,UNBREAKING,3);off=new ItemStack(GOLDEN_APPLE,64);
    at(0,e(NETHERITE_SWORD,SWEEPING_EDGE,3,SHARPNESS,5,UNBREAKING,3));
    at(splash(STRONG_HEALING),slots(1,5));at(6,splash(STRONG_STRENGTH));at(7,splash(STRONG_SWIFTNESS));at(8,TOTEM_OF_UNDYING);
    at(splash(STRONG_HEALING),rows(0,4));at(splash(STRONG_STRENGTH),rows(5,8));at(splash(STRONG_HEALING),rows(9,13));
    at(splash(STRONG_SWIFTNESS),rows(14,17));at(splash(STRONG_HEALING),rows(18,24));
    at(row(25),new ItemStack(EXPERIENCE_BOTTLE,64));at(row(26),TOTEM_OF_UNDYING);
   }
   case 28 -> {
    standard(NETHER);var sword=e(NETHERITE_SWORD,SHARPNESS,5);
    add(sword);give(GOLDEN_APPLE,64);give(EXPERIENCE_BOTTLE,128);
    splash(STRONG_HEALING,18);pairs(6,6);totems(3);
   }
   case 6 -> {
    // SMP.
    suit(NETHER,MENDING,1,PROTECTION,4,UNBREAKING,3);
    e(armor[0],RESPIRATION,3,AQUA_AFFINITY,1);e(armor[2],SWIFT_SNEAK,3);e(armor[3],FEATHER_FALLING,4,SOUL_SPEED,3,DEPTH_STRIDER,3);
    off=e(SHIELD,MENDING,1,UNBREAKING,3);
    at(0,e(NETHERITE_SWORD,SHARPNESS,5,KNOCKBACK,1,SWEEPING_EDGE,3,FIRE_ASPECT,2,UNBREAKING,3));
    at(1,new ItemStack(ENDER_PEARL,16));at(2,new ItemStack(GOLDEN_APPLE,64));
    at(3,e(NETHERITE_AXE,SHARPNESS,5,EFFICIENCY,5,UNBREAKING,3));at(4,new ItemStack(EXPERIENCE_BOTTLE,64));
    at(5,splash(STRONG_STRENGTH));at(6,splash(STRONG_SWIFTNESS));at(7,splash(LONG_FIRE_RESISTANCE));at(8,TOTEM_OF_UNDYING);
    at(splash(STRONG_STRENGTH),rows(0,8));at(splash(STRONG_SWIFTNESS),rows(9,17));
    at(row(18),e(NETHERITE_SWORD,SHARPNESS,5,SWEEPING_EDGE,3,FIRE_ASPECT,2,UNBREAKING,3));
    at(row(19),new ItemStack(ENDER_PEARL,16));at(row(20),new ItemStack(GOLDEN_APPLE,64));
    at(splash(STRONG_STRENGTH),row(21),row(22));at(splash(STRONG_SWIFTNESS),row(23),row(24));at(splash(LONG_FIRE_RESISTANCE),row(25),row(26));
   }
   case 7 -> {
    // Axe.
    suit(DIAMOND);off=of(SHIELD);
    at(0,DIAMOND_SWORD);at(1,DIAMOND_AXE);at(2,BOW);at(3,CROSSBOW);at(8,new ItemStack(ARROW,6));
   }
   case 8 -> {
    // Mace: a Breach mace and a Density mace (the two can't share one), a shulker box of potion refills.
    suit(NETHER,PROTECTION,4);armor[3]=e(NETHERITE_BOOTS,FEATHER_FALLING,4,PROTECTION,4);off=of(TOTEM_OF_UNDYING);
    at(0,e(NETHERITE_SWORD,SHARPNESS,5,UNBREAKING,3));at(1,e(NETHERITE_AXE,SHARPNESS,5,UNBREAKING,3));
    at(2,new ItemStack(ENDER_PEARL,16));at(3,new ItemStack(GOLDEN_APPLE,64));at(4,new ItemStack(WIND_CHARGE,64));
    at(5,ELYTRA);at(6,e(MACE,BREACH,4,UNBREAKING,3));at(7,e(MACE,WIND_BURST,1,DENSITY,5,UNBREAKING,3));
    at(8,e(SHIELD,MENDING,1,UNBREAKING,3));
    at(row(0),new ItemStack(WIND_CHARGE,64));at(splash(STRONG_STRENGTH),rows(1,7));at(row(8),new ItemStack(GOLDEN_APPLE,64));
    at(row(9),new ItemStack(ENDER_PEARL,16));at(splash(STRONG_SWIFTNESS),rows(10,16));
    var refills=new ArrayList<ItemStack>();
    for(int i=0;i<27;i++)refills.add(splash(i<9||i>=18&&i<22?STRONG_STRENGTH:STRONG_SWIFTNESS));
    at(row(17),box(refills));
    at(row(18),new ItemStack(ENDER_PEARL,16));at(splash(STRONG_STRENGTH),rows(19,22));at(splash(STRONG_SWIFTNESS),rows(23,25));
    at(row(26),TOTEM_OF_UNDYING);
   }
   case 9,29 -> {
    standard(NETHER);add(sword(NETHERITE_SWORD),e(NETHERITE_PICKAXE,EFFICIENCY,5),e(BOW,POWER,5,FLAME,1));
    give(RAIL,64);give(TNT_MINECART,1);give(ENDER_PEARL,16);give(COBWEB,64);give(GOLDEN_APPLE,128);
    give(ENDER_PEARL,48);give(EXPERIENCE_BOTTLE,64);give(DYED_SHULKER_BOX.red(),2);totems(1);
    if(id==9){give(TNT_MINECART,10);add(NETHERITE_AXE);give(CHERRY_PLANKS,64);give(ARROW,63);}
    else{give(TNT_MINECART,9);add(CROSSBOW,FLINT_AND_STEEL,ELYTRA);rockets(64,1);give(ARROW,62);}
    pairs(3,3);splash(FIRE_RESISTANCE,id==9?2:1);
   }
   case 10,30 -> {
    blast(DIAMOND);add(sword(DIAMOND_SWORD),e(DIAMOND_PICKAXE,EFFICIENCY,5));
    give(END_CRYSTAL,128);give(OBSIDIAN,128);give(GOLDEN_APPLE,64);give(ENDER_PEARL,80);give(EXPERIENCE_BOTTLE,192);
    pairs(5,5);totems(id==10?12:8);if(id==30){rockets(16,1);add(refill());}
   }
   case 11 -> {
    suit(LEATHER_SET,PROTECTION,2);e(armor[3],FEATHER_FALLING,4);add(WOODEN_SWORD,CROSSBOW);
    off=new ItemStack(ARROW,8);give(ENDER_PEARL,16);give(GOLDEN_CARROT,5);splash(STRONG_HARMING,15);
    splash(STRONG_REGENERATION,3);splash(STRONG_SLOWNESS,3);splash(STRONG_POISON,3);splash(LONG_POISON,1);
    drink(STRONG_HEALING,3);drink(STRONG_SWIFTNESS,2);drink(LONG_REGENERATION,2);
   }
   case 12 -> {
    armor[1]=of(ELYTRA);
    add(e(flame(NETHERITE_SWORD),LOOTING,3,MENDING,1),e(sword(NETHERITE_AXE),EFFICIENCY,5,MENDING,1),
     e(BOW,POWER,5,FLAME,1,PUNCH,2,UNBREAKING,3,INFINITY,1),
     e(CROSSBOW,QUICK_CHARGE,3,UNBREAKING,3,MENDING,1,PIERCING,4),
     e(CROSSBOW,QUICK_CHARGE,3,UNBREAKING,3,MENDING,1,MULTISHOT,1));
    rockets(24,1);rockets(16,2);rockets(12,3);give(ENDER_PEARL,16);
    add(shield());totems(4);give(GOLDEN_APPLE,64);give(WIND_CHARGE,64);give(COBWEB,64);give(OAK_PLANKS,64);
    tipped(STRONG_HARMING,64);add(ARROW);splash(STRONG_STRENGTH,10);
   }
   case 13 -> {suit(DIAMOND,PROTECTION,3);armor[2]=e(IRON_LEGGINGS,PROTECTION,3);add(DIAMOND_SWORD);}
   case 14 -> {
    suit(CHAIN,PROTECTION,3);e(armor[3],FEATHER_FALLING,4);
    add(e(flame(STONE_SWORD),KNOCKBACK,2),e(sword(STONE_AXE),EFFICIENCY,5),
     e(GOLDEN_PICKAXE,EFFICIENCY,5,UNBREAKING,3),e(BOW,POWER,1,PUNCH,2),e(CROSSBOW,QUICK_CHARGE,1));
    off=of(SHIELD);give(CREEPER_SPAWN_EGG,256);tipped(STRONG_SLOWNESS,10);tipped(STRONG_HARMING,10);
    give(TOTEM_OF_UNDYING,2);give(COBBLESTONE,128);give(ENDER_PEARL,32);give(GOLDEN_APPLE,64);give(COBWEB,32);
    give(TNT,32);add(WATER_BUCKET);splash(WIND_CHARGED,15);
   }
   case 15 -> {
    suit(IRON,PROTECTION,2);armor[1]=e(DIAMOND_CHESTPLATE,PROTECTION,1);armor[2]=e(DIAMOND_LEGGINGS,BLAST_PROTECTION,1);
    off=of(SHIELD);add(e(IRON_SWORD,SHARPNESS,1),e(GOLDEN_SWORD,KNOCKBACK,2),e(IRON_AXE,EFFICIENCY,1),
     e(DIAMOND_PICKAXE,EFFICIENCY,1),e(IRON_SHOVEL,EFFICIENCY,1),CROSSBOW,BOW,WATER_BUCKET,LAVA_BUCKET);
    give(ARROW,8);add(SHEARS,FISHING_ROD,FLINT_AND_STEEL,PUFFERFISH_BUCKET);
    give(GOLDEN_APPLE,3);give(COOKED_PORKCHOP,28);give(ENDER_PEARL,4);give(COBWEB,16);give(COBBLESTONE,64);
    give(OAK_PLANKS,64);give(OAK_LOG,48);give(SPONGE,7);give(TNT,24);give(REDSTONE_BLOCK,16);give(SLIME_BLOCK,32);give(POINTED_DRIPSTONE,18);
   }
   case 16 -> {
    standard(DIAMOND);e(armor[2],SWIFT_SNEAK,3);e(armor[3],FEATHER_FALLING,4,DEPTH_STRIDER,3);
    add(flame(DIAMOND_SWORD),sword(DIAMOND_AXE),shield(),e(NETHERITE_PICKAXE,SILK_TOUCH,1,EFFICIENCY,5,UNBREAKING,3,MENDING,1));
    give(GOLDEN_APPLE,128);give(OAK_LOG,64);give(COBWEB,48);give(WATER_BUCKET,4);give(EXPERIENCE_BOTTLE,64);
    give(ENDER_PEARL,12);give(CHORUS_FRUIT,3);totems(1);splash(STRONG_STRENGTH,15);splash(LONG_SWIFTNESS,3);splash(LONG_FIRE_RESISTANCE,3);
   }
   case 17 -> {suit(IRON,PROJECTILE_PROTECTION,1,UNBREAKING,3);add(e(BOW,INFINITY,1,UNBREAKING,3));off=of(ARROW);}
   case 18,31 -> {
    blast(NETHER);add(e(NETHERITE_SWORD,SHARPNESS,5),e(NETHERITE_PICKAXE,EFFICIENCY,5));
    give(BED.red(),10);give(COBBLESTONE,64);give(GOLDEN_APPLE,64);give(EXPERIENCE_BOTTLE,64);give(ENDER_PEARL,64);totems(id==18?8:6);
    for(int i=0;i<3;i++)add(box(Collections.nCopies(27,of(BED.red()))));
    if(id==31){add(SHIELD,ELYTRA);rockets(32,1);}
   }
   case 19 -> {
    suit(DIAMOND,PROTECTION,4,UNBREAKING,3);e(armor[0],RESPIRATION,3,AQUA_AFFINITY,1);e(armor[3],DEPTH_STRIDER,3,FEATHER_FALLING,4);
    add(e(flame(DIAMOND_SWORD),SWEEPING_EDGE,3),e(DIAMOND_PICKAXE,EFFICIENCY,5,UNBREAKING,3,SILK_TOUCH,1),e(BOW,POWER,5,FLAME,1,PUNCH,2,INFINITY,1));
    off=of(ARROW);give(GOLDEN_APPLE,128);give(ENDER_PEARL,80);for(var s:armor)add(s.copy());
    pairs(10,10);splash(LONG_FIRE_RESISTANCE,2);
   }
   case 20 -> {
    suit(GOLD_SET,PROTECTION,4,UNBREAKING,3);armor[0]=of(TURTLE_HELMET);e(armor[3],DEPTH_STRIDER,3);
    add(e(TRIDENT,LOYALTY,1,UNBREAKING,3),e(TRIDENT,RIPTIDE,3,UNBREAKING,3),e(GOLDEN_HOE,EFFICIENCY,5,KNOCKBACK,2),
     e(GOLDEN_PICKAXE,EFFICIENCY,2,UNBREAKING,3),e(SHEARS,EFFICIENCY,5,UNBREAKING,3));
    totems(2);give(GOLDEN_APPLE,6);give(WATER_BUCKET,4);give(PUFFERFISH_BUCKET,3);give(COBWEB,8);give(SPONGE,6);give(COBBLESTONE,64);
   }
   case 21 -> {
    standard(DIAMOND);add(e(MACE,DENSITY,5,WIND_BURST,2),DIAMOND_AXE,SHIELD,CROSSBOW);off=of(FISHING_ROD);
    give(TOTEM_OF_UNDYING,4);give(OAK_BOAT,4);give(ARROW,24);give(GOLDEN_APPLE,64);give(SWEET_BERRIES,32);
    give(SLIME_BLOCK,24);give(EXPERIENCE_BOTTLE,32);give(OAK_DOOR,18);splash(WIND_CHARGED,18);
   }
   case 22 -> {
    standard(NETHER);add(sword(NETHERITE_SWORD),e(MACE,DENSITY,5,WIND_BURST,2));off=new ItemStack(WIND_CHARGE,64);
    give(WIND_CHARGE,256);give(ENDER_PEARL,64);give(GOLDEN_APPLE,64);give(EXPERIENCE_BOTTLE,64);add(TOTEM_OF_UNDYING);
    splash(WIND_CHARGED,10);pairs(10,3);
   }
   case 23,24,25,26 -> {
    standard(NETHER);add(sword(NETHERITE_SWORD),sword(NETHERITE_AXE),e(MACE,DENSITY,5,WIND_BURST,2));
    add(/*? if >=1.21.11 {*/id==26?NETHERITE_SPEAR:e(MACE,BREACH,4)/*?} else {*//*e(MACE,BREACH,4)*//*?}*/); // kit 26 needs 1.21.11 (spears)
    give(WIND_CHARGE,64);give(ENDER_PEARL,16);
    if(id==25){add(armor[1]);armor[1]=of(ELYTRA);}
    if(id==24){add(ELYTRA);rockets(32,1);}
    give(GOLDEN_APPLE,64);
    if(id==23){off=of(SHIELD);give(TOTEM_OF_UNDYING,2);}
    else{add(SHIELD);totems(id==25?1:2);}
    give(ENDER_PEARL,id==25?64:32);give(WIND_CHARGE,id>=25?128:64);
    if(id==26)give(COOKED_BEEF,64);else give(GOLDEN_APPLE,64);
    if(id==24)give(EXPERIENCE_BOTTLE,64);if(id==24||id==25)add(SHULKER_BOX);
    pairs(id==23?11:10,id==23?11:id==26?12:9);
   }
   case 32 -> {
    // TNT PvP: Blast Protection everywhere, TNT lit with flint and steel or a redstone block, obsidian for cover.
    suit(NETHER,BLAST_PROTECTION,4,UNBREAKING,3,MENDING,1);e(armor[3],FEATHER_FALLING,4);
    add(sword(NETHERITE_SWORD));give(TNT,64);add(FLINT_AND_STEEL);give(REDSTONE_BLOCK,64);give(OBSIDIAN,64);
    give(ENDER_PEARL,16);give(GOLDEN_APPLE,64);add(e(NETHERITE_PICKAXE,EFFICIENCY,5),WATER_BUCKET);
    give(TNT,192);give(OBSIDIAN,64);give(COBBLESTONE,128);give(ENDER_PEARL,32);give(COOKED_BEEF,64);
    give(EXPERIENCE_BOTTLE,64);add(shield());totems(4);
   }
   default -> throw new IllegalArgumentException("Unknown kit "+id);
  }
 }
}
