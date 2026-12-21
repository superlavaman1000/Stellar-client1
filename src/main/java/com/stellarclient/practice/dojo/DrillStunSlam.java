package com.stellarclient.practice.dojo;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Stun Slam: the bot holds its shield up. Take the shield down with the axe while you fall, then swap to the
 * mace and smash before you land. The mace hit has to come within the stun window (a setting) of the disable;
 * true stun slams land in the same tick.
 *
 * Start (a setting): held in the air above the bot (the default: you hang there until you press anything, then
 * drop, and every attempt starts the same), a wind charge launch from the floor beside it, or the old ledge.
 * With the spear (1.21.11+, a setting) you start further out with a Lunge spear: lunge in, axe, mace.
 * Verdicts: too early (the shield was still up), too late (landed first, or the window passed), no smash
 * (the mace hit while not falling), or a stun slam rated Perfect / Good / Late by the gap.
 */
final class DrillStunSlam extends Drill {
 static final int[] HEIGHTS={4,6,10,15},WINDOWS={1,4,10};
 /** When the shield went down in this attempt (drill age), or -1. */
 int disabled=-1,rest,lastGap=-1;
 boolean airborne,judged,wasDown,released,lunged;
 double peak;
 DrillStunSlam(OrbitDrills d){super(d);}
 @Override String id(){return "stunslam";}
 @Override String goal(){
  return switch(opt("start")){
   case 0->"You hang above the bot. Press anything to drop, axe the shield down, then mace smash before you land.";
   case 1->"Launch with a wind charge, axe the shield down on the way down, then mace smash before you land.";
   default->"Drop from the ledge, axe the shield down, then mace smash before you land.";
  };
 }
 static boolean spears(){return OrbitDrills.available("lungeswap");}
 @Override List<Opt> options(){
  var list=new ArrayList<Opt>();
  list.add(new Opt("start","Start",0,"Where each attempt begins. Held: you hang still until any input.","Held above the bot","Wind charge launch","Ledge drop"));
  list.add(new Opt("height","Drop height",1,"How high above the bot the hold is (Held start).","4 blocks","6 blocks","10 blocks","15 blocks"));
  // Spears are 1.21.11+: below that the setting isn't offered at all.
  if(spears())list.add(new Opt("spear","Spear",0,"A Lunge spear in your kit, and the start further out: lunge in, then axe and mace.","No spear","Lunge spear"));
  list.add(new Opt("window","Stun window",2,"How soon after the disable the mace must land to count.","Strict (same tick)","Normal (4 ticks)","Lenient (10 ticks)"));
  list.add(new Opt("bot","Bot",0,"Whether the bot stands still or strafes side to side.","Standing still","Strafing"));
  list.add(RESET);
  return list;
 }
 boolean spear(){return spears()&&opt("spear")==1;}
 /** The stun window: the setting is the most it gets, and the level tightens it as you improve. */
 int window(){return Math.min(WINDOWS[opt("window")],DrillScore.stunWindow(level));}
 @Override boolean shield(){return true;}
 @Override String levelInfo(){
  return "window "+DrillScore.ms(window())+(level>=4&&opt("bot")==0?", the bot moves up to "+DrillScore.one(shift())+" blocks":"");
 }
 /** From level 4 a standing bot is somewhere new each attempt, up to this far sideways: you steer the drop. */
 double shift(){return Math.min(2.5,Math.max(0,(level-3)*.45));}
 @Override void build(){
  // The ledge: a 3x3 pillar five blocks high, its north edge 1.5 blocks from the bot.
  if(opt("start")==2){
   d.fill(-1,1,2,1,4,4,Blocks.POLISHED_DEEPSLATE);
   d.fill(-1,5,2,1,5,4,Blocks.SMOOTH_QUARTZ);
  }
  d.put(0,0,0,OrbitDrills.concrete("red"));
  if(opt("start")==1)d.put(0,0,3,OrbitDrills.concrete("lime"));
 }
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  d.give(0,NETHERITE_AXE,1);
  d.give(1,t.room.items.ench(MACE,DENSITY,5));
  d.give(2,WIND_CHARGE,16);
  //? if >=1.21.11
  if(spear())d.give(3,t.room.items.ench(NETHERITE_SPEAR,LUNGE,2));
 }
 @Override void begin(){
  if(bot()==null)d.bot(0,0,0,Armory.DIAMOND,false,true);
  reset();
 }
 /** Where the hold puts you: straight above the bot's side, or further out with the spear. */
 double offset(){return spear()?5.5:1.3;}
 void reset(){
  d.refresh(bot());
  var bb=bot();
  if(bb!=null&&opt("bot")==0){
   double dx=shift()==0?0:(java.util.concurrent.ThreadLocalRandom.current().nextDouble()*2-1)*shift();
   bb.fixed=new Vec3(OrbitDrills.X+.5+dx,OrbitDrills.Y+1,OrbitDrills.Z+.5);bb.snapTo(bb.fixed);
  }
  disabled=-1;judged=false;airborne=false;peak=0;rest=0;released=false;lunged=false;wasDown=false;
  var p=p();
  if(p.getInventory().countItem(WIND_CHARGE)<8){kit();}
  d.sync();
  switch(opt("start")){
   case 0->{
    double h=HEIGHTS[opt("height")];
    var b=bot();
    var eye=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1+h+1.62,OrbitDrills.Z+.5+offset());
    var at=b==null?eye:b.position().add(0,1,0);
    d.hold(0,1+h,offset(),180,pitch(eye,at),DrillHold.RELEASE_ANY);
   }
   case 1->d.tp(0,1,3,180,60);
   default->d.tp(0,6,3,180,20);
  }
 }
 boolean down(){var b=bot();return b!=null&&b.getCooldowns().isOnCooldown(b.getOffhandItem());}
 @Override void released(String input){released=true;d.bar("Dropping!   Axe the shield, then mace");}
 @Override void stab(){
  if(judged)return;
  lunged=true;
  // The lunge has to move you: let go now, before its dash reaches your game.
  if(d.held()){d.unhold();released=true;}
 }
 @Override void tick(){
  var p=p();
  var b=bot();
  if(b!=null&&opt("bot")==1){
   // Strafing: two blocks either way along x, about every three seconds.
   b.fixed=new Vec3(OrbitDrills.X+.5+2*Math.sin(age*.035),OrbitDrills.Y+1,OrbitDrills.Z+.5);
  }
  if(d.held()&&!judged)return;
  boolean isDown=down();
  if(isDown&&!wasDown&&disabled<0&&!judged){disabled=age;d.bar("Shield down!   Mace now");}
  wasDown=isDown;
  if(!p.onGround()){if(!airborne){airborne=true;peak=0;}peak=Math.max(peak,fall(p));}
  else if(airborne){
   airborne=false;
   if(!judged&&disabled>=0)fail("TOO LATE","You landed before the mace hit.");
   else if(!judged&&opt("start")==0)fail("LANDED","You landed without a stun slam. Axe the shield on the way down, then the mace.");
  }
  // The shield is back before you hit: the window is long gone.
  if(!judged&&disabled>=0&&!isDown&&age-disabled>window())fail("TOO LATE","The shield came back up.");
  if(judged&&++rest>=pause(opt("reset"))&&(opt("start")==0||p.onGround()))reset();
  if(!judged&&age%40==0&&disabled<0&&opt("start")!=0)d.bar(opt("start")==1?"Wind charge at your feet, axe the shield, then the mace":"Axe the shield while you fall, then swap to the mace");
 }
 void fail(String big,String sub){judged=true;rest=0;lastGap=-1;judge(false,big,sub);}
 @Override void hurt(float dealt,boolean shield){
  var p=p();
  if(d.held()){d.unhold();released=true;}
  if(judged||!holds(p,MACE))return;
  // Axe and mace in the same tick: the disable shows on the bot's cooldown before this tick's check.
  if(disabled<0&&down())disabled=now();
  double height=Math.max(peak,fall(p));
  if(shield&&dealt<=0){fail("TOO EARLY","The shield was still up. Axe it first, then the mace.");return;}
  if(disabled<0){d.bar("Its shield wasn't up yet: no attempt");return;}
  int gap=now()-disabled;
  if(height<1.5){fail("NO SMASH","Hit while falling at least 1.5 blocks.");return;}
  judged=true;rest=0;lastGap=gap;
  String rating=DrillScore.stunSlam(gap,window());
  String sub=rating+"   "+DrillScore.ms(gap)+" after the disable   "+DrillScore.one(dealt)+" damage   "+DrillScore.one(height)+" blocks"+(lunged?"   with a lunge":"");
  if(DrillScore.stunHit(gap,window())){
   judge(true,"STUN SLAM",sub);
   d.personalBest(id(),streak);
  }else judge(false,"TOO LATE",sub+" (window "+DrillScore.ms(window())+")");
 }
 @Override String extra(){return lastGap>=0?"Last "+DrillScore.ms(lastGap):"";}
 @Override String debug(){return "disabled="+disabled+" judged="+judged+" gap="+lastGap+" held="+d.held()+" released="+released;}
}
