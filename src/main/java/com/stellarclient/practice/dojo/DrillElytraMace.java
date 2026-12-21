package com.stellarclient.practice.dojo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Elytra Mace: launch from the tower (36 blocks up), glide toward the bot 32 blocks away, swap the elytra for the
 * chestplate above it and smash with the mace. A mace hit only smashes once you stop gliding. Each hit scores
 * DrillScore.elytraPoints (damage and height); a landing or a fall off the range is a miss, with how close you got.
 * Accuracy is hits out of runs.
 */
final class DrillElytraMace extends Drill {
 static final int TOWER=36,TZ=20,BZ=-12;
 boolean out,judged,air;
 int rest,lastPoints=-1;
 double peak,closest;
 float bestDamage;
 DrillElytraMace(OrbitDrills d){super(d);}
 @Override String id(){return "elytramace";}
 @Override String goal(){return "Glide from the tower, swap to the chestplate above the bot and mace smash it.";}
 @Override int size(){return 24;}
 double needed(){return DrillScore.elytraHeight(level);}
 @Override String levelInfo(){return "smash from "+DrillScore.one(needed())+"+ blocks";}
 @Override void build(){
  d.fill(0,1,TZ,0,TOWER-1,TZ,Blocks.QUARTZ_PILLAR);
  d.fill(-2,TOWER,TZ-2,2,TOWER,TZ+2,Blocks.SMOOTH_QUARTZ);
  d.put(0,TOWER,TZ-2,Blocks.SEA_LANTERN);
  // A target ring around the bot.
  for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
   double r=Math.hypot(x,z);
   if(r>2.5&&r<3.5)d.put(x,0,BZ+z,OrbitDrills.concrete("red"));
   else if(r<1.5)d.put(x,0,BZ+z,OrbitDrills.concrete("white"));
  }
 }
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  d.wear(EquipmentSlot.CHEST,ELYTRA);
  d.give(0,t.room.items.ench(MACE,DENSITY,5));
  d.give(1,NETHERITE_CHESTPLATE,1);
  d.give(2,FIREWORK_ROCKET,16);
  d.give(3,WIND_CHARGE,16);
 }
 @Override void begin(){
  if(bot()==null)d.bot(0,BZ,0,Armory.DIAMOND,false,false);
  reset();
 }
 void reset(){
  d.refresh(bot());
  out=judged=air=false;rest=0;peak=0;closest=Double.MAX_VALUE;
  d.tp(0,TOWER+1,TZ,180,10);
 }
 @Override void tick(){
  var p=p();
  if(!out&&!judged&&(p.getY()<OrbitDrills.Y+TOWER-.5||Drill.flat(p.position(),Vec3.atCenterOf(d.at(0,0,TZ)))>3.5))out=true;
  if(out&&!judged){
   peak=Math.max(peak,fall(p));
   var b=bot();
   if(b!=null)closest=Math.min(closest,Drill.flat(p.position(),b.position()));
   // A landing only after you were really in the air (right after a teleport the old on-ground state can linger).
   if(!p.onGround())air=true;
   if(age>5&&air&&(p.onGround()||p.isInWater()))miss("Landed "+DrillScore.one(closest)+" blocks from the bot at the closest.");
  }
  if(judged&&++rest>=40){kit();d.sync();reset();}
  if(!out&&age%40==0)d.bar("Jump off, glide, swap to the chestplate over the bot, then smash");
 }
 void miss(String why){
  judged=true;rest=0;lastPoints=0;
  judge(false,"MISSED",why);
 }
 @Override void offRange(){
  if(!judged)miss("Off the range"+(closest<1e6?": "+DrillScore.one(closest)+" blocks from the bot at the closest.":"."));
  kit();d.sync();reset();
 }
 @Override void hurt(float dealt,boolean shield){
  var p=p();
  if(judged||!out||!holds(p,MACE))return;
  double height=Math.max(peak,fall(p));
  if(p.isFallFlying()){d.bar("Still gliding: swap the elytra for the chestplate before you hit");return;}
  if(height<1.5){d.bar("Not a smash: hit while falling");return;}
  judged=true;rest=0;
  if(height<needed()){
   lastPoints=0;
   judge(false,"TOO LOW","Smashed from "+DrillScore.one(height)+" blocks. Level "+level+" needs "+DrillScore.one(needed())+": swap off the elytra higher up.");
   return;
  }
  int points=DrillScore.elytraPoints(height,dealt);lastPoints=points;
  bestDamage=Math.max(bestDamage,dealt);
  boolean record=d.personalBest(id(),points);
  judge(true,record?"NEW BEST":"SMASH",points+" points   "+DrillScore.one(height)+" blocks   "+DrillScore.one(dealt)+" damage");
 }
 @Override String stats(){return "Accuracy "+wins+"/"+tries+" ("+DrillScore.percent(wins,tries)+"%)";}
 @Override String extra(){return (lastPoints>=0?"Last "+lastPoints+" pts":"")+(bestDamage>0?"   Best "+DrillScore.one(bestDamage)+" dmg":"");}
 @Override String debug(){return "out="+out+" judged="+judged+" points="+lastPoints+" closest="+DrillScore.one(closest>1e6?-1:closest);}
}
