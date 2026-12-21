package com.stellarclient.practice.dojo;
import com.mojang.brigadier.CommandDispatcher;
import java.nio.file.*;
import java.io.*;
import java.util.*;
import net.minecraft.commands.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.*;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.phys.Vec3;
import static net.minecraft.ChatFormatting.*;
import static com.stellarclient.practice.dojo.HubRoom.*;

final class Training {
 final ServerLevel w;
 final MinecraftServer server;
 final Changes journal;
 final Path file;
 final HubRoom room;
 final Workshop shop;
 final int[] options={1,1,0,0,1,1,3,0,0};
 final int[] score=new int[3];
 /**
  * The Adaptive bot's skill, 1 to 10, for each mode (index 0: the sword-and-shield bot, 1-8: the MCTiers kits):
  * one up when you win a round, one down when it wins. Kept in bot_skill.txt as "0=3.0 1=4.0 ...".
  */
 final double[] skills={3,3,3,3,3,3,3,3,3};
 /** The kit the bot fights with now (BotKit), 0 for the plain bot. */
 int mode;
 /** The first-to-N set in a kit duel: your round wins, the bot's. */
 final int[] set=new int[2];
 /** After a kit duel round: ticks until the next one starts, and whether you need to be put back in the arena. */
 int next;boolean rematch;
 /** What the last kit bot did (BotKit.used), kept after it dies for the game tests. */
 Map<String,Integer> used=new TreeMap<>();
 int area=-1,clock,cool,frames;
 boolean initialized,dead;
 ServerPlayer p;
 Rival bot;
 /** Stellar Orbit (OrbitHub) when this world is that map, else null. */
 OrbitHub orbit;
 /** deepslate.txt: the biome arenas can be dug down to the bedrock floor at -64. */
 final boolean deep;
 Training(MinecraftServer s,Path dir){
  w=s.overworld();server=s;file=dir.resolve("training.cfg");journal=new Changes(w,dir);
  if(Files.isRegularFile(file))try{
   byte[] data=Files.readAllBytes(file);
   for(int i=0;i<Math.min(data.length,9);i++)if(data[i]>=0&&data[i]<(i==8?2:VALUES[i].length))options[i]=data[i];
  }catch(IOException e){throw new UncheckedIOException(e);}
  try{
   var f=dir.resolve("bot_skill.txt");
   if(Files.isRegularFile(f))for(String part:Files.readString(f).trim().split("\\s+")){
    // Before modes had their own, the file held one number for all of them.
    int eq=part.indexOf('=');
    if(eq<0){Arrays.fill(skills,clampSkill(Double.parseDouble(part)));continue;}
    int i=Integer.parseInt(part.substring(0,eq));
    if(i>=0&&i<skills.length)skills[i]=clampSkill(Double.parseDouble(part.substring(eq+1)));
   }
  }catch(IOException|RuntimeException e){Arrays.fill(skills,3);}
  room=new HubRoom(w,options);shop=new Workshop(this);
  deep=!OrbitAddons.DEEP&&Files.isRegularFile(dir.resolve("deepslate.txt"));
  orbit=OrbitHub.open(this,dir);
 }
 /** Below this you are sent back from an arena (lower in deep biome arenas). */
 double depth(double limit){return deep&&area>=1&&area<=3?-64:limit;}
 static void register(CommandDispatcher<CommandSourceStack> d){
  d.register(Commands.literal("bot").then(Commands.literal("pinned").executes(c->invoke(c.getSource(),"pinned"))));
  for(String name:"hub traininghub spawnbot removebot resetarena kitroom workshop".split(" "))
   d.register(Commands.literal(name).executes(c->invoke(c.getSource(),name)));
  var ar=Commands.literal("arena").executes(c->invoke(c.getSource(),"help"));
  for(String a:ARENAS)ar.then(Commands.literal(a).executes(c->invoke(c.getSource(),a)));
  d.register(ar);
  var res=Commands.literal("resistance");
  for(String v:new String[]{"on","off"})res.then(Commands.literal(v).executes(c->invoke(c.getSource(),v)));
  d.register(res);
  var duel=Commands.literal("duel").executes(c->invoke(c.getSource(),"duel"));
  for(int i=1;i<BotKit.MODES.length;i++){String m=BotKit.MODES[i];duel.then(Commands.literal(m).executes(c->invoke(c.getSource(),"duel:"+m)));}
  d.register(duel);
  d.register(Commands.literal("more").executes(c->invoke(c.getSource(),"more0"))
    .then(Commands.argument("amount",com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,99))
      .executes(c->invoke(c.getSource(),"more"+com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c,"amount")))));
  for(String cmd:new String[]{"kit","kits","practicekits","editkit"}){
   var menu=Commands.literal(cmd).executes(c->invoke(c.getSource(),"kits"));
   for(int i=1;i<=Loadout.NAMES.length;i++){
    String key=(cmd.equals("editkit")?"edit":"preset")+i;
    menu.then(Commands.literal(Loadout.key(i)).executes(c->invoke(c.getSource(),key)));
    menu.then(Commands.literal(""+i).executes(c->invoke(c.getSource(),key)));
    if(i<10)menu.then(Commands.literal("0"+i).executes(c->invoke(c.getSource(),key)));
   }
   d.register(menu);
  }
 }
 static int invoke(CommandSourceStack src,String action){
  Training t=Arena.training(src.getServer());
  if(t==null||src.getPlayer()==null||t.p!=src.getPlayer()||!t.initialized||t.server.isPublished()){
   src.sendFailure(Component.literal("Open Combat Hub in private singleplayer first."));return 0;
  }
  t.command(action);return 1;
 }
 void say(String s){if(orbit!=null){orbit.tell(s);return;}p.sendSystemMessage(Component.literal("DOJO   ").withStyle(AQUA,BOLD).append(Component.literal(s).withStyle(WHITE).withStyle(st->st.withBold(false))));}
 /** The practice text above the hotbar (in Stellar Orbit as its Info text setting says: OrbitPrefs). */
 void bar(String s){if(orbit!=null){orbit.prefs.show(p,Component.literal(s).withStyle(AQUA));return;}p.sendSystemMessage(Component.literal(s).withStyle(AQUA),true);}
 void links(String label,String... cmds){
  var text=Component.literal(label+"  ").withStyle(GRAY);
  for(String c:cmds)text.append(Component.literal("["+c.replace("arena ","").replace("duel ","")+"] ").withStyle(AQUA).withStyle(st->st.withClickEvent(new ClickEvent.RunCommand("/"+c))));
  p.sendSystemMessage(text);
 }
 void help(){
  if(orbit!=null){orbit.guide();return;}
  say("Kits north  |  Supplies west  |  Bot east  |  Arenas south");
  links("Left click loads. Right click edits.","practicekits","kitroom");
  links("Travel","arena netherite","arena mushroom","arena sand","arena forest");
  links("Maps","arena city","arena oasis","arena dojo");
  links("Duel","spawnbot","removebot","resetarena","hub");
  links("MCTiers duels","duel crystal","duel sword","duel uhc","duel pot","duel nethpot","duel smp","duel axe","duel mace");
  links("Still takes knockback. Pinned stays put.","bot dummy","bot pinned");
  links("Player","resistance on","resistance off","bot stats");
 }
 void select(int id){
  if(p.entityTags().contains("dojo.kit.13"))p.removeEffect(MobEffects.SPEED);
  for(int i=1;i<=Loadout.NAMES.length;i++)p.removeTag("dojo.kit."+i);
  if(id>0)p.addTag("dojo.kit."+id);
 }
 void loadPreset(int id){
  if(!p.isAlive())return;

  if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
  if(!shop.equip(id))return;
  select(id);resist();
  say(Loadout.NAMES[id-1]+" equipped. /kits to change.");
 }
 void command(String action){
  if(orbit!=null&&orbit.handle(action))return;
  if(action.startsWith("edit")){shop.edit(Integer.parseInt(action.substring(4)));return;}
  if(action.startsWith("more")){shop.more(Integer.parseInt(action.substring(4)));return;}
  if(action.equals("kitroom")||action.equals("workshop")){shop.visit();return;}
  if(action.equals("kits")){Library.open(this);return;}
  if(action.startsWith("preset")){loadPreset(Integer.parseInt(action.substring(6)));return;}
  if(action.equals("duel")){duelMenu();return;}
  if(action.startsWith("duel:")){duel(BotKit.mode(action.substring(5)));return;}
  for(int i=0;i<ARENAS.length;i++)if(action.equals(ARENAS[i])){travel(i);return;}
  switch(action){
   case "hub","traininghub" -> travel(-1);
   case "spawnbot","spawn" -> spawn();
   case "removebot","stop" -> {remove();next=0;rematch=false;mode=0;set[0]=set[1]=0;say("Bot removed.");}
   case "resetarena","reset" -> {if(area>=0)travel(area);else say("Enter an arena first.");}
   case "on","off" -> {options[8]=action.equals("on")?1:0;apply(8);}
   case "easy","normal","hard","adaptive","dummy","pinned" -> {
    options[5]=action.equals("dummy")?0:action.equals("pinned")?2:1;
    if(options[5]==1)options[6]=action.equals("easy")?0:action.equals("normal")?1:action.equals("hard")?2:3;
    apply(5);if(area>=0)spawn();
   }
   case "stats" -> say("Wins "+score[0]+"   Losses "+score[1]+"   Streak "+score[2]);
   case "sword","shield","heavy" -> say("Edit and load kits on the north wall of the hub.");
   case "auto" -> say("Turn on Infinite Totems on the east wall for automatic bot respawns.");
   default -> help();
  }
 }
 void apply(int i){
  byte[] bytes=new byte[9];for(int j=0;j<9;j++)bytes[j]=(byte)options[j];
  try{Files.write(file,bytes);}catch(IOException e){throw new UncheckedIOException(e);}
  if(area<0)room.indicators();
  if(i==8){p.removeEffect(MobEffects.RESISTANCE);resist();say("Infinite Resistance "+(options[8]==1?"on":"off"));}
  else say(LABELS[i]+"   "+VALUES[i][options[i]]);
 }
 void resist(){
  if(p.entityTags().contains("dojo.kit.13")){
   var speed=p.getEffect(MobEffects.SPEED);
   if(speed==null||speed.getAmplifier()<1||!speed.isInfiniteDuration())p.addEffect(new MobEffectInstance(MobEffects.SPEED,-1,1,false,false,true));
  }
  if(options[8]==1){
   var e=p.getEffect(MobEffects.RESISTANCE);
   if(e==null||e.getAmplifier()<4||!e.isInfiniteDuration())p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE,-1,4,false,false,true));
  }
 }
 void clean(){
  p.stopUsingItem();p.removeAllEffects();p.setHealth(p.getMaxHealth());p.setAbsorptionAmount(0);
  p.setRemainingFireTicks(0);p.resetFallDistance();p.setDeltaMovement(Vec3.ZERO);
  p.getFoodData().setFoodLevel(20);p.getFoodData().setSaturation(5);resist();
 }
 void travel(int to){
  // The hub ends a kit duel.
  if(to<0){next=0;rematch=false;mode=0;set[0]=set[1]=0;}
  if(orbit!=null&&orbit.travel(to))return;
  if(!p.isAlive())return;
  if(OrbitMaps.map(to)&&!OrbitMaps.ready(this,to))return;
  p.closeContainer();p.stopRiding();p.stopUsingItem();remove();journal.reset();
  area=to;cool=0;
  int x=area<0?0:cx(area),z=area<0?0:Z+10;
  w.getChunk(x>>4,z>>4);
  p.setGameMode(area<0?GameType.ADVENTURE:GameType.SURVIVAL);
  p.teleportTo(w,x+.5,65,z+.5,Set.of(),180,0,true);clean();
  if(area<0){
   room.library();shop.install();room.indicators();room.items.refill();
   say("Combat Hub   /   Your gear stays with you. Load a kit to replace it.");
   if(!initialized){room.headers();help();}
  }else{
   room.docks(area);
   if(orbit==null)say(ARENAS[area].toUpperCase(Locale.ROOT)+"   /   Blue pad is yours. Red pad is "+Rival.TRAINER_NAME+"'s.");
   bar(OrbitMaps.map(area)?OrbitMaps.bar(area):area==0?"Protected platform  /  Your builds can break":deep?"Breakable terrain down to deepslate  /  /resetarena restores it":"Breakable terrain  /  /resetarena restores it");
   if(next==0)links("Practice","spawnbot","removebot","resetarena","hub");
  }
 }
 static double clampSkill(double v){return Math.max(1,Math.min(10,v));}
 boolean adaptive(){return options[5]==1&&options[6]==3;}
 String difficulty(){return adaptive()?Rival.skillName(skills[mode]):VALUES[6][options[6]];}
 /** The MCTiers kit (1-8) you have equipped, or 0. The bot fights with the same one. */
 int duelKit(){
  for(int i=1;i<BotKit.MODES.length;i++)if(p.entityTags().contains("dojo.kit."+i))return i;
  return 0;
 }
 void duelMenu(){
  var rows=new String[BotKit.MODES.length-1];
  for(int i=1;i<BotKit.MODES.length;i++)rows[i-1]="duel "+BotKit.MODES[i];
  say("Duel the bot in an MCTiers mode: you both get the mode's kit, first to the MCTiers round count wins the set.");
  links("Duel",rows);
 }
 /** /duel <mode>: your kit and the bot's, the arena, and a first-to-N set against the Adaptive bot. */
 void duel(int kit){
  if(kit<=0){duelMenu();return;}
  if(orbit!=null&&orbit.needs.containsKey(kit)){say(Loadout.NAMES[kit-1]+" needs Minecraft "+orbit.needs.get(kit)+" or newer.");return;}
  travel(area>=0?area:0);
  if(area<0||!p.isAlive())return;
  if(!equipQuiet(kit))return;
  if(options[5]!=1){options[5]=1;apply(5);}
  // A duel is always against the Adaptive bot: each mode keeps its own level.
  if(options[6]!=3){options[6]=3;apply(6);}
  set[0]=set[1]=0;mode=kit;next=60;rematch=false;
  say(Loadout.NAMES[kit-1]+" duel   /   first to "+BotKit.FT[kit]+"   /   "+difficulty()+"   /   starting in 3");
 }
 boolean equipQuiet(int id){
  if(p.containerMenu!=p.inventoryMenu)p.closeContainer();
  if(!shop.equip(id))return false;
  select(id);resist();return true;
 }
 /** You died in an arena with the bot up: a loss, and in a kit duel the next round. */
 void lost(){
  if(area<0||bot==null)return;
  score[1]++;score[2]=0;adjust(false);
  if(mode>0){round(false);rematch=true;}
 }
 /** A kit duel round ended: the score, the set, and the next round in 3 seconds. */
 void round(boolean won){
  if(mode==0)return;
  set[won?0:1]++;
  int ft=BotKit.FT[mode];
  if(set[0]>=ft||set[1]>=ft){
   say((set[0]>=ft?"You won the first to "+ft+", ":Rival.TRAINER_NAME+" won the first to "+ft+", ")+set[0]+"-"+set[1]+". A new set starts.");
   set[0]=set[1]=0;
  }else say((won?"Round won":"Round lost")+"   /   "+set[0]+"-"+set[1]+"   /   first to "+ft);
  next=60;
 }
 /** After a round against the Adaptive bot: a win makes it one step harder, a loss one step easier. */
 void adjust(boolean won){
  if(!adaptive())return;
  double before=skills[mode];skills[mode]=clampSkill(before+(won?1:-1));
  if(skills[mode]==before)return;
  say((won?"Stepping up: ":"Easing off: ")+Rival.skillName(skills[mode])+(mode>0?" in "+Loadout.NAMES[mode-1]:"")+"   (wins raise it, losses lower it)");
  var text=new StringBuilder();
  for(int i=0;i<skills.length;i++)text.append(i).append('=').append(skills[i]).append(' ');
  try{Files.writeString(file.resolveSibling("bot_skill.txt"),text.toString().trim());}catch(IOException e){say("Couldn't save the bot's level.");}
 }
 void remove(){
  cool=0;
  if(bot==null)return;
  if(!bot.isRemoved())bot.level().removePlayerImmediately(bot,Entity.RemovalReason.DISCARDED);
  server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(bot.getUUID())));
  bot=null;
 }
 void spawn(){
  if(area<0){say("Select an arena on the south wall first.");return;}
  remove();
  // With an MCTiers kit on, the bot gets the same kit and fights that mode's way (BotKit).
  mode=options[5]==1?duelKit():0;
  int x=cx(area),z=Z-10;
  w.getChunk(x>>4,z>>4);
  for(int y=65;y<=66;y++)w.setBlock(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState(),18);
  w.setBlock(new BlockPos(x,64,z),Blocks.REDSTONE_BLOCK.defaultBlockState(),18);
  var pos=new Vec3(x+.5,65,z+.5);
  bot=new Rival(w,pos,0,true);bot.practice=true;
  bot.skill=adaptive()?skills[mode]:0;
  bot.tracking=options[4]==1;bot.infinite=options[7]==1&&mode==0;
  // Still skips AI movement but keeps normal player physics. Only Pinned locks the spawn point.
  if(options[5]==2)bot.fixed=pos;
  if(mode>0){new Loadout(room.items,mode).apply(bot);bot.kit=new BotKit(bot,mode);used=bot.kit.used;}
  else if(options[0]!=0)for(int j=0;j<4;j++){
   var stack=new ItemStack((options[0]==1?Armory.DIAMOND:Armory.NETHER)[j]);
   if(options[1]==1)room.items.ench(stack,Enchantments.PROTECTION,4);
   if(options[2]>0&&(j==2||(j==3&&options[2]==2)))room.items.ench(stack,Enchantments.BLAST_PROTECTION,4);
   bot.setItemSlot(Armory.SLOTS[j],stack);
  }
  if(mode==0){
   bot.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.DIAMOND_SWORD));
   if(options[3]==1)bot.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.SHIELD));
   else if(bot.infinite)bot.setItemSlot(EquipmentSlot.OFFHAND,new ItemStack(Items.TOTEM_OF_UNDYING));
  }
  Protection.player(bot);
  server.getPlayerList().broadcastAll(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(bot)));
  w.addNewPlayer(bot);bot.ready=true;clock=options[5]==1?30:0;
  if(mode>0)say(Rival.TRAINER_NAME+"   /   "+Loadout.NAMES[mode-1]+" kit   /   "+difficulty()+"   /   round "+(set[0]+set[1]+1)+", "+set[0]+"-"+set[1]+" (first to "+BotKit.FT[mode]+")");
  else say(Rival.TRAINER_NAME+"   /   "+VALUES[0][options[0]]+"   /   "+VALUES[5][options[5]]+"   /   "+difficulty());
 }
 boolean pressed(BlockPos pos){
  var state=w.getBlockState(pos);
  if(!state.is(Blocks.STONE_BUTTON)||!state.getValue(ButtonBlock.POWERED))return false;
  w.setBlock(pos,state.setValue(ButtonBlock.POWERED,false),3);return true;
 }
 void controls(){
  if(pressed(Workshop.ENTRY)){shop.visit();return;}
  if(pressed(LIBRARY)){Library.open(this);return;}
  for(int i=0;i<7;i++)if(pressed(kitButton(i))){
   if(i<5){select(0);room.items.load(p,i);say(Armory.KITS[i]+" Kit loaded. Your chest is unchanged.");}
   else if(i==5){select(0);p.getInventory().clearContent();clean();p.inventoryMenu.broadcastChanges();say("Inventory and temporary effects cleared.");}
   else{options[8]^=1;apply(8);}
   return;
  }
  for(int i=0;i<8;i++)if(pressed(setting(i))){
   options[i]=(options[i]+1)%VALUES[i].length;apply(i);return;
  }
  for(int x:new int[]{-2,0,2})if(pressed(new BlockPos(x,65,25))){
   if(w.getBlockEntity(new BlockPos(x,66,25)) instanceof SignBlockEntity s){
    //? if >=26.3 {
    s.setAllowedPlayerEditor(p.getUUID());p.openTextEdit(s,SignTextSlot.FRONT);
    //?} else
    /*s.setAllowedPlayerEditor(p.getUUID());p.openTextEdit(s,true);*/
   }
   return;
  }
  for(int i=0;i<4;i++)if(pressed(gate(i))){travel(i);return;}
 }
 void tick(ServerPlayer player){
  if(orbit!=null&&orbit.tick(player))return;
  if(p!=null&&p!=player){
   // Died and respawned between two ticks (instant respawn): the loss still counts.
   if(!dead&&!p.isAlive())lost();
   dead=true;
  }
  p=player;frames++;
  if(!initialized){
   //? if >=1.21.11 || <=1.21.4
   if(!p.connection.hasClientLoaded()||frames<12)return;
   //? if <1.21.11 >1.21.4
   /*if(!p.hasClientLoaded()||frames<12)return; // 1.21.10 and older keep "loaded" on the player*/
   travel(-1);initialized=true;return;
  }
  if(!p.isAlive()){
   if(!dead)lost();
   dead=true;remove();return;
  }
  if(dead){
   dead=false;
   // A kit duel goes on: back to the arena with a fresh kit, next round in 3 seconds.
   if(rematch&&area>=0){rematch=false;int k=mode;travel(area);mode=k;if(equipQuiet(k))next=60;else next=0;}
   else{rematch=false;next=0;travel(-1);}
   return;
  }
  if(p.containerMenu instanceof Library menu&&menu.selection!=0){
   int choice=menu.selection;p.closeContainer();if(choice==100)shop.visit();else if(choice< -1)shop.edit(-choice-1);else if(choice>0)loadPreset(choice);
  }
  Protection.player(p);
  if(bot!=null)Protection.player(bot);
  resist();journal.flush();
  if(area<0){
   if(p.getY()<60||p.level()!=w){travel(-1);return;}
   if(p.getZ()<=-25){
    shop.tick();
    if(frames%40==0){
     var hint=Component.literal("Hover + ").append(Component.keybind("key.swapOffhand")).append(" doubles   |   /more 16   |   /hub").withStyle(AQUA);
     if(orbit!=null)orbit.prefs.show(p,hint);else p.sendSystemMessage(hint,true);
    }
    return;
   }
   room.items.refill();controls();
   if(frames%30==0&&area<0)bar("/kits   /kitroom   |   Stock W   Bot E   Arenas S   "+(options[8]==1?"Resistance V":""));
   return;
  }
  if(p.level()!=w||Changes.area(p.blockPosition())!=area||p.getY()<depth(40.0)){travel(-1);return;}
  journal.entities(false);
  if(p.distanceToSqr(cx(area)+.5,66,Z+12.5)<144){
   if(pressed(dock(area,0))){travel(-1);return;}
   if(pressed(dock(area,1)))spawn();
  }
  if(bot!=null&&!bot.isAlive()){
   remove();score[0]++;score[2]++;say("Win   /   Streak "+score[2]);adjust(true);
   if(mode>0){int k=mode;round(true);travel(area);mode=k;if(!equipQuiet(k))next=0;else next=60;}
   else if(options[7]==1)cool=25;
  }
  if(bot==null){
   if(next>0){
    if(next%20==0)bar("Next round in "+next/20+"   /   "+set[0]+"-"+set[1]+"   /   first to "+BotKit.FT[mode]);
    if(--next==0)spawn();
    return;
   }
   if(cool>0&&--cool==0)spawn();
   if(frames%30==0&&orbit==null)bar("/spawnbot    /resetarena    /hub");
   return;
  }
  if(clock>0)clock--;
  bot.think(p,options[5]==1?1+options[6]:0,mode>0||options[3]==1,clock==0);
  if(frames%5==0)bar(Rival.TRAINER_NAME+"    "+(int)Math.ceil(bot.getHealth())+" HP    /    "+(options[5]==1?difficulty():VALUES[5][options[5]])+"    /    "+score[0]+" W   "+score[1]+" L    /hub");
 }
}
