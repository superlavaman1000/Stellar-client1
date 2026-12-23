package com.stellarclient.practice.dojo;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.item.enchantment.Enchantments.*;
//? if =1.21.6
//import static com.stellarclient.compat.LegacyItems.LUNGE;

final class Workshop {
 static final BlockPos ENTRY=new BlockPos(-2,66,-14);
 static final BlockPos EXIT=new BlockPos(0,66,-27);
 static final BlockPos MARK=new BlockPos(0,63,-40);
 static final String[] SUPPLIES={"Trim patterns","Trim metals","Enchantments","Spare gear","Potions","PvP supplies","Bulk stacks"};
 final Training t;
 final HubRoom room;
 final ServerLevel w;
 final ItemStack[][] stock=new ItemStack[7][54];
 final Map<BlockPos,Integer> lookup=new HashMap<>();
 final List<BlockPos> anvils=new ArrayList<>();
 boolean built;
 record Station(BlockPos first, Direction front){
  BlockPos second(){return first.relative(front.getCounterClockWise());}
 }
 // The right block is the first half of a vanilla double chest.
 static Station station(int i){
  if(i<=8)return new Station(new BlockPos(-18,66,-51+3*(i-1)),EAST);
  if(i<=20)return new Station(new BlockPos(-17+3*(i-9),66,-53),SOUTH);
  if(i<=26)return new Station(new BlockPos(18,66,-50+3*(i-21)),WEST);
  if(i<=31)return new Station(new BlockPos(-16+3*(i-27),66,-27),NORTH);
  if(i<=36)return new Station(new BlockPos(4+3*(i-32),66,-27),NORTH);
  if(i<=38)return new Station(new BlockPos(18,66,-32+3*(i-37)),WEST);
  return new Station(new BlockPos(0,66,-49),SOUTH);
 }
 // Stations 1-31 are the first kits and 32-38 the supplies (existing worlds have them there), so kits
 // added later sit after the supplies: kit 32 (TNT PvP) is station 39, on a stand of its own in the middle.
 static final int STATIONS=39;
 static int kitStation(int kit){return kit<=31?kit:kit+7;}
 static int kitAt(int station){return station<=31?station:station>=39?station-7:0;}
 Workshop(Training t){
  this.t=t;w=t.w;room=t.room;
  for(int i=1;i<=Loadout.NAMES.length;i++){
   var s=station(kitStation(i));lookup.put(s.first,i);lookup.put(s.second(),i);
  }
  for(int i=0;i<5;i++){var pos=Armory.kitPos(i);lookup.put(pos,-i-1);lookup.put(pos.east(),-i-1);}
  for(int x:new int[]{-6,6})for(int z:new int[]{-42,-38})anvils.add(new BlockPos(x,65,z));
  prepareStock();
 }
 void set(int x,int y,int z,Block b){w.setBlock(new BlockPos(x,y,z),b.defaultBlockState(),18);}
 void structure(){
  for(int x=-19;x<=19;x++)for(int z=-54;z<=-26;z++){
   int u=Math.abs(x),v=Math.abs(z+40);
   boolean edge=u==19||v==14;
   boolean axis=u<=1||v<=1;
   Block floor=axis?SMOOTH_QUARTZ:POLISHED_ANDESITE;
   if(u==2||v==2)floor=DARK_PRISMARINE;
   if(u>=16||v>=11)floor=POLISHED_DEEPSLATE;
   if(u==15||v==10)floor=(x+z)%4==0?OCHRE_FROGLIGHT:CUT_COPPER.waxed().unaffected();
   if((u==2&&v%5==0)||(v==2&&u%5==0))floor=SEA_LANTERN;
   if(u+v<=3)floor=u+v==3?GOLD_BLOCK:u+v==0?OCHRE_FROGLIGHT:DARK_PRISMARINE;
   set(x,64,z,floor);
   int top=u<13&&v<9?74:72;
   if(edge)for(int y=65;y<72;y++)set(x,y,z,y==68?CUT_COPPER.waxed().unaffected():y==70?STRIPPED_SPRUCE_LOG:DEEPSLATE_TILES);
   if(u==13||v==9)for(int y=72;y<=74;y++)set(x,y,z,DARK_PRISMARINE);
   else set(x,top,z,axis||u%6==0||v%6==0?DARK_PRISMARINE:u<13&&v<9?GLASS:DARK_OAK_PLANKS);
   if(u%6==0&&v%6==0){set(x,top-1,z,OCHRE_FROGLIGHT);}
  }
  for(int side:new int[]{-1,1}){
   int x=side*6;
   for(int z=-43;z<=-37;z++){
    set(x,64,z,CUT_COPPER.waxed().unaffected());
    set(x,65,z,z==-40?CRAFTING_TABLE:Math.abs(z+40)==1?SMITHING_TABLE:Math.abs(z+40)==2?ANVIL:OCHRE_FROGLIGHT);
   }
   for(int z:new int[]{-43,-37}){
    for(int y=66;y<=73;y++)set(x,y,z,y==68||y==72?CUT_COPPER.waxed().unaffected():STRIPPED_DARK_OAK_LOG);
    var d=side==1?WEST:EAST;
    var p=new BlockPos(x,67,z).relative(d);
    if(z==-37)room.sign(p,d,DyeColor.YELLOW,"ANVIL","SMITHING","XP refills","here");
    else room.sign(p,d,DyeColor.LIME,"Offhand key","doubles items","or /more","in hand");
   }
  }
  room.button(EXIT,NORTH);room.sign(EXIT.above(),NORTH,DyeColor.LIGHT_BLUE,"Return","Combat Hub","/hub");
  room.sign(EXIT.west(),NORTH,DyeColor.WHITE,"Row 1 hotbar","2-4 backpack","Row 5 armor","then offhand");
  room.sign(EXIT.east(),NORTH,DyeColor.WHITE,"Extra items","fill free slots","Chest keeps","all copies");
 }
 // The wall behind the free-standing TNT PvP station: its sign and button hang on it.
 void stand(Station s){
  int z=s.first.getZ()-1;
  for(int x=-1;x<=2;x++)for(int y=65;y<=68;y++){
   boolean post=x==-1||x==2;
   set(x,y,z,post?(y==68?OCHRE_FROGLIGHT:STRIPPED_DARK_OAK_LOG):y==68?CUT_COPPER.waxed().unaffected():DEEPSLATE_TILES);
  }
 }
 Container contents(Station s){
  var st=w.getBlockState(s.first);
  if(!st.is(CHEST))return null;
  return ChestBlock.getContainer((ChestBlock)CHEST,st,w,s.first,true);
 }
 boolean pair(Station s){
  boolean fresh=w.isEmptyBlock(s.first)&&w.isEmptyBlock(s.second());
  for(var pos:List.of(s.first,s.second())){
   if(!w.isEmptyBlock(pos)&&!w.getBlockState(pos).is(CHEST))return false;
  }
  for(var pos:List.of(s.first,s.second())){
   var st=CHEST.defaultBlockState().setValue(ChestBlock.FACING,s.front)
      .setValue(ChestBlock.TYPE,pos.equals(s.first)?ChestType.RIGHT:ChestType.LEFT);
   if(w.getBlockState(pos)!=st)w.setBlock(pos,st,18);
  }
  return fresh;
 }
 void install(){
  if(built)return;
  room.button(ENTRY,SOUTH);
  room.sign(ENTRY.above(),SOUTH,DyeColor.LIME,"KIT ROOM","Chests + forge","/kitroom");
  boolean first=!w.getBlockState(MARK).is(LODESTONE);
  if(first)structure();
  for(int i=1;i<=STATIONS;i++){
   Station s=station(i);
   int id=kitAt(i);
   if(i==39&&w.isEmptyBlock(s.first)&&w.isEmptyBlock(s.second()))stand(s);
   boolean fresh=pair(s);
   Container c=contents(s);
   if(c==null||c.getContainerSize()!=54)continue;
   if(fresh&&id>0){
    var kit=new Loadout(room.items,id);
    for(int j=0;j<kit.bag.size();j++)c.setItem(j,kit.bag.get(j).copy());
    for(int j=0;j<4;j++)c.setItem(36+j,kit.armor[j].copy());
    c.setItem(40,kit.off.copy());c.setChanged();
   }
   if(first||fresh){
    var color=i<=8?DyeColor.LIGHT_BLUE:i<=20?DyeColor.ORANGE:i<=26?DyeColor.MAGENTA:i<=31?DyeColor.LIME:i<=38?DyeColor.YELLOW:DyeColor.RED;
    String name=id>0?Loadout.NAMES[id-1]:SUPPLIES[i-32];
    String upper=name,lower="";
    if(name.length()>11){
     int at=name.lastIndexOf(' ',11);
     if(at>0){upper=name.substring(0,at);lower=name.substring(at+1);}
    }
    if(i==28){upper="Netherite Pot";lower="No Fire";}
    if(i==30){upper="Diamond";lower="Vanilla HT3";}
    room.sign(s.first.above(),s.front,color,id>0?"KIT "+(id<10?"0":"")+id:"SUPPLY",upper,lower);
    room.sign(s.second().above(),s.front,color,id>0?"Edit chest":"Take freely",id>0?"Load below":"Auto refill",id>0?"/kit "+id:"Stock");
    if(id>0)room.button(s.first.below(),s.front);
    else w.setBlock(s.first.below(),OCHRE_FROGLIGHT.defaultBlockState(),18);
    w.setBlock(s.second().below(),(i<=8?DARK_PRISMARINE:i<=20?CUT_COPPER.waxed().unaffected():i<=26?PURPUR_BLOCK:i<=31?MOSS_BLOCK:i<=38?GOLD_BLOCK:RED_NETHER_BRICKS).defaultBlockState(),18);
   }
   if(id==0)refill(i,c);
  }
  // Preserve each original template in the first 27 slots, including user edits.
  for(int j=0;j<5;j++){
   var p=Armory.kitPos(j);
   if(w.getBlockState(p).is(CHEST))pair(new Station(p,SOUTH));
  }
  if(first)w.setBlock(MARK,LODESTONE.defaultBlockState(),18);
  built=true;
 }
 void visit(){
  if(t.orbit!=null){t.orbit.visit();return;}
  if(t.area>=0)t.travel(-1);
  if(t.p.containerMenu!=t.p.inventoryMenu)t.p.closeContainer();
  t.p.teleportTo(w,.5,65,-35.5,Set.of(),180,0,true);
  t.say("Open a double chest to edit. Press the button below to equip. /hub returns.");
  t.say("Row 1 hotbar, 2-4 backpack, 5 armor then offhand.");
  shortcut();
 }
 void shortcut(){
  t.p.sendSystemMessage(Component.literal("In a kit chest, hover over an item and press ").append(Component.keybind("key.swapOffhand").withStyle(net.minecraft.ChatFormatting.AQUA)).append(" to double it."));
 }
 void tick(){
  if(t.p.getZ()>-25)return;
  if(t.p.experienceLevel<100)t.p.setExperienceLevels(100);
  if(t.p.containerMenu instanceof Editor)return;
  for(var pos:anvils)if(!w.getBlockState(pos).is(ANVIL))w.setBlock(pos,ANVIL.defaultBlockState(),18);
  for(int i=32;i<=38;i++){
   Station s=station(i);if(t.p.distanceToSqr(centerOf(s.first))<100)refill(i,contents(s));
  }
  if(t.p.containerMenu!=t.p.inventoryMenu)return;
  if(t.p.distanceToSqr(centerOf(EXIT))<64&&t.pressed(EXIT)){t.travel(-1);return;}
  for(int i=1;i<=Loadout.NAMES.length;i++){
   var p=station(kitStation(i)).first.below();
   if(t.p.distanceToSqr(centerOf(p))<64&&t.pressed(p)){t.loadPreset(i);return;}
  }
 }
 private static net.minecraft.world.phys.Vec3 centerOf(BlockPos p){return net.minecraft.world.phys.Vec3.atCenterOf(p);}
 void refill(int i,Container c){
  if(c==null||c.getContainerSize()!=54)return;
  for(int j=0;j<54;j++){
   var old=c.getItem(j);var want=stock[i-32][j];
   if(!want.isEmpty()&&(old.isEmpty()||ItemStack.isSameItemSameComponents(old,want)&&old.getCount()<want.getCount()))c.setItem(j,want.copy());
  }
 }
 void prepareStock(){
  for(var a:stock)Arrays.fill(a,ItemStack.EMPTY);
  Item[] patterns={Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE,Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE,Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE,
    Items.WILD_ARMOR_TRIM_SMITHING_TEMPLATE,Items.WARD_ARMOR_TRIM_SMITHING_TEMPLATE,Items.EYE_ARMOR_TRIM_SMITHING_TEMPLATE,
    Items.VEX_ARMOR_TRIM_SMITHING_TEMPLATE,Items.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE,Items.SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE,
    Items.RIB_ARMOR_TRIM_SMITHING_TEMPLATE,Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE,Items.WAYFINDER_ARMOR_TRIM_SMITHING_TEMPLATE,
    Items.SHAPER_ARMOR_TRIM_SMITHING_TEMPLATE,Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE,Items.RAISER_ARMOR_TRIM_SMITHING_TEMPLATE,
    Items.HOST_ARMOR_TRIM_SMITHING_TEMPLATE,Items.FLOW_ARMOR_TRIM_SMITHING_TEMPLATE,Items.BOLT_ARMOR_TRIM_SMITHING_TEMPLATE};
  Item[] metals={Items.IRON_INGOT,Items.COPPER_INGOT,Items.GOLD_INGOT,Items.NETHERITE_INGOT,Items.REDSTONE,Items.LAPIS_LAZULI,
    Items.EMERALD,Items.DIAMOND,Items.QUARTZ,Items.AMETHYST_SHARD,Items.RESIN_BRICK,Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE};
  for(int i=0;i<54;i++){
   stock[0][i]=new ItemStack(patterns[i%18],64);
   stock[1][i]=new ItemStack(metals[i%metals.length],64);
   stock[3][i]=room.items.supply[i<27?0:1][i%27].copy();
   stock[4][i]=i%9<5?Armory.heal():room.items.supply[6][5+i%4].copy();
   stock[5][i]=room.items.supply[i<27?6:3][i%27].copy();
   stock[6][i]=room.items.supply[7][i%27].copy();
   for(var line:stock)Protection.protect(line[i]);
  }
  List<ResourceKey<Enchantment>> enchants=List.of(PROTECTION,BLAST_PROTECTION,FIRE_PROTECTION,PROJECTILE_PROTECTION,
    FEATHER_FALLING,THORNS,SWIFT_SNEAK,DEPTH_STRIDER,SOUL_SPEED,SHARPNESS,FIRE_ASPECT,KNOCKBACK,SWEEPING_EDGE,UNBREAKING,MENDING,
    EFFICIENCY,SILK_TOUCH,FORTUNE,POWER,PUNCH,FLAME,INFINITY,MULTISHOT,PIERCING,QUICK_CHARGE,LOOTING,SMITE,
    DENSITY,BREACH,WIND_BURST,/*? if >=1.21.11 {*/LUNGE,/*?}*/RIPTIDE,LOYALTY,CHANNELING,IMPALING,RESPIRATION,AQUA_AFFINITY,FROST_WALKER,
    BANE_OF_ARTHROPODS,LUCK_OF_THE_SEA,LURE);
  int i=0;
  for(var key:enchants){
   var held=w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(key);
   if(held.isEmpty())continue; // not in this Minecraft version (Lunge before 1.21.11)
   int max=held.get().value().getMaxLevel();
   stock[2][i++]=room.items.ench(Items.ENCHANTED_BOOK,key,max);
  }
 }

