package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;
import static net.minecraft.world.item.component.FireworkExplosion.Shape.*;

final class Armory {
 static final String[] LABEL={"Armor","Swords","Bows","Crossbows","Maces","Rockets","Supplies","Stacks of 99"};
 static final String[] KITS={"Sword","Axe","Bow","Crossbow","Chaos"};
 static final Item[] DIAMOND={DIAMOND_HELMET,DIAMOND_CHESTPLATE,DIAMOND_LEGGINGS,DIAMOND_BOOTS};
 static final Item[] NETHER={NETHERITE_HELMET,NETHERITE_CHESTPLATE,NETHERITE_LEGGINGS,NETHERITE_BOOTS};
 static final EquipmentSlot[] SLOTS={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
 final ServerLevel world;
 final ItemStack[][] supply=new ItemStack[8][27],kits=new ItemStack[5][27];
 static ItemStack stack(Item item,int count){
  var s=new ItemStack(item);
  if(count>s.getMaxStackSize())s.set(DataComponents.MAX_STACK_SIZE,count);
  s.setCount(count);return s;
 }
 ItemStack ench(ItemStack s,ResourceKey<Enchantment> key,int n){
  // An enchantment this Minecraft version doesn't have (Lunge before 1.21.11) is left off.
  world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key).ifPresent(h->s.enchant(h,n));return s;
 }
 ItemStack ench(Item item,ResourceKey<Enchantment> key,int n){return ench(new ItemStack(item),key,n);}
 static ItemStack rocket(int duration,int stars){
  var s=stack(FIREWORK_ROCKET,64);
  var fire=new FireworkExplosion(duration==1?BURST:duration==2?STAR:LARGE_BALL,
     new IntArrayList(new int[]{0x00ead2,0xff4848}),new IntArrayList(new int[]{0xffdf95}),true,true);
  s.set(DataComponents.FIREWORKS,new Fireworks(duration,Collections.nCopies(stars,fire)));return s;
 }
 static ItemStack heal(){return PotionContents.createItemStack(SPLASH_POTION,Potions.STRONG_HEALING);}
 static void row(ItemStack[] line,int start,Object... items){
  for(Object i:items)line[start++]=i instanceof ItemStack s?s:new ItemStack((Item)i);
 }
 Armory(ServerLevel w){
  world=w;
  for(ItemStack[] ss:supply)Arrays.fill(ss,ItemStack.EMPTY);
  for(ItemStack[] ss:kits)Arrays.fill(ss,ItemStack.EMPTY);
  for(int j=0;j<4;j++){
   supply[0][j]=new ItemStack(DIAMOND[j]);supply[0][j+9]=new ItemStack(NETHER[j]);
   supply[0][5+j]=ench(DIAMOND[j],PROTECTION,4);supply[0][14+j]=ench(NETHER[j],PROTECTION,4);
  }
  row(supply[0],18,SHIELD,SHIELD,IRON_HELMET,IRON_CHESTPLATE,IRON_LEGGINGS,IRON_BOOTS,ELYTRA,TURTLE_HELMET,SHIELD);
  for(int n=0;n<2;n++){
   Item item=n==0?DIAMOND_SWORD:NETHERITE_SWORD;
   supply[1][9*n]=new ItemStack(item);
   for(int i=1;i<=5;i++)supply[1][9*n+i]=ench(item,SHARPNESS,i);
   for(int i=1;i<=2;i++)supply[1][9*n+5+i]=ench(ench(item,SHARPNESS,5),KNOCKBACK,i);
   supply[1][9*n+8]=ench(item,KNOCKBACK,2);
  }
  row(supply[1],18,WOODEN_SWORD,IRON_SWORD,IRON_AXE,DIAMOND_AXE,NETHERITE_AXE,ench(NETHERITE_AXE,SHARPNESS,5),TRIDENT,FLINT_AND_STEEL,DIAMOND_PICKAXE);
  row(supply[2],0,BOW,ench(BOW,POWER,1),ench(BOW,POWER,3),ench(BOW,POWER,5),ench(BOW,PUNCH,1),
      ench(BOW,PUNCH,2),ench(ench(BOW,POWER,5),PUNCH,2),ench(ench(ench(BOW,POWER,5),PUNCH,2),FLAME,1),ench(BOW,INFINITY,1));
  row(supply[3],0,CROSSBOW,ench(CROSSBOW,QUICK_CHARGE,1),ench(CROSSBOW,QUICK_CHARGE,3),
      ench(ench(CROSSBOW,QUICK_CHARGE,3),PIERCING,4),ench(ench(CROSSBOW,QUICK_CHARGE,3),MULTISHOT,1));
  for(int i=0;i<9;i++){
   supply[2][9+i]=stack(ARROW,64);supply[3][9+i]=stack(ARROW,64);
   supply[2][18+i]=stack(SPECTRAL_ARROW,64);supply[3][18+i]=rocket(i%3+1,i/3+1);
   supply[4][18+i]=stack(WIND_CHARGE,64);
   supply[5][i]=rocket(1+i%3,i/3);supply[5][9+i]=rocket(1+i%3,3+i/3);supply[5][18+i]=rocket(1+i%3,i/3+5);
   supply[7][i]=stack(TOTEM_OF_UNDYING,99);supply[7][9+i]=stack(ENDER_PEARL,99);supply[7][18+i]=stack(TNT_MINECART,99);
  }
  row(supply[4],0,MACE,ench(MACE,DENSITY,5),ench(MACE,BREACH,4));
  for(int i=1;i<=3;i++){
   supply[4][2+i]=ench(ench(MACE,DENSITY,5),WIND_BURST,i);
   supply[4][5+i]=ench(ench(MACE,BREACH,4),WIND_BURST,i);
  }
  row(supply[6],0,stack(COOKED_BEEF,64),stack(GOLDEN_CARROT,64),stack(GOLDEN_APPLE,64),stack(ENCHANTED_GOLDEN_APPLE,16),
    heal(),PotionContents.createItemStack(SPLASH_POTION,Potions.STRONG_SWIFTNESS),
    PotionContents.createItemStack(SPLASH_POTION,Potions.STRONG_STRENGTH),PotionContents.createItemStack(POTION,Potions.LONG_FIRE_RESISTANCE),MILK_BUCKET);
  row(supply[6],9,stack(COBBLESTONE,64),stack(OBSIDIAN,64),stack(OAK_PLANKS,64),stack(DIRT,64),stack(ENDER_PEARL,16),stack(ARROW,64),stack(COBWEB,64),WATER_BUCKET,LAVA_BUCKET);
  row(supply[6],18,stack(RAIL,64),stack(TNT,64),FLINT_AND_STEEL,stack(WIND_CHARGE,64),stack(EXPERIENCE_BOTTLE,64),DIAMOND_PICKAXE,stack(END_CRYSTAL,64),stack(RESPAWN_ANCHOR,64),stack(GLOWSTONE,64));
  row(kits[0],0,DIAMOND_SWORD,heal(),heal(),stack(GOLDEN_APPLE,8),stack(COOKED_BEEF,32));
  row(kits[1],0,DIAMOND_AXE,DIAMOND_SWORD,stack(COOKED_BEEF,32),stack(GOLDEN_APPLE,8));
  row(kits[2],0,supply[2][7].copy(),DIAMOND_SWORD,stack(GOLDEN_CARROT,32),stack(ARROW,64));
  row(kits[3],0,supply[3][4].copy(),rocket(1,3),DIAMOND_SWORD,stack(ARROW,64),stack(COOKED_BEEF,32));
  row(kits[4],0,supply[4][5].copy(),supply[4][8].copy(),stack(WIND_CHARGE,64),stack(ENDER_PEARL,99),
    stack(TNT_MINECART,99),stack(RAIL,64),FLINT_AND_STEEL,stack(OBSIDIAN,64),stack(GOLDEN_APPLE,32));
  for(int i=0;i<5;i++){
   for(int j=0;j<4;j++)kits[i][18+j]=new ItemStack(i==4?NETHER[j]:DIAMOND[j]);
   if(i<2)kits[i][26]=new ItemStack(SHIELD);
   if(i==4)kits[i][26]=stack(TOTEM_OF_UNDYING,99);
  }
 }
 static BlockPos kitPos(int i){return new BlockPos(-12+i*4,66,-15);}
 static BlockPos stockPos(int i){return new BlockPos(-15,65,-14+4*i);}
 void fill(BlockPos pos,ItemStack[] template,boolean initial){
  if(!(world.getBlockEntity(pos) instanceof ChestBlockEntity c))return;
  Protection.contents(c);
  for(int j=0;j<27;j++){
   ItemStack old=c.getItem(j),want=template[j];Protection.protect(want);
   if(ItemStack.matches(old,want))continue;
   if(initial||old.isEmpty()||ItemStack.isSameItemSameComponents(old,want)&&old.getCount()<want.getCount())c.setItem(j,want.copy());
  }
 }
 void refill(){for(int i=0;i<8;i++)fill(stockPos(i),supply[i],false);}
 void load(ServerPlayer p,int i){
  var pos=kitPos(i);
  var state=world.getBlockState(pos);
  if(!state.is(net.minecraft.world.level.block.Blocks.CHEST))return;
  var chest=net.minecraft.world.level.block.ChestBlock.getContainer((net.minecraft.world.level.block.ChestBlock)state.getBlock(),state,world,pos,true);
  if(chest!=null)Workshop.equip(p,chest,true);
 }
}
