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
 * Start (a setting): held in the air above the bot (you hang there until you press anything, then drop), a wind
 * charge launch from the floor beside it, the old ledge, an elytra dive (held high and further out wearing the
 * elytra: glide in, swap to the chestplate, axe, mace), or Mixed (the default: held, wind charge or elytra, picked
 * for every attempt). Drop height can be Random (the default), a new height every attempt.
 * With the spear (1.21.11+, a setting) you start further out with a Lunge spear: lunge in, axe, mace.
 * Verdicts: too early (the shield was still up), too late (landed first, or the window passed), no smash
 * (the mace hit while not falling), or a stun slam rated Perfect / Good / Late by the gap.
 */
final class DrillStunSlam extends Drill {
 static final int[] HEIGHTS={4,6,10,15,20,30},WINDOWS={1,4,10};
 static final int HELD=0,WIND=1,LEDGE=2,DIVE=3,MIXED=4,RANDOM_HEIGHT=6;
 /** This attempt's start (HELD, WIND, LEDGE or DIVE), its height, and for the elytra dive how far out. */
 int start=HELD,height=6,out=1;
 int releasedAt=-1;
 final java.util.Random rng=new java.util.Random();
 /** When the shield went down in this attempt (drill age), or -1. */
 int disabled=-1,rest,lastGap=-1;
 boolean airborne,judged,wasDown,released,lunged;
 double peak;
 DrillStunSlam(OrbitDrills d){super(d);}
 @Override String id(){return "stunslam";}
 @Override String goal(){
  return switch(opt("start")){
   case HELD->"You hang above the bot. Press anything to drop, axe the shield down, then mace smash before you land.";
   case WIND->"Launch with a wind charge, axe the shield down on the way down, then mace smash before you land.";
   case DIVE->"You hang high up wearing the elytra. Glide in, swap to the chestplate, axe the shield, then mace smash.";
   case MIXED->"Every attempt is different: held above the bot, a wind charge launch or an elytra dive, from different heights. Axe the shield, then mace smash.";
   default->"Drop from the ledge, axe the shield down, then mace smash before you land.";
  };
 }
 static boolean spears(){return OrbitDrills.available("lungeswap");}
 @Override List<Opt> options(){
  var list=new ArrayList<Opt>();
  list.add(new Opt("start","Start",MIXED,"Where each attempt begins. Held: you hang still until any input. Mixed: held, wind charge or elytra dive, a new one every attempt.","Held above the bot","Wind charge launch","Ledge drop","Elytra dive","Mixed"));
  list.add(new Opt("height","Drop height",RANDOM_HEIGHT,"How high the hold is (held and elytra starts). Random: a new height every attempt.","4 blocks","6 blocks","10 blocks","15 blocks","20 blocks","30 blocks","Random"));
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
  if(opt("start")==LEDGE){
   d.fill(-1,1,2,1,4,4,Blocks.POLISHED_DEEPSLATE);
   d.fill(-1,5,2,1,5,4,Blocks.SMOOTH_QUARTZ);
  }
  d.put(0,0,0,OrbitDrills.concrete("red"));
  if(opt("start")==WIND||opt("start")==MIXED)d.put(0,0,3,OrbitDrills.concrete("lime"));
 }
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  d.give(0,NETHERITE_AXE,1);
  d.give(1,t.room.items.ench(MACE,DENSITY,5));
  d.give(2,WIND_CHARGE,16);
  //? if >=1.21.11
  if(spear())d.give(3,t.room.items.ench(NETHERITE_SPEAR,LUNGE,2));
  // The elytra dive: the elytra on, the chestplate on the hotbar to swap to before the mace.
  if(start==DIVE){
   d.wear(net.minecraft.world.entity.EquipmentSlot.CHEST,ELYTRA);
   d.give(5,NETHERITE_CHESTPLATE,1);
   d.give(6,FIREWORK_ROCKET,8);
  }
 }
 @Override void begin(){
  if(bot()==null)d.bot(0,0,0,Armory.DIAMOND,false,true);
  reset();
 }
 /** Where the hold puts you: straight above the bot's side, or further out with the spear. */
 double offset(){return start==DIVE?out:spear()?5.5:1.3;}
 /** This attempt's start and height: the setting, or a new pick for Mixed and Random. */
 void pick(){
  int o=opt("start");
  if(o==MIXED){int r=rng.nextInt(10);start=r<5?HELD:r<7?WIND:DIVE;}else start=o;
  int h=opt("height");
  height=h==RANDOM_HEIGHT?HEIGHTS[rng.nextInt(5)]:HEIGHTS[Math.min(h,HEIGHTS.length-1)];
  // An elytra dive needs room to glide in: 15 to 30 blocks up and 8 to 14 out.
  if(start==DIVE){height=Math.max(height,15+rng.nextInt(4)*5);out=8+rng.nextInt(7);}
 }
 void reset(){
  d.refresh(bot());
  var bb=bot();
  if(bb!=null&&opt("bot")==0){
   double dx=shift()==0?0:(java.util.concurrent.ThreadLocalRandom.current().nextDouble()*2-1)*shift();
   bb.fixed=new Vec3(OrbitDrills.X+.5+dx,OrbitDrills.Y+1,OrbitDrills.Z+.5);bb.snapTo(bb.fixed);
  }
  disabled=-1;judged=false;airborne=false;peak=0;rest=0;released=false;lunged=false;wasDown=false;releasedAt=-1;
  var p=p();
  int was=start;
  pick();
  p.stopFallFlying();
  if(start==DIVE||was==DIVE||p.getInventory().countItem(WIND_CHARGE)<8){kit();}
  d.sync();
  switch(start){
   case HELD,DIVE->{
    double h=height;
    var b=bot();
    var eye=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1+h+1.62,OrbitDrills.Z+.5+offset());
    var at=b==null?eye:b.position().add(0,1,0);
    d.hold(0,1+h,offset(),180,pitch(eye,at),DrillHold.RELEASE_ANY);
   }
   case WIND->d.tp(0,1,3,180,60);
   default->d.tp(0,6,3,180,20);
  }
  if(opt("start")==MIXED||opt("height")==RANDOM_HEIGHT)d.bar(startName()+"   Axe the shield, then mace");
 }
 String startName(){
  return switch(start){
   case HELD->"Held, "+height+" blocks";
   case WIND->"Wind charge launch";
   case DIVE->"Elytra dive, "+height+" up, "+out+" out";
   default->"Ledge drop";
  };
 }
 boolean down(){var b=bot();return b!=null&&b.getCooldowns().isOnCooldown(b.getOffhandItem());}
 @Override void released(String input){released=true;releasedAt=age;d.bar(start==DIVE?"Glide in, swap to the chestplate, axe, mace":"Dropping!   Axe the shield, then mace");}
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
   else if(!judged&&(start==HELD||start==DIVE))fail("LANDED","You landed without a stun slam. Axe the shield on the way down, then the mace.");
  }
  // An elytra dive that glides off and never comes down: 12 seconds.
  if(!judged&&start==DIVE&&releasedAt>=0&&age-releasedAt>240)fail("TIME","12 seconds and no stun slam. Glide straight at the bot.");
  // The shield is back before you hit: the window is long gone.
  if(!judged&&disabled>=0&&!isDown&&age-disabled>window())fail("TOO LATE","The shield came back up.");
  if(judged&&++rest>=pause(opt("reset"))&&(start==HELD||start==DIVE||p.onGround()))reset();
  if(!judged&&age%40==0&&disabled<0&&(start==WIND||start==LEDGE))d.bar(start==WIND?"Wind charge at your feet, axe the shield, then the mace":"Axe the shield while you fall, then swap to the mace");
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
  if(p.isFallFlying()){fail("STILL GLIDING","A mace only smashes once you stop gliding: swap to the chestplate first.");return;}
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
 @Override String debug(){return "disabled="+disabled+" judged="+judged+" gap="+lastGap+" held="+d.held()+" released="+released+" start="+start+" height="+height;}
}
