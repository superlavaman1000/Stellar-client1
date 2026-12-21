package com.stellarclient.practice.dojo;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.ChatFormatting.*;

/**
 * One practice drill on the range (OrbitDrills): its course, its kit, where it puts you and how it judges you.
 * age counts the drill's ticks; tries, wins and streak are this session's attempts.
 * Its settings (options()) are picked in the /drills menu and kept in drill_settings.txt; opt(key) reads one.
 */
abstract class Drill {
 /** One setting: its key in drill_settings.txt, its name, the values it cycles through, the default, one line of help. */
 record Opt(String key,String label,String[] values,int def,String help){
  Opt(String key,String label,int def,String help,String... values){this(key,label,values,def,help);}
 }
 final OrbitDrills d;final Training t;
 int age,tries,wins,streak,bestStreak;
 /** Mace Mix running this drill as one of its rounds (it counts the verdicts and keeps the level), or null. */
 Drill parent;
 /** Settings Mace Mix picked for this round: they win over the saved ones. */
 final java.util.Map<String,Integer> forced=new java.util.HashMap<>();
 /** The level, 1 (easiest) to DrillScore.MAX_LEVEL; it follows how you do (adapt) and is kept between sessions. */
 int level=1;
 /** Attempts since the level last changed, newest last (true: good), at most DrillScore.LEVEL_WINDOW. */
 final java.util.ArrayDeque<Boolean> recent=new java.util.ArrayDeque<>();
 Drill(OrbitDrills d){this.d=d;t=d.t;}
 /** This level's value from a table with one entry per level (the last entry also covers any level past it). */
 int lv(int... perLevel){return perLevel[Math.min(level,perLevel.length)-1];}
 double lv(double... perLevel){return perLevel[Math.min(level,perLevel.length)-1];}
 /** Whether this drill has levels (false: one that is judged the same way every time). */
 boolean levels(){return true;}
 /** What this level asks of you, for the level-up message ("window 350 ms"). Empty: nothing to say. */
 String levelInfo(){return "";}
 /** Called after the level changed, before the next attempt (a drill can rebuild or move its bot). */
 void leveled(){}
 /**
  * Counts one attempt towards the level: DrillScore.LEVEL_UP good ones among the last LEVEL_WINDOW raise it,
  * LEVEL_DOWN misses among them lower it. Either way the window starts over, so one level change needs fresh
  * attempts at the new level. Holds you near the 70-80% success that keeps a drill hard but learnable.
  */
 void adapt(boolean good){
  if(!levels())return;
  recent.addLast(good);
  while(recent.size()>DrillScore.LEVEL_WINDOW)recent.removeFirst();
  int change=DrillScore.levelChange(recent,level);
  if(change==0)return;
  level+=change;recent.clear();
  d.saveLevel(id(),level);
  d.levelUp(this,change>0);
  leveled();
 }
 /** The last attempts as dots for the boss bar: filled for good, hollow for missed. */
 String dots(){
  var b=new StringBuilder();
  for(boolean g:recent)b.append(g?"\u25cf":"\u25cb");
  return b.toString();
 }
 ServerPlayer p(){return t.p;}
 /** The current tick in hurt(): hits arrive with the packets, before this tick's tick() counts age up. */
 int now(){return age+1;}
 abstract String id();
 /** One line: what to do. */
 abstract String goal();
 /** The settings this drill has on this Minecraft version (the menu shows them in this order). */
 List<Opt> options(){return List.of();}
 /** A setting's value: its index in the option's values (the default when unset or unknown). */
 int opt(String key){Integer f=forced.get(key);return f!=null?f:d.setting(this,key);}
 /** Floor half-size: the floor is (2 size + 1) blocks across. */
 int size(){return 12;}
 /** The course, on top of the floor. */
 void build(){}
 abstract void kit();
 /** Puts you (and the bot or targets) in place for the first attempt. */
 abstract void begin();
 abstract void tick();
 void end(){}
 /** The bot keeps its shield up. */
 boolean shield(){return false;}
 /** Landings hurt (Clutch: a hard landing is the miss). Everywhere else falls do no damage. */
 boolean fallDamage(){return false;}
 /** The bot was hit by you: the health it lost, and whether its shield was up before the hit. */
 void hurt(float dealt,boolean shield){}
 /** You jabbed with a spear (1.21.11+): the jab itself, hit or miss, before its Lunge dash. */
 void stab(){}
 /** You let go of the hold (OrbitDrills.hold) with this input. */
 void released(String input){}
 /** You fell off the range. */
 void offRange(){d.bar("Off the range");begin();}
 String stats(){return "Hits "+wins+"/"+tries+" ("+DrillScore.percent(wins,tries)+"%)   Streak "+streak;}
 String extra(){return "";}
 float progress(){return tries==0?0:wins/(float)tries;}
 String debug(){return "age="+age;}
 Vec3 target(){return d.bots.isEmpty()?null:d.bots.get(0).position();}
 Rival bot(){return d.bots.isEmpty()?null:d.bots.get(0);}
 /** Counts an attempt and shows the verdict: title, sound, one line in chat. */
 void judge(boolean good,String big,String sub){
  if(parent!=null){parent.judged(this,good,big,sub);return;}
  tries++;
  if(good){wins++;streak++;bestStreak=Math.max(bestStreak,streak);}else streak=0;
  verdict(good,big,sub);
  adapt(good);
 }
 /** A round of this drill (Mace Mix) was judged. */
 void judged(Drill round,boolean good,String big,String sub){judge(good,big,sub);}
 /** Shows a verdict without counting it. */
 void verdict(boolean good,String big,String sub){
  d.title(big,good?GREEN:RED,shortSub(sub));d.sound(good);
  d.s.tell((good?"+ ":"- ")+big.charAt(0)+big.substring(1).toLowerCase(java.util.Locale.ROOT)+"   "+sub);
  d.last=big+" / "+sub;d.lastGood=good;
 }
 /** The subtitle under the big title: the first parts that fit across the screen (chat keeps the whole line). */
 static String shortSub(String sub){
  String[] parts=sub.split(" {3}");
  String out=parts[0];
  for(int i=1;i<parts.length&&out.length()+3+parts[i].length()<=40;i++)out+="   "+parts[i];
  return out.length()>52?out.substring(0,50).trim()+"...":out;
 }
 /** Ticks before the next attempt, from a "Reset" option: quick, normal, slow. */
 static int pause(int option){return option==0?12:option==1?30:60;}
 static final Opt RESET=new Opt("reset","Next attempt",1,"How long the verdict stays before you are put back.","Quick (0.6 s)","Normal (1.5 s)","Slow (3 s)");
 static boolean holds(ServerPlayer p,Item item){return p.getMainHandItem().is(item);}
 static boolean spear(ItemStack s){
  return !s.isEmpty()&&net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("_spear");
 }
 static double flat(Vec3 a,Vec3 b){return Math.hypot(a.x-b.x,a.z-b.z);}
 static double fall(ServerPlayer p){return (double)p.fallDistance;}
 /** Yaw and pitch from a point to another (Minecraft's: yaw 0 looks south, +z). */
 static float yaw(Vec3 from,Vec3 to){return (float)(Math.toDegrees(Math.atan2(to.z-from.z,to.x-from.x))-90);}
 static float pitch(Vec3 from,Vec3 to){return (float)-Math.toDegrees(Math.atan2(to.y-from.y,Math.hypot(to.x-from.x,to.z-from.z)));}
}
