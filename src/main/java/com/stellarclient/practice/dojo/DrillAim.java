package com.stellarclient.practice.dojo;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.*;
//? if >=26.2 {
import net.minecraft.world.entity.monster.cubemob.Slime;
//?} else
/*import net.minecraft.world.entity.monster.Slime;*/
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

/**
 * Aim Trainer, in front of a 25 x 13 black wall 16 blocks away.
 * Flick: DrillScore.FLICK_TARGETS target blocks pop up one at a time; click each (attack) before it goes
 * (FLICK_TIMEOUT ticks). Clicks come from the client with the exact look of that frame (DrillInput), so reaction
 * times are in milliseconds. Score: DrillScore.flickPoints per hit; accuracy is hits out of clicks.
 * Tracking: a glowing slime drifts over the wall for TRACK_TICKS; keep the crosshair on it. The client measures
 * the time on target every frame; the score is that share in tenths of a percent.
 */
final class DrillAim extends Drill {
 static final int WALL=-9,DIST=8;
 final boolean tracking;
 final Random rng=new Random();
 /** Flick: the target, when it appeared, how many have appeared, hits, clicks, expired, points, reaction sum. */
 BlockPos target;
 long shown;int born,spawned,hits,clicks,expired,points,fastest=-1;long reactions;
 boolean done;
 /** Tracking. */
 Slime ball;
 int run;
 double phase1,phase2;
 int lastScore=-1;
 DrillAim(OrbitDrills d,boolean tracking){super(d);this.tracking=tracking;}
 /** Tracking: where along its path the target is (seconds at speed 1), and the on-target totals at the last check. */
 double clock;long lastOn,lastTotal;
 int timeout(){return DrillScore.flickTimeout(level);}
 /** Flick targets spread wider as the level goes up: half-width and top row on the wall. */
 int spreadX(){return Math.min(10,3+level);}
 int top(){return Math.min(12,5+level);}
 @Override String levelInfo(){
  return tracking?"target speed "+DrillScore.one(DrillScore.trackSpeed(level))+"x, "+DrillScore.TRACK_GOOD/10+"% on target each second"
   :"targets last "+DrillScore.ms(timeout())+", spread "+(2*spreadX()+1)+" blocks wide";
 }
 @Override String id(){return tracking?"aimtracking":"aim";}
 @Override String goal(){return tracking?"Keep your crosshair on the glowing target for 20 seconds."
  :"Click each target as fast as you can: "+DrillScore.FLICK_TARGETS+" targets.";}
 @Override void build(){
  d.fill(-12,1,WALL,12,13,WALL,OrbitDrills.concrete("black"));
  d.fill(-13,0,WALL,-13,14,WALL,OrbitDrills.concrete("light_blue"));
  d.fill(13,0,WALL,13,14,WALL,OrbitDrills.concrete("light_blue"));
  d.fill(-13,14,WALL,13,14,WALL,OrbitDrills.concrete("light_blue"));
  d.fill(-1,0,DIST-1,1,0,DIST+1,OrbitDrills.concrete("lime"));
 }
 @Override void kit(){p().getInventory().clearContent();}
 @Override void begin(){
  removeTarget();
  if(ball!=null){ball.discard();d.props.remove(ball);ball=null;}
  spawned=hits=clicks=expired=points=0;reactions=0;fastest=-1;done=false;run=0;
  DrillInput.reset();
  d.tp(0,1,DIST,180,-8);
  if(tracking){
   spawnBall();
   DrillInput.track=ball==null?-1:ball.getId();DrillInput.clicks=false;
  }else{DrillInput.clicks=true;DrillInput.track=-1;next();}
 }
 @Override void end(){removeTarget();DrillInput.disarm();}
 @Override void offRange(){begin();}

 // ------------------------------------------------------------------ flick

 void next(){
  removeTarget();
  if(spawned>=DrillScore.FLICK_TARGETS){finish();return;}
  BlockPos pos;
  do pos=d.at(rng.nextInt(2*spreadX()+1)-spreadX(),2+rng.nextInt(top()-1),WALL+1);
  while(target!=null&&pos.distManhattan(target)<4);
  target=pos;spawned++;
  d.put(pos,Blocks.TARGET.defaultBlockState());
  shown=System.nanoTime();born=age;
 }
 void removeTarget(){
  if(target!=null&&!t.w.getBlockState(target).isAir())d.put(target,Blocks.AIR.defaultBlockState());
 }
 void finish(){
  target=null;done=true;DrillInput.clicks=false;
  int acc=DrillScore.percent(hits,clicks);
  boolean record=d.personalBest(id(),points);
  tries++;if(hits>0)wins++;
  lastScore=points;
  verdict(true,record?"NEW BEST":"SCORE "+points,"Accuracy "+acc+"%   Avg reaction "+(hits==0?"-":reactions/hits+" ms")+"   Fastest "+(fastest<0?"-":fastest+" ms")+"   "+hits+"/"+DrillScore.FLICK_TARGETS+" hit");
  d.s.links("Again",new String[][]{{"retry","Another round."},{"drill aim tracking","Switch to tracking."},{"hub","Leave the drill."}});
 }
 /** One click from the client: hit when the look ray goes through the target block. */
 boolean shot(DrillInput.Click c){
  if(target==null||done)return false;
  clicks++;
  var from=new Vec3(c.x(),c.y(),c.z());
  var to=from.add(new Vec3(c.dx(),c.dy(),c.dz()).scale(64));
  if(new AABB(target).inflate(.04).clip(from,to).isEmpty()){d.click(.5f);return false;}
  long ms=Math.max(0,(c.nanos()-shown)/1_000_000L);
  hits++;reactions+=ms;adapt(true);fastest=fastest<0?(int)ms:Math.min(fastest,(int)ms);
  points+=DrillScore.flickPoints(ms);
  var at=Vec3.atCenterOf(target);
  t.w.sendParticles(ParticleTypes.CRIT,at.x,at.y,at.z,14,.3,.3,.3,.25);
  d.click(1.6f+Math.min(.4f,streak*.02f));
  d.bar(ms+" ms   +"+DrillScore.flickPoints(ms));
  next();
  return true;
 }

