package com.stellarclient.practice.dojo;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;

/**
 * What the Aim Trainer needs from your screen. Practice runs in the singleplayer server inside the game, so the
 * client (practice.DrillClicks, every frame) hands over each attack click with where you were looking at that
 * moment, and for tracking how long the crosshair sat on the target. The server reads it on its own thread.
 * Plain Java: nothing here touches Minecraft.
 */
public final class DrillInput {
 private DrillInput(){}
 /** One attack click: eye position, look direction, System.nanoTime() of the frame. */
 public record Click(double x,double y,double z,double dx,double dy,double dz,long nanos){}
 /** A flick round is running: clicks are recorded. */
 public static volatile boolean clicks;
 /** The tracking target's entity id, or -1. */
 public static volatile int track=-1;
 static final ConcurrentLinkedQueue<Click> queue=new ConcurrentLinkedQueue<>();
 /** Tracking: nanoseconds with the crosshair on the target, and in all. */
 static final AtomicLong on=new AtomicLong(),total=new AtomicLong();
 public static void click(Click c){if(clicks&&queue.size()<64)queue.add(c);}
 public static void frame(boolean onTarget,long nanos){
  if(track<0||nanos<=0)return;
  total.addAndGet(nanos);if(onTarget)on.addAndGet(nanos);
 }
 static void reset(){queue.clear();on.set(0);total.set(0);}
 static void disarm(){clicks=false;track=-1;reset();}
}
