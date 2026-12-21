package com.stellarclient.practice.dojo;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static net.minecraft.ChatFormatting.*;

/**
 * The Orbit Concourse: the hub's big hall of stations, so nothing needs a command. An open-air plaza on its own
 * floating island (centre x 0, z -640, placed on empty ground the first time you go, like the fight maps) with a
 * fountain under an orbit sculpture, four avenues and four pavilions:
 *  - north, ARENAS: the four arenas, the three fight maps and the hall's bot lab;
 *  - east, DRILLS: every drill and the drill menu;
 *  - south, COURSES: the parkour courses and the ice races, with your best times;
 *  - west, KITS & TOOLS: the kit menu, kit gallery, supplies, restock, clear gear, builder, export and the guide,
 *    around the portal back to the Orbit Hall.
 * Each station is a button under a sign in its own lit bay (the sign works too). The Hall's PLAY wall has
 * Concourse signs (left of the map signs); the west pavilion has a portal back to the Hall.
 */
public final class OrbitConcourse {
 static final int CX=0,CZ=-640,R=60,VERSION=2;
 static final String NAME="concourse";
 /** The back wall of every pavilion, the bay spacing, the floor you stand on. */
 static final int BACK=52,FLOOR=65;
 static final String[] WINGS={"A R E N A S","D R I L L S","C O U R S E S","K I T S   &   T O O L S"};
 static final String[] COLORS={"light_blue","orange","lime","magenta"};
 /** A station: side (0 north .. 3 west), bay (0-9 left to right facing the wall), command (null: an info board). */
 record Station(int side,int bay,String cmd,String emblem,String... lines){}
 static final Station[] STATIONS={
  new Station(0,0,null,"bookshelf","ARENAS","Fight the bot","Pick one, then","the red pad"),
  new Station(0,1,"arena netherite","netherite_block","ARENA 01","Netherite","Protected","platform"),
  new Station(0,2,"arena mushroom","red_mushroom_block","ARENA 02","Mushroom","Dig down to","deepslate"),
  new Station(0,3,"arena sand","chiseled_sandstone","ARENA 03","Sand","Desert dunes",""),
  new Station(0,4,"arena forest","oak_log","ARENA 04","Forest","Trees for cover",""),
  new Station(0,5,"arena city","polished_andesite","MAP 05","City","Streets and","rooftops"),
  new Station(0,6,"arena oasis","cut_red_sandstone","MAP 06","Desert Oasis","Palms and a","well-house"),
  new Station(0,7,"arena dojo","cherry_planks","MAP 07","Dojo","Koi pond and","pagodas"),
  new Station(0,8,"botlab","target","BOT LAB","Bot settings","in the Hall",""),
  new Station(0,9,"orbitsettings","comparator","PRACTICE","Settings","Ping practice,","info text"),
  new Station(1,0,null,"bookshelf","DRILLS","Button: start","Sign: settings","/hub to leave"),
  new Station(1,1,"drill stunslam","orange_glazed_terracotta","DRILL","Stun Slam","Axe, then mace",""),
  new Station(1,2,"drill lungeswap","cyan_glazed_terracotta","DRILL","Lunge Swap","Spear lunge,","swap to finish"),
  new Station(1,3,"drill breachswap","purple_glazed_terracotta","DRILL","Breach Swap","Breach mace on","armour"),
  new Station(1,4,"drill elytramace","light_blue_glazed_terracotta","DRILL","Elytra Mace","Glide and smash",""),
  new Station(1,5,"drill clutch","lime_glazed_terracotta","DRILL","Clutch","Survive falls","and knockback"),
  new Station(1,6,"drill aim","red_glazed_terracotta","DRILL","Aim: Flick","Snap to targets",""),
  new Station(1,7,"drill aim tracking","magenta_glazed_terracotta","DRILL","Aim: Tracking","Follow a target",""),
  new Station(1,8,"drills","white_glazed_terracotta","ALL DRILLS","Drill menu","",""),
  new Station(1,9,"drills mace","yellow_glazed_terracotta","DRILL","Mace Mix","Every mace drill,","random each try"),
  new Station(2,0,null,"bookshelf","PARKOUR","A fall takes you","back to your","checkpoint"),
  new Station(2,1,"course starfall","amethyst_block","PARKOUR","Starfall","Crystal spiral",""),
  new Station(2,2,"course space","crying_obsidian","PARKOUR","Outer Space","Low gravity",""),
  new Station(2,3,"course rooftops","bricks","PARKOUR","Rooftops","City roofs",""),
  new Station(2,4,"course ancient","sculk_catalyst","PARKOUR","Ancient City","Deepslate climb",""),
  new Station(2,5,"parkour classic","purpur_block","PARKOUR","Starfall","Classic","36 jumps"),
  new Station(2,6,"ice","blue_ice","ICE RACE","Nova Circuit","Eight arches",""),
  new Station(2,7,"course sakura","cherry_leaves","ICE RACE","Sakura Circuit","Torii garden",""),
  new Station(2,8,"course summit","snow_block","ICE RACE","Summit Descent","Down a mountain",""),
  new Station(2,9,null,"bookshelf","ICE RACES","Hold forward","to drive. /retry","for a new boat"),
  new Station(3,0,"kits","bookshelf","KITS","Kit menu","Pick any kit",""),
  new Station(3,1,"kitroom","barrel","KITS","Kit gallery","Edit the chests","in the Hall"),
  new Station(3,2,"supplies","smithing_table","SUPPLIES","Supply room","Restocking","chests"),
  new Station(3,3,"restock","composter","SUPPLIES","Restock","Pick what","refills"),
  new Station(3,6,"clear","cauldron","GEAR","Clear gear","and effects",""),
  new Station(3,7,"builder on","crafting_table","CREATE","Builder mode","Creative; your","changes stay"),
  new Station(3,8,"exportmap","cartography_table","CREATE","Export map","A shareable ZIP",""),
  new Station(3,9,"orbit","lectern","HELP","Every command","in chat",""),
 };
 static int bayX(int bay){return -18+4*bay;}
 /** North-side local (x, z) turned to a side: a quarter turn clockwise (seen from above) per side. */
 static int[] rot(int x,int z,int k){for(int i=0;i<k;i++){int t=x;x=-z;z=t;}return new int[]{x,z};}
 static BlockPos at(int side,int x,int y,int z){int[] p=rot(x,z,side);return new BlockPos(CX+p[0],y,CZ+p[1]);}
 static BlockPos button(Station s){return at(s.side,bayX(s.bay),FLOOR+2,-BACK);}
 static BlockPos sign(Station s){return at(s.side,bayX(s.bay),FLOOR+3,-BACK);}
 /** The way a station faces (out of its wall, toward the plaza). */
 static Direction face(int side){return new Direction[]{Direction.SOUTH,Direction.WEST,Direction.NORTH,Direction.EAST}[side];}
 /** Where you arrive: before the Hall portal in the west pavilion, facing the plaza. */
 static final double[] ARRIVE={CX-48.5,FLOOR+1,CZ+.5,-90};

