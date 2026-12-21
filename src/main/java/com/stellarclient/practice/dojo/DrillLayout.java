package com.stellarclient.practice.dojo;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * Where a drill puts its kit: in your own layout, not the drill's. Every drill hands out its items in its own
 * order (OrbitDrills.give); then they are moved to where you keep that kind of item:
 *  1. where you moved it during a drill before (learned: drill_layout.txt), else
 *  2. where your kit has it: the kit you last loaded when it has a mace, else your Mace kit chest, else
 *  3. the drill's own slot, else the first free hotbar slot.
 * Kinds, not exact items: any sword counts as "sword", any axe as "axe", the elytra and a chestplate share the
 * chest slot ("chest": whichever is not worn sits there), and maces are told apart by Breach and Density but
 * fall back to any mace slot. /drill layout: kit (the default), save (your inventory now), reset, off.
 */
final class DrillLayout {
 static final String FILE="drill_layout.txt";
 static final String KIT="kit",OFF="off";
 final OrbitDrills d;
 String mode=KIT;
 /** Learned: kind to inventory slot (0-35). */
 final Map<String,Integer> learned=new TreeMap<>();
 /** Where the last arrangement put each kind, to notice when you move something. */
 final Map<String,Integer> placed=new HashMap<>();
 /** The slot the drill's opening item (its slot 0) ended up in. */
 int opener;

 DrillLayout(OrbitDrills d){
  this.d=d;
  try{
   var f=d.dir.resolve(FILE);
   if(Files.isRegularFile(f))for(String line:Files.readAllLines(f)){
    var kv=line.trim().split(" ");
    if(kv.length!=2)continue;
    if(kv[0].equals("mode"))mode=kv[1].equals(OFF)?OFF:KIT;
    else{int slot=Integer.parseInt(kv[1]);if(slot>=0&&slot<36)learned.put(kv[0],slot);}
   }
  }catch(Exception e){learned.clear();mode=KIT;}
 }
 void save(){
  var lines=new ArrayList<String>();
  if(!mode.equals(KIT))lines.add("mode "+mode);
  for(var e:learned.entrySet())lines.add(e.getKey()+" "+e.getValue());
  try{
   var f=d.dir.resolve(FILE);
   if(lines.isEmpty())Files.deleteIfExists(f);else Files.write(f,lines);
  }catch(IOException e){d.s.tell("Could not save your drill layout.");}
 }

 /** What kind of item this is for the layout, or null for nothing. */
 static String kind(ItemStack s){
  if(s==null||s.isEmpty())return null;
  if(s.is(Items.MACE)){
   for(var h:s.getEnchantments().keySet()){
    if(h.is(Enchantments.BREACH))return "mace_breach";
    if(h.is(Enchantments.DENSITY))return "mace_density";
   }
   return "mace";
  }
  if(s.is(Items.ELYTRA))return "chest";
  String path=BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
  if(path.endsWith("_chestplate"))return "chest";
  if(path.endsWith("_sword"))return "sword";
  if(path.endsWith("_axe"))return "axe";
  if(path.endsWith("_spear"))return "spear";
  if(path.endsWith("_pickaxe"))return "pickaxe";
  return path;
 }
 static String family(String kind){return kind!=null&&kind.startsWith("mace")?"mace":kind;}

 /** Your layout now: a kind per inventory slot (null: nothing there). */
 String[] layout(){
  var out=new String[36];
  var c=kitChest();
  if(c!=null)for(int j=0;j<Math.min(36,c.getContainerSize());j++)out[j]=kind(c.getItem(j));
  for(var e:learned.entrySet()){
   for(int j=0;j<36;j++)if(e.getKey().equals(out[j]))out[j]=null;
   out[e.getValue()]=e.getKey();
  }
  return out;
 }
 /** The kit chest to follow: the kit you last loaded when it has a mace, else the Mace kit (8). */
 Container kitChest(){
  try{
   int k=d.s.selected();
   if(k!=0){
    var c=d.t.shop.contents(d.s.g.kit(k));
    if(c!=null&&hasMace(c))return c;
   }
   var c=d.t.shop.contents(d.s.g.kit(8));
   return c!=null&&!c.isEmpty()?c:null;
  }catch(RuntimeException e){return null;}
 }
 static boolean hasMace(Container c){for(int j=0;j<c.getContainerSize();j++)if(c.getItem(j).is(Items.MACE))return true;return false;}

