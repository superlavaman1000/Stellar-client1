package com.stellarclient.practice.dojo;
import net.minecraft.world.level.block.Blocks;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Stun Slam: the bot holds its shield up. Drop from the ledge (or launch with a wind charge), take the shield
 * down with the axe while you fall, then swap to the mace and smash before you land. The mace hit has to come
 * within DrillScore.STUN_WINDOW ticks of the disable; true stun slams land in the same tick.
 * Verdicts: too early (the shield was still up), too late (landed first, or the window passed), no smash
 * (the mace hit while not falling), or a stun slam rated Perfect / Good / Late by the gap.
 */
final class DrillStunSlam extends Drill {
 /** When the shield went down in this attempt (drill age), or -1. */
 int disabled=-1,rest,lastGap=-1;
 boolean airborne,judged,wasDown;
 double peak;
 DrillStunSlam(OrbitDrills d){super(d);}
 @Override String id(){return "stunslam";}
 @Override String goal(){return "Drop from the ledge, axe the shield down, then mace smash before you land.";}
 @Override boolean shield(){return true;}
 int window(){return DrillScore.stunWindow(level);}
 @Override String levelInfo(){
  return "window "+DrillScore.ms(window())+(level>=4?", the bot moves up to "+DrillScore.one(offset())+" blocks":"");
 }
 /** From level 4 the bot stands somewhere new each attempt, up to this far sideways: you steer the drop. */
 double offset(){return Math.min(2.5,Math.max(0,(level-3)*.45));}
 @Override void build(){
  // The ledge: a 3x3 pillar five blocks high, its north edge 1.5 blocks from the bot.
  d.fill(-1,1,2,1,4,4,Blocks.POLISHED_DEEPSLATE);
  d.fill(-1,5,2,1,5,4,Blocks.SMOOTH_QUARTZ);
  d.put(0,0,0,OrbitDrills.concrete("red"));
 }
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  d.give(0,NETHERITE_AXE,1);
  d.give(1,t.room.items.ench(MACE,DENSITY,5));
  d.give(2,WIND_CHARGE,16);
 }
 @Override void begin(){
  if(bot()==null)d.bot(0,0,0,Armory.DIAMOND,false,true);
  reset();
 }
 void reset(){
  d.refresh(bot());
  var b=bot();
  if(b!=null){
   double dx=offset()==0?0:(java.util.concurrent.ThreadLocalRandom.current().nextDouble()*2-1)*offset();
   b.fixed=new net.minecraft.world.phys.Vec3(OrbitDrills.X+.5+dx,OrbitDrills.Y+1,OrbitDrills.Z+.5);b.snapTo(b.fixed);
  }
  disabled=-1;judged=false;airborne=false;peak=0;rest=0;
  d.tp(0,6,3,180,20);
 }
 boolean down(){var b=bot();return b!=null&&b.getCooldowns().isOnCooldown(b.getOffhandItem());}
 @Override void tick(){
  var p=p();
  boolean isDown=down();
  if(isDown&&!wasDown&&disabled<0&&!judged){disabled=age;d.bar("Shield down!   Mace now");}
  wasDown=isDown;
  if(!p.onGround()){if(!airborne){airborne=true;peak=0;}peak=Math.max(peak,fall(p));}
  else if(airborne){
   airborne=false;
   if(!judged&&disabled>=0)fail("TOO LATE","You landed before the mace hit.");
  }
  // The shield is back before you hit: the window is long gone.
  if(!judged&&disabled>=0&&!isDown&&age-disabled>window())fail("TOO LATE","The shield came back up.");
  if(judged&&++rest>=30&&p.onGround())reset();
  if(!judged&&age%40==0&&disabled<0)d.bar("Axe the shield while you fall, then swap to the mace");
 }
 void fail(String big,String sub){judged=true;rest=0;lastGap=-1;judge(false,big,sub);}
 @Override void hurt(float dealt,boolean shield){
  var p=p();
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
  String sub=rating+"   "+DrillScore.ms(gap)+" after the disable   "+DrillScore.one(dealt)+" damage   "+DrillScore.one(height)+" blocks";
  if(DrillScore.stunHit(gap,window())){
   judge(true,"STUN SLAM",sub);
   d.personalBest(id(),streak);
  }else judge(false,"TOO LATE",sub+" (window "+DrillScore.ms(window())+")");
 }
 @Override String extra(){return lastGap>=0?"Last "+DrillScore.ms(lastGap):"";}
 @Override String debug(){return "disabled="+disabled+" judged="+judged+" gap="+lastGap;}
}
