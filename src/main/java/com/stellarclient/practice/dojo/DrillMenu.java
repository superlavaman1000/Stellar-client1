package com.stellarclient.practice.dojo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static net.minecraft.ChatFormatting.*;
import static net.minecraft.world.item.Items.*;

/** /drills: one tile per drill (Lunge Swap shows as needing 1.21.11 below that). Click starts it. */
final class DrillMenu extends ChestMenu {
 static final int[] SLOTS={10,11,12,13,14,15,16};
 final OrbitDrills d;
 /** The drill picked (an OrbitDrills id), or null. */
 String selection;
 static void open(OrbitDrills d){
  d.t.p.openMenu(new SimpleMenuProvider((id,inv,viewer)->new DrillMenu(id,inv,d),Component.literal("Stellar Orbit   /   Drills")));
 }
 static String about(String id){
  return switch(id){
   case "stunslam"->"Axe the shield down, mace smash in the stun window";
   case "lungeswap"->"Spear lunge, then hotbar-swap to finish";
   case "breachswap"->"Swap to a Breach mace on an armoured bot";
   case "elytramace"->"Glide, swap off the elytra, smash from height";
   case "clutch"->"Random falls: water, cobweb, ladder, wind charge";
   case "aim"->"Flick: click "+DrillScore.FLICK_TARGETS+" popping targets";
   default->"Tracking: keep your crosshair on a moving target";
  };
 }
 static Item icon(String id){
  return switch(id){
   case "stunslam"->NETHERITE_AXE;
   case "lungeswap"->/*? if >=1.21.11 {*/OrbitDrills.available(id)?NETHERITE_SPEAR:BARRIER/*?} else {*//*BARRIER*//*?}*/;
   case "breachswap"->MACE;
   case "elytramace"->ELYTRA;
   case "clutch"->WATER_BUCKET;
   case "aim"->TARGET;
   default->ENDER_EYE;
  };
 }
 static SimpleContainer page(OrbitDrills d){
  var grid=new SimpleContainer(27);
  for(int i=0;i<27;i++)grid.setItem(i,Library.tile(STAINED_GLASS_PANE.gray()," ",DARK_GRAY));
  for(int i=0;i<OrbitDrills.IDS.length;i++){
   String id=OrbitDrills.IDS[i];
   boolean ok=OrbitDrills.available(id);
   Integer best=d.best.get(id);
   var s=ok?Library.tile(icon(id),OrbitDrills.NAMES[i],i<4?LIGHT_PURPLE:i==4?AQUA:GREEN,about(id),best==null?"No best yet":"Best "+best,"Level "+d.level(id)+"/"+DrillScore.MAX_LEVEL+" (adapts as you play)","/drill "+(id.equals("aimtracking")?"aim tracking":id),"Click to start")
    :Library.tile(BARRIER,OrbitDrills.NAMES[i],GRAY,"Needs Minecraft 1.21.11 or newer (spears)");
   if(d.drill!=null&&d.drill.id().equals(id))s.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
   grid.setItem(SLOTS[i],s);
  }
  grid.setItem(18,Library.tile(BOOK,"Drills",AQUA,"Each drill brings its own kit.","Levels go up when you do well","and down when it's too hard.","/drill level 1-10 picks one.","Your gear comes back when you leave.","/retry starts over, /hub leaves."));
  grid.setItem(26,Library.tile(BARRIER,"Close",RED,"Keep going"));
  return grid;
 }
 DrillMenu(int id,Inventory inventory,OrbitDrills d){
  super(MenuType.GENERIC_9x3,id,inventory,page(d),3);
  this.d=d;
 }
 @Override public ItemStack quickMoveStack(Player viewer,int slot){return ItemStack.EMPTY;}
 @Override public void clicked(int slot,int button,ContainerInput type,Player viewer){
  if(viewer!=d.t.p||selection!=null)return;
  if(type==ContainerInput.PICKUP||type==ContainerInput.QUICK_MOVE){
   if(slot==26)selection="";
   for(int i=0;i<SLOTS.length;i++)if(SLOTS[i]==slot&&OrbitDrills.available(OrbitDrills.IDS[i]))selection=OrbitDrills.IDS[i];
  }
  if(selection==null)broadcastFullState();
 }
}