 // Preserve the 36 chosen slots. Extra stacks are copied only where there is space.
 static int equip(ServerPlayer p,Container c,boolean original){
  var inv=p.getInventory();p.stopUsingItem();inv.clearContent();
  var extra=new ArrayList<ItemStack>();
  for(int j=0;j<c.getContainerSize();j++){
   var s=c.getItem(j).copy();if(s.isEmpty())continue;
   Protection.protect(s);
   var slot=p.getEquipmentSlotForItem(s);
   if(original&&slot.isArmor()&&!p.hasItemInSlot(slot)&&s.getCount()==1)p.setItemSlot(slot,s);
   else if(original&&(s.is(Items.SHIELD)||s.is(Items.TOTEM_OF_UNDYING))&&!p.hasItemInSlot(EquipmentSlot.OFFHAND))p.setItemSlot(EquipmentSlot.OFFHAND,s);
   else if(j<36)inv.setItem(j,s);
   else if(!original&&j<40&&slot==Armory.SLOTS[j-36]&&s.getCount()==1)p.setItemSlot(slot,s);
   else if(!original&&j==40)p.setItemSlot(EquipmentSlot.OFFHAND,s);
   else extra.add(s);
  }
  int left=0;
  for(var s:extra){
   int free=-1;
   for(int j=9;j<36;j++)if(inv.getItem(j).isEmpty()){free=j;break;}
   if(free<0)free=inv.getFreeSlot();
   if(free>=0){inv.setItem(free,s);continue;}
   //? if <1.21.2 {
   /*for(var dest:inv.items){
   *///?} else
   for(var dest:inv.getNonEquipmentItems()){
    if(s.isEmpty())break;
    if(!ItemStack.isSameItemSameComponents(dest,s)||dest.getMaxDamage()>0||dest.has(DataComponents.CONTAINER))continue;
    int n=Math.min(s.getCount(),99-dest.getCount());
    if(n>0){increase(dest,n);s.shrink(n);}
   }
   if(!s.isEmpty())left++;
  }
  inv.setSelectedSlot(0);p.connection.send(new ClientboundSetHeldSlotPacket(0));p.inventoryMenu.broadcastFullState();
  return left;
 }
 static boolean increase(ItemStack s,int add){
  if(s.isEmpty()||s.getMaxDamage()>0||s.has(DataComponents.CONTAINER)||s.has(DataComponents.BUNDLE_CONTENTS))return false;
  int count=Math.min(99,s.getCount()+add);
  if(count>s.getMaxStackSize())s.set(DataComponents.MAX_STACK_SIZE,99);
  s.setCount(count);return true;
 }
 void more(int n){
  var held=t.p.getMainHandItem();
  if(held.isEmpty()){t.say("Hold the item you want more of.");return;}
  if(increase(held,n==0?99:n))t.say("Held stack   /   "+held.getCount()+" of 99");
  else{
   if(n==0)n=1;
   int copies=0;
   while(copies<n){
    int free=t.p.getInventory().getFreeSlot();if(free<0)break;
    t.p.getInventory().setItem(free,held.copyWithCount(1));copies++;
   }
   t.say("Added "+copies+" separate copies.");
  }
  t.p.inventoryMenu.broadcastFullState();
 }
 boolean equip(int id){
  if(t.orbit!=null)return t.orbit.equip(id,false);
  var c=contents(station(kitStation(id)));
  if(c==null||c.getContainerSize()!=54||c.isEmpty()){t.say("Kit unavailable or empty. Your inventory is unchanged.");return false;}
  int left=equip(t.p,c,false);
  if(left>0)t.say("Inventory full. "+left+" extra stacks stayed in the chest.");
  return true;
 }
 void edit(int id){
  if(t.orbit!=null){t.orbit.edit(id);return;}
  if(!t.p.isAlive())return;
  var s=id<0?new Station(Armory.kitPos(-id-1),SOUTH):station(kitStation(id));var c=contents(s);
  if(c==null||c.getContainerSize()!=54){t.say("Chest unavailable. Try /kitroom.");return;}
  if(id>0)t.say("Row 1 hotbar, rows 2-4 backpack. Row 5 starts with head, chest, legs, boots and offhand.");
  else t.say("Custom chest. Your first armor pieces and shield or totem equip automatically.");
  shortcut();
  String name=id<0?"Custom "+Armory.KITS[-id-1]:id+" "+Loadout.NAMES[id-1];
  t.p.openMenu(new SimpleMenuProvider((n,inv,viewer)->new Editor(n,inv,c,s,w),Component.literal(name).append("  + ").append(Component.keybind("key.swapOffhand").withStyle(net.minecraft.ChatFormatting.DARK_AQUA))));
 }
 static final class Editor extends ChestMenu {
  final ServerLevel world;
  final Station station;
  final ChestBlockEntity original;
  Editor(int id,Inventory inv,Container c,Station s,ServerLevel w){
   super(MenuType.GENERIC_9x6,id,inv,c,6);world=w;station=s;
   original=(ChestBlockEntity)w.getBlockEntity(s.first);
  }
  @Override public boolean stillValid(Player p){
   if(p.level()!=world||!p.isAlive()||original==null||original.isRemoved())return false;
   for(var pos:List.of(station.first,station.second()))world.getChunkSource().addTicketWithRadius(TicketType.UNKNOWN,ChunkPos.containing(pos),0);
   return world.getBlockEntity(station.first)==original;
  }
  @Override public void clicked(int index,int button,ContainerInput input,Player player){
   if(input==ContainerInput.SWAP&&button==40&&index>=0&&index<54){
    var c=getContainer();var item=c.getItem(index);
    if(!item.isEmpty()){
     if(!increase(item,item.getCount())){
      for(int j=0;j<54;j++){
       int empty=(j+41)%54;
       if(empty>=36&&empty<=40)continue;
       if(c.getItem(empty).isEmpty()){c.setItem(empty,item.copyWithCount(1));break;}
      }
     }
     c.setChanged();
    }
    broadcastFullState();player.inventoryMenu.broadcastFullState();return;
   }
   super.clicked(index,button,input,player);
  }
 }
}

