package com.stellarclient.practice.dojo;
import java.util.List;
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
 static boolean wind(){return com.stellarclient.practice.hub.HubItems.item("minecraft:wind_charge");}
 @Override void kit(){
  var inv=p().getInventory();inv.clearContent();
  int items=opt("items");
  if(items!=2)d.give(0,WATER_BUCKET,1);
  if(items!=1){
   d.give(1,COBWEB,8);
   d.give(2,LADDER,16);
   if(wind())d.give(3,WIND_CHARGE,8);
  }
 }
 @Override void begin(){ready();}
 void ready(){
  d.undo(false);kit();d.sync();
  phase=0;timer=20*(1+opt("timer"));settle=0;left=false;
  kind=opt("kind")==0?rng.nextInt(3):opt("kind")-1;
  var h=HEIGHTS[opt("height")];
  height=kind==2?PILLAR:h[0]+rng.nextInt(h[1]);
  d.tp(0,1,0,180,0);
  d.title("GET READY",net.minecraft.ChatFormatting.AQUA,"Next: "+KINDS[kind]+"   "+height+" blocks");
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
