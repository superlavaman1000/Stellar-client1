package com.stellarclient.practice.dojo;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.*;
import net.minecraft.core.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.world.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import static net.minecraft.ChatFormatting.*;
import static com.stellarclient.practice.dojo.OrbitGallery.key;
import static com.stellarclient.practice.dojo.OrbitGallery.kitName;

/**
 * Stellar Orbit, the Combat Hub map: a compact hub with 32 kit chests and 5 custom chests, 15 restocking
 * supply chests, the bot lab, the four arenas and two timed courses (Nova Circuit on ice, Starfall parkour),
 * plus a builder mode and /exportmap.
 *
 * It runs on top of Training (arenas, the bot and duels stay Training's; the hub, kits, supplies, courses and
 * building are handled here) in two kinds of world, each with its own layout (OrbitGallery):
 *  - orbit_hub.txt: the Orbit Hall, the compact hub Stellar ships. Always Stellar's own, add-on jars or not.
 *  - summit.txt: the add-on era's map (a hand-installed "Stellar Orbit"). The Stellar-Orbit add-on jar runs
 *    those when it is installed (OrbitAddons); without it, Stellar does, with the old coordinates.
 */
public final class OrbitHub {
 /** The add-on era's marker, and the Orbit Hall's. */
 static final String MARKER="summit.txt",HALL="orbit_hub.txt";
 final Training t;
 final Path dir;
 final OrbitGallery g;
 final OrbitSupplies supply;
 final OrbitTrial trial;
 /** The practice drills on the drill range. */
 final OrbitDrills drills;
 /** The Concourse: a station for everything. */
 final OrbitConcourse concourse;
 /** Ping practice and the info text (orbit_settings.txt). */
 final OrbitPrefs prefs;
 boolean build;
 int custom,refill;
 /** Kits this world's Minecraft is too old for (hub_version.txt): kit number to the version they need. */
 final Map<Integer,String> needs;
 OrbitHub(Training t,Path dir,OrbitGallery g){
  this.t=t;this.dir=dir;this.g=g;
  t.shop.lookup.clear();
  for(int i=-5;i<=32;i++)if(i!=0){
   var b=g.kit(i);t.shop.lookup.put(b.first(),i);t.shop.lookup.put(b.second(),i);
  }
  prefs=new OrbitPrefs(dir);
  supply=new OrbitSupplies(this);trial=new OrbitTrial(this);drills=new OrbitDrills(this);concourse=new OrbitConcourse(this);
  needs=OrbitHubFilter.needs(dir);
 }
 /** Orbit for a world folder, or null: not an Orbit map, or the add-on jar runs this (add-on era) map. */
 static OrbitHub open(Training t,Path dir){
  if(Files.isRegularFile(dir.resolve(HALL)))return new OrbitHub(t,dir,OrbitGallery.HALL);
  return !OrbitAddons.SUMMIT&&Files.isRegularFile(dir.resolve(MARKER))?new OrbitHub(t,dir,OrbitGallery.LEGACY):null;
 }
 static OrbitHub get(MinecraftServer server){var t=Arena.training(server);return t==null?null:t.orbit;}
 static OrbitHub get(ServerLevel w){return get(w.getServer());}

 // ------------------------------------------------------------------ hooks from Arena, HubRoom, mixins