 final OrbitHub s;final Training t;
 OrbitConcourse(OrbitHub s){this.s=s;t=s.t;}
 static OrbitMaps.Site site(){
  return new OrbitMaps.Site(NAME,"the Concourse",VERSION,CX,CZ,ConcourseMap::draw,t->{if(t.orbit!=null)t.orbit.concourse.arrive();});
 }
 static boolean inside(net.minecraft.world.entity.Entity p){return Math.abs(p.getX()-CX)<=R+4&&Math.abs(p.getZ()-CZ)<=R+4;}

 /** /concourse: to the Concourse (placing it the first time). */
 void go(){
  t.travel(-1);
  if(OrbitMaps.ready(t,site()))arrive();
 }
 void arrive(){
  var p=t.p;if(p==null||!p.isAlive())return;
  t.w.getChunk(((int)ARRIVE[0])>>4,((int)ARRIVE[2])>>4);
  p.stopRiding();
  float yaw=(float)ARRIVE[3];
  p.teleportTo(t.w,ARRIVE[0],ARRIVE[1],ARRIVE[2],Set.of(),yaw,0,true);
  p.resetFallDistance();p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
  labels();
  OrbitSigns.concourse(t.w);
  s.tell("The Concourse   /   Arenas north, drills east, courses south, kits and tools west. Press a button or click its sign.");
 }
 /** Every station's sign, with your best time on the course boards. */
 void labels(){
  var best=OrbitCourses.best(s.dir);
  for(var st:STATIONS){
   String[] lines=st.lines.clone();
   if(st.cmd!=null&&st.cmd.startsWith("course ")){
    Integer b=best.get(st.cmd.substring(7));
    lines[3]=b==null?"no time yet":"best "+OrbitTrial.time(b);
   }else if("ice".equals(st.cmd)&&s.trial.best[1]>0)lines[3]="best "+OrbitTrial.time(s.trial.best[1]);
   else if("parkour classic".equals(st.cmd)&&s.trial.best[2]>0)lines[3]="best "+OrbitTrial.time(s.trial.best[2]);
   if(st.cmd!=null&&st.cmd.startsWith("drill ")&&!OrbitDrills.available(st.cmd.substring(6).split(" ")[0]))lines=new String[]{"DRILL",st.lines[1],"Needs Minecraft","1.21.11+"};
   write(sign(st),st.side,COLORS[st.side],lines);
  }
 }
 void write(BlockPos pos,int side,String color,String[] lines){
  var w=t.w;
  if(!(w.getBlockState(pos).getBlock() instanceof WallSignBlock))return;
  if(!(w.getBlockEntity(pos) instanceof SignBlockEntity sign))return;
  var list=new ArrayList<Component>();
  for(int i=0;i<4;i++)list.add(Component.literal(i<lines.length?lines[i]:""));
  com.stellarclient.compat.Signs.set(sign,com.stellarclient.compat.Signs.of(list,DyeColor.byName(color,DyeColor.WHITE),true),true);
  sign.setWaxed(true);sign.setChanged();
  w.sendBlockUpdated(pos,w.getBlockState(pos),w.getBlockState(pos),3);
 }
 /** OrbitHub.tick while you are in the Concourse: true when you are (stations, the portal, a fall). */
 boolean tick(ServerPlayer p){
  if(!inside(p))return false;
  p.setPortalCooldown(40); // the Hall portal is ours: never a trip to the Nether
  if(p.getY()<FLOOR-12){arrive();return true;}
  if(portal(p.blockPosition())){toHall();return true;}
  for(var st:STATIONS)if(st.cmd!=null&&t.pressed(button(st))){run(st);return true;}
  if(t.frames%40==0)p.sendSystemMessage(Component.literal("CONCOURSE").withStyle(LIGHT_PURPLE,BOLD)
    .append(Component.literal("    Arenas N    Drills E    Courses S    Kits W    Hall portal W").withStyle(AQUA).withStyle(v->v.withBold(false))),true);
  return true;
 }
 /** The west pavilion's portal back to the Hall. */
 static boolean portal(BlockPos b){
  for(int x=-1;x<=1;x++)for(int y=FLOOR+1;y<=FLOOR+5;y++)if(b.equals(at(3,x,y,-BACK)))return true;
  return false;
 }
 void toHall(){
  t.travel(-1);
  if(!s.g.legacy)s.warp(0,65,10,180);
 }
 void run(Station st){
  switch(st.cmd){
   case "clear"->{
    var p=t.p;
    t.select(0);for(int j=1;j<=5;j++)p.removeTag("orbit.custom."+j);
    p.getInventory().clearContent();t.clean();p.inventoryMenu.broadcastFullState();s.tell("Gear and effects cleared.");
   }
   case "botlab"->{t.travel(-1);if(!s.g.legacy)s.warp(-9,65,9,0);s.tell("The bot lab: click a sign on the wall to change a setting.");}
   default->t.server.getCommands().performPrefixedCommand(t.p.createCommandSourceStack(),st.cmd);
  }
 }
 /** RoomHook: a click on a station's sign runs it. */
 public static boolean click(ServerPlayer p,BlockPos pos){
  if(!inside(p))return false;
  var h=OrbitHub.get(p.level().getServer());
  if(h==null||h.t.p!=p)return false;
  for(var st:STATIONS)if(st.cmd!=null&&(pos.equals(sign(st))||pos.equals(button(st)))){
   // a drill's sign opens its settings (the button starts it), as in the drill menu
   if(pos.equals(sign(st))&&st.cmd.startsWith("drill ")&&!st.cmd.equals("drill settings"))h.t.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),st.cmd+" settings");
   else h.concourse.run(st);
   return true;
  }
  return false;
 }

 // ------------------------------------------------------------------ the Hall's side

 /** Signs on the Hall's PLAY wall (z 12, y 68, x 0 to -3, left of the map signs): where the Concourse is. */
 static final String[][] HALL_SIGNS={{"","CONCOURSE","every station","click to go"},{"","Drills","the drill menu",""},{"","Starfall","parkour",""},{"","Courses","parkour + ice","in the Concourse"}};
 static void hall(OrbitHub s){
  if(s.g.legacy)return;
  var w=s.t.w;
  for(int i=0;i<HALL_SIGNS.length;i++){
   var q=new BlockPos(-i,68,12);
   if(!(w.getBlockState(q).getBlock() instanceof WallSignBlock)){
    if(!w.getBlockState(q).isAir()||w.getBlockState(q.south()).isAir())continue;
    w.setBlock(q,Blocks.WARPED_WALL_SIGN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH),3);
   }
   if(!(w.getBlockEntity(q) instanceof SignBlockEntity sign))continue;
   var list=new ArrayList<Component>();
   for(String l:HALL_SIGNS[i])list.add(Component.literal(l));
   com.stellarclient.compat.Signs.set(sign,com.stellarclient.compat.Signs.of(list,i==0?DyeColor.MAGENTA:DyeColor.LIME,true),true);
   sign.setWaxed(true);sign.setChanged();
   w.sendBlockUpdated(q,w.getBlockState(q),w.getBlockState(q),3);
  }
 }
 /** RoomHook: the Hall's Concourse signs. */
 public static boolean hallClick(ServerPlayer p,BlockPos pos){
  if(pos.getZ()!=12||pos.getY()!=68||pos.getX()>0||pos.getX()< -3)return false;
  var h=OrbitHub.get(p.level().getServer());
  if(h==null||h.t.p!=p||h.g.legacy)return false;
  if(!(p.level().getBlockState(pos).getBlock() instanceof WallSignBlock))return false;
  switch(-pos.getX()){
   case 0,3->h.concourse.go();
   case 1->h.drills.command("menu");
   default->h.t.server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"parkour");
  }
  return true;
 }
}
