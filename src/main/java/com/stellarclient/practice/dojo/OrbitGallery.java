package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import static net.minecraft.core.Direction.*;
import static com.stellarclient.practice.dojo.Workshop.Station;
import static net.minecraft.world.item.DyeColor.*;

/**
 * Where everything sits in an Orbit hub. Two layouts:
 * LEGACY is the add-on era's spread-out hub (worlds marked summit.txt, like a hand-installed "Stellar Orbit");
 * HALL is Stellar's compact Orbit Hall (orbit_hub.txt, the map Stellar ships): one room around spawn with the
 * kits on the north and east walls, the supplies on the west wall, custom kits, arenas, courses and the bot
 * lab on the south wall and the forge benches north of spawn.
 * The map itself holds the chests, signs and buttons; build() only runs for a fresh map that has a setup.flag
 * (it writes supply templates, signs and buttons), never on a played world.
 */
final class OrbitGallery {
 static final OrbitGallery LEGACY=new OrbitGallery(true),HALL=new OrbitGallery(false);
 /** The hall's layout version: stellar_practice.txt and orbit_hub.txt say "layout 2". */
 static final int LAYOUT=2;
 final boolean legacy;
 /** Utility buttons: kit menu, kit room, restock menu, supply room, clear gear. */
 final BlockPos menu,kits,restock,stores,clear,ender;
 final Direction menuFace,kitsFace,restockFace,storesFace,clearFace,enderFace,gateFace,controlFace;
 /** The workshop anvils, repaired while you play in the hub. */
 final List<BlockPos> anvils=new ArrayList<>();
 /** /kitroom and /supplies arrivals: x, y, z, yaw. */
 final int[] gallery,supplies;
 /** Where the hub's floating titles hang: x, y, z, yaw for each. */
 final String[] titles;
 final double[][] titleAt;
 private OrbitGallery(boolean legacy){
  this.legacy=legacy;
  if(legacy){
   menu=new BlockPos(-4,66,-10);kits=new BlockPos(4,66,-10);restock=new BlockPos(-12,66,-4);stores=new BlockPos(-12,66,4);clear=new BlockPos(8,66,-10);ender=new BlockPos(-8,65,-10);
   menuFace=kitsFace=clearFace=enderFace=SOUTH;restockFace=storesFace=EAST;gateFace=NORTH;controlFace=WEST;
   for(int x:new int[]{-7,-4,4,7})for(int z:new int[]{-23,-21})anvils.add(new BlockPos(x,65,z));
   gallery=new int[]{0,65,-18,180};supplies=new int[]{-23,65,0,90};
   titles=new String[]{"K I T   G A L L E R Y","B O T   L A B","P L A Y","S U P P L I E S","ORBIT    /    32 KITS","S U P P L I E S"};
   titleAt=new double[][]{{.5,69.12,-8.5,0},{12.85,69.12,.5,90},{.5,69.12,10.85,180},{-11.85,69.12,.5,270},{.5,69.12,-29.8,0},{-31.8,69.12,.5,270}};
  }else{
   menu=new BlockPos(-7,66,-14);clear=new BlockPos(7,66,-14);ender=new BlockPos(0,65,-15);
   kits=new BlockPos(14,66,-1);restock=new BlockPos(-14,66,-1);stores=new BlockPos(-14,66,-8);
   menuFace=clearFace=enderFace=SOUTH;kitsFace=WEST;restockFace=storesFace=EAST;gateFace=controlFace=NORTH;
   for(int x:new int[]{-5,-4,4,5})anvils.add(new BlockPos(x,65,-9));
   gallery=new int[]{0,65,-11,180};supplies=new int[]{-11,65,-1,90};
   titles=new String[]{"K I T S   0 1 - 1 6","K I T S   1 7 - 3 2","S U P P L I E S","C U S T O M","P L A Y","B O T   L A B"};
   titleAt=new double[][]{{.5,69.2,-13.94,0},{14.94,69.2,-.5,90},{-13.94,69.2,-.5,270},{9.5,69.2,12.94,180},{.5,69.2,12.94,180},{-8.5,69.2,12.94,180}};
  }
 }
 /** North wall x of the eight kit stacks (span east), east and west walls' z (span south / north). */
 static final int[] NORTH_X={-13,-10,-6,-3,1,4,8,11},EAST_Z={-14,-11,-7,-4,0,3,7,10},WEST_Z={-12,-9,-5,-2,2,5,9,12};
 /** South wall x of the three custom stacks (span west). */
 static final int[] CUSTOM_X={13,10,7};
 /** Kit chests: 1-32 are the numbered kits, -1 to -5 the five custom chests. */
 Station kit(int i){
  if(legacy){
   if(i<0)return new Station(new BlockPos(new int[]{-4,-7,-10,6,9}[-i-1],65,-12),NORTH);
   int k=(i-1)/2,y=i%2==1?65:67;
   if(k<4)return new Station(new BlockPos(-13,y,-15-k*3),EAST);
   if(k<12)return new Station(new BlockPos(-12+(k-4)*3,y,-31),SOUTH);
   return new Station(new BlockPos(13,y,-27+(k-12)*3),WEST);
  }
  if(i<0){int k=-i-1;return new Station(new BlockPos(CUSTOM_X[k/2],k%2==0?65:67,13),NORTH);}
  int k=(i-1)/2,y=i%2==1?65:67;
  if(k<8)return new Station(new BlockPos(NORTH_X[k],y,-15),SOUTH);
  return new Station(new BlockPos(15,y,EAST_Z[k-8]),WEST);
 }
 /** Built-in supply chests: the old stockroom's 15, the hall's 24 (the 15, then OrbitStock's nine). */
 int supplyCount(){return legacy?15:24;}
 /** A built-in supply chest: the old west stockroom, or the hall's west wall, three high (north to south). */
 Station stock(int i){
  if(legacy){
   if(i<5)return new Station(new BlockPos(-31+3*i,65,-9),SOUTH);
   if(i<10)return new Station(new BlockPos(-33,65,7-(i-5)*3),EAST);
   return new Station(new BlockPos(-17-3*(i-10),65,9),NORTH);
  }
  return new Station(new BlockPos(-15,65+2*(i%3),WEST_Z[i/3]),EAST);
 }
 static String stockName(int i){return i<8?Armory.LABEL[i]:i<15?Workshop.SUPPLIES[i-8]:OrbitStock.NAMES[i-15];}
 /** The button beside a chest: one block on from the second half. */
 static BlockPos key(Station s){return s.second().relative(s.front().getCounterClockWise());}
 /** Netherite, mushroom, sand, forest, ice, parkour. */
 BlockPos gate(int i){return legacy?new BlockPos(new int[]{-9,-6,-3,3,6,9}[i],66,11):new BlockPos(new int[]{3,2,1,-1,-2,-3}[i],66,13);}
 /** The eight bot settings and Resistance. The hall's bot lab: two rows on the south wall. */
 BlockPos control(int i){
  if(legacy)return new BlockPos(13,66,-8+2*i);
  return i<5?new BlockPos(-5-2*i,67,13):new BlockPos(-5-2*(i-5),65,13);
 }
 static String kitName(int i){return i<0?Armory.KITS[-i-1]:Loadout.NAMES[i-1];}
 /** A wall sign: the hall's are warped wood, the old hub's dark oak. Keeps a sign already there. */
 void sign(HubRoom h,BlockPos pos,Direction front,DyeColor color,String... lines){
  if(legacy){h.sign(pos,front,color,lines);return;}
  var w=h.w;
  if(!(w.getBlockState(pos).getBlock() instanceof WallSignBlock))h.set(pos,Blocks.WARPED_WALL_SIGN,front);
  var list=new ArrayList<Component>();
  for(int i=0;i<4;i++)list.add(Component.literal(i<lines.length?lines[i]:""));
  if(!(w.getBlockEntity(pos) instanceof SignBlockEntity s))return;
  //? if >=26.3 {
  s.setText(new SignText(list,list,color,true),SignTextSlot.FRONT);
  //?} else
  /*s.setText(new SignText(list.toArray(new Component[0]),list.toArray(new Component[0]),color,true),true);*/
  s.setWaxed(true);s.setChanged();
  w.sendBlockUpdated(pos,w.getBlockState(pos),w.getBlockState(pos),3);
 }
 void station(HubRoom h,BlockPos pos,Direction front,DyeColor color,String name,String sub){
  h.button(pos,front);sign(h,pos.above(),front,color,"",name,sub,"");
 }
 /** The bot lab's setting signs (the Orbit map's own version of HubRoom.indicators). */
 void settings(Training t){
  for(int i=0;i<9;i++){
   int v=t.options[i];
   sign(t.room,control(i).above(),controlFace,v==0?LIGHT_GRAY:LIGHT_BLUE,"",i==8?"Resistance":HubRoom.LABELS[i],i==8?(v==0?"Off":"On"):HubRoom.VALUES[i][v],legacy?"":"click to change");
  }
 }
 static String shortName(int i){
  String name=kitName(i);
  if(i==28)name="Pot no fire";if(i==30)name="Dia HT3";if(i==29)name="Cart HT3";if(i==10)name="Dia Vanilla";
  return name;
 }
 /** A fresh map: the chests, supply templates, signs and buttons. */
 void build(Training t){
  var h=t.room;
  for(int i=-5;i<=32;i++)if(i!=0){
   var b=kit(i);if(!t.shop.pair(b))throw new IllegalStateException("Blocked kit "+i+" "+b);
  }
  for(int i=0;i<supplyCount();i++){
   var b=stock(i);if(!t.shop.pair(b))throw new IllegalStateException("Blocked stock "+i);
   var c=t.shop.contents(b);
   ItemStack[] a=i<8?h.items.supply[i]:i<15?t.shop.stock[i-8]:OrbitStock.chest(t.w,i-15);
   for(int j=0;j<a.length;j++)c.setItem(j,a[j].copy());
   Protection.contents(c);c.setChanged();
  }
  labels(t);
 }
 /** Every station's signs and buttons, and the Ender Chest. Chest contents stay as they are. */
 void labels(Training t){
  var h=t.room;
  for(int i=-5;i<=32;i++)if(i!=0){
   var b=kit(i);
   DyeColor color=i<0?LIME:i==32?RED:i%2==1?LIGHT_BLUE:PINK;
   if(legacy)sign(h,b.first().above(),b.front(),color,"",i<0?"Custom":String.format("%02d",i),shortName(i),"");
   else{
    sign(h,b.first().above(),b.front(),color,i<0?"CUSTOM "+(-i):String.format("KIT %02d",i),shortName(i),"",i<0?"":"/kit "+i);
    sign(h,b.second().above(),b.front(),WHITE,"","open: edit","button: equip","");
   }
   h.button(key(b),b.front());
  }
  for(int i=0;i<supplyCount();i++){
   var b=stock(i);
   if(legacy)sign(h,b.first().above(),b.front(),LIGHT_BLUE,"",String.format("SUPPLY %02d",i+1),stockName(i),"");
   else{
    sign(h,b.first().above(),b.front(),LIGHT_BLUE,String.format("SUPPLY %02d",i+1),stockName(i),"","infinite");
    sign(h,b.second().above(),b.front(),WHITE,"","left: stack","right: one","");
   }
   h.button(key(b),b.front());
  }
  for(int i=0;i<9;i++)h.button(control(i),controlFace);
  settings(t);
  String[] names={"Netherite","Mushroom","Sand","Forest","Ice Circuit","Parkour"};
  for(int i=0;i<6;i++)station(h,gate(i),gateFace,i<4?LIGHT_BLUE:PINK,names[i],i==4?"/ice":i==5?"/parkour":"Arena 0"+(i+1));
  station(h,menu,menuFace,LIGHT_BLUE,"Kit menu","/kits");
  station(h,kits,kitsFace,LIGHT_BLUE,"Kit room","/kitroom");
  station(h,restock,restockFace,PINK,"Restock","/restock");
  station(h,stores,storesFace,PINK,"Supply room","/supplies");
  station(h,clear,clearFace,ORANGE,"Clear gear","and effects");
  h.set(ender,Blocks.ENDER_CHEST,enderFace);
  sign(h,ender.above(),enderFace,WHITE,"","Ender chest","Personal","");
  if(legacy)sign(h,new BlockPos(0,67,11),NORTH,WHITE,"","Return","/hub","");
 }
}