 /** Builder mode: the map's protection and the arena journal stand aside. */
 static boolean building(ServerLevel w){
  if(!w.getServer().isSameThread())return false;
  var s=get(w);return s!=null&&s.build&&s.t.w==w&&!s.t.server.isPublished();
 }
 /** The east wall's signs instead of the old hub's indicator lamps. */
 static boolean panel(HubRoom room){
  var s=get(room.w);if(s==null||s.t.room!=room)return false;
  s.g.settings(s.t);return true;
 }
 /** A successful ender pearl in an arena reloads the selected kit on the next tick. */
 public static void pearl(ServerPlayer p){
  //? if >=1.21.6 || <=1.21.2
  var s=get(p.level());
  //? if >1.21.2 <1.21.6
  /*var s=get(p.serverLevel());*/
  // Not in a kit duel: there the bot has no refills either.
  if(s!=null&&s.t.p==p&&!s.build&&s.t.area>=0&&s.t.mode==0&&!s.t.server.isPublished())s.refill=s.selected();
 }
 /** Opens an enabled supply chest's copy. False: let the chest open normally. */
 public static boolean take(ServerPlayer p,BlockPos pos){
  //? if >=1.21.6 || <=1.21.2
  var s=get(p.level());
  //? if >1.21.2 <1.21.6
  /*var s=get(p.serverLevel());*/
  return s!=null&&s.t.p==p&&!s.build&&s.t.w==p.level()&&!s.t.server.isPublished()&&s.supply.take(pos);
 }
 /** True when Stellar's own Orbit runs this server's world (for tests and the practice screen). */
 public static boolean active(MinecraftServer server){return get(server)!=null;}
 /** A one-line state for tests: "course gate ticks running finished build area". */
 public static String state(MinecraftServer server){
  var s=get(server);if(s==null)return "none";
  return s.trial.mode+" "+s.trial.gate+" "+s.trial.ticks+" "+s.trial.running+" "+s.trial.finished+" "+s.build+" "+s.t.area;
 }
 /** The ice track's centre points, for the game test's lap. */
 public static int[][] track(){return OrbitRoutes.TRACK.clone();}
 /** The themed course running ("" for none), for tests. */
 public static String course(MinecraftServer server){var s=get(server);return s==null||s.trial.mode!=3?"":s.trial.course.id;}
 /** A course's checkpoints {x, feet y, z, yaw, floor, radius}, start first and finish last, for tests. */
 public static int[][] coursePoints(String id){var c=OrbitCourses.get(id);return c==null?null:c.points.clone();}
 /** A course's centre and size {cx, cz, r, boat 1/0}, and its launch pads, for tests. */
 public static int[] courseInfo(String id){var c=OrbitCourses.get(id);return c==null?null:new int[]{c.cx,c.cz,c.r,c.boat?1:0};}
 public static int[][] courseLifts(String id){var c=OrbitCourses.get(id);return c==null?null:c.lifts.clone();}
 public static List<String> courses(){return List.of(OrbitCourses.IDS);}
 /** Your best time on a course in ticks (0: none), for tests. */
 public static int courseBest(MinecraftServer server,String id){var s=get(server);return s==null?0:s.trial.courseBest.getOrDefault(id,0);}
 /** The Concourse station's button for a command, or null, for tests. */
 public static BlockPos station(String cmd){for(var st:OrbitConcourse.STATIONS)if(cmd.equals(st.cmd()))return OrbitConcourse.button(st);return null;}
 /** The Concourse: {centre x, centre z, arrival x, y, z}, for tests. */
 public static double[] concourse(){var a=OrbitConcourse.ARRIVE;return new double[]{OrbitConcourse.CX,OrbitConcourse.CZ,a[0],a[1],a[2]};}

 // ------------------------------------------------------------------ commands

