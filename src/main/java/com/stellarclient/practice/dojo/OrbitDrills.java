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
 static final String FILE="drill_range.bin",BEST="drill_best.txt";
 static final String[] IDS={"stunslam","lungeswap","breachswap","elytramace","clutch","aim","aimtracking"};
 static final String[] NAMES={"Stun Slam","Lunge Swap","Breach Swap","Elytra Mace","Clutch","Aim Trainer","Aim Tracking"};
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
 int age;
 /** The last judged attempt, for tests: "TITLE / subtitle". */
 String last="";

 OrbitDrills(OrbitHub s){
  this.s=s;t=s.t;dir=s.dir;
  DrillInput.disarm();
  try{
   var f=dir.resolve(BEST);
   if(Files.isRegularFile(f))for(String line:Files.readAllLines(f)){
    var kv=line.trim().split(" ");if(kv.length==2)best.put(kv[0],Integer.parseInt(kv[1]));
   }
  }catch(Exception e){best.clear();}
 }

 // ------------------------------------------------------------------ what exists

 /** A concrete block by colour id ("light_blue"): looked up by name, the same on every version. */
 static Block concrete(String color){return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(color+"_concrete"));}
 static boolean site(BlockPos p){return Math.abs(p.getX()-X)<=REACH&&Math.abs(p.getZ()-Z)<=REACH;}
 /** True when the running Minecraft has what the drill needs (Lunge Swap: spears, 1.21.11+). */
 public static boolean available(String id){
  if(id.equals("lungeswap"))return com.stellarclient.practice.hub.HubItems.item("minecraft:netherite_spear");
  return true;
 }
 static String name(String id){int i=Arrays.asList(IDS).indexOf(id);return i<0?id:NAMES[i];}
 boolean active(){return drill!=null;}

 // ------------------------------------------------------------------ commands

 static void register(CommandDispatcher<CommandSourceStack> d){
  d.register(Commands.literal("drills").executes(c->run(c.getSource(),"menu")));
  var node=Commands.literal("drill").executes(c->run(c.getSource(),"menu"));
  for(String id:new String[]{"stunslam","lungeswap","breachswap","elytramace","clutch"})node.then(Commands.literal(id).executes(c->run(c.getSource(),id)));
  node.then(Commands.literal("aim").executes(c->run(c.getSource(),"aim"))
   .then(Commands.literal("flick").executes(c->run(c.getSource(),"aim")))
   .then(Commands.literal("tracking").executes(c->run(c.getSource(),"aimtracking"))));
  for(String a:new String[]{"stop","reset","stats"})node.then(Commands.literal(a).executes(c->run(c.getSource(),a)));
  // /drill level 4: start the running drill at that level (it still adapts from there).
  node.then(Commands.literal("level").executes(c->run(c.getSource(),"level"))
   .then(Commands.argument("level",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,DrillScore.MAX_LEVEL))
    .executes(c->run(c.getSource(),"level"+com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"level")))));
  d.register(node);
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
   case "menu"->DrillMenu.open(this);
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
     drill.level=Integer.parseInt(a.substring(5));drill.recent.clear();saveLevel(drill.id(),drill.level);
     s.tell(name(drill.id())+"   Level "+drill.level+levelText(drill));drill.leveled();show();
    }else start(a);
   }
  }
 }

 // ------------------------------------------------------------------ starting and stopping

 static Drill create(OrbitDrills d,String id){
  return switch(id){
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
  t.select(0);for(int j=1;j<=5;j++)p.removeTag("orbit.custom."+j);
  p.setGameMode(GameType.SURVIVAL);
  p.removeAllEffects();
  // Resistance IV: no fall or bot damage can kill you, but a hard landing still shows (Clutch counts it).
  p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,-1,3,false,false,true));
  undo(true);
  load(drill.size());
  building=true;
  try{floor(drill.size());drill.build();}finally{building=false;}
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
  s.tell("Level "+drill.level+"/"+DrillScore.MAX_LEVEL+levelText(drill)+"   "+DrillScore.LEVEL_UP+" good out of "+DrillScore.LEVEL_WINDOW+" raises it, "+DrillScore.LEVEL_DOWN+" misses lower it.");
  s.links("Drill",new String[][]{{"retry","Start this drill over (clears its stats)."},{"drills","Pick another drill."},{"hub","Leave the drill. Your own gear comes back."}});
  show();save();
 }
 /** Ends the drill: the range back as it was, bots and targets gone, your own gear back. */
 void stop(){
  if(drill!=null){try{drill.end();}catch(RuntimeException e){com.stellarclient.StellarClient.LOGGER.warn("Drill cleanup",e);}}
  drill=null;
  removeBots();
  for(var e:props)if(!e.isRemoved())e.discard();
  props.clear();
  DrillInput.disarm();
  if(bossbar!=null){bossbar.removeAllPlayers();bossbar=null;}
  undo(true);
  var p=t.p;
  if(saved!=null&&p!=null){
   var inv=p.getInventory();inv.clearContent();
   for(int i=0;i<Math.min(saved.size(),inv.getContainerSize());i++)inv.setItem(i,saved.get(i));
   p.getInventory().setSelectedSlot(savedSlot);p.connection.send(new ClientboundSetHeldSlotPacket(savedSlot));
   p.inventoryMenu.broadcastChanges();
  }
  saved=null;
 }
 void tick(){
  var p=t.p;
  if(p.level()!=t.w){t.travel(-1);return;}
  age++;
  var food=p.getFoodData();food.setFoodLevel(20);food.setSaturation(5);
  for(var b:bots)if(b.isAlive()&&!b.isRemoved())b.think(p,0,drill.shield(),true);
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
  for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)
   put(x,0,z,Math.abs(x)==r||Math.abs(z)==r?concrete("light_blue"):x%6==0&&z%6==0?Blocks.SEA_LANTERN:concrete("gray"));
 }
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
 Rival bot(int dx,int dz,float yaw,Item[] armor,boolean protection,boolean shield){
  removeBots();
  var pos=new Vec3(X+dx+.5,Y+1,Z+dz+.5);
  t.w.getChunk((X+dx)>>4,(Z+dz)>>4);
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
 void give(int slot,ItemStack stack){Protection.protect(stack);t.p.getInventory().setItem(slot,stack);}
 void give(int slot,Item item,int count){give(slot,Armory.stack(item,count));}
 void wear(EquipmentSlot slot,Item item){var s=new ItemStack(item);Protection.protect(s);t.p.setItemSlot(slot,s);}
 void sync(){
  var p=t.p;
  p.getInventory().setSelectedSlot(0);p.connection.send(new ClientboundSetHeldSlotPacket(0));
  p.inventoryMenu.broadcastChanges();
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
   .append(Component.literal("   LV "+drill.level+(drill.recent.isEmpty()?"":" "+drill.dots())).withStyle(GOLD).withStyle(v->v.withBold(true)))
   .append(Component.literal("   "+drill.stats()).withStyle(WHITE).withStyle(v->v.withBold(false)));
  var extra=drill.extra();
  if(!extra.isEmpty())name.append(Component.literal("   "+extra).withStyle(YELLOW).withStyle(v->v.withBold(false)));
  bossbar.setName(name);bossbar.setProgress(Math.max(0f,Math.min(1f,drill.progress())));
  if(!bossbar.getPlayers().contains(t.p)){bossbar.removeAllPlayers();bossbar.addPlayer(t.p);}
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
 /** Where the drill's current target is (bot, target block or tracking target), or null. */
 public static Vec3 target(MinecraftServer server){
  var d=get(server);
  return d==null||d.drill==null?null:d.drill.target();
 }
}
