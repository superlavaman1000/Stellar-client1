package com.stellarclient.practice.dojo;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import static net.minecraft.ChatFormatting.*;

/**
 * Stellar Orbit's practice drills: Stun Slam, Lunge Swap, Breach Swap, Elytra Mace, Clutch and the Aim Trainer.
 *
 * They run on the drill range, open ground west of the arenas (around x -1536, z 768, nothing else is there).
 * A drill builds its own small course there when it starts and takes it away again when you leave, so the map
 * itself, its kits, supply chests and settings are never touched. Everything placed on the range (the course and
 * whatever you place, like water or cobwebs) is journalled in drill_range.bin and put back as it was, also after a
 * crash. A drill swaps your gear for its own kit and gives your gear back when you leave (/hub, /drills, a kit).
 *
 * Version notes: spears and Lunge are 1.21.11+, so Lunge Swap is left out below that (available()). Maces,
 * Breach, Density and wind charges exist on every version Stellar supports (1.21+).
 */
public final class OrbitDrills {
 /** The range: floor top at Y (you stand at Y+1), centred on X, Z. In the arenas' z band, so blocks are journalled. */
 static final int X=-1536,Y=64,Z=768,REACH=64;
 static final String FILE="drill_range.bin",BEST="drill_best.txt",SETTINGS="drill_settings.txt",GEAR="drill_gear.json";
 static final String[] IDS={"mace","stunslam","lungeswap","breachswap","elytramace","smash","clutch","aim","aimtracking"};
 static final String[] NAMES={"Mace Mix","Stun Slam","Lunge Swap","Breach Swap","Elytra Mace","Mace Smash","Clutch","Aim Trainer","Aim Tracking"};
 final OrbitHub s;final Training t;final Path dir;
 Drill drill;
 ServerBossEvent bossbar;
 final List<Rival> bots=new ArrayList<>();
 final List<Entity> props=new ArrayList<>();
 /** The first state of every block changed on the range, and which of those the drill's course placed. */
 final Map<Long,BlockState> before=new LinkedHashMap<>();
 final Set<Long> built=new HashSet<>();
 boolean building,restoring,dirty,loaded;
 /** Your gear from before the drill. */
 List<ItemStack> saved;int savedSlot;
 final Map<String,Integer> best=new HashMap<>();
 /** Every drill's settings ("stunslam.start" to the index of its value), from drill_settings.txt. */
 final Map<String,Integer> settings=new TreeMap<>();
 int age;
 /** The last judged attempt, for tests: "TITLE / subtitle". */
 String last="";boolean lastGood;
 /** The hold you are in (DrillHold token, 0: none), where it holds you and since when (drill age). */
 int hold,holdSince;
 Vec3 anchor;float anchorYaw,anchorPitch;
 /** The drill whose settings changed while it ran: it starts over when the menu closes. */
 String restart;
 /** Where kits go: your layout (DrillLayout). */
 final DrillLayout layout;
 /** A kit was handed out since the last sync(): it gets moved to your layout there. */
 boolean kitGiven;
 /** Blocks the drill's course placed (not the floor): taken away when Mace Mix switches drills. */
 boolean coursing;final List<BlockPos> course=new ArrayList<>();int floorR;

 OrbitDrills(OrbitHub s){
  this.s=s;t=s.t;dir=s.dir;
  DrillInput.disarm();DrillHold.clear();
  layout=new DrillLayout(this);
  try{
   var f=dir.resolve(BEST);
   if(Files.isRegularFile(f))for(String line:Files.readAllLines(f)){
    var kv=line.trim().split(" ");if(kv.length==2)best.put(kv[0],Integer.parseInt(kv[1]));
   }
  }catch(Exception e){best.clear();}
  try{
   var f=dir.resolve(SETTINGS);
   if(Files.isRegularFile(f))for(String line:Files.readAllLines(f)){
    var kv=line.trim().split(" ");if(kv.length==2)settings.put(kv[0],Integer.parseInt(kv[1]));
   }
  }catch(Exception e){settings.clear();}
 }

 // ------------------------------------------------------------------ what exists

