package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.*;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import static net.minecraft.ChatFormatting.*;
import static net.minecraft.world.item.Items.*;
//? if =1.21.6
//import static com.stellarclient.compat.LegacyItems.*;

final class Library extends ChestMenu {
 static final int[] SLOTS={1,2,3,4,5,6,7,8,10,11,12,13,14,15,19,20,21,22,23,24,28,29,30,31,32,33,37,38,39,40,41,43};
 static final String[] NOTES={
  "MCTiers kit  /  16 totems, crystals, anchors, mace","MCTiers kit  /  Prot IV/III and an Unbreaking sword","MCTiers kit  /  buckets, webs, golden heads",
  "MCTiers kit  /  26 Healing II and 9 buffs","MCTiers kit  /  22 heals, 2 totems, 64 gapples","MCTiers kit  /  two swords, axe, 27 buffs","MCTiers kit  /  plain armor, axe and shield",
  "MCTiers kit  /  Breach IV and Density V maces","Below HT3  /  11 carts, no elytra","LT3  /  12 totems, diamond armor",
  "15 Harming II and mixed debuffs","Elytra only, with three rocket durations","Permanent Speed II and iron leggings",
  "256 spawn eggs and 15 Wind Charged","Buckets, webs, TNT and tools","Swift Sneak III and Feather Falling IV",
  "Infinity bow and one arrow","Below HT3  /  8 totems and 3 bed boxes","Two full sets of diamond armor",
  "Loyalty I and Riptide III","Offhand rod and 18 Wind Charged","320 charges including the offhand",
  "Shield offhand and two maces","Elytra and 32 rockets","Elytra worn, chestplate in hotbar",
  "Netherite spear and 192 charges","8 totems and a refill box","No Fire Aspect and 18 heals",
  "10 carts, crossbow and elytra","8 totems, 16 rockets and a refill box","6 totems, shield and plain elytra",
  "Blast Protection IV, 256 TNT, flint and steel and redstone blocks"};
 final Training t;
 int selection;
 static void open(Training t){
  t.p.openMenu(new SimpleMenuProvider((id,inv,viewer)->new Library(id,inv,t),Component.literal(t.orbit!=null?"Stellar Orbit   /   32 kits":"PvP Kits   /   27 + 5 variants")));
 }
 static ItemStack tile(Item item,String label,ChatFormatting color,String... lines){
  var s=new ItemStack(item);
  s.set(DataComponents.CUSTOM_NAME,Component.literal(label).withStyle(color,BOLD).withStyle(st->st.withItalic(false)));
  List<Component> lore=new ArrayList<>();
  for(String l:lines)lore.add(Component.literal(l).withStyle(GRAY).withStyle(st->st.withItalic(false)));
  if(!lore.isEmpty())s.set(DataComponents.LORE,new ItemLore(lore));
  return s;
 }
 static SimpleContainer page(Training t){
  var grid=new SimpleContainer(54);
  for(int i=0;i<54;i++)grid.setItem(i,tile(STAINED_GLASS_PANE.gray()," ",DARK_GRAY));
  grid.setItem(0,tile(STAINED_GLASS_PANE.cyan(),"PvPTiers",AQUA,"01 - 08"));
  grid.setItem(9,tile(STAINED_GLASS_PANE.orange(),"SubTiers",GOLD,"09 - 14"));
  grid.setItem(18,tile(STAINED_GLASS_PANE.orange(),"SubTiers",GOLD,"15 - 20"));
  grid.setItem(27,tile(STAINED_GLASS_PANE.purple(),"Mace SubModes",LIGHT_PURPLE,"21 - 26"));
  grid.setItem(36,tile(STAINED_GLASS_PANE.lime(),"Variants",GREEN,"Four HT3 kits and a no-fire alternative"));
  grid.setItem(42,tile(STAINED_GLASS_PANE.red(),"Explosives",RED,"32"));
  for(int i=0;i<SLOTS.length;i++){
   var color=i<8?AQUA:i<20?GOLD:i<26?LIGHT_PURPLE:i<31?GREEN:RED;
   String name=(i<26||i>=31?String.format(Locale.ROOT,"%02d  ",i+1):"+  ")+Loadout.NAMES[i];
   // Orbit kits are whatever is in their chest, so describe that rather than the old defaults.
   String about=t.orbit!=null?t.orbit.summary(i+1):"Default: "+NOTES[i];
   //? if <1.21.2 {
   /*var s=tile(Loadout.ICON[i]==AIR?BARRIER:Loadout.ICON[i],name,color,about,"/kit "+(i+1)+"   /kit "+Loadout.key(i+1),"Left click to equip","Right click to edit the chest");
   *///?} else
   var s=tile(Loadout.ICON[i],name,color,about,"/kit "+(i+1)+"   /kit "+Loadout.key(i+1),"Left click to equip","Right click to edit the chest");
   if(t.p.entityTags().contains("dojo.kit."+(i+1)))s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
   grid.setItem(SLOTS[i],s);
  }
  grid.setItem(45,tile(BOOK,"Choose a kit",AQUA,"Click a kit to replace your items.","Your five custom chests stay intact.","Press Esc to close without changing gear."));
  grid.setItem(47,tile(CHEST,"Kit room",GREEN,"Visit all double chests and the forge.","Leaving an arena resets it."));
  grid.setItem(49,tile(NETHER_STAR,"Practice rules",YELLOW,"Gear and map blocks are unbreakable.","Food, potions and totems are consumed.","Use /resetarena to clear placed blocks."));
  grid.setItem(53,tile(BARRIER,"Close",RED,"Keep your current gear"));
  return grid;
 }
 Library(int id,Inventory inventory,Training t){
  super(MenuType.GENERIC_9x6,id,inventory,page(t),6);
  this.t=t;
 }
 @Override public ItemStack quickMoveStack(Player viewer,int slot){return ItemStack.EMPTY;}
 @Override public void clicked(int slot,int button,ContainerInput type,Player viewer){
  if(viewer!=t.p||selection!=0)return;
  if(type==ContainerInput.PICKUP||type==ContainerInput.QUICK_MOVE){
   if(slot==53)selection=-1;
   if(slot==47)selection=100;
   for(int i=0;i<SLOTS.length;i++)if(SLOTS[i]==slot)selection=button==1?-i-2:i+1;
  }
  if(selection==0)broadcastFullState();
 }
}
