package com.stellarclient.practice.dojo;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.item.Items.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;

/**
 * Lunge Swap (Minecraft 1.21.11+, spears): you and the bot are held still in the air, facing each other at spear
 * range. Jab with the Lunge spear, swap to another weapon on the hotbar and finish with it inside the swap window
 * (a setting). The jab is seen as it happens (mixin.DrillStabMixin), hit or miss. Every attempt is judged on the
 * spot (how long after the lunge you swapped and hit, the damage, Perfect / Good / Slow), then you are put back
 * with the spear in hand.
 *
 * With "Lunge moves you" the jab lets go of you and its dash carries you at the bot from further out; you are
 * caught and put back after the hit, the window, or a fall.
 */
final class DrillLungeSwap extends Drill {
 // Spelled this way because older version builds rewrite the bare upper-case word to the enchantment.
 static final String JAB="Lunge".toUpperCase(java.util.Locale.ROOT);
 /** Height of the hold above the floor; the held gap (spear and sword both reach); the gaps when the lunge moves you. */
 static final int UP=4;
 static final double CLOSE=2.8;
 static final double[] GAPS={4.5,7};
 static final int[] WINDOWS={4,8,30};
 /** Drill age of the lunge and the swap in this attempt (-1: not yet). */
 int lunge=-1,swap=-1,rest,lastHit=-1;
 boolean judged,jabbed;
 DrillLungeSwap(OrbitDrills d){super(d);}
 @Override String id(){return "lungeswap";}
 @Override String goal(){return moves()?"Lunge at the bot with the spear, swap weapons mid-dash and finish the hit."
  :"You are held in the air facing the bot. Jab with the Lunge spear, swap weapons and finish the hit.";}
 @Override List<Opt> options(){
  return List.of(
   new Opt("moves","Lunge",0,"Held still: the lunge doesn't move you, only the swap counts. Or let it dash you in.","Held still","Lunge moves you"),
   new Opt("finisher","Finish with",0,"Which weapon has to land the finishing hit.","Any weapon","Sword","Axe","Mace"),
   new Opt("window","Swap window",2,"How soon after the lunge the finishing hit must land.","Strict (4 ticks)","Normal (8 ticks)","Lenient (30 ticks)"),
   new Opt("distance","Gap when moving",0,"How far the bot is when the lunge moves you.","4.5 blocks","7 blocks"),
   RESET);
 }
 boolean moves(){return opt("moves")==1;}
 /** The swap window: the setting is the most it gets, and the level tightens it as you improve. */
 int window(){return Math.min(WINDOWS[opt("window")],DrillScore.lungeWindow(level));}
 @Override String levelInfo(){return "finish within "+DrillScore.ms(window())+" of the lunge";}
 double gap(){return moves()?GAPS[opt("distance")]:CLOSE;}
 @Override int size(){return 10;}
 @Override void build(){
  // A marker under each of you.
  d.put(0,0,0,OrbitDrills.concrete("red"));
  d.put(0,0,(int)Math.round(gap()),OrbitDrills.concrete("lime"));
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
  if(bot()==null)d.bot(.5,1+UP,.5,0,Armory.DIAMOND,false,false);
  reset(true);
 }
 void reset(boolean place){
  d.refresh(bot());
  lunge=swap=-1;judged=jabbed=false;rest=0;
  var p=p();
  d.sync();
  // Still held right where the hold put you: no teleport, so your view stays where it is.
  if(!place&&d.held()&&d.anchor!=null&&p.position().distanceToSqr(d.anchor)<.01)return;
  var eye=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1+UP+1.62,OrbitDrills.Z+.5+gap());
  var at=new Vec3(OrbitDrills.X+.5,OrbitDrills.Y+1+UP+1.2,OrbitDrills.Z+.5);
  d.hold(0,1+UP,gap(),180,pitch(eye,at),moves()?DrillHold.RELEASE_ATTACK:0);
 }
 Item finisher(){
  return switch(opt("finisher")){case 1->NETHERITE_SWORD;case 2->NETHERITE_AXE;case 3->MACE;default->null;};
 }
 @Override void stab(){
  if(judged||lunge>=0)return;
  lunge=now();swap=-1;
  if(moves()&&d.held())d.unhold();
  d.bar("Lunge!   Swap and hit");
 }
 @Override void tick(){
  var p=p();
  boolean spearNow=spear(p.getMainHandItem());
  if(lunge>=0&&!judged){
   if(swap<0&&!spearNow)swap=age;
   if(age-lunge>window())
    finish(false,"MISSED",jabbed&&swap<0?"Only the spear hit. Swap to another weapon to finish.":"No finishing hit within "+DrillScore.ms(window())+" of the lunge"+(swap>=0?" (swapped after "+DrillScore.ms(swap-lunge)+")":"."));
   else if(moves()&&!d.held()&&(p.onGround()||p.getY()<OrbitDrills.Y+1+UP-2.5))finish(false,"MISSED","You fell past the bot.");
  }
  if(judged&&++rest>=pause(opt("reset")))reset(moves());
  if(!judged&&lunge<0&&age%40==0)d.bar(moves()?"Jab with the spear to lunge, then swap and hit":"Jab with the spear, then swap and hit");
 }
 void finish(boolean good,String big,String sub){judged=true;rest=0;judge(good,big,sub);}
 @Override void hurt(float dealt,boolean shield){
  var p=p();
  if(judged)return;
  if(spear(p.getMainHandItem())){
   jabbed=true;
   // The jab itself (also where the jab hook isn't there to see it).
   if(lunge<0)stab();
   return;
  }
  if(lunge<0){finish(false,"NO "+JAB,"Jab with the Lunge spear first, then swap and hit.");return;}
  int hit=now()-lunge;
  if(swap<0)swap=now();
  lastHit=hit;
  var want=finisher();
  String with=p.getMainHandItem().getHoverName().getString();
  if(want!=null&&!holds(p,want)){finish(false,"WRONG WEAPON","Finish with the "+new net.minecraft.world.item.ItemStack(want).getHoverName().getString()+", not the "+with+".");return;}
  String rating=DrillScore.lungeSwap(hit,window());
  String sub=rating+"   swap "+DrillScore.ms(swap-lunge)+"   hit "+DrillScore.ms(hit)+" after the lunge   "+(dealt>0.05?DrillScore.one(dealt)+" damage   ":"")+with;
  boolean good=!rating.equals("Missed");
  finish(good,good?JAB+" SWAP":"TOO SLOW",sub);
  if(good)d.personalBest(id(),streak);
 }
 @Override void offRange(){if(!judged)finish(false,"MISSED","You fell off the range.");reset(true);}
 @Override String extra(){return lastHit>=0?"Last hit "+DrillScore.ms(lastHit):"";}
 @Override String debug(){return "lunge="+lunge+" swap="+swap+" judged="+judged+" held="+d.held();}
}
