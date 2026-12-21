package com.stellarclient.practice.dojo;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Stellar Orbit's practice settings, kept in the world folder (orbit_settings.txt, its own file: training.cfg and
 * the kit chests are never touched):
 *  - Ping practice: a latency you choose, applied to everything you send while you play Orbit in private
 *    singleplayer (practice.PingPractice). Never on a server: the delay only sits on the in-memory connection to
 *    this world's own built-in server.
 *  - Info text: the practice text above your hotbar as Minecraft's action bar, as a scoreboard-style panel on the
 *    right (practice.OrbitPanel), or off.
 * Also the info text itself while it is a panel: the last message and the running drill's lines.
 */
public final class OrbitPrefs {
 public static final int[] PINGS={0,25,50,75,100,150,200,250,300};
 public static final String[] INFO={"Action bar","Side panel","Off"};
 public static final int BAR=0,PANEL=1,OFF=2;
 static final String FILE="orbit_settings.txt";
 final Path file;
 volatile int ping,info;
 /** What the side panel shows: the drill's lines (or none), the last message's lines and when it came (ms). */
 public record Panel(String title,List<Component> top,List<Component> message,long at){}
 volatile Panel panel=new Panel("STELLAR ORBIT",List.of(),List.of(),0);

 OrbitPrefs(Path dir){
  file=dir.resolve(FILE);
  try{
   if(Files.isRegularFile(file))for(String line:Files.readAllLines(file)){
    var kv=line.trim().split(" ");
    if(kv.length!=2)continue;
    int v=Integer.parseInt(kv[1]);
    if(kv[0].equals("ping"))ping=Math.max(0,Math.min(300,v));
    if(kv[0].equals("info")&&v>=0&&v<INFO.length)info=v;
   }
  }catch(Exception e){ping=0;info=0;}
 }
 void save(){
  try{Files.write(file,List.of("ping "+ping,"info "+info));}catch(IOException e){com.stellarclient.StellarClient.LOGGER.warn("Couldn't save Orbit settings",e);}
 }
 /** The next (step 1) or previous (step -1) ping in PINGS. */
 void stepPing(int step){
  int next=step>0?PINGS[0]:PINGS[PINGS.length-1];
  if(step>0){for(int v:PINGS)if(v>ping){next=v;break;}}
  else for(int i=PINGS.length-1;i>=0;i--)if(PINGS[i]<ping){next=PINGS[i];break;}
  ping=next;save();
 }
 void setPing(int ms){ping=Math.max(0,Math.min(300,ms));save();}
 void stepInfo(int step){info=Math.floorMod(info+step,INFO.length);if(info!=PANEL)panel=new Panel(panel.title(),List.of(),List.of(),0);save();}
 static String ping(int ms){return ms==0?"Off":ms+" ms";}

 // ------------------------------------------------------------------ the info text

 /** Practice text for above the hotbar: there (action bar), in the side panel, or nowhere, as set. */
 void show(net.minecraft.server.level.ServerPlayer p,Component text){
  if(info==BAR){p.sendSystemMessage(text,true);return;}
  if(info!=PANEL)return;
  var lines=new ArrayList<Component>();
  for(String part:text.getString().split("\\s{3,}|\\s+/\\s+|\\s+\\|\\s+")){
   part=part.trim();
   if(part.isEmpty()||part.equals("ORBIT"))continue;
   if(lines.size()<8)lines.add(Component.literal(part).withStyle(net.minecraft.ChatFormatting.AQUA));
  }
  var old=panel;panel=new Panel(old.title(),old.top(),List.copyOf(lines),System.currentTimeMillis());
 }
 /** The panel's top lines (the running drill: name, stats), or none. */
 void top(List<Component> lines){
  if(info!=PANEL)return;
  var old=panel;panel=new Panel(old.title(),List.copyOf(lines),old.message(),old.at());
 }

 // ------------------------------------------------------------------ for the client (same game, other thread)

 static OrbitPrefs get(MinecraftServer server){
  var t=server==null?null:Arena.training(server);
  return t==null||t.orbit==null||!t.initialized||server.isPublished()?null:t.orbit.prefs;
 }
 /** The practice ping in ms while this server runs Stellar Orbit privately, else 0. */
 public static int pingMs(MinecraftServer server){var p=get(server);return p==null?0:p.ping;}
 /** The info text mode (BAR, PANEL, OFF); BAR outside Orbit. */
 public static int info(MinecraftServer server){var p=get(server);return p==null?BAR:p.info;}
 /** The side panel's lines, or null when the info text isn't a panel. */
 public static Panel panel(MinecraftServer server){var p=get(server);return p==null||p.info!=PANEL?null:p.panel;}
}
