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
 public static boolean stunHit(int gap){return gap>=0&&gap<=STUN_WINDOW;}

 /** Lunge Swap rating for the ticks from the lunge to the finishing hit (negative: no hit). */
 public static String lungeSwap(int hit){
  if(hit<0||hit>LUNGE_WINDOW)return "Missed";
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

 public static int percent(int part,int whole){return whole<=0?0:Math.round(100f*part/whole);}
 public static String ms(int ticks){return ticks*50+" ms";}
 public static String one(double v){return String.format(Locale.ROOT,"%.1f",v);}
}