 /** Moves the kit just handed out (in the drill's slots) to your layout. */
 void arrange(Inventory inv){
  placed.clear();
  var items=new ArrayList<ItemStack>();var from=new ArrayList<Integer>();
  for(int j=0;j<36;j++){var s=inv.getItem(j);if(!s.isEmpty()){items.add(s);from.add(j);}}
  if(items.isEmpty()){opener=0;return;}
  if(mode.equals(OFF)){
   for(int i=0;i<items.size();i++)placed.putIfAbsent(kind(items.get(i)),from.get(i));
   opener=0;return;
  }
  var layout=layout();
  int[] to=new int[items.size()];Arrays.fill(to,-1);
  var used=new boolean[36];
  // exact kind, then the same family (any mace), then the drill's own slot if your layout has nothing there
  for(int pass=0;pass<3;pass++)for(int i=0;i<items.size();i++){
   if(to[i]>=0)continue;
   String k=kind(items.get(i));
   for(int j=0;j<36&&to[i]<0;j++){
    if(used[j])continue;
    boolean ok=switch(pass){
     case 0->k.equals(layout[j]);
     case 1->Objects.equals(family(k),family(layout[j]));
     default->j==from.get(i)&&layout[j]==null;
    };
    if(ok){to[i]=j;used[j]=true;}
   }
  }
  // anything left: the first free hotbar slot your layout doesn't use, then any free slot
  for(int i=0;i<items.size();i++){
   if(to[i]>=0)continue;
   for(int pass=0;pass<2&&to[i]<0;pass++)for(int j=0;j<36&&to[i]<0;j++)if(!used[j]&&(pass==1||layout[j]==null)){to[i]=j;used[j]=true;}
  }
  for(int j=0;j<36;j++)inv.setItem(j,ItemStack.EMPTY);
  opener=0;
  for(int i=0;i<items.size();i++){
   inv.setItem(to[i],items.get(i));
   placed.putIfAbsent(kind(items.get(i)),to[i]);
   if(from.get(i)==0)opener=to[i]<9?to[i]:0;
  }
 }

 /**
  * You moved something during the drill: when a kind of item from the kit is now in another slot (and not
  * where it was put), that is where you want it. Returns the kinds learned, for a short message.
  */
 List<String> learn(Inventory inv){
  var news=new ArrayList<String>();
  if(mode.equals(OFF)||placed.isEmpty())return news;
  for(int j=0;j<36;j++){
   String k=kind(inv.getItem(j));
   Integer was=placed.get(k);
   if(k==null||was==null||was==j)continue;
   if(k.equals(kind(inv.getItem(was))))continue; // still one where it was put: a second stack, not a move
   placed.put(k,j);
   if(!Objects.equals(learned.get(k),j)){learned.put(k,j);news.add(k);}
  }
  if(!news.isEmpty())save();
  return news;
 }

 /** Your inventory now becomes your drill layout (every kind where it is). */
 int saveFrom(Inventory inv){
  learned.clear();
  for(int j=0;j<36;j++){String k=kind(inv.getItem(j));if(k!=null&&!learned.containsKey(k))learned.put(k,j);}
  mode=KIT;save();
  return learned.size();
 }

 /** "mace in slot 2" for messages. */
 static String name(String kind){
  return switch(kind){
   case "mace_breach"->"Breach mace";
   case "mace_density"->"Density mace";
   case "chest"->"elytra/chestplate";
   default->kind.replace('_',' ');
  };
 }
}
