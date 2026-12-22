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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.network.protocol.game.*;
import net.minecraft.network.chat.Component;
import static net.minecraft.ChatFormatting.*;
import static com.stellarclient.practice.dojo.OrbitRoutes.*;

/**
 * The timed courses. Nova Circuit (mode 1): an oak boat on the ice, eight gates in order, then back across the
 * start. Starfall Classic (mode 2): 36 jumps by the hub with a checkpoint every sixth. The themed courses (mode 3,
 * OrbitCourses): parkour pads with checkpoint platforms, or ice races through gates. The clock starts when you
 * move a block; /checkpoint recovers with the clock running, /retry starts over. A boss bar shows progress, time
 * and your best. best.txt holds the first two best times in ticks (ice, then parkour), course_best.txt the rest.
 */
final class OrbitTrial {
 static final String TAG="fixzy.orbit.course";
 final OrbitHub s;final Training t;
 int mode,gate,ticks,hold,retries,cool,padTicks;
 /** A launch pad that pushed you up last tick: the push across comes now. */
 int[] launch;
 boolean running,finished;
 final int[] best={0,0,0};
 /** The themed course running in mode 3, and its best times. */
 OrbitCourses.Course course;
 final Map<String,Integer> courseBest;
 Boat boat;
 ServerBossEvent bossbar;
 OrbitTrial(OrbitHub s){
  this.s=s;t=s.t;
  try{var f=s.dir.resolve("best.txt");if(Files.isRegularFile(f)){
   var data=Files.readAllLines(f);best[1]=Integer.parseInt(data.get(0).trim());best[2]=Integer.parseInt(data.get(1).trim());
  }}catch(Exception ex){best[1]=best[2]=0;}
  courseBest=OrbitCourses.best(s.dir);
 }
 void cleanBoats(){
  for(var b:t.w.getEntitiesOfClass(Boat.class,new AABB(42,40,-130,240,99,130)))if(b.entityTags().contains(TAG)&&!b.isVehicle())b.discard();
  for(var c:OrbitCourses.all())if(c.boat&&t.w.hasChunk(c.cx>>4,c.cz>>4))
   for(var b:t.w.getEntitiesOfClass(Boat.class,new AABB(c.cx-c.r,0,c.cz-c.r,c.cx+c.r,320,c.cz+c.r)))if(b.entityTags().contains(TAG)&&!b.isVehicle())b.discard();
 }
 void remove(){
  if(boat!=null){boat.ejectPassengers();boat.discard();boat=null;}
 }
 void stop(){
  remove();
  if(mode==3&&t.p!=null){
   if(course.jump>0)t.p.removeEffect(MobEffects.JUMP_BOOST);
   if(course.night)t.p.removeEffect(MobEffects.NIGHT_VISION);
  }
  mode=0;course=null;running=finished=false;
  if(bossbar!=null){bossbar.removeAllPlayers();bossbar=null;}
 }
 String course(){return mode==3?course.title:mode==1?"Nova Circuit":"Starfall Classic";}
 boolean race(){return mode==1||mode==3&&course.boat;}
 int best(){return mode==3?courseBest.getOrDefault(course.id,0):best[mode];}
 void start(int game){start(game,null);}
 void start(OrbitCourses.Course c){start(3,c);}
 void start(int game,OrbitCourses.Course c){
  t.travel(-1);mode=game;course=c;gate=0;ticks=retries=0;running=finished=false;
  t.p.removeAllEffects();t.resist();
  boolean ice=race();
  var color=mode==3?(ice?BossEvent.BossBarColor.PINK:BossEvent.BossBarColor.GREEN):game==1?BossEvent.BossBarColor.BLUE:BossEvent.BossBarColor.PURPLE;
  var overlay=ice?BossEvent.BossBarOverlay.PROGRESS:mode==3?BossEvent.BossBarOverlay.PROGRESS:BossEvent.BossBarOverlay.NOTCHED_6;
  //? if !=1.21.4 {
  //? if >=26.1 {
  bossbar=new ServerBossEvent(UUID.randomUUID(),Component.literal(course()),color,overlay);
  //?} else
  /*bossbar=new ServerBossEvent(Component.literal(course()),color,overlay);*/
  //?} else {
  /*bossbar=new ServerBossEvent(UUID.randomUUID(),Component.literal(course()),color,overlay);
  *///?}
  bossbar.setProgress(0);bossbar.addPlayer(t.p);
  effects();
  respawn();
  if(mode==3)s.tell(course.title+"   /   "+course.blurb);
  else s.tell(game==1?"Nova Circuit   /   Drive through the eight arches in order, then cross the start again.":"Starfall Classic   /   Climb the colored pads. Green platforms save your progress, gold is the finish.");
  s.links("Course",new String[][]{{"checkpoint","Back to your last checkpoint. The clock keeps running."},{"retry","Start the course again."},{"concourse","Pick another course."},{"hub","Leave the course."}});
  show();
 }
 /** A course's Jump Boost and Night Vision, hidden and for as long as you are on it. */
 void effects(){
  if(mode!=3)return;
  var p=t.p;
  if(course.jump>0){var e=p.getEffect(MobEffects.JUMP_BOOST);if(e==null||e.getAmplifier()!=course.jump-1)p.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST,-1,course.jump-1,false,false,false));}
  if(course.night&&!p.hasEffect(MobEffects.NIGHT_VISION))p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,-1,0,false,false,false));
 }
 int[] point(int i){return mode==3?course.points[i]:(mode==1?RACE:JUMP)[i];}
 void respawn(){
  remove();launch=null;
  int[] q=point(gate);
  s.warp(q[0],q[1]+(mode==2?1:0),q[2],q[3]);hold=8;
  if(race()){
   t.w.getChunk(q[0]>>4,q[2]>>4);cleanBoats();
   boat=boat(mode==3?course.wood:"oak");
   boat.snapTo(q[0]+.5,q[1]+.04,q[2]+.5,q[3],0);boat.addTag(TAG);
   t.w.addFreshEntity(boat);
   //? if <1.21.2 || =1.21.6 {
   /*t.p.startRiding(boat,true);
   *///?} else
   t.p.startRiding(boat,true,false);
  }
 }
 Boat boat(String wood){
  //? if <1.21.2 {
  /*var b=EntityTypes.BOAT.create(t.w);
  b.setVariant(Boat.Type.byName(wood));
  return b;
  *///?} else {
  var type=switch(wood){case "cherry"->EntityTypes.CHERRY_BOAT;case "spruce"->EntityTypes.SPRUCE_BOAT;default->EntityTypes.OAK_BOAT;};
  return type.create(t.w,EntitySpawnReason.COMMAND);
  //?}
 }
 void retry(boolean all){
  if(mode==0){s.tell("Start a course first: /parkour, /ice or the Concourse.");return;}
  if(all||finished){start(mode,course);return;}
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
  int previous=best();
  boolean record=previous==0||ticks<previous;
  if(record){
   try{
    if(mode==3){courseBest.put(course.id,ticks);OrbitCourses.save(s.dir,courseBest);}
    else{best[mode]=ticks;Files.write(s.dir.resolve("best.txt"),List.of(""+best[1],""+best[2]));}
   }catch(IOException e){s.tell("Could not save your best time.");}
  }
  if(mode==1){remove();s.warp(73,65,16,180);}
  if(mode==3&&course.boat){
   remove();
   var q=point(course.points.length-1);
   s.warp(q[0],q[1],q[2],q[3]);
  }
  title(time(ticks),record?(previous==0?"First finish":"Personal best!"):"Best "+time(best()));
  s.tell((record?"Personal best   ":"Finish   ")+time(ticks)+"    Recoveries "+retries);
  s.links("Again",new String[][]{{"retry","Run the course again."},{"concourse","Pick another course."},{"hub","Back to the hub."}});
  show();
 }
 int total(){return mode==3?course.points.length-1:mode==1?8:6;}
 int done(){return finished?total():mode==3?gate:mode==1?gate:gate/6;}
 /** Updates the boss bar: course, progress, clock and best. */
 void show(){
  if(bossbar==null)return;
  int total=total(),done=done();
  boolean ice=race();
  var name=Component.literal(course().toUpperCase(Locale.ROOT)).withStyle(ice?AQUA:mode==3?GREEN:LIGHT_PURPLE,BOLD)
   .append(Component.literal("   "+(ice?"Gate ":"Checkpoint ")+done+"/"+total).withStyle(WHITE).withStyle(v->v.withBold(false)))
   .append(Component.literal("   "+(finished?"Finish "+time(ticks):running?time(ticks):"Move to start")).withStyle(finished?GREEN:YELLOW).withStyle(v->v.withBold(false)));
  if(best()>0)name.append(Component.literal("   Best "+time(best())).withStyle(GRAY).withStyle(v->v.withBold(false)));
  bossbar.setName(name);bossbar.setProgress(Math.min(1f,done/(float)total));
  if(!bossbar.getPlayers().contains(t.p)){bossbar.removeAllPlayers();bossbar.addPlayer(t.p);}
 }
 void tick(){
  var p=t.p;p.resetFallDistance();
  if(p.hasEffect(MobEffects.SPEED))p.removeEffect(MobEffects.SPEED);
  if(mode!=3||course.jump==0){if(p.hasEffect(MobEffects.JUMP_BOOST))p.removeEffect(MobEffects.JUMP_BOOST);}
  else if(t.frames%20==0)effects();
  if(mode==3){courseTick(p);return;}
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
    chime(p);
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
   s.prefs.show(p,hint.append("    /checkpoint   /retry   /hub").withStyle(AQUA));
  }
  if(t.frames%2==0)show();
 }
 void chime(net.minecraft.server.level.ServerPlayer p){
  p.connection.send(new ClientboundSoundPacket(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME,net.minecraft.sounds.SoundSource.PLAYERS,p.getX(),p.getY(),p.getZ(),.6f,.8f+Math.min(gate,12)*.1f,0));
 }
 /** A themed course: falls and leaving the map send you back, launch pads launch, checkpoints and gates count. */
 void courseTick(net.minecraft.server.level.ServerPlayer p){
  var c=course;
  if(finished){
   if(t.frames%30==0)t.bar("/retry to go again    /concourse for another    /hub to leave");
   if(p.getY()<c.points[c.points.length-1][4]||Math.abs(p.getX()-c.cx)>c.r+2||Math.abs(p.getZ()-c.cz)>c.r+2)respawnFinish();
   return;
  }
  if(!running&&(dist(c.points[0])>1.6||Math.abs(p.getY()-c.points[0][1])>1.2))running=true;
  if(running)ticks++;
  if(hold>0)hold--;
  if(cool>0)cool--;
  boolean out=Math.abs(p.getX()-c.cx)>c.r+1||Math.abs(p.getZ()-c.cz)>c.r+1;
  if(c.boat){
   if(hold==0&&(boat==null||p.getVehicle()!=boat||p.getY()<c.points[gate][4]||out)){retry(false);return;}
   var n=c.points[gate+1];
   if(running&&p.getVehicle()==boat&&dist(n)<n[5]&&Math.abs(p.getY()-n[1])<4){
    gate++;
    if(gate==c.points.length-1){finish();return;}
    chime(p);
   }
  }else{
   if(hold==0&&(p.getY()<c.points[gate][4]||out)){retry(false);return;}
   if(launch!=null){
    var l=launch;launch=null;
    p.setDeltaMovement(new Vec3(l[3]/1000.0,(l[4]/1000.0-0.08)*0.98,l[5]/1000.0));
    p.connection.send(new ClientboundSetEntityMotionPacket(p));
   }
   boolean onPad=false;
   for(var l:c.lifts){
    if(cool>0||!p.onGround())break;
    if(p.getBlockY()-1==l[1]&&Math.floor(p.getX())==l[0]&&Math.floor(p.getZ())==l[2]&&++padTicks>=2){
     // straight up first, then across once off the ground (on the ground the first tick of a push is slowed by friction)
     p.setDeltaMovement(new Vec3(0,l[4]/1000.0,0));launch=l;
     p.connection.send(new ClientboundSetEntityMotionPacket(p));
     p.connection.send(new ClientboundSoundPacket(net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_LAUNCH),net.minecraft.sounds.SoundSource.PLAYERS,p.getX(),p.getY(),p.getZ(),.8f,1.2f,0));
     cool=15;padTicks=0;onPad=true;break;
    }
   }
   if(!onPad&&(!p.onGround()||c.lifts.length==0||!standing(p)))padTicks=0;
   var n=c.points[gate+1];
   if(p.onGround()&&Math.abs(p.getX()-n[0]-.5)<=n[5]+.8&&Math.abs(p.getZ()-n[2]-.5)<=n[5]+.8&&Math.abs(p.getY()-n[1])<.6){
    gate++;
    if(gate==c.points.length-1){finish();return;}
    chime(p);
    title("Checkpoint "+gate+"/"+(c.points.length-1),running?time(ticks):"");
   }
  }
  if(!running&&t.frames%20==0){
   var hint=c.boat?Component.literal("Hold ").append(Component.keybind("key.forward")).append(" to drive"):Component.literal(c.jump>0?"Low gravity: jumps go higher and farther":"Jump to the next pad");
   p.sendSystemMessage(hint.append("    /checkpoint   /retry   /hub").withStyle(AQUA),true);
  }
  if(t.frames%2==0)show();
 }
 /** On one of the course's launch pads. */
 boolean standing(net.minecraft.server.level.ServerPlayer p){
  for(var l:course.lifts)if(p.getBlockY()-1==l[1]&&Math.floor(p.getX())==l[0]&&Math.floor(p.getZ())==l[2])return true;
  return false;
 }
 /** After the finish: a fall puts you back on the finish. */
 void respawnFinish(){
  var q=point(course.points.length-1);
  s.warp(q[0],q[1],q[2],q[3]);
 }
}
