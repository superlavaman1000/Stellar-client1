package com.stellarclient.practice.dojo;
import java.util.*;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.world.item.Items.*;

/**
 * Clutch: a random fall every round. Drop (open air, 14 to 37 blocks), Wall drop (beside the pillar, ladders work)
 * or Knockback (shoved off the pillar top, 30 blocks). Land without fall damage: water bucket, cobweb, ladder or
 * wind charge. You can't die (Resistance IV), so a hard landing shows as damage and counts as a miss. Whatever you
 * placed is cleared before the next round. Success rate overall and per clutch item.
 */
final class DrillClutch extends Drill {
 static final String[] KINDS={"Drop","Wall drop","Knockback"};
 static final int PILLAR=30;
 /** 0 ready (countdown on the pad), 1 brace (knockback: on the pillar), 2 falling, 3 result. */
 int phase,timer,kind,height,winds,settle,lastKind=-1;
 boolean left;
 final Random rng=new Random();
 final int[] saves=new int[5];
 DrillClutch(OrbitDrills d){super(d);}
 @Override String id(){return "clutch";}
 @Override String goal(){return "Survive the fall: water bucket, cobweb, ladder or wind charge before you land.";}
 static final int[][] HEIGHTS={{10,11},{14,24},{30,21}};
 @Override List<Opt> options(){
  return List.of(
   new Opt("kind","Falls",0,"Which falls come up: a mix, or one kind every round.","Mixed","Drop","Wall drop","Knockback"),
   new Opt("height","Height",1,"How far you fall (Knockback is always off the pillar).","Low (10-20)","Mixed (14-37)","High (30-50)"),
   new Opt("items","Items",0,"What you get to clutch with.","All of them","Water bucket only","No water bucket"),
   new Opt("timer","Countdown",1,"The wait on the pad before each fall.","1 s","2 s","3 s"));
 }
 @Override boolean fallDamage(){return true;}
 @Override int size(){return 16;}
 @Override void build(){
  d.fill(8,1,-1,10,PILLAR,1,Blocks.STONE_BRICKS);
  d.fill(8,PILLAR,-1,10,PILLAR,1,Blocks.SMOOTH_QUARTZ);
  d.put(0,0,0,OrbitDrills.concrete("lime"));
 }
 /** The items you get this round (indexes into ITEMS); from level 6 only some of them. */
 static final String[] ITEM_NAMES={"Water","Web","Ladder","Wind"};
 final List<Integer> items=new ArrayList<>(List.of(0,1,2,3));
 int lo(){return lv(10,12,14,16,18,20,22,24,26,28);}
 int span(){return lv(6,8,10,12,14,16,18,20,22,24);}
 /** Which falls this level has: 1 Drop only, 2 Drop and Wall drop, 3 all three. */
 int kinds(){return level<=2?1:level<=4?2:3;}
 int allowed(){return level<=5?4:level<=7?2:1;}
 @Override String levelInfo(){
  return (kinds()==1?"drops":kinds()==2?"drops and wall drops":"drops, wall drops and knockback")+" of "+lo()+"-"+(lo()+span()-1)+" blocks"
   +(allowed()<4?", "+allowed()+" clutch item"+(allowed()==1?"":"s")+" a round":"");
 }
 /**
  * Picks this round's items. A setting other than "All of them" decides; otherwise the level does, always with at
  * least one item that works for this fall (a ladder needs the wall).
  */
 void pickItems(){
  items.clear();
  if(opt("items")==1){items.add(0);return;}
  if(opt("items")==2){items.addAll(List.of(1,2));if(wind())items.add(3);return;}
  var all=new ArrayList<>(List.of(0,1,2,3));
  if(!wind())all.remove(Integer.valueOf(3));
  if(allowed()>=all.size()){items.addAll(all);return;}
  var useful=new ArrayList<>(all);if(kind!=1)useful.remove(Integer.valueOf(2));
  java.util.Collections.shuffle(useful,rng);
  items.add(useful.get(0));
  java.util.Collections.shuffle(all,rng);
  for(int i:all)if(items.size()<allowed()&&!items.contains(i))items.add(i);
  java.util.Collections.sort(items);
 }
 static boolean wind(){return com.stellarclient.practice.hub.HubItems.item("minecraft:wind_charge");}
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  int slot=0;
  for(int i:items){
   if(i==0)d.give(slot++,WATER_BUCKET,1);
   else if(i==1)d.give(slot++,COBWEB,8);
   else if(i==2)d.give(slot++,LADDER,16);
   else if(wind())d.give(slot++,WIND_CHARGE,8);
  }
 }
 @Override void begin(){ready();}
 void ready(){
  d.undo(false);
  phase=0;timer=20*(1+opt("timer"));settle=0;left=false;
  // Mixed falls and heights follow the level; a fixed setting is kept as it is.
  kind=opt("kind")==0?rng.nextInt(kinds()):opt("kind")-1;
  var h=HEIGHTS[opt("height")];
  height=kind==2?PILLAR:opt("height")==1?lo()+rng.nextInt(span()):h[0]+rng.nextInt(h[1]);
  pickItems();kit();d.sync();
  d.tp(0,1,0,180,0);
  var names=new StringBuilder();for(int i:items)names.append(names.length()==0?"":" + ").append(ITEM_NAMES[i]);
  d.title("GET READY",net.minecraft.ChatFormatting.AQUA,"Next: "+KINDS[kind]+"   "+height+" blocks"+(allowed()<4?"   "+names:""));
 }
 int count(net.minecraft.world.item.Item item){return p().getInventory().countItem(item);}
 void launch(){
  var p=p();
  winds=count(WIND_CHARGE);
  if(kind==0){
   double a=rng.nextDouble()*Math.PI*2,r=2+rng.nextDouble()*6;
   d.tp(Math.cos(a)*r-4,height+1,Math.sin(a)*r,rng.nextFloat()*360-180,40);
   push(new Vec3(rng.nextDouble()*.3-.15,0,rng.nextDouble()*.3-.15));
   phase=2;
  }else if(kind==1){
   // Beside the pillar's west face, looking at it: a ladder goes on the wall.
   d.tp(7,height+1,0,-90,50);
   phase=2;
  }else{
   d.tp(9,PILLAR+1,0,180,0);
   phase=1;timer=20+rng.nextInt(25);
   d.bar("Brace...");
  }
  settle=0;left=false;
 }
 void push(Vec3 v){var p=p();p.setDeltaMovement(v);p.connection.send(new ClientboundSetEntityMotionPacket(p));}
 @Override void tick(){
  var p=p();
  switch(phase){
   case 0->{
    if(timer%20==0&&timer>0)d.click(1f+timer/40f);
    if(--timer<=0)launch();
   }
   case 1->{
    if(--timer<=0){
     // Shoved off the 3x3 top, north, south or west (east is open too, the range is wide).
     int dir=rng.nextInt(4);
     double sx=dir==0?-1:dir==1?1:0,sz=dir==2?-1:dir==3?1:0;
     push(new Vec3(sx*1.1,.45,sz*1.1));
     d.title("",net.minecraft.ChatFormatting.RED,"Knocked off!");
     phase=2;settle=0;
    }
   }
   case 2->falling();
   case 3->{if(--timer<=0)ready();}
  }
 }
 void falling(){
  var p=p();
  if(!p.onGround())left=true;
  float lost=p.getMaxHealth()-p.getHealth();
  var src=p.getLastDamageSource();
  if(lost>0&&src!=null&&src.is(DamageTypes.FALL)){result(false,"SPLAT","Took "+DrillScore.one(lost/2)+" hearts (with Resistance IV) from "+height+" blocks",-1);return;}
  if(!left)return;
  var w=p.level();var feet=p.blockPosition();
  boolean web=w.getBlockState(feet).is(Blocks.COBWEB)||w.getBlockState(feet.above()).is(Blocks.COBWEB);
  boolean safe=p.onGround()||p.isInWater()||p.onClimbable()||web;
  settle=safe?settle+1:0;
  if(settle>=6){
   int how=p.isInWater()?0:web?1:p.onClimbable()?2:count(WIND_CHARGE)<winds?3:4;
   String[] names={"Water bucket","Cobweb","Ladder","Wind charge","Clean landing"};
   result(true,"CLUTCHED",names[how]+"   "+KINDS[kind]+", "+height+" blocks",how);
  }
 }
 void result(boolean good,String big,String sub,int how){
  if(how>=0)saves[how]++;
  lastKind=kind;
  judge(good,big,sub);
  if(good)d.personalBest(id(),streak);
  phase=3;timer=40;
 }
 @Override void offRange(){
  if(phase==2)result(false,"MISSED","You fell off the range.",-1);
  else ready();
 }
 @Override String extra(){
  if(phase==0)return "Next: "+KINDS[kind]+" "+height;
  return "Water "+saves[0]+"  Web "+saves[1]+"  Ladder "+saves[2]+(wind()?"  Wind "+saves[3]:"");
 }
 @Override String stats(){return "Clutched "+wins+"/"+tries+" ("+DrillScore.percent(wins,tries)+"%)   Streak "+streak;}
 @Override String debug(){return "phase="+phase+" kind="+kind+" height="+height+" timer="+timer;}
 @Override net.minecraft.world.phys.Vec3 target(){return net.minecraft.world.phys.Vec3.atCenterOf(d.at(0,1,0));}
 BlockPos feet(){return p().blockPosition();}
}
