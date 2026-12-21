package com.stellarclient.practice.dojo;
import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Mace Smash: plain macing. The bot has no shield; land the mace on it while you fall. Each attempt starts held
 * above it (any input drops you) or on the floor beside it with wind charges (launch, then smash on the way down),
 * or a mix. The bot stands still, strafes, walks circles around the middle, or a new one each attempt; the drop
 * height can be fixed or random. A smash has to come from at least DrillScore.smashHeight(level) blocks, more at
 * each level, and scores DrillScore.elytraPoints (damage and height). Landing without a hit, gliding, the wrong
 * weapon or a hit from too low are misses.
 */
final class DrillMaceSmash extends Drill {
 static final int[] HEIGHTS={6,10,15,25};
 static final int HELD=0,WIND=1,MIXED=2,RANDOM=4,STILL=0,STRAFE=1,CIRCLE=2,ANY=3;
 int start=HELD,height=10,move=STILL,rest,releasedAt=-1,lastPoints=-1;
 boolean airborne,judged,released;
 double peak;
 float bestDamage;
 final Random rng=new Random();
 DrillMaceSmash(OrbitDrills d){super(d);}
 @Override String id(){return "smash";}
 @Override String goal(){return "Mace smash the bot while you fall: drop from the hold or launch with a wind charge. No shield, but it moves.";}
 @Override List<Opt> options(){
  return List.of(
   new Opt("start","Start",MIXED,"Held above the bot (any input drops you), on the floor with wind charges, or a new one every attempt.","Held above the bot","Wind charge launch","Mixed"),
   new Opt("height","Drop height",RANDOM,"How high the hold is. Random: a new height every attempt.","6 blocks","10 blocks","15 blocks","25 blocks","Random"),
   new Opt("bot","Bot",ANY,"What the bot does.","Standing still","Strafing","Walking circles","Random"),
   RESET);
 }
 @Override int size(){return 12;}
 double needed(){return lv(1.5,2,3,4,5,6,7,8,9,10);}
 @Override String levelInfo(){return "smash from "+DrillScore.one(needed())+"+ blocks";}
 @Override void build(){d.put(0,0,0,OrbitDrills.concrete("red"));d.put(0,0,3,OrbitDrills.concrete("lime"));}
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  d.give(0,t.room.items.ench(MACE,DENSITY,5));
  d.give(1,WIND_CHARGE,16);
  d.give(2,t.room.items.ench(NETHERITE_SWORD,SHARPNESS,5));
 }
 @Override void begin(){
  if(bot()==null)d.bot(0,0,0,Armory.DIAMOND,true,false);
  reset();
 }
 void pick(){
  int o=opt("start");start=o==MIXED?(rng.nextInt(10)<6?HELD:WIND):o;
  int h=opt("height");height=h==RANDOM?HEIGHTS[rng.nextInt(HEIGHTS.length)]:HEIGHTS[h];
  int b=opt("bot");move=b==ANY?rng.nextInt(3):b;
 }
 void reset(){
  d.refresh(bot());
  judged=false;airborne=false;released=false;peak=0;rest=0;releasedAt=-1;
  pick();
  var p=p();p.stopFallFlying();
  if(p.getInventory().countItem(WIND_CHARGE)<8)kit();
  d.sync();
  var b=bot();
  if(start==HELD){
   var eye=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1+height+1.62,OrbitDrills.Z+1.8);
   var at=b==null?eye:b.position().add(0,1,0);
   d.hold(0,1+height,1.3,180,pitch(eye,at),DrillHold.RELEASE_ANY);
  }else d.tp(0,1,3,180,60);
  d.bar((start==HELD?"Held, "+height+" blocks":"Wind charge launch")+"   /   bot "+switch(move){case STRAFE->"strafing";case CIRCLE->"walking circles";default->"standing still";});
 }
 @Override void released(String input){released=true;releasedAt=age;d.bar("Dropping!   Smash it with the mace");}
 @Override void tick(){
  var p=p();
  var b=bot();
  if(b!=null){
   double x=0,z=0;
   if(move==STRAFE)x=2.2*Math.sin(age*.05);
   else if(move==CIRCLE){x=2.5*Math.cos(age*.04);z=2.5*Math.sin(age*.04);}
   b.fixed=new Vec3(OrbitDrills.X+.5+x,OrbitDrills.Y+1,OrbitDrills.Z+.5+z);
  }
  if(d.held()&&!judged)return;
  if(!p.onGround()){if(!airborne){airborne=true;peak=0;}peak=Math.max(peak,fall(p));}
  else if(airborne){
   airborne=false;
   // A little jump on the floor is not an attempt; a drop or a launch is.
   if(!judged&&(start==HELD||peak>2))miss("MISSED","You landed without hitting the bot"+(b==null?".":", "+DrillScore.one(Drill.flat(p.position(),b.position()))+" blocks away."));
  }
  if(judged&&++rest>=pause(opt("reset"))&&(start==HELD||p.onGround()))reset();
  if(!judged&&start==WIND&&age%40==0&&!airborne)d.bar("Wind charge at your feet, then smash the bot on the way down");
 }
 void miss(String big,String why){judged=true;rest=0;lastPoints=0;judge(false,big,why);}
 @Override void hurt(float dealt,boolean shield){
  var p=p();
  if(d.held()){d.unhold();released=true;}
  if(judged)return;
  double h=Math.max(peak,fall(p));
  if(!holds(p,MACE)){miss("NO MACE","Smash with the mace: that was the "+p.getMainHandItem().getHoverName().getString()+".");return;}
  if(p.isFallFlying()){miss("STILL GLIDING","A mace only smashes once you stop gliding.");return;}
  if(h<1.5){miss("NO SMASH","Hit while falling at least 1.5 blocks.");return;}
  if(h<needed()){
   judged=true;rest=0;lastPoints=0;
   judge(false,"TOO LOW","Smashed from "+DrillScore.one(h)+" blocks. Level "+level+" needs "+DrillScore.one(needed())+".");
   return;
  }
  judged=true;rest=0;
  int points=DrillScore.elytraPoints(h,dealt);lastPoints=points;
  bestDamage=Math.max(bestDamage,dealt);
  boolean record=d.personalBest(id(),points);
  judge(true,record?"NEW BEST":"SMASH",points+" points   "+DrillScore.one(h)+" blocks   "+DrillScore.one(dealt)+" damage");
 }
 @Override String extra(){return (lastPoints>=0?"Last "+lastPoints+" pts":"")+(bestDamage>0?"   Best "+DrillScore.one(bestDamage)+" dmg":"");}
 @Override String debug(){return "judged="+judged+" held="+d.held()+" start="+start+" height="+height+" move="+move+" points="+lastPoints;}
}