 /**
  * Registered after Training's commands (Arena.register), so after the Stellar-Orbit add-on's own /ice,
  * /restock and so on when that jar is installed: Stellar's version runs in a world Stellar's Orbit runs,
  * and the add-on's (kept from the node it replaces) everywhere else.
  */
 static void register(CommandDispatcher<CommandSourceStack> d){
  for(String name:"ice iceboat parkour course concourse retry checkpoint orbit supplies restock builder exportmap".split(" ")){
   var old=d.getRoot().getChild(name);
   // Taken now: registering merges into this same node and replaces its command with ours.
   var addon=addon(old);
   var cmd=Commands.literal(name).executes(new Ours(name,"",addon));
   String opts=switch(name){
    case "restock"->"all none add remove";
    case "builder"->"on off";
    case "orbit"->"help";
    case "parkour"->"classic starfall space rooftops ancient";
    case "ice","iceboat"->"nova sakura summit";
    case "course"->String.join(" ",OrbitCourses.IDS);
    default->"";
   };
   if(!opts.isEmpty())for(String v:opts.split(" ")){
    var before=addon(old==null?null:old.getChild(v));
    cmd.then(Commands.literal(v).executes(new Ours(name,v,before)));
   }
   d.register(cmd);
  }
  OrbitDrills.register(d);
  for(String n:new String[]{"kit","editkit"})d.register(Commands.literal(n).then(Commands.literal("tnt").executes(c->Training.invoke(c.getSource(),n.equals("kit")?"preset32":"edit32"))));
 }
 /** Stellar's version of an Orbit command, falling back to the add-on's outside Stellar's Orbit. */
 record Ours(String cmd,String arg,com.mojang.brigadier.Command<CommandSourceStack> addon) implements com.mojang.brigadier.Command<CommandSourceStack>{
  @Override public int run(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c)throws com.mojang.brigadier.exceptions.CommandSyntaxException{return OrbitHub.run(c,cmd,arg,addon);}
 }
 /** The add-on's command on a node, never one of ours (registering twice would call itself). */
 static com.mojang.brigadier.Command<CommandSourceStack> addon(com.mojang.brigadier.tree.CommandNode<CommandSourceStack> node){
  var c=node==null?null:node.getCommand();
  return c instanceof Ours o?o.addon():c;
 }
 static int run(com.mojang.brigadier.context.CommandContext<CommandSourceStack> c,String cmd,String arg,com.mojang.brigadier.Command<CommandSourceStack> addon)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  var src=c.getSource();
  var t=Arena.training(src.getServer());var s=t==null?null:t.orbit;
  if(s==null&&addon!=null)return addon.run(c);
  if(s==null||src.getPlayer()==null||src.getPlayer()!=t.p||!t.initialized||t.server.isPublished()){
   src.sendFailure(Component.literal("Open Stellar Orbit (Practice in the launcher) in private singleplayer first."));return 0;
  }
  if(!t.p.isAlive())return 0;
  s.doCmd(cmd,arg);return 1;
 }
 static MutableComponent prefix(){return Component.literal("ORBIT   ").withStyle(LIGHT_PURPLE,BOLD);}
 void tell(String msg){t.p.sendSystemMessage(prefix().append(Component.literal(msg).withStyle(WHITE).withStyle(v->v.withBold(false))));}
 /** A row of clickable commands; each {command, what it does} shows its description on hover. */
 void links(String label,String[][] cmds){
  var text=Component.literal(String.format(Locale.ROOT,"%-9s",label)).withStyle(GRAY);
  for(String[] c:cmds){
   String shown=c[0].replace("arena ","").replace("bot ","").replace("drill ","").replace("duel ","");
   text.append(Component.literal("["+shown+"] ").withStyle(AQUA).withStyle(st->st
     .withClickEvent(new ClickEvent.RunCommand("/"+c[0]))
     .withHoverEvent(new HoverEvent.ShowText(Component.literal("/"+c[0]).withStyle(AQUA).append(Component.literal("\n"+c[1]).withStyle(GRAY))))));
  }
  t.p.sendSystemMessage(text);
 }
 void guide(){
  t.p.sendSystemMessage(prefix().append(Component.literal("Stellar Orbit   ").withStyle(WHITE).withStyle(v->v.withBold(true)))
    .append(Component.literal("Click a command. Hover to see what it does.").withStyle(GRAY).withStyle(v->v.withBold(false))));
  links("Practice",new String[][]{{"kits","Pick a kit. Left click equips, right click edits."},{"kitroom","Walk the gallery of kit chests."},
    {"supplies","Visit the supply chests."},{"restock","Edit and switch the restocking chests."},{"hub","Back to spawn from anywhere."}});
  links("Places",new String[][]{{"concourse","The Concourse: a button for every arena, drill, course and tool."},{"hub","The Orbit Hall."}});
  links("Parkour",new String[][]{{"parkour","Starfall: a crystal spiral over the clouds."},{"parkour space","Outer Space: low gravity and launch pads."},
    {"parkour rooftops","Rooftops: across a city skyline."},{"parkour ancient","Ancient City: up through a deep dark cavern."},{"parkour classic","Starfall Classic: 36 jumps by the Hall."}});
  links("Ice races",new String[][]{{"ice","Nova Circuit: a timed boat lap on ice."},{"ice sakura","Sakura Circuit: a lap through a torii garden."},{"ice summit","Summit Descent: down a mountain."}});
  links("Courses",new String[][]{
    {"checkpoint","Back to your last checkpoint."},{"retry","Start the course or drill again."}});
  links("Drills",drillLinks());
  links("Arenas",new String[][]{{"arena netherite","Protected platform."},{"arena mushroom","Mushroom fields. Dig to deepslate."},
    {"arena sand","Desert. Dig to deepslate."},{"arena forest","Forest. Dig to deepslate."}});
  links("Maps",OrbitMaps.menu());
  links("Duel",duelLinks());
  links("Bot",new String[][]{{"spawnbot","Spawn FixzyTheBot in the arena."},{"removebot","Dismiss the bot."},{"resetarena","Restore the arena."},
    {"bot dummy","Stands still, takes knockback."},{"bot pinned","Locked in place."},{"bot hard","Fights back at full strength."},{"bot stats","Wins, losses and streak."}});
  links("Create",new String[][]{{"builder on","Creative building. Changes stay."},{"builder off","Back to play."},{"exportmap","Save a shareable ZIP of this map."}});
 }
 void doCmd(String cmd,String arg){
  switch(cmd){
   case "orbit"->guide();
   case "ice","iceboat"->{if(arg.isEmpty()||arg.equals("nova"))trial.start(1);else course(arg);}
   case "parkour"->{if(arg.equals("classic"))trial.start(2);else course(arg.isEmpty()?"starfall":arg);}
   case "course"->{if(arg.isEmpty())concourse.go();else course(arg);}
   case "concourse"->concourse.go();
   case "checkpoint"->{if(drills.active())tell("Drills have no checkpoints: /retry starts over.");else trial.retry(false);}
   case "retry"->{if(drills.active())drills.start(drills.drill.id());else trial.retry(true);}
   case "restock"->supply.manage(arg);
   case "builder"->builder(arg.equals("on")||arg.isEmpty()&&!build);
   case "supplies"->{t.travel(-1);warp(g.supplies);t.bar("Restocking chests   /   Left takes a stack, right takes one   /   /restock");}
   case "exportmap"->OrbitExport.save(this);
  }
 }
 /** A themed course: placed the first time (you wait in the hub), then started. */
 void course(String id){
  var c=OrbitCourses.get(id);
  if(c==null){tell("No course called "+id+". Try the Concourse: /concourse");return;}
  t.travel(-1);
  if(OrbitMaps.ready(t,c.site()))trial.start(c);
 }
 void warp(int[] at){warp(at[0],at[1],at[2],at[3]);}
 void warp(int x,int y,int z,float yaw){
  var p=t.p;
  p.stopRiding();p.teleportTo(t.w,x+.5,y,z+.5,Set.of(),yaw,0,true);
  p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
 }
 void builder(boolean on){
  if(on==build){tell(on?"Builder is already on.":"Builder is already off.");return;}
  t.p.closeContainer();
  if(on){
   t.remove();
   if(t.area>=0){t.journal.reset();warp(HubRoom.cx(t.area),65,778,180);}
   trial.stop();drills.stop();
   build=true;t.p.setGameMode(GameType.CREATIVE);
   tell("Builder ON. Blocks you place and break stay. /builder off to play.");
   tell("Aim at a chest and use /restock add or /restock remove. /hub returns to play.");
  }else{
   build=false;
   if(t.area>=0)t.travel(t.area);else t.travel(-1);
   tell("Builder OFF. Your changes are saved.");
  }
 }
 /**
  * The kit chests that follow MCTiers' test kits (Loadout builds them). When KITS_VERSION goes up, Stellar writes
  * them into this world's chests once (kits_version.txt remembers it), so an update reaches maps made before it.
  * The five custom chests are never touched, and between updates any edit you make to a kit chest stays.
  */
 static final int KITS_VERSION=1;
 static final int[] TIER_KITS={1,2,3,4,5,6,7,8};
 void updateKits(){
  var f=dir.resolve("kits_version.txt");
  int have=0;
  try{if(Files.isRegularFile(f))have=Integer.parseInt(Files.readString(f).trim());}catch(IOException|NumberFormatException e){have=0;}
  if(have>=KITS_VERSION)return;
  int n=0;
  for(int id:TIER_KITS){
   if(needs.containsKey(id))continue;
   var station=g.kit(id);
   t.w.getChunk(station.first().getX()>>4,station.first().getZ()>>4);
   var c=t.shop.contents(station);
   if(c==null||c.getContainerSize()!=54)continue;
   Loadout kit;
   try{kit=new Loadout(t.room.items,id);}catch(RuntimeException e){com.stellarclient.StellarClient.LOGGER.warn("Kit "+id,e);continue;}
   c.clearContent();
   for(int j=0;j<kit.bag.size();j++)c.setItem(j,kit.bag.get(j).copy());
   for(int j=0;j<4;j++)c.setItem(36+j,kit.armor[j].copy());
   c.setItem(40,kit.off.copy());c.setChanged();n++;
  }
  try{Files.writeString(f,Integer.toString(KITS_VERSION));}catch(IOException e){com.stellarclient.StellarClient.LOGGER.warn("kits_version.txt",e);}
  if(n>0)tell("Kits updated to match MCTiers' test kits ("+n+" kits). Your custom kits are unchanged.");
 }
 /** For the game tests: the chunks ("x,z") holding the MCTiers kit chests that updateKits rewrites. */
 public static Set<String> kitChunks(){
  var out=new TreeSet<String>();
  for(int id:TIER_KITS)for(var b:new BlockPos[]{OrbitGallery.HALL.kit(id).first(),OrbitGallery.HALL.kit(id).second()})out.add((b.getX()>>4)+","+(b.getZ()>>4));
  return out;
 }
 /** For the game tests: sets the duel bot's skill, 1 to 10 (this mode's level, and the bot in the arena now). */
 public static void botSkill(MinecraftServer server,double skill){
  var o=get(server);if(o==null)return;
  o.t.skills[o.t.mode]=skill;if(o.t.bot!=null)o.t.bot.skill=skill;
 }
 /** For the game tests: the kit duel ("mode set next bot-health bot-mainhand used..."). */
 public static String duelState(MinecraftServer server){
  var o=get(server);if(o==null)return "no hub";
  var t=o.t;var b=t.bot;
  var did=new StringBuilder();t.used.forEach((k,v)->did.append(k).append(':').append(v).append(','));
  return "area="+t.area+" used="+did+" mode="+(t.mode>0?BotKit.MODES[t.mode]:"none")+" skill="+t.skills[t.mode]+" set="+t.set[0]+"-"+t.set[1]+" next="+t.next
    +" bot="+(b==null?"none":(int)Math.ceil(b.getHealth())+" holding="+net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(b.getMainHandItem().getItem()).getPath()
    +" off="+net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(b.getOffhandItem().getItem()).getPath()
    +" y="+String.format(java.util.Locale.ROOT,"%.1f",b.getY())+(b.kit==null?" kit=none":" acts="+b.kit.acts+" range="+String.format(java.util.Locale.ROOT,"%.1f",b.kit.lastRange)));
 }
 /** For the game tests: how many MCTiers kit chests hold exactly what Loadout builds, as "matching/checked". */
 public static String kitCheck(MinecraftServer server){
  var o=get(server);
  if(o==null)return "no hub";
  int ok=0,all=0;
  for(int id:TIER_KITS){
   if(o.needs.containsKey(id))continue;
   var c=o.t.shop.contents(o.g.kit(id));
   if(c==null)continue;
   all++;
   var kit=new Loadout(o.t.room.items,id);
   boolean same=true;
   for(int j=0;j<36;j++)same&=net.minecraft.world.item.ItemStack.matches(c.getItem(j),j<kit.bag.size()?kit.bag.get(j):net.minecraft.world.item.ItemStack.EMPTY);
   for(int j=0;j<4;j++)same&=net.minecraft.world.item.ItemStack.matches(c.getItem(36+j),kit.armor[j]);
   same&=net.minecraft.world.item.ItemStack.matches(c.getItem(40),kit.off);
   if(same)ok++;
  }
  return ok+"/"+all;
 }
 /** Training.travel: arenas (to>=0) stay Training's; the hub is Orbit's. */
 boolean travel(int to){
  drills.stop();build=false;trial.stop();refill=0;
  if(to>=0)return false;
  var p=t.p;if(!p.isAlive())return true;
  p.closeContainer();p.stopRiding();p.stopUsingItem();t.remove();t.journal.reset();
  t.area=-1;p.setGameMode(GameType.ADVENTURE);warp(0,65,0,180);t.clean();
  if(!t.initialized){
   if(Files.isRegularFile(dir.resolve("setup.flag"))){
    g.build(t);
    try{Files.delete(dir.resolve("setup.flag"));}catch(IOException e){throw new UncheckedIOException(e);}
   }
   g.settings(t);trial.cleanBoats();updateKits();
   p.connection.send(new ClientboundSetTitlesAnimationPacket(10,50,15));
   p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Combat Hub   /   /orbit for every command").withStyle(GRAY)));
   p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("STELLAR ORBIT").withStyle(LIGHT_PURPLE,BOLD)));
   guide();
  }
  OrbitSigns.show(t.w,g);
  OrbitMaps.hubSigns(this);
  OrbitConcourse.hall(this);
  return true;
 }
 void visit(){t.travel(-1);warp(g.gallery);t.bar("Open a chest to edit   /   Button beside it equips   /   /hub");}
 /** Training.command: true when Orbit handled it. */
 boolean handle(String a){
  if(a.equals("help")){guide();return true;}
  // A kit replaces the drill's kit: the drill ends first (and gives your gear back), then the kit loads.
  if(drills.active()&&(a.startsWith("preset")||a.startsWith("edit")||a.equals("kitroom")||a.equals("workshop")))t.travel(-1);
  if(build&&(a.equals("spawn")||a.equals("spawnbot")||a.equals("pinned")||a.equals("dummy")||a.equals("easy")||a.equals("normal")||a.equals("hard"))){tell("/builder off to resume duels.");return true;}
  return false;
 }
 void edit(int i){
  if(!valid(i))return;
  var b=g.kit(i);var c=t.shop.contents(b);
  if(c==null||c.getContainerSize()!=54){tell("Restore both halves of this kit chest.");return;}
  var title=Component.literal((i<0?"Custom ":String.format(Locale.ROOT,"%02d ",i))+kitName(i)+"   /   ")
    .append(Component.keybind("key.swapOffhand").withStyle(DARK_AQUA)).append(" doubles");
  t.p.openMenu(new SimpleMenuProvider((id,inv,p)->new Workshop.Editor(id,inv,c,b,t.w),title));
 }
 static boolean valid(int i){return i!=0&&i>=-5&&i<=32;}
 boolean equip(int i,boolean refresh){
  if(!valid(i))return false;
  var c=t.shop.contents(g.kit(i));var p=t.p;
  if(c!=null&&c.isEmpty()&&needs.containsKey(i)){tell(kitName(i)+" needs Minecraft "+needs.get(i)+" or newer. Gear unchanged.");return false;}
  if(c==null||c.getContainerSize()!=54||c.isEmpty()){tell("Empty kit. Gear unchanged.");return false;}
  int selected=p.getInventory().getSelectedSlot();
  int left=Workshop.equip(p,c,i<0);
  if(refresh&&selected!=0){p.getInventory().setSelectedSlot(selected);p.connection.send(new ClientboundSetHeldSlotPacket(selected));}
  if(!refresh){
   refill=0;custom=i<0?i:0;
   for(int j=1;j<=5;j++)p.removeTag("orbit.custom."+j);
   if(i<0){t.select(0);p.addTag("orbit.custom."+(-i));t.resist();}
   if(left>0)tell("Extra stacks stayed in the chest.");
  }
  return true;
 }
 /** One line for the kit menu: the first items of the kit's hotbar, as its chest holds them now. */
 String summary(int i){
  var c=t.shop.contents(g.kit(i));
  if(c!=null&&c.isEmpty()&&needs.containsKey(i))return "Needs Minecraft "+needs.get(i)+"+";
  if(c==null||c.isEmpty())return "Empty chest";
  var names=new ArrayList<String>();int more=0;
  for(int j=0;j<9;j++){
   var s=c.getItem(j);if(s.isEmpty())continue;
   if(names.size()<3)names.add((s.getCount()>1?s.getCount()+" ":"")+s.getHoverName().getString());else more++;
  }
  if(names.isEmpty())return "Hotbar empty";
  return String.join(", ",names)+(more>0?", +"+more:"");
 }
 /** The kit you last equipped: 1-32, -1 to -5 for a custom chest, 0 for none. */
 int selected(){
  for(int i=1;i<=32;i++)if(t.p.entityTags().contains("dojo.kit."+i))return i;
  for(int i=1;i<=5;i++)if(t.p.entityTags().contains("orbit.custom."+i))return -i;
  return 0;
 }
 /** Training.tick: true when Orbit handled this tick (the hub, a course or builder mode). */
 boolean tick(ServerPlayer p){
  if(t.p!=null&&t.p!=p){trial.stop();drills.stop(p);build=false;refill=0;}
  if(refill!=0){
   int i=refill;refill=0;
   if(p.isAlive()&&p==t.p&&i==selected()&&!build)equip(i,true);
  }
  if(!t.initialized||!p.isAlive()||t.dead||p!=t.p)return false;
  if(build){
   if(t.frames++%30==0)t.bar("BUILDER    /    Changes stay    /    /builder off    /restock add");
   return true;
  }
  if(t.area>=0)return false;
  t.frames++;
  if(p.level()!=t.w){t.travel(-1);return true;}
  if(p.containerMenu instanceof Library menu&&menu.selection!=0){
   int k=menu.selection;p.closeContainer();if(k!=-1&&drills.active())t.travel(-1);if(k==100)visit();else if(k< -1)edit(-k-1);else if(k>0)t.loadPreset(k);
  }
  if(p.containerMenu instanceof DrillMenu menu&&menu.selection!=null){
   String k=menu.selection;p.closeContainer();if(k.equals("hub"))t.travel(-1);else if(!k.isEmpty())drills.start(k);
  }
  Protection.player(p);t.journal.flush();
  if(trial.mode!=0){trial.tick();return true;}
  if(drills.active()){drills.tick();return true;}
  if(concourse.tick(p)){t.resist();return true;}
  if(p.getY()<59||Math.abs(p.getX())>43||Math.abs(p.getZ())>42){t.travel(-1);return true;}
  t.resist();
  if(t.frames%10==0){
   if(p.experienceLevel<100)p.setExperienceLevels(100);
   for(var q:g.anvils){
    var b=t.w.getBlockState(q);
    if(b.is(Blocks.CHIPPED_ANVIL)||b.is(Blocks.DAMAGED_ANVIL)||!g.legacy&&b.isAir())t.w.setBlock(q,Blocks.ANVIL.defaultBlockState(),18);
   }
  }
  if(p.containerMenu!=p.inventoryMenu)return true;
  if(t.frames%50==0)hint(p);
  if(!g.legacy||p.getZ()<-10){
   for(int i=-5;i<=32;i++)if(i!=0&&t.pressed(key(g.kit(i)))){
    if(i>0)t.loadPreset(i);else if(equip(i,false))tell("Custom "+Armory.KITS[-i-1]+" equipped");return true;
   }
  }
  if(!g.legacy||p.getX()<-13){
   for(int i=0;i<supply.builtIn;i++)if(t.pressed(key(g.stock(i)))){supply.edit(i);return true;}
  }
  if(t.pressed(g.menu))Library.open(t);
  else if(t.pressed(g.kits))visit();
  else if(t.pressed(g.restock))supply.manage("");
  else if(t.pressed(g.stores))doCmd("supplies","");
  else if(t.pressed(g.clear)){
   t.select(0);for(int j=1;j<=5;j++)p.removeTag("orbit.custom."+j);
   p.getInventory().clearContent();t.clean();p.inventoryMenu.broadcastFullState();tell("Gear and effects cleared.");
  }
  else{
   for(int i=0;i<6;i++)if(t.pressed(g.gate(i))){if(i<4)t.travel(i);else trial.start(i-3);return true;}
   for(int i=0;i<9;i++)if(t.pressed(g.control(i))){t.options[i]=(t.options[i]+1)%(i==8?2:HubRoom.VALUES[i].length);t.apply(i);return true;}
  }
  return true;
 }
 /** The hub's action bar: where things are, and which kit you have. */
 /** The /orbit guide's duel row: one click for each MCTiers mode, kits and set included. */
 String[][] duelLinks(){
  var list=new ArrayList<String[]>();
  for(int i=1;i<BotKit.MODES.length;i++){
   if(needs.containsKey(i))continue;
   list.add(new String[]{"duel "+BotKit.MODES[i],Loadout.NAMES[i-1]+": you and the bot both get the MCTiers kit. First to "+BotKit.FT[i]+" rounds; the bot gets better as you win."});
  }
  return list.toArray(new String[0][]);
 }
 /** The /orbit guide's drill row (Lunge Swap only where spears exist). */
 String[][] drillLinks(){
  var list=new ArrayList<String[]>();
  list.add(new String[]{"drills","Pick a drill from a menu. Right click one for its settings."});
  list.add(new String[]{"drills mace","Mace Mix: a different mace drill every attempt, at random heights and difficulties."});
  list.add(new String[]{"drill stunslam","Stun Slam: axe the shield down, then mace smash in the stun window."});
  list.add(new String[]{"drill smash","Mace Smash: drop or wind charge onto a moving bot and mace smash it."});
  if(OrbitDrills.available("lungeswap"))list.add(new String[]{"drill lungeswap","Lunge Swap: held in the air, spear lunge, then swap and hit."});
  list.add(new String[]{"drill breachswap","Breach Swap: held in the air, swap to the Breach mace as you hit."});
  list.add(new String[]{"drill elytramace","Elytra Mace: held up high, any input lets go, glide in and smash."});
  list.add(new String[]{"drill clutch","Clutch: survive random falls and knockbacks."});
  list.add(new String[]{"drill aim","Aim Trainer: flick targets. /drill aim tracking for tracking."});
  list.add(new String[]{"drill layout","Drill kits follow your kit's layout; move things in a drill and it remembers."});
  list.add(new String[]{"orbitsettings","Practice settings: ping practice and the info text above your hotbar."});
  return list.toArray(new String[0][]);
 }
 void hint(ServerPlayer p){
  int k=selected();
  var text=Component.literal("ORBIT").withStyle(LIGHT_PURPLE,BOLD)
    .append(Component.literal(g.legacy?"    Kits N    Supplies W    Bot E    Play S    /orbit":"    Kits N + E    Supplies W    Play + Bot S    /orbit").withStyle(AQUA).withStyle(v->v.withBold(false)));
  if(k!=0)text.append(Component.literal("    "+(k<0?"Custom "+Armory.KITS[-k-1]:Loadout.NAMES[k-1])).withStyle(GREEN).withStyle(v->v.withBold(false)));
  prefs.show(p,text);
 }
}
