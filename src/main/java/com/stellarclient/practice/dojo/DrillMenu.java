package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static net.minecraft.ChatFormatting.*;
import static net.minecraft.world.item.Items.*;
//? if =1.21.6
//import static com.stellarclient.compat.LegacyItems.*;

/**
 * /drills: one page with every drill (click starts it, right click or the comparator below opens its settings),
 * a settings page per drill (click a setting to cycle it, right click goes back one value) and Stellar Orbit's
 * practice settings (ping practice, info text). All on one chest menu that changes pages in place, so nothing
 * needs a command. Lunge Swap shows as needing 1.21.11 below that.
 */
final class DrillMenu extends ChestMenu {
 /** Settings on a drill's page; LIST: the drills on the list page (nine across), their settings buttons below. */
 static final int[] SLOTS={10,11,12,13,14,15,16},LIST={9,10,11,12,13,14,15,16,17};
 /** The page with Stellar Orbit's own practice settings. */
 static final String PREFS="prefs";
 static final int BACK=27,DEFAULTS=29,START=31,PRACTICE=30,STOP=32,CLOSE=35,PING=12,INFO=14;
 final OrbitDrills d;
 final SimpleContainer grid;
 /** The page: null for the drill list, a drill id for its settings, PREFS. */
 String page;
 /** The drill picked (an OrbitDrills id), "" to close, or null. */
 String selection;
 static void open(OrbitDrills d,String page){
  if(page!=null&&!page.equals(PREFS)&&OrbitDrills.create(d,page)==null)page=null;
  String first=page;
  d.t.p.openMenu(new SimpleMenuProvider((id,inv,viewer)->new DrillMenu(id,inv,d,first),Component.literal("Stellar Orbit   /   Drills")));
 }
 static String about(String id){
  return switch(id){
   case "mace"->"Every mace drill mixed: random drills, heights, difficulty";
   case "smash"->"Drop or wind charge onto a moving bot: mace smash";
   case "stunslam"->"Axe the shield down, mace smash in the stun window";
   case "lungeswap"->"Held in the air: spear lunge, then swap and hit";
   case "breachswap"->"Held in the air: swap to the Breach mace as you hit";
   case "elytramace"->"Held up high: any input lets go, then smash the bot";
   case "clutch"->"Random falls: water, cobweb, ladder, wind charge";
   case "aim"->"Flick: click popping targets as fast as you can";
   default->"Tracking: keep your crosshair on a moving target";
  };
 }
 static Item icon(String id){
  return switch(id){
   case "mace"->HEAVY_CORE;
   case "smash"->WIND_CHARGE;
   case "stunslam"->NETHERITE_AXE;
   case "lungeswap"->/*? if >=1.21.11 {*/OrbitDrills.available(id)?NETHERITE_SPEAR:BARRIER/*?} else {*//*BARRIER*//*?}*/;
   case "breachswap"->MACE;
   case "elytramace"->ELYTRA;
   case "clutch"->WATER_BUCKET;
   case "aim"->TARGET;
   default->ENDER_EYE;
  };
 }
 /** An item for a setting, by its key. */
 static Item optIcon(String key){
  return switch(key){
   case "start"->FEATHER;
   case "mix"->HEAVY_CORE;
   case "height"->LADDER;
   case "spear"->/*? if >=1.21.11 {*/IRON_SPEAR/*?} else {*//*TRIDENT*//*?}*/;
   case "window","timer"->CLOCK;
   case "bot","shield"->SHIELD;
   case "armor"->NETHERITE_CHESTPLATE;
   case "distance"->LEAD;
   case "opener","finisher"->NETHERITE_SWORD;
   case "moves"->RABBIT_FOOT;
   case "wear"->ELYTRA;
   case "kind"->STONE_BRICKS;
   case "items"->WATER_BUCKET;
   case "targets"->TARGET;
   case "speed"->SUGAR;
   case "size"->SLIME_BALL;
   case "select"->CHEST;
   default->REPEATER;
  };
 }
 DrillMenu(int id,Inventory inventory,OrbitDrills d,String page){
  this(id,inventory,d,new SimpleContainer(36),page);
 }
 private DrillMenu(int id,Inventory inventory,OrbitDrills d,SimpleContainer grid,String page){
  super(MenuType.GENERIC_9x4,id,inventory,grid,4);
  this.d=d;this.grid=grid;this.page=page;
  fill();
 }
 static ItemStack glow(ItemStack s){s.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);return s;}
 static ItemStack tile(Item item,String label,ChatFormatting color,List<String> lines){return Library.tile(item,label,color,lines.toArray(new String[0]));}

 /** Puts the current page in the grid. */
 void fill(){
  for(int i=0;i<36;i++)grid.setItem(i,Library.tile(STAINED_GLASS_PANE.gray()," ",DARK_GRAY));
  if(page==null)list();
  else if(page.equals(PREFS))prefs();
  else settings(OrbitDrills.create(d,page));
  grid.setItem(CLOSE,Library.tile(BARRIER,"Close",RED,"Keep going"));
 }
 void list(){
  grid.setItem(4,Library.tile(BOOK,"Drills",AQUA,"Click a drill to start it.","Right click, or the comparator below it, for its settings.","Levels 1-10 go up when you do well and down when it's too hard;","your settings are the easiest a drill gets. /drill level N picks one.","Each drill brings its own kit, laid out like your kit (/drill layout);","move things during a drill and it remembers. Your gear comes back when you leave."));
  for(int i=0;i<OrbitDrills.IDS.length;i++){
   String id=OrbitDrills.IDS[i];
   boolean ok=OrbitDrills.available(id);
   Integer best=d.best.get(id);
   var s=ok?Library.tile(icon(id),OrbitDrills.NAMES[i],i==0?GOLD:i<6?LIGHT_PURPLE:i==6?AQUA:GREEN,about(id),best==null?"No best yet":"Best "+best,
      OrbitDrills.leveled(id)?"Level "+d.level(id)+"/"+DrillScore.MAX_LEVEL+" (adapts as you play)":"Same-tick swap, every time",
      "/drill "+(id.equals("aimtracking")?"aim tracking":id),"Click to start   Right click: settings")
    :Library.tile(BARRIER,OrbitDrills.NAMES[i],GRAY,"Needs Minecraft 1.21.11 or newer (spears)");
   if(d.drill!=null&&d.drill.id().equals(id))glow(s);
   grid.setItem(LIST[i],s);
   if(ok)grid.setItem(LIST[i]+9,Library.tile(COMPARATOR,OrbitDrills.NAMES[i]+" settings",YELLOW,d.summary(id),"Click to change"));
  }
  var prefs=d.s.prefs;
  grid.setItem(PRACTICE,Library.tile(REPEATER,"Practice settings",AQUA,"Ping practice: "+OrbitPrefs.ping(prefs.ping),"Info text: "+OrbitPrefs.INFO[prefs.info],"Click to change"));
  if(d.drill!=null)grid.setItem(STOP,Library.tile(OAK_DOOR,"Leave the drill",RED,"Back to the hub with your own gear"));
 }
 void settings(Drill x){
  int i=Arrays.asList(OrbitDrills.IDS).indexOf(x.id());
  grid.setItem(4,glow(Library.tile(icon(x.id()),OrbitDrills.NAMES[i]+" settings",LIGHT_PURPLE,about(x.id()),"Click a setting for the next value,","right click for the one before.")));
  var opts=x.options();
  for(int k=0;k<Math.min(opts.size(),SLOTS.length);k++){
   var o=opts.get(k);int v=d.setting(x,o.key());
   var lines=new ArrayList<String>();
   lines.add(o.help());lines.add("");
   for(int j=0;j<o.values().length;j++)lines.add((j==v?"> ":"   ")+o.values()[j]+(j==o.def()?"  (default)":""));
   grid.setItem(SLOTS[k],tile(optIcon(o.key()),o.label()+": "+o.values()[v],v==o.def()?AQUA:YELLOW,lines));
  }
  if(opts.isEmpty())grid.setItem(13,Library.tile(PAPER,"No settings",GRAY,"This drill has nothing to set."));
  grid.setItem(BACK,Library.tile(ARROW,"Back",WHITE,"All drills"));
  grid.setItem(DEFAULTS,Library.tile(BUCKET,"Defaults",WHITE,"Every setting of this drill back to its default"));
  boolean running=d.drill!=null&&d.drill.id().equals(x.id());
  grid.setItem(START,glow(Library.tile(EMERALD,running?"Restart with these settings":"Start "+OrbitDrills.NAMES[i],GREEN,running?"Changes apply when you close this menu, too":"Your gear comes back when you leave")));
 }
 void prefs(){
  var prefs=d.s.prefs;
  grid.setItem(4,glow(Library.tile(REPEATER,"Practice settings",AQUA,"For all of Stellar Orbit, in private singleplayer only.")));
  var ping=new ArrayList<String>(List.of("Plays like a connection with this much latency:","your hits, blocks and moves reach this world late.","Only ever on this practice world, never on a server.",""));
  for(int ms:OrbitPrefs.PINGS)ping.add((ms==prefs.ping?"> ":"   ")+OrbitPrefs.ping(ms));
  ping.add("");ping.add("Click: more   Right click: less");
  grid.setItem(PING,tile(CLOCK,"Ping practice: "+OrbitPrefs.ping(prefs.ping),prefs.ping>0?YELLOW:AQUA,ping));
  var info=new ArrayList<String>(List.of("The practice text above your hotbar:","as it is, as a scoreboard-style panel","on the right of the screen, or hidden.",""));
  for(int j=0;j<OrbitPrefs.INFO.length;j++)info.add((j==prefs.info?"> ":"   ")+OrbitPrefs.INFO[j]);
  info.add("");info.add("Click to change");
  grid.setItem(INFO,tile(OAK_SIGN,"Info text: "+OrbitPrefs.INFO[prefs.info],prefs.info==0?AQUA:YELLOW,info));
  grid.setItem(BACK,Library.tile(ARROW,"Back",WHITE,"All drills"));
 }

 @Override public ItemStack quickMoveStack(Player viewer,int slot){return ItemStack.EMPTY;}
 @Override public void clicked(int slot,int button,ContainerInput type,Player viewer){
  if(viewer!=d.t.p||selection!=null)return;
  if(type==ContainerInput.PICKUP||type==ContainerInput.QUICK_MOVE){
   boolean back=type==ContainerInput.PICKUP&&button==1;
   if(slot==CLOSE)selection="";
   else if(page==null)listClick(slot,back);
   else if(page.equals(PREFS))prefsClick(slot,back);
   else settingsClick(slot,back);
  }
  if(selection==null){fill();broadcastFullState();}
 }
 void listClick(int slot,boolean right){
  for(int i=0;i<OrbitDrills.IDS.length;i++){
   String id=OrbitDrills.IDS[i];
   if(!OrbitDrills.available(id))continue;
   if(LIST[i]==slot){if(right)page=id;else selection=id;}
   if(LIST[i]+9==slot)page=id;
  }
  if(slot==PRACTICE)page=PREFS;
  if(slot==STOP&&d.drill!=null)selection="hub";
 }
 void settingsClick(int slot,boolean right){
  var x=OrbitDrills.create(d,page);
  if(slot==BACK){page=null;return;}
  if(slot==START){selection=page;return;}
  var opts=x.options();
  if(slot==DEFAULTS){for(var o:opts)d.change(x,o,0);return;}
  for(int k=0;k<Math.min(opts.size(),SLOTS.length);k++)if(SLOTS[k]==slot){d.change(x,opts.get(k),right?-1:1);d.click(1.2f);}
 }
 void prefsClick(int slot,boolean right){
  var prefs=d.s.prefs;
  if(slot==BACK){page=null;return;}
  if(slot==PING){prefs.stepPing(right?-1:1);d.click(1.2f);}
  if(slot==INFO){prefs.stepInfo(right?-1:1);d.click(1.2f);}
 }
}
