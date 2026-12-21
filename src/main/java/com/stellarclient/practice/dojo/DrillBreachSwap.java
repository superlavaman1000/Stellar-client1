package com.stellarclient.practice.dojo;
import net.minecraft.world.level.block.Blocks;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Breach Swap: the bot wears netherite with Protection IV. Open with the sword (or axe), then swap to the Breach
 * mace and hit again, within DrillScore.BREACH_WINDOW ticks. The breach hit lands when it does damage: too soon
 * after the opening hit and Minecraft's hurt cooldown swallows it. Feedback: how fast you swapped, the gap between
 * the hits, the damage, and Fast / Good / Slow.
 */
final class DrillBreachSwap extends Drill {
 /** Drill age of the opening hit and of the mace coming into your hand (-1: not yet). */
 int opened=-1,swapped=-1,lastGap=-1;
 float opening,bestHit;
 DrillBreachSwap(OrbitDrills d){super(d);}
 @Override String id(){return "breachswap";}
 @Override String goal(){return "Hit with the sword, swap to the Breach mace and land the armour-piercing hit.";}
 @Override int size(){return 10;}
 int window(){return DrillScore.breachWindow(level);}
 @Override String levelInfo(){return "mace hit within "+DrillScore.ms(window())+" of the opening hit";}
 @Override void build(){d.put(0,0,0,OrbitDrills.concrete("red"));d.put(0,0,3,OrbitDrills.concrete("lime"));}
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  d.give(0,t.room.items.ench(NETHERITE_SWORD,SHARPNESS,5));
  d.give(1,t.room.items.ench(MACE,BREACH,4));
  d.give(2,NETHERITE_AXE,1);
 }
 @Override void begin(){
  if(bot()==null)d.bot(0,0,0,Armory.NETHER,true,false);
  d.refresh(bot());opened=swapped=-1;
  d.tp(0,1,3,180,10);
 }
 @Override void tick(){
  var p=p();
  if(opened>=0){
   if(swapped<0&&holds(p,MACE))swapped=age;
   if(age-opened>window()){
    opened=-1;
    judge(false,"NO BREACH HIT","Swap to the mace and hit within "+DrillScore.ms(window())+" of the opening hit.");
    d.refresh(bot());
   }
  }else if(age%40==0)d.bar("Open with the sword, then swap to the Breach mace");
 }
 @Override void hurt(float dealt,boolean shield){
  var p=p();
  if(!holds(p,MACE)){opened=now();swapped=-1;opening=dealt;d.bar("Opening hit "+DrillScore.one(dealt)+"   Swap to the mace");return;}
  if(opened<0){d.bar("Open with the sword first, then the mace");return;}
  int gap=now()-opened;
  int swap=(swapped<0?now():swapped)-opened;
  boolean landed=dealt>.01f;
  String rating=DrillScore.breachSwap(gap,landed);
  lastGap=gap;opened=-1;
  if(landed&&gap>window()){
   judge(false,"TOO SLOW",DrillScore.ms(gap)+" after the opening hit. Level "+level+" needs "+DrillScore.ms(window())+".");
  }else if(landed){
   bestHit=Math.max(bestHit,dealt);
   judge(true,"BREACH HIT",rating+"   "+DrillScore.one(dealt)+" damage through netherite   swap "+DrillScore.ms(swap)+"   "+DrillScore.ms(gap)+" after the opening hit");
   d.personalBest(id(),streak);
  }else if(rating.equals("Too soon"))judge(false,"TOO SOON",
   "The hurt cooldown swallowed it: "+DrillScore.ms(gap)+" after the opening hit. Wait "+DrillScore.ms(DrillScore.HURT_COOLDOWN)+".");
  else judge(false,"NO DAMAGE","The mace hit did no damage "+DrillScore.ms(gap)+" after the opening hit.");
  d.refresh(bot());
 }
 @Override String extra(){return lastGap>=0?"Last "+DrillScore.ms(lastGap)+(bestHit>0?"   Best hit "+DrillScore.one(bestHit):""):"";}
 @Override String debug(){return "opened="+opened+" swapped="+swapped+" gap="+lastGap+" best="+DrillScore.one(bestHit);}
}
