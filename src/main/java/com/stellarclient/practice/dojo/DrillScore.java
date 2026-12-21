package com.stellarclient.practice.dojo;
import java.util.Locale;

/**
 * How the drills judge and score an attempt, kept apart from the game so the game test can check it directly.
 * Times are in server ticks (50 ms) unless the name says ms.
 */
public final class DrillScore {
 private DrillScore(){}
 /** Stun Slam: the mace hit must come this many ticks or fewer after the axe takes the shield down. */
 public static final int STUN_WINDOW=10;
 /** Lunge Swap: the finishing hit must come this many ticks or fewer after the lunge. */
 public static final int LUNGE_WINDOW=30;
 /** Breach Swap: the mace hit must follow the opening hit within this many ticks. */
 public static final int BREACH_WINDOW=40;
 /** A hit inside this many ticks of the last one only deals what it has over that one (Minecraft's hurt cooldown). */
 public static final int HURT_COOLDOWN=10;
 /** Aim Trainer: targets in a flick round, ticks a target stays, ticks in a tracking round. */
 public static final int FLICK_TARGETS=30,FLICK_TIMEOUT=40,TRACK_TICKS=400;

 /** Stun Slam rating for the gap between the disable and the mace hit (negative: before the disable). */
 public static String stunSlam(int gap){
  if(gap<0)return "Too early";
  if(gap<=1)return "Perfect";
  if(gap<=4)return "Good";
  return gap<=STUN_WINDOW?"Late":"Too late";
 }
 public static boolean stunHit(int gap){return stunHit(gap,STUN_WINDOW);}
 public static boolean stunHit(int gap,int window){return gap>=0&&gap<=window;}
 /** Stun Slam rating with the window of the drill's level. */
 public static String stunSlam(int gap,int window){
  if(gap<0)return "Too early";
  if(gap<=1)return "Perfect";
  if(gap<=Math.min(4,window))return "Good";
  return gap<=window?"Late":"Too late";
 }

 /** Lunge Swap rating for the ticks from the lunge to the finishing hit (negative: no hit). */
 public static String lungeSwap(int hit){return lungeSwap(hit,LUNGE_WINDOW);}
 public static String lungeSwap(int hit,int window){
  if(hit<0||hit>window)return "Missed";
  if(hit<=4)return "Perfect";
  return hit<=8?"Good":"Slow";
 }

 /** Breach Swap rating: ticks from the opening hit to the mace hit, and whether the mace hit did damage. */
 public static String breachSwap(int gap,boolean landed){
  if(!landed)return gap<HURT_COOLDOWN?"Too soon":"No damage";
  if(gap<=13)return "Fast";
  return gap<=20?"Good":"Slow";
 }

 /** Elytra Mace points: ten per point of damage plus two per block fallen. */
 public static int elytraPoints(double height,float damage){return (int)Math.round(Math.max(0,damage)*10+Math.max(0,height)*2);}

 /** Aim Trainer points for one flick hit: 100 at 250 ms or faster, down to 10. */
 public static int flickPoints(long ms){return (int)Math.max(10,Math.min(100,100-(ms-250)/8));}
 /** Tracking score: tenths of a percent of the time on target. */
 public static int trackingScore(long onNanos,long totalNanos){return totalNanos<=0?0:(int)Math.round(1000.0*onNanos/totalNanos);}

 /** Drill levels: 1 to MAX_LEVEL. Up after LEVEL_UP good attempts among the last LEVEL_WINDOW, down after LEVEL_DOWN misses. */
 public static final int MAX_LEVEL=10,LEVEL_WINDOW=5,LEVEL_UP=4,LEVEL_DOWN=3;
 /** +1, -1 or 0: what the last attempts (oldest first, true: good) do to the level. */
 public static int levelChange(Iterable<Boolean> recent,int level){
  int good=0,bad=0;
  for(boolean g:recent)if(g)good++;else bad++;
  if(good>=LEVEL_UP&&level<MAX_LEVEL)return 1;
  if(bad>=LEVEL_DOWN&&level>1)return -1;
  return 0;
 }
 /** Stun Slam window (ticks after the disable) at a level. */
 public static int stunWindow(int level){return pick(level,14,12,10,8,7,6,5,4,3,2);}
 /** Lunge Swap window (ticks after the lunge) at a level. */
 public static int lungeWindow(int level){return pick(level,30,24,20,16,13,11,9,8,7,6);}
 /** Breach Swap window (ticks after the opening hit) at a level; never below the hurt cooldown plus two ticks. */
 public static int breachWindow(int level){return pick(level,40,34,30,26,22,20,18,16,14,12);}
 /** Elytra Mace: the fall (blocks) a smash needs at a level. */
 public static double elytraHeight(int level){return pick(level,2,4,6,8,10,12,14,16,18,20);}
 /** Aim Trainer: ticks a flick target stays at a level. */
 public static int flickTimeout(int level){return pick(level,60,52,46,40,35,31,27,24,21,18);}
 /** Aim Tracking: how fast the target moves at a level (1 = the old fixed speed). */
 public static double trackSpeed(int level){return new double[]{1,1.08,1.16,1.24,1.32,1.4,1.48,1.56,1.63,1.7}[Math.max(1,Math.min(10,level))-1];}
 /** Aim Tracking: share of a second on target (tenths of a percent) that counts as a good second. */
 public static final int TRACK_GOOD=600;
 static int pick(int level,int... perLevel){return perLevel[Math.max(1,Math.min(level,perLevel.length))-1];}

 public static int percent(int part,int whole){return whole<=0?0:Math.round(100f*part/whole);}
 public static String ms(int ticks){return ticks*50+" ms";}
 public static String one(double v){return String.format(Locale.ROOT,"%.1f",v);}
}