 /** A concrete block by colour id ("light_blue"): looked up by name, the same on every version. */
 static Block concrete(String color){return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(color+"_concrete"));}
 static boolean site(BlockPos p){return Math.abs(p.getX()-X)<=REACH&&Math.abs(p.getZ()-Z)<=REACH;}
 /** True when the running Minecraft has what the drill needs (Lunge Swap: spears, 1.21.11+). */
 /** Whether a drill has levels (Breach Swap is judged on the swap's tick alone). */
 static boolean leveled(String id){return !id.equals("breachswap");}
 public static boolean available(String id){
  if(id.equals("lungeswap"))return com.stellarclient.practice.hub.HubItems.item("minecraft:netherite_spear");
  return true;
 }
 static String name(String id){int i=Arrays.asList(IDS).indexOf(id);return i<0?id:NAMES[i];}
 boolean active(){return drill!=null;}

 // ------------------------------------------------------------------ commands

 static void register(CommandDispatcher<CommandSourceStack> d){
  // /drills mace: every mace drill mixed (also /drill mace).
  d.register(Commands.literal("drills").executes(c->run(c.getSource(),"menu")).then(Commands.literal("mace").executes(c->run(c.getSource(),"mace"))));
  var node=Commands.literal("drill").executes(c->run(c.getSource(),"menu"));
  for(String id:new String[]{"mace","stunslam","lungeswap","breachswap","elytramace","smash","clutch"})
   node.then(Commands.literal(id).executes(c->run(c.getSource(),id)).then(Commands.literal("settings").executes(c->run(c.getSource(),"settings:"+id))));
  node.then(Commands.literal("aim").executes(c->run(c.getSource(),"aim"))
   .then(Commands.literal("settings").executes(c->run(c.getSource(),"settings:aim")))
   .then(Commands.literal("flick").executes(c->run(c.getSource(),"aim")).then(Commands.literal("settings").executes(c->run(c.getSource(),"settings:aim"))))
   .then(Commands.literal("tracking").executes(c->run(c.getSource(),"aimtracking")).then(Commands.literal("settings").executes(c->run(c.getSource(),"settings:aimtracking")))));
  for(String a:new String[]{"stop","reset","stats","settings"})node.then(Commands.literal(a).executes(c->run(c.getSource(),a)));
  // /drill layout: where drill kits go (your kit's layout, what you save, or the drill's own).
  var lay=Commands.literal("layout").executes(c->run(c.getSource(),"layout"));
  for(String v:new String[]{"kit","save","reset","off"})lay.then(Commands.literal(v).executes(c->run(c.getSource(),"layout:"+v)));
  node.then(lay);
  // /drill level 4: put the running drill at that level (it still adapts from there).
  node.then(Commands.literal("level").executes(c->run(c.getSource(),"level"))
   .then(Commands.argument("level",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,DrillScore.MAX_LEVEL))
    .executes(c->run(c.getSource(),"level"+com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"level")))));
  d.register(node);
  // Stellar Orbit's practice settings: ping practice and the info text. /orbitsettings opens the menu page.
  var prefs=Commands.literal("orbitsettings").executes(c->run(c.getSource(),"prefs"));
  prefs.then(Commands.literal("ping").executes(c->run(c.getSource(),"ping:next"))
   .then(Commands.literal("next").executes(c->run(c.getSource(),"ping:next")))
   .then(Commands.argument("ms",com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,300))
    .executes(c->run(c.getSource(),"ping:"+com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"ms")))));
  var info=Commands.literal("info").executes(c->run(c.getSource(),"info:next"));
  for(String v:new String[]{"next","bar","panel","off"})info.then(Commands.literal(v).executes(c->run(c.getSource(),"info:"+v)));
  prefs.then(info);
  d.register(prefs);
 }
 static int run(CommandSourceStack src,String action){
  var t=Arena.training(src.getServer());var s=t==null?null:t.orbit;
  if(s==null||src.getPlayer()==null||src.getPlayer()!=t.p||!t.initialized||t.server.isPublished()){
   src.sendFailure(Component.literal("Open Stellar Orbit (Practice in the launcher) in private singleplayer first."));return 0;
  }
  if(!t.p.isAlive())return 0;
  s.drills.command(action);return 1;
 }
 void command(String a){
  switch(a){
   case "menu"->DrillMenu.open(this,null);
   case "settings"->DrillMenu.open(this,active()?drill.id():null);
   case "prefs"->DrillMenu.open(this,DrillMenu.PREFS);
   case "layout"->s.tell(layoutText());
   case "layout:kit"->{layout.mode=DrillLayout.KIT;layout.save();s.tell("Drill kits follow your layout again. "+layoutText());resync();}
   case "layout:off"->{layout.mode=DrillLayout.OFF;layout.save();s.tell("Drill kits use each drill's own slots. /drill layout kit to follow yours.");resync();}
   case "layout:reset"->{layout.learned.clear();layout.save();s.tell("Forgot where you moved things. Drill kits follow your kit chest. "+layoutText());resync();}
   case "layout:save"->{int n=layout.saveFrom(t.p.getInventory());s.tell("Saved: "+n+" kinds of item where they are in your inventory now. Every drill puts them there.");resync();}
   case "stop"->{if(active())t.travel(-1);else s.tell("No drill is running. /drills to pick one.");}
   case "reset"->{if(active())start(drill.id());else s.tell("Start a drill first: /drills");}
   case "level"->{
    if(active())s.tell(name(drill.id())+"   Level "+drill.level+"/"+DrillScore.MAX_LEVEL+levelText(drill)+"   /drill level 1-"+DrillScore.MAX_LEVEL+" to pick one");
    else s.tell("Start a drill first: /drills");
   }
   case "stats"->{
    if(active())s.tell(name(drill.id())+"   "+drill.stats());
    else for(int i=0;i<IDS.length;i++)if(best.containsKey(IDS[i]))s.tell(NAMES[i]+"   best "+best.get(IDS[i]));
   }
   default->{
    if(a.startsWith("level")&&a.length()>5){
     if(!active()){s.tell("Start a drill first: /drills");return;}
     if(!drill.levels()){s.tell(name(drill.id())+" has no levels: it's judged the same way every time.");return;}
     drill.level=Integer.parseInt(a.substring(5));drill.recent.clear();saveLevel(drill.id(),drill.level);
     s.tell(name(drill.id())+"   Level "+drill.level+levelText(drill));drill.leveled();show();
    }else if(a.startsWith("settings:"))DrillMenu.open(this,a.substring(9));
    else if(a.startsWith("ping:")){
     var prefs=s.prefs;
     if(a.equals("ping:next"))prefs.stepPing(1);else prefs.setPing(Integer.parseInt(a.substring(5)));
     s.tell("Ping practice   "+OrbitPrefs.ping(prefs.ping)+(prefs.ping>0?"   Everything you send reaches this world "+prefs.ping+" ms late.":""));
    }else if(a.startsWith("info:")){
     var prefs=s.prefs;String v=a.substring(5);
     if(v.equals("next"))prefs.stepInfo(1);else{prefs.info=v.equals("panel")?OrbitPrefs.PANEL:v.equals("off")?OrbitPrefs.OFF:OrbitPrefs.BAR;prefs.stepInfo(0);}
     s.tell("Info text   "+OrbitPrefs.INFO[prefs.info]);
    }else start(a);
   }
  }
 }

 // ------------------------------------------------------------------ settings

 /** A drill's setting (see Drill.opt). */
 int setting(Drill drill,String key){
  for(var o:drill.options())if(o.key().equals(key)){
   Integer v=settings.get(drill.id()+"."+key);
   return v==null||v<0||v>=o.values().length?o.def():v;
  }
  return 0;
 }
 /** Changes a drill's setting by step (1 next, -1 previous; 0 puts it back to its default) and saves. */
 void change(Drill drill,Drill.Opt o,int step){
  String k=drill.id()+"."+o.key();
  int v=step==0?o.def():Math.floorMod(setting(drill,o.key())+step,o.values().length);
  if(v==o.def())settings.remove(k);else settings.put(k,v);
  var lines=new ArrayList<String>();
  for(var e:settings.entrySet())lines.add(e.getKey()+" "+e.getValue());
  try{if(lines.isEmpty())Files.deleteIfExists(dir.resolve(SETTINGS));else Files.write(dir.resolve(SETTINGS),lines);}
  catch(IOException e){s.tell("Could not save the drill settings.");}
  if(drill!=null&&this.drill!=null&&this.drill.id().equals(drill.id()))restart=drill.id();
 }
 /** One line for the menu: the drill's settings that differ from the defaults. */
 String summary(String id){
  var x=create(this,id);var parts=new ArrayList<String>();
  for(var o:x.options()){int v=setting(x,o.key());if(v!=o.def())parts.add(o.label()+": "+o.values()[v]);}
  return parts.isEmpty()?"Default settings":String.join(", ",parts);
 }

 // ------------------------------------------------------------------ starting and stopping

 static Drill create(OrbitDrills d,String id){
  return switch(id){
   case "mace"->new DrillMaceMix(d);
   case "smash"->new DrillMaceSmash(d);
   case "stunslam"->new DrillStunSlam(d);
   case "lungeswap"->new DrillLungeSwap(d);
   case "breachswap"->new DrillBreachSwap(d);
   case "elytramace"->new DrillElytraMace(d);
   case "clutch"->new DrillClutch(d);
   case "aim"->new DrillAim(d,false);
   case "aimtracking"->new DrillAim(d,true);
   default->null;
  };
 }
 void start(String id){
  if(create(this,id)==null){s.tell("No drill called "+id+". /drills lists them.");return;}
  if(!available(id)){s.tell(name(id)+" needs Minecraft 1.21.11 or newer (spears). Gear unchanged.");return;}
  if(s.build){s.tell("/builder off first.");return;}
  // Back to the hub first: ends a course, an arena round or the drill before, and gives that gear back.
  t.travel(-1);
  var p=t.p;if(!p.isAlive())return;
  drill=create(this,id);age=0;last="";
  drill.level=level(id);
  var inv=p.getInventory();saved=new ArrayList<>();
  for(int i=0;i<inv.getContainerSize();i++)saved.add(inv.getItem(i).copy());
  savedSlot=p.getInventory().getSelectedSlot();
  saveGear();
  t.select(0);for(int j=1;j<=5;j++)p.removeTag("orbit.custom."+j);
  p.setGameMode(GameType.SURVIVAL);
  p.removeAllEffects();
  // Resistance IV: no fall or bot damage can kill you, but a hard landing still shows (Clutch counts it).
  p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,-1,3,false,false,true));
  undo(true);
  load(drill.size());
  building=true;course.clear();
  try{floor(drill.size());coursing=true;drill.build();}finally{building=false;coursing=false;}
  drill.kit();sync();
  drill.begin();
  //? if !=1.21.4 {
  //? if >=26.1 {
  bossbar=new ServerBossEvent(UUID.randomUUID(),Component.literal(name(id)),
  //?} else
  /*bossbar=new ServerBossEvent(Component.literal(name(id)),*/
   BossEvent.BossBarColor.GREEN,
  //?} else {
  /*bossbar=new ServerBossEvent(UUID.randomUUID(),Component.literal(name(id)),BossEvent.BossBarColor.GREEN,
  *///?}
    BossEvent.BossBarOverlay.PROGRESS);
  bossbar.setProgress(0);bossbar.addPlayer(p);
  // The goal is a sentence; it goes to chat, the title stays short enough for any window.
  title(name(id).toUpperCase(Locale.ROOT),AQUA,"");
  s.tell(name(id)+"   /   "+drill.goal());
  if(drill.levels())s.tell("Level "+drill.level+"/"+DrillScore.MAX_LEVEL+levelText(drill)+"   "+DrillScore.LEVEL_UP+" good out of "+DrillScore.LEVEL_WINDOW+" raises it, "+DrillScore.LEVEL_DOWN+" misses lower it.");
  s.links("Drill",new String[][]{{"retry","Start this drill over (clears its stats)."},{"drills","Pick another drill."},{"hub","Leave the drill. Your own gear comes back."}});
  show();save();
 }
 /** Ends the drill: the range back as it was, bots and targets gone, your own gear back. */
 void stop(){stop(t.p);}
 /** Ends the drill, your gear going back to this player (after a respawn the new one, not the one that died). */
 void stop(ServerPlayer p){
  if(drill!=null){try{drill.end();}catch(RuntimeException e){com.stellarclient.StellarClient.LOGGER.warn("Drill cleanup",e);}}
  drill=null;restart=null;
  unhold();DrillHold.clear();
  removeBots();
  for(var e:props)if(!e.isRemoved())e.discard();
  props.clear();
  DrillInput.disarm();
  if(bossbar!=null){bossbar.removeAllPlayers();bossbar=null;}
  s.prefs.top(List.of());
  undo(true);
  // The game closed during a drill: your gear from before it is in drill_gear.json.
  if(saved==null&&p!=null)loadGear();
  if(saved!=null&&p!=null){
   var inv=p.getInventory();inv.clearContent();
   for(int i=0;i<Math.min(saved.size(),inv.getContainerSize());i++)inv.setItem(i,saved.get(i));
   p.getInventory().setSelectedSlot(savedSlot);p.connection.send(new ClientboundSetHeldSlotPacket(savedSlot));
   p.inventoryMenu.broadcastChanges();
   try{Files.deleteIfExists(dir.resolve(GEAR));}catch(IOException e){com.stellarclient.StellarClient.LOGGER.warn("Couldn't remove "+GEAR,e);}
  }
  saved=null;
 }
 /** Your gear from before the drill, also on disk until it is back (so quitting mid-drill never loses it). */
 void saveGear(){
  try{
   var ops=t.server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
   var json=new com.google.gson.JsonObject();var items=new com.google.gson.JsonObject();
   json.addProperty("slot",savedSlot);
   for(int i=0;i<saved.size();i++){
    var st=saved.get(i);if(st.isEmpty())continue;
    int slot=i;ItemStack.CODEC.encodeStart(ops,st).result().ifPresent(el->items.add(""+slot,el));
   }
   json.add("items",items);
   Files.writeString(dir.resolve(GEAR),json.toString());
  }catch(RuntimeException|IOException e){com.stellarclient.StellarClient.LOGGER.warn("Couldn't save your gear for the drill",e);}
 }
 void loadGear(){
  var f=dir.resolve(GEAR);
  if(!Files.isRegularFile(f))return;
  try{
   var ops=t.server.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
   var json=com.google.gson.JsonParser.parseString(Files.readString(f)).getAsJsonObject();
   var inv=t.p.getInventory();
   var list=new ArrayList<ItemStack>();
   for(int i=0;i<inv.getContainerSize();i++)list.add(ItemStack.EMPTY);
   for(var e:json.getAsJsonObject("items").entrySet()){
    int slot=Integer.parseInt(e.getKey());
    if(slot>=0&&slot<list.size())list.set(slot,ItemStack.CODEC.parse(ops,e.getValue()).result().orElse(ItemStack.EMPTY));
   }
   saved=list;savedSlot=Math.max(0,Math.min(8,json.get("slot").getAsInt()));
   s.tell("Your gear from before the drill is back.");
  }catch(RuntimeException|IOException e){
   com.stellarclient.StellarClient.LOGGER.warn("Couldn't read "+GEAR,e);
   try{Files.deleteIfExists(f);}catch(IOException ignored){}
  }
 }

 // ------------------------------------------------------------------ holding you in the air

 /**
  * Holds you still at (dx, dy, dz) on the range, looking yaw/pitch: no gravity, no movement, no knockback (your
  * own game skips your movement while held, see DrillHold). release: the inputs that let you go (DrillHold.RELEASE_*),
  * 0 to stay held until the drill lets go.
  */
 void hold(double dx,double dy,double dz,float yaw,float pitch,int release){
  tp(dx,dy,dz,yaw,pitch);
  anchor=t.p.position();anchorYaw=yaw;anchorPitch=pitch;
  hold=DrillHold.hold(t.server,release);holdSince=age;
 }
 /** Lets go of you (you fall, move and glide again from where you are). */
 void unhold(){if(hold!=0){DrillHold.free();hold=0;anchor=null;}}
 boolean held(){return hold!=0;}
 void holdTick(){
  if(hold==0)return;
  var p=t.p;
  String by=DrillHold.releasedBy(hold);
  if(by!=null||!DrillHold.held()){hold=0;anchor=null;if(drill!=null)drill.released(by==null?"":by);return;}
  p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
  // Your game holds you; this only catches a hold that didn't take (you moved off anyway): back into place.
  if(anchor!=null&&age-holdSince>10&&p.position().distanceToSqr(anchor)>4){
   tp(anchor.x-X-.5,anchor.y-Y,anchor.z-Z-.5,p.getYRot(),p.getXRot());holdSince=age;
  }
 }

 // ------------------------------------------------------------------ hooks (mixins)

 /** A spear jab by this player (mixin.DrillStabMixin, 1.21.11+), before its Lunge dash. */
 public static void stab(net.minecraft.world.entity.LivingEntity who){
  if(!(who instanceof ServerPlayer p)||p instanceof Rival)return;
  var d=get(p.level().getServer());
  if(d!=null&&d.drill!=null&&d.t.p==p&&p.level().getServer().isSameThread())d.drill.stab();
 }
 /** No fall damage on the range (except in Clutch, where a hard landing is the miss). mixin.DrillHoldMixin */
 public static boolean noFall(net.minecraft.world.entity.LivingEntity who){
  if(!(who instanceof ServerPlayer p)||p instanceof Rival)return false;
  var server=p.level().getServer();
  if(server==null||!server.isSameThread())return false;
  var d=get(server);
  return d!=null&&d.drill!=null&&d.t.p==p&&!d.drill.fallDamage();
 }

 void tick(){
  var p=t.p;
  if(p.level()!=t.w){t.travel(-1);return;}
  if(restart!=null&&p.containerMenu==p.inventoryMenu){String id=restart;restart=null;start(id);return;}
  age++;
  var food=p.getFoodData();food.setFoodLevel(20);food.setSaturation(5);
  holdTick();
  if(drill==null)return;
  for(var b:bots)if(b.isAlive()&&!b.isRemoved())b.think(p,0,drill.shield(),true);
  // You moved part of the kit: that is where it goes from now on.
  if(age%10==0&&p.containerMenu==p.inventoryMenu&&p.inventoryMenu.getCarried().isEmpty()){
   var news=layout.learn(p.getInventory());
   if(!news.isEmpty()){
    var parts=new ArrayList<String>();for(var k:news)parts.add(DrillLayout.name(k)+" in slot "+(layout.learned.get(k)+1));
    s.tell("Layout saved: "+String.join(", ",parts)+". Every drill puts it there now.   /drill layout");
   }
  }
  if(p.getY()<Y-12)drill.offRange();
  else{drill.age++;drill.tick();}
  if(drill==null)return;
  if(p.getHealth()<p.getMaxHealth())p.setHealth(p.getMaxHealth());
  if(age%2==0)show();
  if(age%20==0)save();
 }

 // ------------------------------------------------------------------ the range

 BlockPos at(int dx,int dy,int dz){return new BlockPos(X+dx,Y+dy,Z+dz);}
 void put(BlockPos pos,BlockState state){
  if(coursing)course.add(pos.immutable());
  boolean was=building;building=true;
  try{t.w.setBlock(pos,state,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);}finally{building=was;}
 }
 void put(int dx,int dy,int dz,Block b){put(at(dx,dy,dz),b.defaultBlockState());}
 void fill(int x1,int y1,int z1,int x2,int y2,int z2,Block b){
  for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)for(int y=Math.min(y1,y2);y<=Math.max(y1,y2);y++)for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)put(x,y,z,b);
 }
 /** Loads the chunks within r of the centre. */
 void load(int r){
  for(int cx=(X-r-1)>>4;cx<=(X+r+1)>>4;cx++)for(int cz=(Z-r-1)>>4;cz<=(Z+r+1)>>4;cz++)t.w.getChunk(cx,cz);
 }
 /** The floor: gray with a light blue rim and a lantern every six blocks. */
 void floor(int r){
  floorR=r;
  for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)put(x,0,z,floorBlock(x,z,r));
 }
 static Block floorBlock(int x,int z,int r){return Math.abs(x)==r||Math.abs(z)==r?concrete("light_blue"):x%6==0&&z%6==0?Blocks.SEA_LANTERN:concrete("gray");}
 /** Arena.record: the first state of a block on the range, before anything changes it. */
 void record(BlockPos pos,BlockState previous){
  if(restoring||previous==null||!site(pos))return;
  long k=pos.asLong();
  if(before.putIfAbsent(k,previous)==null)dirty=true;
  if(building&&built.add(k))dirty=true;
 }
 /** Arena.protectedBlock on the range: only blocks you placed there can be broken. */
 boolean locked(BlockPos pos){
  long k=pos.asLong();
  if(built.contains(k))return true;
  var first=before.get(k);
  return first==null||!first.isAir();
 }
 /** Puts the range back: everything (all), or only what you placed (water, cobwebs, ladders) and loose entities. */
 void undo(boolean all){
  journal();
  restoring=true;
  try{
   var list=new ArrayList<>(before.entrySet());Collections.reverse(list);
   for(var e:list){
    long k=e.getKey();
    if(!all&&built.contains(k))continue;
    var pos=BlockPos.of(k);t.w.getChunk(pos.getX()>>4,pos.getZ()>>4);
    if(t.w.getBlockEntity(pos)!=null)t.w.removeBlockEntity(pos);
    t.w.setBlock(pos,e.getValue(),Block.UPDATE_CLIENTS|Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
    before.remove(k);dirty=true;
   }
   if(all&&!built.isEmpty()){built.clear();dirty=true;}
   var box=new AABB(X-REACH,Y-130,Z-REACH,X+REACH+1,Y+200,Z+REACH+1);
   for(var e:t.w.getEntitiesOfClass(Entity.class,box,e->!(e instanceof ServerPlayer)&&(all||!props.contains(e))))e.discard();
  }finally{restoring=false;}
  save();
 }
 /** Reads drill_range.bin once (what a drill left when the game closed during it). */
 void journal(){
  if(loaded)return;
  loaded=true;
  var f=dir.resolve(FILE);
  if(!Files.isRegularFile(f))return;
  try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(f)))){
   while(in.available()>=13){
    long k=in.readLong();int id=in.readInt();boolean b=in.readBoolean();
    if(!site(BlockPos.of(k)))continue;
    before.putIfAbsent(k,Block.stateById(id));if(b)built.add(k);
   }
  }catch(IOException e){com.stellarclient.StellarClient.LOGGER.warn("Drill range journal unreadable",e);}
 }
 void save(){
  if(!dirty)return;
  dirty=false;
  var f=dir.resolve(FILE);
  try{
   if(before.isEmpty()){Files.deleteIfExists(f);return;}
   var out=new ByteArrayOutputStream();var data=new DataOutputStream(out);
   for(var e:before.entrySet()){data.writeLong(e.getKey());data.writeInt(Block.getId(e.getValue()));data.writeBoolean(built.contains(e.getKey()));}
   Files.write(f,out.toByteArray());
  }catch(IOException e){com.stellarclient.StellarClient.LOGGER.warn("Couldn't save the drill range journal",e);}
 }

 // ------------------------------------------------------------------ the bot, items, messages

 /** A pinned KremyryTheTrainer at (dx, dz) on the floor that faces you and reports every hit to the drill. */
 Rival bot(int dx,int dz,float yaw,Item[] armor,boolean protection,boolean shield){return bot(dx+.5,1,dz+.5,yaw,armor,protection,shield);}
 /** The same bot held at (dx, dy, dz) from the range's corner block (dy 1 stands on the floor; higher holds it in the air). */
 Rival bot(double dx,double dy,double dz,float yaw,Item[] armor,boolean protection,boolean shield){
  removeBots();
  var pos=new Vec3(X+dx,Y+dy,Z+dz);
  t.w.getChunk(net.minecraft.util.Mth.floor(pos.x)>>4,net.minecraft.util.Mth.floor(pos.z)>>4);
  var b=new Rival(t.w,pos,yaw,true);
  b.practice=true;b.tracking=true;b.fixed=pos;
  if(armor!=null)for(int j=0;j<4;j++){
   var stack=new ItemStack(armor[j]);
   if(protection)t.room.items.ench(stack,net.minecraft.world.item.enchantment.Enchantments.PROTECTION,4);
   b.setItemSlot(Armory.SLOTS[j],stack);
  }
  b.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.DIAMOND_SWORD));
  if(shield)b.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
  // A target dummy: lots of health, healed after every attempt, so even a big smash never kills it.
  var health=b.getAttribute(Attributes.MAX_HEALTH);
  if(health!=null)health.setBaseValue(1024);
  b.setHealth(b.getMaxHealth());
  Protection.player(b);
  b.watcher=(source,dealt,up)->{if(drill!=null&&source.getEntity()==t.p)drill.hurt(dealt,up);};
  t.server.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(b)));
  t.w.addNewPlayer(b);b.ready=true;
  bots.add(b);
  return b;
 }
 void removeBots(){
  for(var bot:bots){
   if(!bot.isRemoved())t.w.removePlayerImmediately(bot,Entity.RemovalReason.DISCARDED);
   t.server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(bot.getUUID())));
  }
  bots.clear();
 }
 /** Heals the bot and lets it raise its shield again. */
 void refresh(Rival b){
  if(b==null||b.isRemoved())return;
  b.setHealth(b.getMaxHealth());
  b.getCooldowns().removeCooldown(b.getCooldowns().getCooldownGroup(new ItemStack(Items.SHIELD)));
 }
 void give(int slot,ItemStack stack){Protection.protect(stack);t.p.getInventory().setItem(slot,stack);kitGiven=true;}
 void give(int slot,Item item,int count){give(slot,Armory.stack(item,count));}
 void wear(EquipmentSlot slot,Item item){var s=new ItemStack(item);Protection.protect(s);t.p.setItemSlot(slot,s);}
 /** The kit into your layout (when one was just handed out) and the opening item in your hand. */
 void sync(){
  var p=t.p;
  if(kitGiven){kitGiven=false;layout.arrange(p.getInventory());}
  int slot=layout.opener;
  p.getInventory().setSelectedSlot(slot);p.connection.send(new ClientboundSetHeldSlotPacket(slot));
  p.inventoryMenu.broadcastChanges();
 }
 /** After a layout change: the running drill's kit again, laid out the new way. */
 void resync(){if(drill!=null&&t.p!=null){drill.kit();sync();}}
 String layoutText(){
  if(layout.mode.equals(DrillLayout.OFF))return "Drill layout: each drill's own slots.   /drill layout kit to use yours";
  var c=layout.kitChest();
  String from=c==null?"the drills' own slots":"your "+(s.selected()!=0&&DrillLayout.hasMace(c)?OrbitGallery.kitName(s.selected()):"Mace")+" kit";
  var parts=new ArrayList<String>();
  for(var e:layout.learned.entrySet())parts.add(DrillLayout.name(e.getKey())+" "+(e.getValue()+1));
  return "Drill layout: "+from+(parts.isEmpty()?"":", and where you moved things: "+String.join(", ",parts))
   +".   Move items during a drill and it remembers.   /drill layout save | reset | off";
 }
 /**
  * Mace Mix's next round: the last round's course, bots and props away, this drill's course, kit and start. The
  * floor stays (it is as big as the biggest round needs).
  */
 void swap(Drill next){
  unhold();DrillHold.clear();
  removeBots();
  for(var e:props)if(!e.isRemoved())e.discard();
  props.clear();
  var p=t.p;p.stopFallFlying();p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
  building=true;
  try{
   for(var pos:course){
    int dx=pos.getX()-X,dz=pos.getZ()-Z;
    put(pos,pos.getY()==Y&&Math.abs(dx)<=floorR&&Math.abs(dz)<=floorR?floorBlock(dx,dz,floorR).defaultBlockState():Blocks.AIR.defaultBlockState());
   }
   course.clear();
   coursing=true;next.build();
  }finally{building=false;coursing=false;}
  next.kit();sync();
  next.begin();
 }
 /** Puts you at (dx, dy, dz) on the range, block centred; dy 1 stands on the floor. */
 void tp(double dx,double dy,double dz,float yaw,float pitch){
  var p=t.p;
  p.stopRiding();
  //? if <1.21.2 {
  /*p.teleportTo(t.w,X+dx+.5,Y+dy,Z+dz+.5,Set.of(),yaw,pitch);
  *///?} else
  p.teleportTo(t.w,X+dx+.5,Y+dy,Z+dz+.5,Set.of(),yaw,pitch,true);
  p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
 }
 void title(String big,net.minecraft.ChatFormatting color,String sub){
  var p=t.p;
  p.connection.send(new ClientboundSetTitlesAnimationPacket(2,30,8));
  p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(sub).withStyle(GRAY)));
  p.connection.send(new ClientboundSetTitleTextPacket(Component.literal(big).withStyle(color,BOLD)));
 }
 void sound(boolean good){
  var p=t.p;
  p.connection.send(new ClientboundSoundPacket(good?net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING:net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS,
    net.minecraft.sounds.SoundSource.PLAYERS,p.getX(),p.getY(),p.getZ(),.8f,good?1.5f:.6f,0));
 }
 void click(float pitch){
  var p=t.p;
  p.connection.send(new ClientboundSoundPacket(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT,net.minecraft.sounds.SoundSource.PLAYERS,p.getX(),p.getY(),p.getZ(),.6f,pitch,0));
 }
 void bar(String msg){t.bar(msg);}
 /** A new personal best for this drill (higher is better): saved in drill_best.txt. */
 boolean personalBest(String id,int value){
  Integer old=best.get(id);
  if(old!=null&&old>=value)return false;
  best.put(id,value);
  write();
  return true;
 }
 /** drill_best.txt: the bests ("stunslam 12") and the levels ("level.stunslam 4"). */
 void write(){
  var lines=new ArrayList<String>();
  for(var e:best.entrySet())lines.add(e.getKey()+" "+e.getValue());
  Collections.sort(lines);
  try{Files.write(dir.resolve(BEST),lines);}catch(IOException e){s.tell("Could not save your drill progress.");}
 }
 /** The level a drill starts at: where you left it, or 1. */
 int level(String id){Integer v=best.get("level."+id);return v==null?1:Math.max(1,Math.min(DrillScore.MAX_LEVEL,v));}
 void saveLevel(String id,int level){best.put("level."+id,level);write();}
 static String levelText(Drill x){var info=x.levelInfo();return info.isEmpty()?"":"   "+info;}
 /** The level went up or down: a title, a sound and what the new level asks. */
 void levelUp(Drill x,boolean up){
  var p=t.p;
  p.connection.send(new ClientboundSoundPacket(up?net.minecraft.sounds.SoundEvents.NOTE_BLOCK_CHIME:net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BASS,
    net.minecraft.sounds.SoundSource.PLAYERS,p.getX(),p.getY(),p.getZ(),.7f,up?1.2f:.5f,0));
  s.tell((up?"Level up! ":"Level down: ")+"Level "+x.level+"/"+DrillScore.MAX_LEVEL+levelText(x)
    +(up?"":"   Get "+DrillScore.LEVEL_UP+" of the next "+DrillScore.LEVEL_WINDOW+" to go back up."));
  bar((up?"LEVEL UP   ":"LEVEL DOWN   ")+"Level "+x.level+levelText(x));
 }
 void show(){
  if(bossbar==null||drill==null)return;
  var name=Component.literal(name(drill.id()).toUpperCase(Locale.ROOT)).withStyle(AQUA,BOLD)
   .append(Component.literal(drill.levels()?"   LV "+drill.level+(drill.recent.isEmpty()?"":" "+drill.dots()):"").withStyle(GOLD).withStyle(v->v.withBold(true)))
   .append(Component.literal("   "+drill.stats()).withStyle(WHITE).withStyle(v->v.withBold(false)));
  var extra=drill.extra();
  if(!extra.isEmpty())name.append(Component.literal("   "+extra).withStyle(YELLOW).withStyle(v->v.withBold(false)));
  bossbar.setName(name);bossbar.setProgress(Math.max(0f,Math.min(1f,drill.progress())));
  if(!bossbar.getPlayers().contains(t.p)){bossbar.removeAllPlayers();bossbar.addPlayer(t.p);}
  // The side panel (Info text: Side panel) shows the same: the drill, its stats, the last result.
  var top=new ArrayList<Component>();
  top.add(Component.literal(name(drill.id())).withStyle(LIGHT_PURPLE,BOLD));
  for(String part:drill.stats().split(" {3}"))if(!part.isBlank())top.add(Component.literal(part.trim()).withStyle(WHITE));
  for(String part:extra.split(" {3}"))if(!part.isBlank())top.add(Component.literal(part.trim()).withStyle(YELLOW));
  if(!last.isEmpty())top.add(Component.literal(last.split(" / ")[0]).withStyle(lastGood?GREEN:RED));
  s.prefs.top(top);
 }

 // ------------------------------------------------------------------ for tests

 static OrbitDrills get(MinecraftServer server){var t=Arena.training(server);return t==null||t.orbit==null?null:t.orbit.drills;}
 /** A line for the game test: "drill=id tries=n wins=n streak=n" plus the drill's own state and the last result. */
 public static String state(MinecraftServer server){
  var d=get(server);
  if(d==null)return "none";
  if(d.drill==null)return "drill=none journal="+d.before.size();
  var x=d.drill;
  return "drill="+x.id()+" level="+x.level+" tries="+x.tries+" wins="+x.wins+" streak="+x.streak+" "+x.debug()+" last="+d.last.replace(' ','_');
 }
 /** A drill's settings for the test: "key=index" pairs, in menu order. */
 public static String options(MinecraftServer server,String id){
  var d=get(server);if(d==null)return "none";
  var x=create(d,id);var parts=new ArrayList<String>();
  for(var o:x.options())parts.add(o.key()+"="+d.setting(x,o.key()));
  return String.join(",",parts);
 }
 /** Sets a drill's setting for the test, as the menu would (step from the default, so 0 is the default). */
 public static void setting(MinecraftServer server,String id,String key,int value){
  var d=get(server);if(d==null)return;
  var x=create(d,id);
  for(var o:x.options())if(o.key().equals(key)){d.change(x,o,0);for(int i=0;i<Math.floorMod(value-o.def(),o.values().length);i++)d.change(x,o,1);}
 }
 /** The drill layout for the test: "kit", "off" (each drill's own slots); either way nothing learned. */
 public static void layoutMode(MinecraftServer server,String mode){
  var d=get(server);if(d==null)return;
  d.layout.mode=mode.equals(DrillLayout.OFF)?DrillLayout.OFF:DrillLayout.KIT;d.layout.learned.clear();d.layout.save();
 }
 /** Every drill's settings back to the defaults (for the test). */
 public static void defaults(MinecraftServer server){
  var d=get(server);if(d==null)return;
  d.settings.clear();
  try{Files.deleteIfExists(d.dir.resolve(SETTINGS));}catch(IOException e){d.s.tell("Could not save the drill settings.");}
 }
 /** Where you are held, or null when no drill holds you. */
 public static Vec3 anchor(MinecraftServer server){var d=get(server);return d==null||d.hold==0?null:d.anchor;}
 /** Ping practice and the info text for the test: sets them (ping -1 and info -1 leave them). */
 public static void prefs(MinecraftServer server,int ping,int info){
  var d=get(server);if(d==null)return;
  if(ping>=0)d.s.prefs.setPing(ping);
  if(info>=0){d.s.prefs.info=info;d.s.prefs.stepInfo(0);}
 }
 /** Where the drill's current target is (bot, target block or tracking target), or null. */
 public static Vec3 target(MinecraftServer server){
  var d=get(server);
  return d==null||d.drill==null?null:d.drill.target();
 }
}
