package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.ChatFormatting.*;

/**
 * Mace Mix (/drills mace): every attempt is a different mace drill with its settings picked at random: Stun Slam
 * (held, wind charge or elytra dive, 4 to 30 blocks, standing or strafing bot), Breach Swap (sword or axe, any
 * armour, either gap), Elytra Mace (either chest piece, any height and distance, shield or not), Mace Smash (held
 * or wind charge, any height, still, strafing or circling bot) and Lunge Swap where spears exist (1.21.11+).
 *
 * Each round is the real drill (its course, kit, bot and judging), run with the settings Mix picked (Drill.forced)
 * and a level near Mix's own (one either side), so the difficulty moves around too. Mix counts every verdict and
 * keeps its own level, which adapts like any drill's. After a verdict (and the Next attempt pause) the next round
 * swaps in (OrbitDrills.swap): the last course and bot go, the new ones come, the floor stays.
 */
final class DrillMaceMix extends Drill {
 static final String[] ROUNDS={"stunslam","breachswap","elytramace","smash","lungeswap"};
 final Random rng=new Random();
 Drill round;
 String label="";
 boolean done;int rest;
 /** Per drill: tries and good ones, for the stats. */
 final Map<String,int[]> per=new LinkedHashMap<>();
 DrillMaceMix(OrbitDrills d){super(d);}
 @Override String id(){return "mace";}
 @Override String goal(){return "A different mace drill every attempt: stun slams from any height (sometimes off an elytra), breach swaps, elytra mace, mace smashes"+(OrbitDrills.available("lungeswap")?" and lunge swaps":"")+", at different difficulties.";}
 @Override List<Opt> options(){
  return List.of(
   new Opt("mix","Drills",0,"Which mace drills come up.","Every mace drill","Stun slams only","Swaps only (breach, lunge)","Smashes only (mace smash, elytra mace)"),
   RESET);
 }
 /** Room for the biggest round (an elytra run 28 blocks out). */
 @Override int size(){return 34;}
 @Override String levelInfo(){return "rounds at level "+Math.max(1,level-1)+"-"+Math.min(DrillScore.MAX_LEVEL,level+1);}
 List<String> pool(){
  var list=new ArrayList<String>();
  for(String id:ROUNDS){
   if(!OrbitDrills.available(id))continue;
   boolean ok=switch(opt("mix")){
    case 1->id.equals("stunslam");
    case 2->id.equals("breachswap")||id.equals("lungeswap");
    case 3->id.equals("smash")||id.equals("elytramace");
    default->true;
   };
   if(ok)list.add(id);
  }
  return list;
 }
 /** The next round: a drill (not the same as the last one when there is a choice) and its random settings. */
 void pick(){
  var pool=pool();
  if(round!=null&&pool.size()>1)pool.remove(round.id());
  String id=pool.get(rng.nextInt(pool.size()));
  var x=OrbitDrills.create(d,id);
  x.parent=this;
  x.level=Math.max(1,Math.min(DrillScore.MAX_LEVEL,level+rng.nextInt(3)-1));
  for(var o:x.options()){
   int n=o.values().length;
   int v=switch(id+"."+o.key()){
    // Mix moves on after the Next attempt pause; the round itself would wait longer.
    case "stunslam.reset","breachswap.reset","elytramace.reset","smash.reset","lungeswap.reset"->2;
    case "stunslam.start"->new int[]{DrillStunSlam.HELD,DrillStunSlam.HELD,DrillStunSlam.WIND,DrillStunSlam.DIVE}[rng.nextInt(4)];
    case "stunslam.height"->rng.nextInt(DrillStunSlam.HEIGHTS.length);
    case "stunslam.window"->o.def();
    case "stunslam.spear"->rng.nextInt(4)==0?1:0;
    case "breachswap.select"->0;
    case "elytramace.timer"->2;
    case "smash.start"->rng.nextInt(2);
    case "smash.height"->rng.nextInt(DrillMaceSmash.HEIGHTS.length);
    case "smash.bot"->rng.nextInt(3);
    case "lungeswap.finisher"->0;
    case "lungeswap.window"->o.def();
    default->rng.nextInt(n);
   };
   x.forced.put(o.key(),Math.max(0,Math.min(n-1,v)));
  }
  round=x;
  label=OrbitDrills.name(id);
 }
 @Override void build(){if(round==null)pick();round.build();}
 @Override void kit(){round.kit();}
 @Override void begin(){round.begin();announce();}
 void announce(){
  d.title(label.toUpperCase(Locale.ROOT),LIGHT_PURPLE,"Level "+round.level);
  d.s.tell("Mace Mix   /   "+label+" (level "+round.level+")   /   "+round.goal());
 }
 @Override void tick(){
  round.age++;round.tick();
  if(done&&++rest>=pause(opt("reset"))){
   done=false;rest=0;
   pick();
   d.swap(round);
   announce();
  }
 }
 @Override void judged(Drill from,boolean good,String big,String sub){
  var c=per.computeIfAbsent(from.id(),k->new int[2]);c[0]++;if(good)c[1]++;
  judge(good,big,label+"   "+sub);
  if(good)d.personalBest(id(),streak);
  done=true;rest=0;
 }
 @Override boolean shield(){return round!=null&&round.shield();}
 @Override void hurt(float dealt,boolean shield){if(!done)round.hurt(dealt,shield);}
 @Override void stab(){if(!done)round.stab();}
 @Override void released(String input){round.released(input);}
 @Override void offRange(){if(done){d.tp(0,1,3,180,20);return;}round.offRange();}
 @Override Vec3 target(){return round==null?null:round.target();}
 @Override String extra(){
  var parts=new ArrayList<String>();
  parts.add("Now: "+label);
  for(var e:per.entrySet())parts.add(OrbitDrills.name(e.getKey())+" "+e.getValue()[1]+"/"+e.getValue()[0]);
  return String.join("   ",parts);
 }
 @Override String debug(){return "round="+(round==null?"none":round.id())+" done="+done+" "+(round==null?"":round.debug());}
}
