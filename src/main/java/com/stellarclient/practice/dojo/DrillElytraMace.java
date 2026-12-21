package com.stellarclient.practice.dojo;
import java.util.List;
import java.util.Random;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Elytra Mace: you start held high in the air (a setting) with the chestplate on and the elytra on your hotbar (or
 * the other way round), the bot on the ground ahead. The moment you give any input (move, jump, use a rocket or
 * put on the elytra, attack or lunge) you are let go. Glide in, swap the elytra for the chestplate above the bot and
 * smash it with the mace: a mace hit only smashes once you stop gliding.
 *
 * Every attempt ends, and you are held at the start again, when you hit the bot, hit its shield, land, or run out
 * of time (10 seconds by default). Each smash scores DrillScore.elytraPoints (damage and height); the rest are misses
 * with how close you got. With the bot's shield up (a setting) an axe is in your kit: axe it down, then the mace.
 */
final class DrillElytraMace extends Drill {
 static final int[] HEIGHTS={20,30,45},DISTS={12,20,28},TIMERS={5,10,15,20};
 boolean out,judged,shieldUp;
 int rest,lastPoints=-1,releasedAt,disabled=-1;
 double peak,closest;
 float bestDamage;
 final Random rng=new Random();
 DrillElytraMace(OrbitDrills d){super(d);}
 @Override String id(){return "elytramace";}
 @Override String goal(){return "You hang high above the range. Any input lets you go: glide in, swap to the chestplate above the bot and mace smash it.";}
 @Override List<Opt> options(){
  return List.of(
   new Opt("wear","Start wearing",0,"What is on your chest when the hold begins; the other one is on your hotbar.","Chestplate","Elytra"),
   new Opt("height","Start height",1,"How high the hold is.","20 blocks","30 blocks","45 blocks"),
   new Opt("distance","Bot distance",1,"How far ahead the bot stands.","12 blocks","20 blocks","28 blocks"),
   new Opt("shield","Bot shield",0,"A raised shield blocks the mace: an axe is in your kit to take it down.","No shield","Shield up","Random"),
   new Opt("timer","Time limit",1,"How long you have after you let go.","5 s","10 s","15 s","20 s"),
   RESET);
 }
 int height(){return HEIGHTS[opt("height")];}
 int dist(){return DISTS[opt("distance")];}
 @Override int size(){return dist()+6;}
 @Override boolean shield(){return shieldUp;}
 /** The smash has to come from at least this high: higher at each level. */
 double needed(){return DrillScore.elytraHeight(level);}
 @Override String levelInfo(){return "smash from "+DrillScore.one(needed())+"+ blocks";}
 @Override void build(){
  // A target ring around the bot, and a marker under the start.
  for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
   double r=Math.hypot(x,z);
   if(r>2.5&&r<3.5)d.put(x,0,z,OrbitDrills.concrete("red"));
   else if(r<1.5)d.put(x,0,z,OrbitDrills.concrete("white"));
  }
  d.put(0,0,dist(),OrbitDrills.concrete("lime"));
 }
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  boolean elytra=opt("wear")==1;
  d.wear(EquipmentSlot.CHEST,elytra?ELYTRA:NETHERITE_CHESTPLATE);
  d.give(0,t.room.items.ench(MACE,DENSITY,5));
  d.give(1,elytra?NETHERITE_CHESTPLATE:ELYTRA,1);
  d.give(2,FIREWORK_ROCKET,16);
  d.give(3,WIND_CHARGE,16);
  if(opt("shield")!=0)d.give(4,NETHERITE_AXE,1);
 }
 @Override void begin(){
  if(bot()==null)d.bot(0,0,0,Armory.DIAMOND,false,opt("shield")!=0);
  reset();
 }
 void reset(){
  var b=bot();
  d.refresh(b);
  shieldUp=switch(opt("shield")){case 1->true;case 2->rng.nextBoolean();default->false;};
  if(b!=null&&!shieldUp&&b.isUsingItem())b.stopUsingItem();
  out=judged=false;rest=0;peak=0;closest=Double.MAX_VALUE;disabled=-1;
  var p=p();
  p.stopFallFlying();
  kit();d.sync();
  var eye=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1+height()+1.62,OrbitDrills.Z+.5+dist());
  var at=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1,OrbitDrills.Z+.5);
  d.hold(0,1+height(),dist(),180,pitch(eye,at),DrillHold.RELEASE_ANY);
  if(opt("shield")==2)d.bar(shieldUp?"Shield up this time: axe first":"No shield this time");
 }
 int limit(){return TIMERS[opt("timer")]*20;}
 @Override void released(String input){
  if(judged)return;
  out=true;releasedAt=age;peak=0;
  d.bar("Go!   "+TIMERS[opt("timer")]+" seconds");
 }
 @Override void tick(){
  var p=p();
  if(out&&!judged){
   peak=Math.max(peak,fall(p));
   var b=bot();
   if(b!=null)closest=Math.min(closest,Drill.flat(p.position(),b.position()));
   int left=limit()-(age-releasedAt);
   if(left<=0)miss("TIME","Out of time: "+TIMERS[opt("timer")]+" s. Closest "+DrillScore.one(closest)+" blocks from the bot.");
   else if(age-releasedAt>3&&(p.onGround()||p.isInWater()))miss("MISSED","Landed "+DrillScore.one(closest)+" blocks from the bot at the closest.");
   else if(left%20==0&&left<=60)d.click(1.4f);
   if(!judged&&disabled>=0&&age-disabled>DrillScore.STUN_WINDOW&&!down())disabled=-1;
  }
  if(judged&&++rest>=pause(opt("reset")))reset();
  if(!out&&!judged&&age%40==0)d.bar("Move, jump or use a rocket to let go");
 }
 boolean down(){var b=bot();return b!=null&&b.getCooldowns().isOnCooldown(b.getOffhandItem());}
 void miss(String big,String why){
  judged=true;rest=0;lastPoints=0;
  judge(false,big,why);
 }
 @Override void offRange(){
  if(!judged)miss("MISSED","Off the range"+(closest<1e6?": "+DrillScore.one(closest)+" blocks from the bot at the closest.":"."));
  reset();
 }
 @Override void hurt(float dealt,boolean shield){
  var p=p();
  if(judged)return;
  if(!out){out=true;releasedAt=age;}
  double height=Math.max(peak,fall(p));
  boolean mace=holds(p,MACE);
  // The axe taking the raised shield down is the start of the combo, not the end of the attempt.
  if(!mace&&shield&&holds(p,NETHERITE_AXE)){disabled=now();d.bar("Shield down!   Mace now");return;}
  if(shield&&dealt<=0){miss("BLOCKED","You hit the bot's shield."+(opt("shield")!=0?" Axe it down first, then the mace.":""));return;}
  if(!mace){miss("NO MACE","Smash with the mace: that was the "+p.getMainHandItem().getHoverName().getString()+".");return;}
  if(p.isFallFlying()){miss("STILL GLIDING","Swap the elytra for the chestplate before you hit.");return;}
  if(height<1.5){miss("NO SMASH","Hit while falling at least 1.5 blocks.");return;}
  judged=true;rest=0;
  if(height<needed()){
   lastPoints=0;
   judge(false,"TOO LOW","Smashed from "+DrillScore.one(height)+" blocks. Level "+level+" needs "+DrillScore.one(needed())+": swap off the elytra higher up.");
   return;
  }
  int points=DrillScore.elytraPoints(height,dealt);lastPoints=points;
  bestDamage=Math.max(bestDamage,dealt);
  boolean record=d.personalBest(id(),points);
  judge(true,record?"NEW BEST":"SMASH",points+" points   "+DrillScore.one(height)+" blocks   "+DrillScore.one(dealt)+" damage   "+DrillScore.one((age-releasedAt)/20.0)+" s");
 }
 @Override String stats(){return "Accuracy "+wins+"/"+tries+" ("+DrillScore.percent(wins,tries)+"%)";}
 @Override String extra(){
  String time=out&&!judged?Math.max(0,(limit()-(age-releasedAt)+19)/20)+" s left   ":"";
  return time+(lastPoints>=0?"Last "+lastPoints+" pts":"")+(bestDamage>0?"   Best "+DrillScore.one(bestDamage)+" dmg":"");
 }
 @Override String debug(){return "out="+out+" judged="+judged+" held="+d.held()+" points="+lastPoints+" closest="+DrillScore.one(closest>1e6?-1:closest);}
}
