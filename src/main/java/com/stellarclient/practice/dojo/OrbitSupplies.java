package com.stellarclient.practice.dojo;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.network.chat.Component;
import static net.minecraft.ChatFormatting.*;

/**
 * Restocking supply chests. An enabled chest shows a copy of itself: left click takes the stack, right
 * click one item, and the template stays. A disabled chest is ordinary storage. restock.cfg holds one
 * "packed BlockPos on|off" per line; a double chest is stored by its right half. The 15 built-ins come
 * first, then up to 30 chests linked with /restock add in builder mode. No file: every built-in is on.
 */
final class OrbitSupplies {
 static final Item[] ICONS={Items.DIAMOND_CHESTPLATE,Items.DIAMOND_SWORD,Items.BOW,Items.CROSSBOW,Items.MACE,Items.FIREWORK_ROCKET,Items.GOLDEN_APPLE,Items.TOTEM_OF_UNDYING,Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE,Items.DIAMOND,Items.ENCHANTED_BOOK,Items.NETHERITE_HELMET,Items.SPLASH_POTION,Items.OBSIDIAN,Items.TNT_MINECART};
 /** Chests you can link with /restock add, on top of the built-ins. */
 static final int EXTRA=30;
 final OrbitHub s;final Training t;final Path file;
 /** The map's own supply chests (15, or 24 in the Orbit Hall), then up to EXTRA linked ones. */
 final int builtIn,max;
 final List<BlockPos> sites=new ArrayList<>();
 final Set<BlockPos> off=new HashSet<>();
 OrbitSupplies(OrbitHub s){
  this.s=s;t=s.t;file=s.dir.resolve("restock.cfg");
  builtIn=s.g.supplyCount();max=builtIn+EXTRA;
  for(int i=0;i<builtIn;i++)sites.add(s.g.stock(i).first());
  if(Files.exists(file))try{
   for(String line:Files.readAllLines(file)){
    String[] fields=line.trim().split(" ");if(fields.length!=2)continue;
    BlockPos pos;
    try{pos=BlockPos.of(Long.parseLong(fields[0]));}catch(NumberFormatException e){continue;}
    if(!sites.contains(pos)&&sites.size()<max)sites.add(pos);
    if(fields[1].equals("off"))off.add(pos);
   }
  }catch(IOException ex){throw new UncheckedIOException(ex);}
 }
 void save(){
  try{var lines=new ArrayList<String>();for(var p:sites)lines.add(p.asLong()+" "+(off.contains(p)?"off":"on"));
   var tmp=file.resolveSibling("restock.tmp");Files.write(tmp,lines);Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
  }catch(IOException e){throw new UncheckedIOException(e);}
 }
 /** The right half of the chest at pos (the half the game lists first), or null for no chest. */
 BlockPos first(BlockPos pos){
  var b=t.w.getBlockState(pos);if(!b.is(Blocks.CHEST))return null;
  return b.getValue(ChestBlock.TYPE)==ChestType.LEFT?pos.relative(ChestBlock.getConnectedDirection(b)):pos;
 }
 Container box(BlockPos pos){
  var b=t.w.getBlockState(pos);
  return !b.is(Blocks.CHEST)?null:ChestBlock.getContainer((ChestBlock)Blocks.CHEST,b,t.w,pos,true);
 }
 String label(int i){var p=sites.get(i);return i<builtIn?OrbitGallery.stockName(i):"Chest "+(i+1)+"   "+p.toShortString();}
 void toggle(int i){
  var p=sites.get(i);
  if(!off.remove(p))off.add(p);save();
 }
 void manage(String what){
  switch(what){
   case "add","remove"->{
    if(!s.build){s.tell("Use /builder on first, then aim at a regular chest.");return;}
    if(!(t.p.pick(6,1,false) instanceof BlockHitResult h)||h.getType()!=HitResult.Type.BLOCK){s.tell("Aim at a chest within six blocks.");return;}
    var pos=first(h.getBlockPos());
    if(pos==null||t.shop.lookup.containsKey(pos)){s.tell("Choose a regular chest outside the kit racks.");return;}
    int i=sites.indexOf(pos);
    if(what.equals("remove")){
     if(i<0){s.tell("That chest isn't a supply chest.");return;}
     if(i<builtIn){s.tell("Use /restock to turn off a built-in chest.");return;}
     off.remove(pos);sites.remove(i);save();s.tell("Chest unlinked. Its contents are unchanged.");return;
    }
    if(i<0&&sites.size()>=max){s.tell("All "+EXTRA+" extra supply slots are in use.");return;}
    if(i<0)sites.add(pos);
    off.remove(pos);save();s.tell("Supply chest linked. Its current contents are the template.");return;
   }
   case "all","none"->{off.clear();if(what.equals("none"))off.addAll(sites);save();s.tell("Refills "+(off.isEmpty()?"on":"paused")+" for every chest.");}
  }
  open(-1,false);
 }
 void edit(int i){open(i,true);}
 /** Opens the copy of an enabled supply chest. False: not one, so the chest opens normally. */
 boolean take(BlockPos pos){
  var first=first(pos);if(first==null||off.contains(first))return false;
  int i=sites.indexOf(first);if(i<0)return false;
  open(i,false);return true;
 }
 void open(int i,boolean edit){
  if(t.p.containerMenu!=t.p.inventoryMenu)t.p.closeContainer();
  if(i<0){
   t.p.openMenu(new SimpleMenuProvider((id,inv,p)->new StockMenu(id,inv),Component.literal("Supply chests")));return;
  }
  var pos=sites.get(i);var c=box(pos);
  if(c==null){s.tell("Restore the chest at "+pos.toShortString());return;}
  if(edit){
   t.p.openMenu(new SimpleMenuProvider((id,inv,p)->new ChestMenu(c.getContainerSize()==54?MenuType.GENERIC_9x6:MenuType.GENERIC_9x3,id,inv,c,c.getContainerSize()/9){
    @Override public boolean stillValid(Player user){
     t.w.getChunkSource().addTicketWithRadius(net.minecraft.server.level.TicketType.UNKNOWN,net.minecraft.world.level.ChunkPos.containing(pos),1);
     return user==t.p&&t.w.getBlockState(pos).is(Blocks.CHEST);
    }
   },Component.literal("Edit  /  "+label(i))));
   s.tell("Arrange the items and close to save. Empty slots stay empty.");
  }else{
   int count=c.getContainerSize();var copy=new SimpleContainer(count);
   for(int j=0;j<count;j++)copy.setItem(j,c.getItem(j).copy());
   t.p.openMenu(new SimpleMenuProvider((id,inv,p)->new ChestMenu(count==54?MenuType.GENERIC_9x6:MenuType.GENERIC_9x3,id,inv,copy,count/9){
    @Override public ItemStack quickMoveStack(Player player,int k){return ItemStack.EMPTY;}
    @Override public void clicked(int k,int button,ContainerInput type,Player player){
     if(k>=0&&k<count&&(type==ContainerInput.PICKUP||type==ContainerInput.QUICK_MOVE)){
      var item=copy.getItem(k).copy();
      if(!item.isEmpty()){
       if(button==1)item.setCount(1);
       player.getInventory().add(item);
       if(!item.isEmpty())s.tell("Inventory full.");
      }
     }
     broadcastFullState();player.inventoryMenu.broadcastFullState();
    }
   },Component.literal(label(i)+"   /   Infinite copies")));
  }
 }
 /** The /restock menu: 45 chests a page (the Orbit Hall's 24 built-ins plus 30 linked ones need two). */
 final class StockMenu extends ChestMenu {
  int page;
  StockMenu(int id,Inventory inv){super(MenuType.GENERIC_9x6,id,inv,new SimpleContainer(54),6);draw();}
  int pages(){return Math.max(1,(sites.size()+44)/45);}
  void draw(){
   var g=getContainer();g.clearContent();
   if(page>=pages())page=0;
   for(int k=0;k<45;k++){
    int i=page*45+k;if(i>=sites.size())break;
    boolean enabled=!off.contains(sites.get(i));
    g.setItem(k,Library.tile(enabled?(i<builtIn?(i<ICONS.length?ICONS[i]:OrbitStock.ICONS[i-ICONS.length]):Items.ENDER_CHEST):Items.CHEST,(i+1)+"  "+label(i),enabled?AQUA:GRAY,enabled?"ON  /  Infinite copies":"OFF  /  Normal chest","Left click to edit contents","Right click to toggle",sites.get(i).toShortString()));
   }
   g.setItem(45,Library.tile(Items.EMERALD,"Enable all",GREEN));
   g.setItem(47,Library.tile(Items.REDSTONE,"Pause all",RED));
   g.setItem(49,Library.tile(Items.BOOK,"Supply editor",LIGHT_PURPLE,"Edit any chest, then close to save.","Builder mode lets you add new chests.","Aim at one and use /restock add."));
   if(pages()>1)g.setItem(51,Library.tile(Items.ARROW,"Page "+(page+1)+" of "+pages(),AQUA,"Click for the next page"));
   g.setItem(53,Library.tile(Items.BARRIER,"Close",RED));broadcastFullState();
  }
  @Override public ItemStack quickMoveStack(Player p,int k){return ItemStack.EMPTY;}
  @Override public void clicked(int k,int button,ContainerInput type,Player player){
   if(type!=ContainerInput.PICKUP&&type!=ContainerInput.QUICK_MOVE){broadcastFullState();return;}
   int i=page*45+k;
   if(k>=0&&k<45&&i<sites.size()){if(button==1){toggle(i);draw();}else edit(i);}
   else if(k==45||k==47){off.clear();if(k==47)off.addAll(sites);save();draw();}
   else if(k==51&&pages()>1){page=(page+1)%pages();draw();}
   else if(k==53)t.p.closeContainer();else broadcastFullState();
  }
 }
}
