package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.core.Direction.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING; import static net.minecraft.world.level.block.state.properties.BlockStateProperties.ATTACH_FACE;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.world.item.DyeColor.*;

final class HubRoom {
 /** The four biome arenas, then the fight maps (OrbitMaps, areas 4 to 6). */
 static final String[] ARENAS={"netherite","mushroom","sand","forest","city","oasis","dojo"};
 static final int[] GATES={-12,-6,6,12};
 static final String[] LABELS={"Armor","Protection","Blast prot.","Shield","Tracking","Behavior","Difficulty","Inf. totems"};
 static final String[][] VALUES={{"None","Diamond","Netherite"},{"Off","IV / all"},{"Off","Legs","Legs + boots"},{"Off","On"},{"Forward","Follow"},{"Still","Fight","Pinned"},{"Easy","Medium","Hard","Adaptive"},{"Off","On"}};
 static final String[] KEYS={"armor","protection","blast","shield","tracking","behavior","difficulty","totems"};
 static int cx(int arena){return 768+1536*arena;}
 static final int Z=768;
 static BlockPos dock(int arena,int id){return new BlockPos(cx(arena)+(id==0?4:-4),66,Z+12);}
 static BlockPos setting(int i){return new BlockPos(15,66,-14+4*i);}
 static BlockPos gate(int i){return new BlockPos(GATES[i],66,15);}
 static BlockPos kitButton(int i){return Armory.kitPos(i).below();}
 final ServerLevel w;
 final Armory items;
 final int[] settings;
 HubRoom(ServerLevel w,int[] settings){this.w=w;this.settings=settings;items=new Armory(w);}
 void set(BlockPos p,Block b,Direction dir){
  w.setBlock(p,b.defaultBlockState().setValue(HORIZONTAL_FACING,dir),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
 }
 void button(BlockPos p,Direction d){
  w.setBlock(p,STONE_BUTTON.defaultBlockState().setValue(ATTACH_FACE,AttachFace.WALL).setValue(HORIZONTAL_FACING,d),18);
 }
 void sign(BlockPos p,Direction dir,DyeColor color,String... lines){
  if(!w.getBlockState(p).is(DARK_OAK_WALL_SIGN))set(p,DARK_OAK_WALL_SIGN,dir);
  var list=new ArrayList<Component>();
  for(int i=0;i<4;i++)list.add(Component.literal(i<lines.length?lines[i]:""));
  var sign=(SignBlockEntity)w.getBlockEntity(p);
  com.stellarclient.compat.Signs.set(sign,com.stellarclient.compat.Signs.of(list,color,true),true);
  sign.setWaxed(true);sign.setChanged();
  w.sendBlockUpdated(p,w.getBlockState(p),w.getBlockState(p),3);
 }
 static final BlockPos LIBRARY=new BlockPos(2,66,-14);
 void library(){
  button(LIBRARY,SOUTH);
  sign(LIBRARY.above(),SOUTH,YELLOW,"27 KITS","5 variants","Open menu","/kits");
  for(int i=0;i<5;i++)if(w.getBlockEntity(Armory.kitPos(i)) instanceof ChestBlockEntity c)Protection.contents(c);
 }
 void indicators(){
  if(OrbitHub.panel(this))return;
  for(int i=0;i<8;i++){
   int v=settings[i];BlockPos pos=setting(i);
   sign(pos.above(),WEST,v==0?LIGHT_GRAY:LIME,"",LABELS[i],"< "+VALUES[i][v]+" >","Click to cycle");
   for(int j=0;j<3;j++)w.setBlock(pos.offset(0,-1,j-1),
     (j>=VALUES[i].length?POLISHED_BLACKSTONE:j==v?VERDANT_FROGLIGHT:REDSTONE_LAMP).defaultBlockState(),18);
  }
  var p=kitButton(6);
  sign(p.above(),SOUTH,settings[8]==1?LIME:WHITE,"Resistance",settings[8]==1?"Infinite":"Off","Click to toggle");
  w.setBlock(p.east(),(settings[8]==1?VERDANT_FROGLIGHT:REDSTONE_LAMP).defaultBlockState(),18);
 }
 void headers(){
  String[] labels={"K I T S","B O T   C O N T R O L","A R E N A S","P V P   S T O C K"};
  String[] colors={"#63ffdf","#ffa788","#8fd7ff","#ffdc7a"};
  double[] dx={.5,14.85,.5,-13.85},dz={-13.85,.5,14.85,.5};
  for(int i=0;i<4;i++){
   String tag="dojo.header"+i;
   //? if !=1.21.4 {
   //? if <1.21.2 {
   /*String nbt="{Tags:['"+tag+"'],Rotation:["+90*i+"f,0f],alignment:'center',text:'{\"text\":\""+labels[i]+"\",\"bold\":true,\"color\":\""+colors[i]+"\"}',"
   *///?} else
   String nbt="{Tags:['"+tag+"'],Rotation:["+90*i+"f,0f],text:{text:'"+labels[i]+"',bold:true,color:'"+colors[i]+"'},"
   //?} else {
   /*String nbt="{Tags:['"+tag+"'],Rotation:["+90*i+"f,0f],alignment:'center',text:'{\"text\":\""+labels[i]+"\",\"bold\":true,\"color\":\""+colors[i]+"\"}',"
   *///?}
     +"background:-15655650,shadow:1b,brightness:{block:15,sky:15},line_width:300,transformation:{translation:[0f,0f,0f],scale:[4.8f,4.8f,4.8f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}";
   String cmd="execute unless entity @e[type=text_display,tag="+tag+"] run summon text_display "+dx[i]+" 69.4 "+dz[i]+" "+nbt;
   w.getServer().getCommands().performPrefixedCommand(w.getServer().createCommandSourceStack().withSuppressedOutput(),cmd);
  }
 }
 void install(){
  for(int i=0;i<5;i++){
   var p=Armory.kitPos(i);set(p,CHEST,SOUTH);
   sign(p.above(),SOUTH,LIGHT_BLUE,"0"+(i+1),Armory.KITS[i]+" Kit","Edit chest","Load below");
   items.fill(p,items.kits[i],true);
  }
  for(int i=0;i<7;i++)button(kitButton(i),SOUTH);
  sign(kitButton(5).above(),SOUTH,ORANGE,"Clear gear","+ effects","Inventory","will empty");
  for(int i=0;i<8;i++){
   var p=Armory.stockPos(i);
   set(p,CHEST,EAST);sign(p.above(),EAST,YELLOW,"SUPPLY  0"+(i+1),Armory.LABEL[i],"Auto refill","Take only");
   button(setting(i),WEST);
  }
  items.refill();indicators();
  for(int i=0;i<4;i++){
   var p=gate(i);button(p,NORTH);
   sign(p.above(),NORTH,LIGHT_BLUE,"ARENA  0"+(i+1),ARENAS[i].toUpperCase(Locale.ROOT),i==0?"250 x 250":"500 x 500","Enter below");
  }
  for(int x:new int[]{-2,0,2}){
   var pos=new BlockPos(x,66,25);set(pos,DARK_OAK_WALL_SIGN,NORTH);
   button(pos.below(),NORTH);
  }
  sign(new BlockPos(0,67,25),NORTH,YELLOW,"NOTES","Use buttons","to write");
  sign(new BlockPos(-4,67,25),NORTH,LIGHT_BLUE,"Rest","Bed below");
  sign(new BlockPos(4,67,25),NORTH,LIGHT_BLUE,"Personal","Ender chest");
  sign(new BlockPos(-3,66,15),NORTH,LIME,"Safe room","--->");
  sign(new BlockPos(3,66,15),NORTH,LIME,"Safe room","<---");
 }
 void docks(int a){
  for(int i=0;i<2;i++){
   var p=dock(a,i);
   var look=OrbitMaps.dock(a);
   for(int y=-1;y<=1;y++)w.setBlock(p.offset(0,y,1),(look!=null?look[y==1?1:0]:y==1?SEA_LANTERN:DARK_PRISMARINE).defaultBlockState(),18);
   button(p,NORTH);
   sign(p.above(),NORTH,i==0?LIGHT_BLUE:ORANGE,"",i==0?"Return / hub":"Spawn bot",i==0?"/hub":"/spawnbot");
  }
 }
}

