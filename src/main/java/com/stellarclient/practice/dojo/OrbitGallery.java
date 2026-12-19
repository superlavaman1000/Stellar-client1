package com.stellarclient.practice.dojo;
import net.minecraft.core.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import static net.minecraft.core.Direction.*;
import static com.stellarclient.practice.dojo.Workshop.Station;
import static net.minecraft.world.item.DyeColor.*;

/**
 * Where everything sits in the Orbit hub. The map itself holds the chests, signs and buttons; build() only
 * runs for a fresh map that has a setup.flag (it writes supply templates, signs and buttons), never on a
 * played world.
 */
final class OrbitGallery {
 private OrbitGallery(){}
 /** Kit chests: 1-32 are the numbered kits, -1 to -5 the five custom chests. */
 static Station kit(int i){
  if(i<0)return new Station(new BlockPos(new int[]{-4,-7,-10,6,9}[-i-1],65,-12),NORTH);
  int k=(i-1)/2,y=i%2==1?65:67;
  if(k<4)return new Station(new BlockPos(-13,y,-15-k*3),EAST);
  if(k<12)return new Station(new BlockPos(-12+(k-4)*3,y,-31),SOUTH);
  return new Station(new BlockPos(13,y,-27+(k-12)*3),WEST);
 }
 /** The 15 built-in supply chests in the west stockroom. */
 static Station stock(int i){
  if(i<5)return new Station(new BlockPos(-31+3*i,65,-9),SOUTH);
  if(i<10)return new Station(new BlockPos(-33,65,7-(i-5)*3),EAST);
  return new Station(new BlockPos(-17-3*(i-10),65,9),NORTH);
 }
 static String stockName(int i){return i<8?Armory.LABEL[i]:Workshop.SUPPLIES[i-8];}
 /** The button beside a chest: one block on from the second half. */
 static BlockPos key(Station s){return s.second().relative(s.front().getCounterClockWise());}
 /** South wall: netherite, mushroom, sand, forest, ice, parkour. */
 static BlockPos gate(int i){return new BlockPos(new int[]{-9,-6,-3,3,6,9}[i],66,11);}
 /** East wall: the eight bot settings and Resistance. */
 static BlockPos control(int i){return new BlockPos(13,66,-8+2*i);}
 static final BlockPos MENU=new BlockPos(-4,66,-10),KITS=new BlockPos(4,66,-10),RESTOCK=new BlockPos(-12,66,-4),STORES=new BlockPos(-12,66,4),CLEAR=new BlockPos(8,66,-10);
 static String kitName(int i){return i<0?Armory.KITS[-i-1]:Loadout.NAMES[i-1];}
 static void station(HubRoom h,BlockPos pos,Direction front,DyeColor color,String name,String sub){
  h.button(pos,front);h.sign(pos.above(),front,color,"",name,sub,"");
 }
 /** The east wall's setting signs (the Orbit map's own version of HubRoom.indicators). */
 static void settings(Training t){
  for(int i=0;i<9;i++){
   int v=t.options[i];
   t.room.sign(control(i).above(),WEST,v==0?LIGHT_GRAY:LIGHT_BLUE,"",i==8?"Resistance":HubRoom.LABELS[i],i==8?(v==0?"Off":"On"):HubRoom.VALUES[i][v],"");
  }
 }
 static void build(Training t){
  var h=t.room;
  for(int i=-5;i<=32;i++)if(i!=0){
   var b=kit(i);if(!t.shop.pair(b))throw new IllegalStateException("Blocked kit "+i+" "+b);
   String name=kitName(i);
   if(i==28)name="Pot no fire";if(i==30)name="Dia HT3";if(i==29)name="Cart HT3";if(i==10)name="Dia Vanilla";
   h.sign(b.first().above(),b.front(),i<0?LIME:i==32?RED:i%2==1?LIGHT_BLUE:PINK,"",i<0?"Custom":String.format("%02d",i),name,"");
   h.button(key(b),b.front());
  }
  for(int i=0;i<15;i++){
   var b=stock(i);if(!t.shop.pair(b))throw new IllegalStateException("Blocked stock "+i);
   var c=t.shop.contents(b);
   ItemStack[] a=i<8?h.items.supply[i]:t.shop.stock[i-8];
   for(int j=0;j<a.length;j++)c.setItem(j,a[j].copy());
   Protection.contents(c);c.setChanged();
   h.sign(b.first().above(),b.front(),LIGHT_BLUE,"",String.format("SUPPLY %02d",i+1),stockName(i),"");
   h.button(key(b),b.front());
  }
  for(int i=0;i<9;i++)h.button(control(i),WEST);
  settings(t);
  String[] names={"Netherite","Mushroom","Sand","Forest","Ice Circuit","Parkour"};
  for(int i=0;i<6;i++)station(h,gate(i),NORTH,i<4?LIGHT_BLUE:PINK,names[i],i==4?"/ice":i==5?"/parkour":"Arena 0"+(i+1));
  station(h,MENU,SOUTH,LIGHT_BLUE,"Kit menu","/kits");
  station(h,KITS,SOUTH,LIGHT_BLUE,"Kit room","/kitroom");
  station(h,RESTOCK,EAST,PINK,"Restock","/restock");
  station(h,STORES,EAST,PINK,"Supply room","/supplies");
  station(h,CLEAR,SOUTH,ORANGE,"Clear gear","and effects");
  h.set(new BlockPos(-8,65,-10),Blocks.ENDER_CHEST,SOUTH);
  h.sign(new BlockPos(-8,66,-10),SOUTH,WHITE,"","Ender chest","Personal","");
  h.sign(new BlockPos(0,67,11),NORTH,WHITE,"","Return","/hub","");
 }
}
