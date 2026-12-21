package com.stellarclient.practice.dojo;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Lunge Swap (Minecraft 1.21.11+, spears): jab with the Lunge spear to dash at the bot, swap to another weapon on
 * the hotbar and finish with it. A lunge is the dash itself: holding a spear (now or a tick ago) and moving faster
 * than any sprint (over LUNGE_SPEED blocks a tick). The finishing hit must come within DrillScore.LUNGE_WINDOW
 * ticks. Feedback: how long after the lunge you swapped and hit, the damage, and Perfect / Good / Slow.
 */
final class DrillLungeSwap extends Drill {
 static final double LUNGE_SPEED=.75;
 /** Drill age of the lunge, the swap and the hit in this attempt (-1: not yet). */
 int lunge=-1,swap=-1,rest,skip,lastHit=-1;
 boolean judged,wasSpear,jabbed;
 double speed;
 Vec3 last;
 DrillLungeSwap(OrbitDrills d){super(d);}
 @Override String id(){return "lungeswap";}
 int window(){return DrillScore.lungeWindow(level);}
 @Override String levelInfo(){return "finish within "+DrillScore.ms(window())+" of the lunge";}
 @Override String goal(){return "Lunge at the bot with the spear, swap weapons mid-dash and finish the hit.";}
 @Override void build(){
  // The lane: a light strip from the start pad to the bot.
  for(int z=0;z<=9;z++)d.put(0,0,z,z==9?OrbitDrills.concrete("lime"):OrbitDrills.concrete("light_gray"));
  d.put(0,0,-1,OrbitDrills.concrete("red"));
 }
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  // Spears and Lunge are 1.21.11+; the drill is not offered below that (OrbitDrills.available).
  //? if >=1.21.11
  d.give(0,t.room.items.ench(NETHERITE_SPEAR,LUNGE,3));
  d.give(1,NETHERITE_SWORD,1);
  d.give(2,NETHERITE_AXE,1);
  d.give(3,MACE,1);
 }
 @Override void begin(){
  if(bot()==null)d.bot(0,-1,0,Armory.DIAMOND,false,false);
  reset();
 }
 void reset(){
  d.refresh(bot());
  lunge=swap=-1;judged=jabbed=false;rest=0;speed=0;skip=3;
  d.tp(0,1,9,180,5);last=null;
 }
 @Override void tick(){
  var p=p();
  boolean spearNow=spear(p.getMainHandItem());
  var pos=p.position();
  double v=last==null||skip>0?0:Math.hypot(pos.x-last.x,pos.z-last.z);
  last=pos;if(skip>0)skip--;
  if(!judged&&lunge<0&&(spearNow||wasSpear)&&v>LUNGE_SPEED){lunge=age;speed=v;swap=spearNow?-1:age;d.bar("Lunge!   Swap and hit");}
  if(lunge>=0&&!judged){
   speed=Math.max(speed,v);
   if(swap<0&&!spearNow)swap=age;
   if(age-lunge>window())
    finish(false,"MISSED",jabbed&&swap<0?"Only the spear hit. Swap to another weapon to finish.":"No finishing hit within "+DrillScore.ms(window())+" of the lunge"+(swap>=0?" (swapped after "+DrillScore.ms(swap-lunge)+")":"."));
  }
  wasSpear=spearNow;
  if(judged&&++rest>=30)reset();
  if(!judged&&lunge<0&&age%40==0)d.bar("Sprint, jab with the spear to lunge, then swap and hit");
 }
 void finish(boolean good,String big,String sub){judged=true;rest=0;judge(good,big,sub);}
 @Override void hurt(float dealt,boolean shield){
  var p=p();
  if(judged)return;
  if(spear(p.getMainHandItem())){jabbed=true;return;}
  if(lunge<0){d.bar("Lunge first: jab with the spear while you sprint");return;}
  int hit=now()-lunge;
  if(swap<0)swap=now();
  lastHit=hit;
  String rating=DrillScore.lungeSwap(hit,window());
  String sub=rating+"   swap "+DrillScore.ms(swap-lunge)+"   hit "+DrillScore.ms(hit)+" after the lunge   "+DrillScore.one(dealt)+" damage   "+p.getMainHandItem().getHoverName().getString();
  boolean good=!rating.equals("Missed");
  finish(good,good?"Lunge swap".toUpperCase(java.util.Locale.ROOT):"TOO SLOW",sub);
  if(good)d.personalBest(id(),streak);
 }
 @Override String extra(){return lastHit>=0?"Last hit "+DrillScore.ms(lastHit):"";}
 @Override String debug(){return "lunge="+lunge+" swap="+swap+" judged="+judged+" speed="+DrillScore.one(speed);}
}
