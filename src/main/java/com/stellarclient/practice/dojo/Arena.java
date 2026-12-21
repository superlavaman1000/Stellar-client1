package com.stellarclient.practice.dojo;

import com.mojang.brigadier.CommandDispatcher;
import java.util.*;
import java.lang.ref.WeakReference;
import java.nio.file.Files;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import static net.minecraft.ChatFormatting.*;

public final class Arena {
 private static final Map<MinecraftServer,WeakReference<Arena>> sessions=Collections.synchronizedMap(new WeakHashMap<>());
 private static final String[] modes={"dummy","easy","normal","hard","adaptive"};
 /** The adaptive rival's skill (1-10): up one after you win a round, down one after you lose. */
 private double skill=3;
 private static final String[] kits={"sword","shield","heavy"};
 private final MinecraftServer server;
 private final boolean dojo;
 private final Training training;
 public static Training training(MinecraftServer s){
  var ref=sessions.get(s);Arena a=ref==null?null:ref.get();return a==null?null:a.training;
 }
 public static void record(ServerLevel w,BlockPos pos,net.minecraft.world.level.block.state.BlockState previous){
  if(!w.getServer().isSameThread()||OrbitHub.building(w))return;
  Training t=training(w.getServer());
  if(t!=null&&t.w==w){t.journal.remember(pos,previous);if(t.orbit!=null)t.orbit.drills.record(pos,previous);}
 }
 /** The lowest locked layer of an arena: the bedrock floor at -64 in deep biome arenas, else 48. */
 private static int floor(Training t,int a,int y){return t.deep&&a>=1&&a<=3?-64:y;}
 /** Before a block in an arena changes: remember its chest (or other block entity) contents for the restore. */
 public static void capture(ServerLevel w,BlockPos pos,net.minecraft.world.level.block.state.BlockState next){
  if(!w.getServer().isSameThread()||OrbitHub.building(w))return;
  Training t=training(w.getServer());
  if(t!=null&&t.w==w)t.journal.capture(pos,next);
 }
 public static boolean protectedLevel(ServerLevel w){
  var ref=sessions.get(w.getServer());Arena a=ref==null?null:ref.get();
  return a!=null&&(a.dojo||a.training!=null);
 }
 // Arena walls, floor limit and control panels are fixtures. The rest of each
 // biome is ordinary terrain. On the platform, only builds in previously empty
 // spaces can be broken. Changes remembers the first state for the whole round.
 private static boolean locked(Training t,int a,BlockPos pos){
  int x=pos.getX()-HubRoom.cx(a),y=pos.getY(),z=pos.getZ()-HubRoom.Z;
  int r=a==0?125:250;
  if(y<=floor(t,a,48)||x< -r||x>=r||z< -r||z>=r)return true;
  if(Math.abs(x)==4 && y<=67 && ((z==12 && y>=66)||(z==13 && y>=65)))return true;
  if(OrbitMaps.map(a))return OrbitMaps.locked(a,x,y,z);
  if(a!=0)return false;
  var first=t.journal.before.get(pos.asLong());
  return first==null||!first.isAir();
 }
 public static boolean protectedBlock(ServerLevel w,BlockPos pos){
  if(OrbitHub.building(w))return false;
  if(!protectedLevel(w))return false;
  var t=training(w.getServer());
  if(t==null||w!=t.w)return true;
  int a=Changes.area(pos);
  // The drill range (OrbitDrills): only what you placed there can be broken.
  if(a<0&&t.orbit!=null&&OrbitDrills.site(pos))return t.orbit.drills.locked(pos);
  return a<0||locked(t,a,pos);
 }
 public static boolean permanent(ServerLevel w,BlockPos pos,net.minecraft.world.level.block.state.BlockState old,net.minecraft.world.level.block.state.BlockState next){
  if(OrbitHub.building(w))return false;
  if(old.isAir()||old.is(next.getBlock())||!w.getServer().isSameThread())return false;
  Training t=training(w.getServer());
  if(t==null||w!=t.w||t.journal.restoring)return false;
  int a=Changes.area(pos);
  return a>=0&&locked(t,a,pos);
 }
 public static boolean openChest(ServerPlayer p,BlockPos pos){
  if(OrbitHub.take(p,pos))return true;
  var t=training(p.level().getServer());
  if(t==null||t.p!=p||t.area>=0)return false;
  var id=t.shop.lookup.get(pos);
  if(id==null)return false;
  t.shop.edit(id);return true;
 }
 public static boolean inHub(ServerPlayer p){
  //? if !=1.21.5
  if(OrbitHub.building(p.level()))return false;
  //? if =1.21.5
  /*if(OrbitHub.building(p.serverLevel()))return false;*/
  var t=training(p.level().getServer());return t!=null&&t.p==p&&t.area<0&&(t.orbit==null||!t.orbit.drills.active());
 }
 private ServerPlayer owner;
 private Rival rival;
 private boolean joined, active, auto, waiting;
 private int level=2,kit=0,wins,losses,streak,best,timer,elapsed,held,settle,hits,received;
 private int chain,peak,lastHit;
 private float previousHp,previousBot;
 public Arena(MinecraftServer s) {
  server=s;sessions.put(s,new WeakReference<>(this));
  dojo=Files.isRegularFile(s.getWorldPath(LevelResource.ROOT).resolve("turtle_dojo.txt"))
       &&s.overworld().getBlockState(new BlockPos(0,63,0)).is(Blocks.LODESTONE);
  auto=dojo;
  var dir=s.getWorldPath(LevelResource.ROOT);
  training=Files.isRegularFile(dir.resolve("combat_hub.txt"))?new Training(s,dir):null;
 }
 public static void register(CommandDispatcher<CommandSourceStack> dispatcher){
  var node=Commands.literal("bot").executes(c->run(c.getSource(),"help"));
  for(String action:"spawn stop reset easy normal hard adaptive dummy sword shield heavy auto stats help".split(" "))
   node.then(Commands.literal(action).executes(c->run(c.getSource(),action)));
  dispatcher.register(node);Training.register(dispatcher);OrbitHub.register(dispatcher);
 }
 private static int run(CommandSourceStack src,String action){
  var ref=sessions.get(src.getServer()); Arena a=ref==null?null:ref.get();
  if(a==null||src.getPlayer()==null||src.getPlayer()!=a.owner||src.getServer().isPublished()){
   src.sendFailure(Component.literal("Use /bot in a private singleplayer world."));return 0;
  }
  if(a.training!=null)return Training.invoke(src,action);
  a.command(action);return 1;
 }
 private static MutableComponent text(String s,ChatFormatting style){return Component.literal(s).withStyle(style);}
 private void message(String s){owner.sendSystemMessage(text(Rival.NAME+"  ",AQUA).append(text(s,WHITE)));}
 private void buttons(String label,String... actions){
  var row=text(label+"  ",GRAY);
  for(String a:actions){
   boolean selected=modes[level].equals(a)||kits[kit].equals(a)||(a.equals("auto")&&auto);
   row.append(text("["+a+"] ",selected?GREEN:AQUA).withStyle(style->style.withClickEvent(new ClickEvent.RunCommand("/bot "+a))));
  }
  owner.sendSystemMessage(row);
 }
 private void help(){
  message("Click a choice in chat. /bot opens these controls.");
  buttons("Rival","dummy","easy","normal","hard","adaptive");
  buttons("Gear","sword","shield","heavy");
  buttons("Round","spawn","stop","stats","auto");
  if(dojo)message("Hold the star in slot 9 to pause. Gear changes start a fresh round.");
  else message("Outside the dojo, use /bot spawn on flat ground. Bring your own gear.");
 }
 private void command(String a){
  switch(a){
   case "help" -> help();
   case "stats" -> message("Session: "+wins+" wins   "+losses+" losses   "+streak+" streak   "+best+" best");
   case "stop" -> pause();
   case "auto" -> {if(!dojo){message("Auto rematch is only available in the dojo.");return;}
    auto=!auto;message("Auto rematch "+(auto?"on":"off"));}
   case "spawn","reset" -> start();
   default -> {
    for(int i=0;i<modes.length;i++)if(a.equals(modes[i]))level=i;
    for(int i=0;i<kits.length;i++)if(a.equals(kits[i]))kit=i;
    message(Rival.NAME+" / "+modes[level]+" / "+kits[kit]);
    if(dojo||active)start();
   }
  }
 }
 private void title(String value,ChatFormatting color,int stay){
  float tone=value.equals("VICTORY")?1.9f:value.equals("DEFEAT")?.55f:value.equals("FIGHT")?1.6f:1f;
  owner.connection.send(new ClientboundSoundPacket(net.minecraft.sounds.SoundEvents.NOTE_BLOCK_BELL,
     net.minecraft.sounds.SoundSource.PLAYERS,owner.getX(),owner.getY(),owner.getZ(),.5f,tone,elapsed));
  owner.connection.send(new ClientboundSetTitlesAnimationPacket(1,stay,5));
  owner.connection.send(new ClientboundSetTitleTextPacket(text(value,color).withStyle(BOLD)));
 }
 private void bar(String value){owner.sendSystemMessage(text(value,AQUA),true);}
 private void remove(){
  if(rival!=null){
   if(!rival.isRemoved())rival.level().removePlayerImmediately(rival,Entity.RemovalReason.DISCARDED);
   server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(rival.getUUID())));
   rival=null;
  }
  active=false;
 }
 private void pause(){
  remove();waiting=false;held=0;
  if(dojo&&owner.isAlive())restore();
  bar("Paused   /bot spawn to duel");help();
 }
 private void equip(ServerPlayer player,boolean human){
  var inv=player.getInventory();inv.clearContent();inv.setSelectedSlot(0);
  Item[] armor=kit==2?new Item[]{Items.NETHERITE_HELMET,Items.NETHERITE_CHESTPLATE,Items.NETHERITE_LEGGINGS,Items.NETHERITE_BOOTS}:
   kit==1?new Item[]{Items.IRON_HELMET,Items.IRON_CHESTPLATE,Items.IRON_LEGGINGS,Items.IRON_BOOTS}:
   new Item[]{Items.DIAMOND_HELMET,Items.DIAMOND_CHESTPLATE,Items.DIAMOND_LEGGINGS,Items.DIAMOND_BOOTS};
  EquipmentSlot[] slots={EquipmentSlot.HEAD,EquipmentSlot.CHEST,EquipmentSlot.LEGS,EquipmentSlot.FEET};
  for(int i=0;i<4;i++)player.setItemSlot(slots[i],new ItemStack(armor[i]));
  inv.setItem(0,new ItemStack(kit==1?Items.DIAMOND_AXE:kit==2?Items.NETHERITE_SWORD:Items.DIAMOND_SWORD));
  if(kit==1){inv.setItem(1,new ItemStack(Items.DIAMOND_SWORD));player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));}
  if(kit==2){inv.setItem(1,new ItemStack(Items.NETHERITE_AXE));player.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.TOTEM_OF_UNDYING));}
  if(dojo)Protection.player(player);
  if(human){
   if(kit==2)inv.setItem(2,new ItemStack(Items.GOLDEN_APPLE,2));
   ItemStack star=new ItemStack(Items.NETHER_STAR);star.set(DataComponents.CUSTOM_NAME,text("Hold for menu  /bot",AQUA));
   inv.setItem(8,star);
   player.connection.send(new ClientboundSetHeldSlotPacket(0));
   player.inventoryMenu.broadcastChanges();
  }
 }
 private void restore(){
  owner.stopUsingItem();owner.removeAllEffects();owner.setRemainingFireTicks(0);
  owner.setHealth(owner.getMaxHealth());owner.setAbsorptionAmount(0);
  owner.getFoodData().setFoodLevel(20);owner.getFoodData().setSaturation(5);
  owner.getCooldowns().removeCooldown(owner.getCooldowns().getCooldownGroup(new ItemStack(Items.SHIELD)));
  owner.setDeltaMovement(Vec3.ZERO);owner.resetFallDistance();
 }
 private Vec3 nearby(){
  var w=owner.level();
  for(int d=6;d>=2;d--){
   var look=Vec3.directionFromRotation(0,owner.getYRot()).scale(d);
   BlockPos p=BlockPos.containing(owner.position().add(look));
   for(int dy:new int[]{0,1,-1}){
    BlockPos b=p.offset(0,dy,0);
    //? if <1.21.2 {
    /*if(w.getBlockState(b.below()).isSolidRender(w,b.below())&&w.isEmptyBlock(b)&&w.isEmptyBlock(b.above())&&w.getWorldBorder().isWithinBounds(b))
    *///?} else
    if(w.getBlockState(b.below()).isSolidRender()&&w.isEmptyBlock(b)&&w.isEmptyBlock(b.above())&&w.getWorldBorder().isWithinBounds(b))
     return Vec3.atBottomCenterOf(b);
   }
  }
  return null;
 }
 private void start(){
  remove();waiting=false;held=0;
  if(!owner.isAlive()||owner.isSpectator()){message("Respawn before starting.");return;}
  if(dojo){
   owner.setGameMode(GameType.ADVENTURE);
   owner.teleportTo(server.overworld(),.5,65,9.5,Set.of(),180,0,true);
   restore();equip(owner,true);
   for(ItemEntity drop:owner.level().getEntitiesOfClass(ItemEntity.class,new AABB(-19,61,-19,20,80,20)))drop.discard();
  }
  Vec3 spawn=dojo?new Vec3(.5,65,-8.5):nearby();
  if(spawn==null){message("Face an open stretch of flat ground and use /bot spawn.");return;}
  rival=new Rival(owner.level(),spawn,dojo?0:owner.getYRot()+180);
  equip(rival,false);
  server.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(rival)));
  owner.level().addNewPlayer(rival);
  previousHp=owner.getHealth();previousBot=rival.getHealth();
  chain=peak=lastHit=hits=received=elapsed=0;timer=60;active=true;
  title("3",YELLOW,12);
 }
 private void finish(boolean won){
  remove();
  if(won){wins++;best=Math.max(best,++streak);}else{losses++;streak=0;}
  if(level==4){
   double before=skill;skill=Math.max(1,Math.min(10,skill+(won?1:-1)));
   if(skill!=before)message((won?"Stepping up: ":"Easing off: ")+Rival.skillName(skill));
  }
  title(won?"VICTORY":"DEFEAT",won?GREEN:RED,29);
  message((won?"Win":"Loss")+"  /  "+elapsed/20+"s  /  "+hits+" hits dealt, "+received+" taken  /  best combo "+peak+"  /  streak "+streak);
  waiting=auto;timer=70;
  if(!auto)buttons("Again?","spawn","help");
 }
 public void tick(){
  var players=server.getPlayerList().getPlayers();
  if(server.isPublished()||players.size()!=1){
   if(training!=null)training.remove();
   remove();owner=null;waiting=false;return;
  }
  var current=players.get(0);
  if(training!=null){owner=current;OrbitMaps.tick(training);training.tick(current);return;}
  if(dojo)Protection.player(current);
  if(owner!=null&&owner!=current&&active)finish(false);
  owner=current;
  if(!joined){
   //? if >=1.21.11 || <=1.21.4
   if(!owner.connection.hasClientLoaded()||++settle<15)return;
   //? if <1.21.11 >1.21.4
   /*if(!owner.hasClientLoaded()||++settle<15)return; // 1.21.10 and older keep "loaded" on the player*/
   joined=true;
   if(dojo){help();start();}
   return;
  }
  if(!owner.isAlive()){if(active){received++;finish(false);}return;}
  if(dojo&&(active||waiting)&&owner.getMainHandItem().is(Items.NETHER_STAR)){
   if(++held>=10){pause();return;}
  }else held=0;
  if(waiting){
   if(--timer<=0)start();
   else if(timer%10==0)bar("Rematch in "+(timer+19)/20+"s    /bot stop to pause");
   return;
  }
  if(!active)return;
  if(rival.level()!=owner.level()||rival.distanceToSqr(owner)>4096){remove();message("Duel ended. /bot spawn to restart.");return;}
  if(owner.getHealth()<previousHp){received++;chain=0;}
  if(elapsed-lastHit>35)chain=0;
  if(rival.getHealth()<previousBot){hits++;peak=Math.max(peak,++chain);lastHit=elapsed;}
  previousHp=owner.getHealth();previousBot=rival.getHealth();
  if(!rival.isAlive()){finish(true);return;}
  if(timer>0){
   --timer;
   rival.ready=timer==0;
   if(timer==40||timer==20)title(""+timer/20,YELLOW,12);
   if(timer==0)title("FIGHT",AQUA,9);
  }else elapsed++;
  rival.skill=level==4?skill:0;
  rival.think(owner,level,kit==1,timer==0);
  if((elapsed+timer)%5==0)bar(Rival.NAME+"  "+(int)Math.ceil(previousBot)+" HP    /    "+(level==4?Rival.skillName(skill):modes[level])+"    /    "+wins+" W   "+losses+" L    /    "+streak+" streak    /    "+chain+"x    /bot");
 }
}

