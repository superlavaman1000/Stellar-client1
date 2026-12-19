package com.stellarclient.practice.dojo;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import net.minecraft.world.BossEvent;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.*;
//? if <1.21.2 {
/*import net.minecraft.world.entity.vehicle.Boat;
*///?} else
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.phys.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.Component;
import static net.minecraft.ChatFormatting.*;
import static com.stellarclient.practice.dojo.OrbitRoutes.*;

/**
 * The two timed courses. Nova Circuit (mode 1): an oak boat on the ice, eight gates in order, then back
 * across the start. Starfall (mode 2): 36 jumps with a checkpoint every sixth. The clock starts when you
 * move a block; /checkpoint recovers with the clock running, /retry starts over. A boss bar shows progress,
 * time and your best. best.txt holds the best times in ticks, ice first, parkour second.
 */
final class OrbitTrial {
 static final String TAG="fixzy.orbit.course";
 final OrbitHub s;final Training t;
 int mode,gate,ticks,hold,retries;
 boolean running,finished;
 final int[] best={0,0,0};
 Boat boat;
 ServerBossEvent bossbar;
 OrbitTrial(OrbitHub s){
  this.s=s;t=s.t;
  try{var f=s.dir.resolve("best.txt");if(Files.isRegularFile(f)){
   var data=Files.readAllLines(f);best[1]=Integer.parseInt(data.get(0).trim());best[2]=Integer.parseInt(data.get(1).trim());
  }}catch(Exception ex){best[1]=best[2]=0;}
 }
 void cleanBoats(){
  for(var b:t.w.getEntitiesOfClass(Boat.class,new AABB(42,40,-130,240,99,130)))if(b.entityTags().contains(TAG)&&!b.isVehicle())b.discard();
 }
 void remove(){
  if(boat!=null){boat.ejectPassengers();boat.discard();boat=null;}
 }
 void stop(){
  remove();mode=0;running=finished=false;
  if(bossbar!=null){bossbar.removeAllPlayers();bossbar=null;}
 }
 String course(){return mode==1?"Nova Circuit":"Starfall";}
 void start(int game){
  t.travel(-1);mode=game;gate=0;ticks=retries=0;running=finished=false;
  t.p.removeAllEffects();t.resist();
  //? if !=1.21.4 {
  //? if >=26.1 {
  bossbar=new ServerBossEvent(UUID.randomUUID(),Component.literal(course()),
  //?} else
  /*bossbar=new ServerBossEvent(Component.literal(course()),*/
   game==1?BossEvent.BossBarColor.BLUE:BossEvent.BossBarColor.PURPLE,
  //?} else {
  /*bossbar=new ServerBossEvent(UUID.randomUUID(),Component.literal(course()),game==1?BossEvent.BossBarColor.BLUE:BossEvent.BossBarColor.PURPLE,
  *///?}
    game==1?BossEvent.BossBarOverlay.PROGRESS:BossEvent.BossBarOverlay.NOTCHED_6);
  bossbar.setProgress(0);bossbar.addPlayer(t.p);
  respawn();
  s.tell(game==1?"Nova Circuit   /   Drive through the eight arches in order, then cross the start again.":"Starfall   /   Climb the colored pads. Green platforms save your progress, gold is the finish.");
  s.links("Course",new String[][]{{"checkpoint","Back to your last checkpoint. The clock keeps running."},{"retry","Start the course again."},{"hub","Leave the course."}});
  show();
 }
 void respawn(){
  remove();
  int[] q=(mode==1?RACE:JUMP)[gate];
  s.warp(q[0],q[1]+(mode==2?1:0),q[2],q[3]);hold=8;
  if(mode==1){
   t.w.getChunk(q[0]>>4,q[2]>>4);cleanBoats();
   //? if <1.21.2 {
   /*boat=EntityTypes.BOAT.create(t.w);
   *///?} else
   boat=EntityTypes.OAK_BOAT.create(t.w,EntitySpawnReason.COMMAND);
   boat.snapTo(q[0]+.5,q[1]+.04,q[2]+.5,q[3],0);boat.addTag(TAG);
   t.w.addFreshEntity(boat);
   //? if <1.21.2 || =1.21.6 {
   /*t.p.startRiding(boat,true);
   *///?} else
   t.p.startRiding(boat,true,false);
  }
 }
 void retry(boolean all){
  if(mode==0){s.tell("Start /ice or /parkour first.");return;}
  if(all||finished){start(mode);return;}
  retries++;respawn();
 }
 double dist(int[] point){return Math.hypot(t.p.getX()-point[0]-.5,t.p.getZ()-point[2]-.5);}
 static String time(int value){return String.format(Locale.ROOT,"%d:%05.2f",value/1200,(value%1200)/20.0);}
 void title(String msg,String sub){
  t.p.connection.send(new ClientboundSetTitlesAnimationPacket(2,23,6));
  t.p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub).withStyle(GRAY)));
  t.p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(msg).withStyle(AQUA,BOLD)));
 }
 void finish(){
  finished=true;running=false;
  boolean record=best[mode]==0||ticks<best[mode];
  int previous=best[mode];
  if(record){
   best[mode]=ticks;
   try{Files.write(s.dir.resolve("best.txt"),List.of(""+best[1],""+best[2]));}catch(IOException e){s.tell("Could not save your best time.");}
  }
  if(mode==1){remove();s.warp(73,65,16,180);}
  title(time(ticks),record?(previous==0?"First finish":"Personal best!"):"Best "+time(best[mode]));
  s.tell((record?"Personal best   ":"Finish   ")+time(ticks)+"    Recoveries "+retries);
  s.links("Again",new String[][]{{"retry","Run the course again."},{"hub","Back to the hub."}});
  show();
 }
 /** Updates the boss bar: course, progress, clock and best. */
 void show(){
  if(bossbar==null)return;
  int total=mode==1?8:6,done=mode==1?gate:gate/6;
  if(finished)done=total;
  var name=Component.literal(course().toUpperCase(Locale.ROOT)).withStyle(mode==1?AQUA:LIGHT_PURPLE,BOLD)
   .append(Component.literal("   "+(mode==1?"Gate ":"Checkpoint ")+done+"/"+total).withStyle(WHITE).withStyle(v->v.withBold(false)))
   .append(Component.literal("   "+(finished?"Finish "+time(ticks):running?time(ticks):"Move to start")).withStyle(finished?GREEN:YELLOW).withStyle(v->v.withBold(false)));
  if(best[mode]>0)name.append(Component.literal("   Best "+time(best[mode])).withStyle(GRAY).withStyle(v->v.withBold(false)));
  bossbar.setName(name);bossbar.setProgress(Math.min(1f,done/(float)total));
  if(!bossbar.getPlayers().contains(t.p)){bossbar.removeAllPlayers();bossbar.addPlayer(t.p);}
 }
 void tick(){
  var p=t.p;p.resetFallDistance();
  if(p.hasEffect(MobEffects.SPEED))p.removeEffect(MobEffects.SPEED);
  if(p.hasEffect(MobEffects.JUMP_BOOST))p.removeEffect(MobEffects.JUMP_BOOST);
  if(finished){if(t.frames%30==0)t.bar("/retry to go again    /hub to leave");if(p.getY()<59)t.travel(-1);return;}
  var route=mode==1?RACE:JUMP;
  if(!running&&dist(route[0])>1){running=true;}
  if(running)ticks++;
  if(hold>0)hold--;
  if(mode==1){
   if(hold==0&&(boat==null||p.getVehicle()!=boat||p.getY()<62)){retry(false);return;}
   int next=(gate+1)%RACE.length;
   if(running&&dist(RACE[next])<12&&p.getVehicle()==boat){
    if(next==0){finish();return;}
    gate=next;
    p.connection.send(new ClientboundSoundPacket(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,p.getX(),p.getY(),p.getZ(),.6f,.8f+gate*.1f,0));
   }
  }else{
   if(p.getY()<JUMP[gate][1]-.25||Math.abs(p.getX()+14)>7||p.getZ()<43){retry(false);return;}
   var q=JUMP[gate+6];
   if(Math.abs(p.getX()-q[0]-.5)<2.7&&Math.abs(p.getZ()-q[2]-.5)<1.76&&Math.abs(p.getY()-q[1]-1)<.1&&p.onGround()){
    gate+=6;
    if(gate==36){finish();return;}
    title("Checkpoint "+gate/6,running?time(ticks):"");
   }
  }
  if(!running&&t.frames%20==0){
   var hint=mode==1?Component.literal("Hold ").append(Component.keybind("key.forward")).append(" to drive"):Component.literal("Jump to the next pad");
   p.sendSystemMessage(hint.append("    /checkpoint   /retry   /hub").withStyle(AQUA),true);
  }
  if(t.frames%2==0)show();
 }
}