 // ------------------------------------------------------------------ tracking

 void spawnBall(){
  //? if <1.21.2 {
  /*ball=EntityTypes.SLIME.create(t.w);
  *///?} else
  ball=EntityTypes.SLIME.create(t.w,EntitySpawnReason.COMMAND);
  if(ball==null)return;
  ball.setSize(2,true);
  ball.setNoAi(true);ball.setNoGravity(true);ball.setSilent(true);ball.setGlowingTag(true);
  ball.addTag("stellar.drill");
  phase1=rng.nextDouble()*6;phase2=rng.nextDouble()*6;
  clock=0;lastOn=lastTotal=0;
  var at=path(0);
  ball.snapTo(at.x,at.y,at.z,0,0);
  t.w.addFreshEntity(ball);d.props.add(ball);
 }
 /** Where the tracking target is at tick i: two sine sweeps that speed up and slow down. */
 Vec3 path(double s){
  double x=8.5*Math.sin(s*1.35+phase1+.6*Math.sin(s*.7));
  double y=6.5+4*Math.sin(s*1.9+phase2);
  return new Vec3(OrbitDrills.X+.5+x,OrbitDrills.Y+y,OrbitDrills.Z+WALL+2.5);
 }

 @Override void tick(){
  if(tracking){trackTick();return;}
  if(done){if(age%40==0)d.bar("/retry for another round   /hub to leave");return;}
  DrillInput.Click c;
  while((c=DrillInput.queue.poll())!=null)shot(c);
  if(target!=null&&age-born>timeout()){expired++;d.click(.6f);adapt(false);next();}
 }
 void trackTick(){
  if(ball==null||ball.isRemoved()){if(!done)spawnBall();if(ball!=null)DrillInput.track=ball.getId();return;}
  if(done){if(age%40==0)d.bar("/retry for another round   /hub to leave");return;}
  run++;
  clock+=DrillScore.trackSpeed(level)/20.0;
  var at=path(clock);
  // Every second: on target long enough is a good second; the level (and the speed) follows.
  if(run%20==0){
   long on=DrillInput.on.get(),total=DrillInput.total.get();
   if(total>lastTotal)adapt(DrillScore.trackingScore(on-lastOn,total-lastTotal)>=DrillScore.TRACK_GOOD);
   lastOn=on;lastTotal=total;
  }
  ball.setPos(at.x,at.y,at.z);
  if(run>=DrillScore.TRACK_TICKS){
   done=true;DrillInput.track=-1;
   int score=DrillScore.trackingScore(DrillInput.on.get(),DrillInput.total.get());
   lastScore=score;tries++;if(score>=500)wins++;
   boolean record=d.personalBest(id(),score);
   verdict(score>=500,record?"NEW BEST":"TRACKING "+score/10+"%","Time on target "+DrillScore.one(score/10.0)+"%   Score "+score);
   d.s.links("Again",new String[][]{{"retry","Another round."},{"drill aim","Switch to flick."},{"hub","Leave the drill."}});
  }
 }
 int onTarget(){return DrillScore.trackingScore(DrillInput.on.get(),DrillInput.total.get());}
 @Override String stats(){
  if(tracking)return "On target "+DrillScore.one(onTarget()/10.0)+"%   "+Math.max(0,(DrillScore.TRACK_TICKS-run)/20)+"s left";
  return "Score "+points+"   Hits "+hits+"/"+clicks+" ("+DrillScore.percent(hits,clicks)+"%)   Target "+Math.min(spawned,DrillScore.FLICK_TARGETS)+"/"+DrillScore.FLICK_TARGETS;
 }
 @Override String extra(){
  if(tracking)return lastScore>=0?"Last "+lastScore:"";
  return hits>0?"Avg "+reactions/hits+" ms":"";
 }
 @Override float progress(){return tracking?run/(float)DrillScore.TRACK_TICKS:spawned/(float)DrillScore.FLICK_TARGETS;}
 @Override String debug(){
  return "mode="+(tracking?"tracking":"flick")+" spawned="+spawned+" hits="+hits+" clicks="+clicks+" expired="+expired+" points="+points+" done="+done
   +" on="+onTarget()+" run="+run;
 }
 @Override Vec3 target(){return tracking?(ball==null?null:ball.position()):target==null?null:Vec3.atCenterOf(target);}
}
