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
import static com.stellarclient.practice.dojo.OrbitGallery.*;

/**
 * Stellar Orbit, the Combat Hub map: a compact hub with a gallery of 32 kit chests and 5 custom chests,
 * a stockroom of restocking supply chests, bot controls on the east wall, the four arenas and two timed
 * courses (Nova Circuit on ice, Starfall parkour) to the south, plus a builder mode and /exportmap.
 *
 * It runs in any world with combat_hub.txt and summit.txt, on top of Training: arenas, the bot and duels
 * stay Training's; the hub, kits, supplies, courses and building are handled here. It started as the
 * Stellar-Orbit add-on jar; when that jar is still installed it does this job instead (OrbitAddons).
 */
public final class OrbitHub {
 static final String MARKER="summit.txt";
 final Training t;
 final Path dir;
 final OrbitSupplies supply;
 final OrbitTrial trial;
 boolean build;
 int custom,refill;
 OrbitHub(Training t,Path dir){
  this.t=t;this.dir=dir;
  t.shop.lookup.clear();
  for(int i=-5;i<=32;i++)if(i!=0){
   var b=kit(i);t.shop.lookup.put(b.first(),i);t.shop.lookup.put(b.second(),i);
  }
  supply=new OrbitSupplies(this);trial=new OrbitTrial(this);
 }
 /** Orbit for a world folder, or null: not an Orbit map, or the add-on jar runs it. */
 static OrbitHub open(Training t,Path dir){
  return !OrbitAddons.SUMMIT&&Files.isRegularFile(dir.resolve(MARKER))?new OrbitHub(t,dir):null;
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
  settings(s.t);return true;
 }
 /** A successful ender pearl in an arena reloads the selected kit on the next tick. */
 public static void pearl(ServerPlayer p){
  var s=get(p.level());if(s!=null&&s.t.p==p&&!s.build&&s.t.area>=0&&!s.t.server.isPublished())s.refill=s.selected();
 }
 /** Opens an enabled supply chest's copy. False: let the chest open normally. */
 public static boolean take(ServerPlayer p,BlockPos pos){
  var s=get(p.level());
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

 // ------------------------------------------------------------------ commands

 static void register(CommandDispatcher<CommandSourceStack> d){
  for(String name:"ice iceboat parkour retry checkpoint orbit supplies restock builder exportmap".split(" ")){
   var cmd=Commands.literal(name).executes(c->run(c.getSource(),name,""));
   String opts=switch(name){
    case "restock"->"all none add remove";
    case "builder"->"on off";
    case "orbit"->"help";
    default->"";
   };
   if(!opts.isEmpty())for(String v:opts.split(" "))cmd.then(Commands.literal(v).executes(c->run(c.getSource(),name,v)));
   d.register(cmd);
  }
  for(String n:new String[]{"kit","editkit"})d.register(Commands.literal(n).then(Commands.literal("tnt").executes(c->Training.invoke(c.getSource(),n.equals("kit")?"preset32":"edit32"))));
 }
 static int run(CommandSourceStack src,String cmd,String arg){
  var t=Arena.training(src.getServer());var s=t==null?null:t.orbit;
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
   String shown=c[0].replace("arena ","").replace("bot ","");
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
    {"supplies","Visit the west stockroom."},{"restock","Edit and switch the restocking chests."},{"hub","Back to spawn from anywhere."}});
  links("Courses",new String[][]{{"ice","Nova Circuit: a timed boat lap on ice."},{"parkour","Starfall: 36 timed jumps."},
    {"checkpoint","Back to your last checkpoint."},{"retry","Start the course again."}});
  links("Arenas",new String[][]{{"arena netherite","Protected platform."},{"arena mushroom","Mushroom fields. Dig to deepslate."},
    {"arena sand","Desert. Dig to deepslate."},{"arena forest","Forest. Dig to deepslate."}});
  links("Bot",new String[][]{{"spawnbot","Spawn FixzyTheBot in the arena."},{"removebot","Dismiss the bot."},{"resetarena","Restore the arena."},
    {"bot dummy","Stands still, takes knockback."},{"bot pinned","Locked in place."},{"bot hard","Fights back at full strength."},{"bot stats","Wins, losses and streak."}});
  links("Create",new String[][]{{"builder on","Creative building. Changes stay."},{"builder off","Back to play."},{"exportmap","Save a shareable ZIP of this map."}});
 }
 void doCmd(String cmd,String arg){
  switch(cmd){
   case "orbit"->guide();
   case "ice","iceboat"->trial.start(1);
   case "parkour"->trial.start(2);
   case "checkpoint"->trial.retry(false);
   case "retry"->trial.retry(true);
   case "restock"->supply.manage(arg);
   case "builder"->builder(arg.equals("on")||arg.isEmpty()&&!build);
   case "supplies"->{t.travel(-1);warp(-23,65,0,90);t.bar("Restocking chests   /   Left takes a stack, right takes one   /   /restock");}
   case "exportmap"->OrbitExport.save(this);
  }
 }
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
   trial.stop();
   build=true;t.p.setGameMode(GameType.CREATIVE);
   tell("Builder ON. Blocks you place and break stay. /builder off to play.");
   tell("Aim at a chest and use /restock add or /restock remove. /hub returns to play.");
  }else{
   build=false;
   if(t.area>=0)t.travel(t.area);else t.travel(-1);
   tell("Builder OFF. Your changes are saved.");
  }
 }
 /** Training.travel: arenas (to>=0) stay Training's; the hub is Orbit's. */
 boolean travel(int to){
  build=false;trial.stop();refill=0;
  if(to>=0)return false;
  var p=t.p;if(!p.isAlive())return true;
  p.closeContainer();p.stopRiding();p.stopUsingItem();t.remove();t.journal.reset();
  t.area=-1;p.setGameMode(GameType.ADVENTURE);warp(0,65,0,180);t.clean();
  if(!t.initialized){
   if(Files.isRegularFile(dir.resolve("setup.flag"))){
    OrbitGallery.build(t);
    try{Files.delete(dir.resolve("setup.flag"));}catch(IOException e){throw new UncheckedIOException(e);}
   }
   settings(t);trial.cleanBoats();
   p.connection.send(new ClientboundSetTitlesAnimationPacket(10,50,15));
   p.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Combat Hub   /   /orbit for every command").withStyle(GRAY)));
   p.connection.send(new ClientboundSetTitleTextPacket(Component.literal("STELLAR ORBIT").withStyle(LIGHT_PURPLE,BOLD)));
   guide();
  }
  OrbitSigns.show(t.w);
  return true;
 }
 void visit(){t.travel(-1);warp(0,65,-18,180);t.bar("Open a chest to edit   /   Button beside it equips   /   /hub");}
 /** Training.command: true when Orbit handled it. */
 boolean handle(String a){
  if(a.equals("help")){guide();return true;}
  if(build&&(a.equals("spawn")||a.equals("spawnbot")||a.equals("pinned")||a.equals("dummy")||a.equals("easy")||a.equals("normal")||a.equals("hard"))){tell("/builder off to resume duels.");return true;}
  return false;
 }
 void edit(int i){
  if(!valid(i))return;
  var b=kit(i);var c=t.shop.contents(b);
  if(c==null||c.getContainerSize()!=54){tell("Restore both halves of this kit chest.");return;}
  var title=Component.literal((i<0?"Custom ":String.format(Locale.ROOT,"%02d ",i))+kitName(i)+"   /   ")
    .append(Component.keybind("key.swapOffhand").withStyle(DARK_AQUA)).append(" doubles");
  t.p.openMenu(new SimpleMenuProvider((id,inv,p)->new Workshop.Editor(id,inv,c,b,t.w),title));
 }
 static boolean valid(int i){return i!=0&&i>=-5&&i<=32;}
 boolean equip(int i,boolean refresh){
  if(!valid(i))return false;
  var c=t.shop.contents(kit(i));var p=t.p;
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
  var c=t.shop.contents(kit(i));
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
  if(t.p!=null&&t.p!=p){trial.stop();build=false;refill=0;}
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
   int k=menu.selection;p.closeContainer();if(k==100)visit();else if(k< -1)edit(-k-1);else if(k>0)t.loadPreset(k);
  }
  Protection.player(p);t.journal.flush();
  if(trial.mode!=0){trial.tick();return true;}
  if(p.getY()<59||Math.abs(p.getX())>43||Math.abs(p.getZ())>42){t.travel(-1);return true;}
  t.resist();
  if(t.frames%10==0){
   if(p.experienceLevel<100)p.setExperienceLevels(100);
   for(int x:new int[]{-7,-4,4,7})for(int z:new int[]{-23,-21}){
    var q=new BlockPos(x,65,z);var b=t.w.getBlockState(q);
    if(b.is(Blocks.CHIPPED_ANVIL)||b.is(Blocks.DAMAGED_ANVIL))t.w.setBlock(q,Blocks.ANVIL.defaultBlockState(),18);
   }
  }
  if(p.containerMenu!=p.inventoryMenu)return true;
  if(t.frames%50==0)hint(p);
  if(p.getZ()<-10){
   for(int i=-5;i<=32;i++)if(i!=0&&t.pressed(key(kit(i)))){
    if(i>0)t.loadPreset(i);else if(equip(i,false))tell("Custom "+Armory.KITS[-i-1]+" equipped");return true;
   }
  }
  if(p.getX()<-13){
   for(int i=0;i<OrbitSupplies.BUILT_IN;i++)if(t.pressed(key(stock(i)))){supply.edit(i);return true;}
  }
  if(t.pressed(MENU))Library.open(t);
  else if(t.pressed(KITS))visit();
  else if(t.pressed(RESTOCK))supply.manage("");
  else if(t.pressed(STORES))doCmd("supplies","");
  else if(t.pressed(CLEAR)){
   t.select(0);for(int j=1;j<=5;j++)p.removeTag("orbit.custom."+j);
   p.getInventory().clearContent();t.clean();p.inventoryMenu.broadcastFullState();tell("Gear and effects cleared.");
  }
  else{
   for(int i=0;i<6;i++)if(t.pressed(gate(i))){if(i<4)t.travel(i);else trial.start(i-3);return true;}
   for(int i=0;i<9;i++)if(t.pressed(control(i))){t.options[i]=(t.options[i]+1)%(i==8?2:HubRoom.VALUES[i].length);t.apply(i);return true;}
  }
  return true;
 }
 /** The hub's action bar: where things are, and which kit you have. */
 void hint(ServerPlayer p){
  int k=selected();
  var text=Component.literal("ORBIT").withStyle(LIGHT_PURPLE,BOLD)
    .append(Component.literal("    Kits N    Supplies W    Bot E    Play S    /orbit").withStyle(AQUA).withStyle(v->v.withBold(false)));
  if(k!=0)text.append(Component.literal("    "+(k<0?"Custom "+Armory.KITS[-k-1]:Loadout.NAMES[k-1])).withStyle(GREEN).withStyle(v->v.withBold(false)));
  p.sendSystemMessage(text,true);
 }
}
