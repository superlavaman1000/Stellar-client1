package com.stellarclient.practice.dojo;
import static com.stellarclient.practice.dojo.MapCanvas.*;

/**
 * City: a compact downtown, 129 x 129. A paved square with a fountain in the middle (the two pads), streets in a
 * grid around it, a park to the north and south, a station with a clock tower to the east and west that you can
 * climb to the lookout, and in each corner four buildings round an alley: a brick shop, a warehouse, an apartment
 * block with a fire escape and an office tower, all with floors and stairs inside. Tall facades close the city in.
 * Drawn in the north-west quarter and mirrored both ways, so both pads face the same city; each quarter then gets
 * its own colours. Ground level is y 64.
 */
final class CityMap {
 private CityMap(){}
 static final int G=64;

 static MapCanvas draw(){
  var c=new MapCanvas(64,50,150);
  ground(c);
  plaza(c);
  park(c);
  station(c);
  corner(c);
  streets(c);
  perimeter(c);
  c.mirrorX();c.mirrorZ();
  colours(c);
  pads(c);
  c.biome(-64,-64,64,64,"minecraft:plains");
  return c;
 }

 // ------------------------------------------------------------------ ground and streets

 static void ground(MapCanvas c){
  c.fill(-64,50,-64,0,59,0,"stone");
  c.fill(-64,60,-64,0,G-1,0,"andesite");
  // Asphalt everywhere first; the cells and the square pave over it.
  c.fill(-64,G,-64,0,G,0,"gray_concrete");
 }
 /** Streets: |v| 13..19 (7 wide) and the outer ring 53..57. Dashed centre lines, zebra crossings, parked cars. */
 static void streets(MapCanvas c){
  for(int a=-57;a<=0;a++){
   boolean dash=Math.floorMod(a,6)<3;
   if(dash&&!(a>=-19&&a<=-13)&&a>-53){c.set(-16,G,a,"white_concrete");c.set(a,G,-16,"white_concrete");}
   if(dash&&a>-53&&!(a>=-19&&a<=-13)){c.set(-55,G,a,"yellow_concrete");c.set(a,G,-55,"yellow_concrete");}
  }
  for(int a=-19;a<=-13;a++)for(int b=-3;b<=0;b++)if(Math.floorMod(b,2)==0){c.set(b,G,a,"white_concrete");c.set(a,G,b,"white_concrete");}
  for(int a=-19;a<=-13;a++)for(int b=-30;b<=-24;b++)if(Math.floorMod(b,2)==0){c.set(a,G,b,"white_concrete");c.set(b,G,a,"white_concrete");}
  car(c,-18,-46,true,"red_concrete");
  car(c,-14,-36,true,"light_blue_concrete");
  car(c,-46,-18,false,"white_concrete");
  car(c,-56,-32,true,"black_concrete");
  car(c,-32,-56,false,"lime_concrete");
  car(c,-9,-56,false,"orange_concrete");
  bus(c,-44,-14);
  for(int[] p:new int[][]{{-21,-21},{-12,-21},{-21,-12},{-52,-21},{-21,-52},{-52,-52},{-52,-12},{-12,-52}})lamp(c,p[0],p[1]);
 }
 /** A small car, 2 x 4, two blocks tall: cover on the street. */
 static void car(MapCanvas c,int x,int z,boolean alongZ,String paint){
  int dx=alongZ?0:1,dz=alongZ?1:0,sx=alongZ?1:0,sz=alongZ?0:1;
  for(int i=0;i<4;i++)for(int j=0;j<2;j++){
   int px=x+dx*i+sx*j,pz=z+dz*i+sz*j;
   c.set(px,G+1,pz,i==0?"redstone_block":i==3?"quartz_block":paint);
   c.set(px,G+2,pz,(i==1||i==2)?"black_stained_glass":paint.replace("_concrete","_carpet"));
  }
 }
 /** A bus, 9 x 3 x 3, a door in the middle you can walk through. */
 static void bus(MapCanvas c,int x,int z){
  c.fill(x,G+1,z-1,x+8,G+1,z+1,"yellow_concrete");
  c.fill(x,G+2,z-1,x+8,G+2,z+1,"black_stained_glass");
  c.fill(x,G+3,z-1,x+8,G+3,z+1,"yellow_terracotta");
  c.fill(x+1,G+1,z,x+7,G+2,z,"air");
  c.set(x,G+1,z-1,"sea_lantern");c.set(x,G+1,z+1,"sea_lantern");
  c.fill(x+4,G+1,z+1,x+4,G+2,z+1,"air");c.fill(x+4,G+1,z-1,x+4,G+2,z-1,"air");
 }
 static void lamp(MapCanvas c,int x,int z){
  c.fill(x,G+1,z,x,G+3,z,"polished_blackstone_wall");
  c.set(x,G+4,z,"polished_blackstone_slab[type=bottom]");
  c.set(x,G+5,z,"lantern[hanging=false]");
 }

 // ------------------------------------------------------------------ the square

 static void plaza(MapCanvas c){
  for(int x=-12;x<=0;x++)for(int z=-12;z<=0;z++){
   int d=Math.max(-x,-z);
   String b=d==12?"stone_bricks":d%4==0?"polished_andesite":Math.floorMod(x+z,2)==0?"smooth_stone":"polished_andesite";
   if(d<=6)b=Math.floorMod(x+z,2)==0?"polished_diorite":"smooth_stone";
   c.set(x,G,z,b);
  }
  // fountain: a basin of water level with the ground, a rim of slabs, a column with a bowl
  for(int x=-5;x<=0;x++)for(int z=-5;z<=0;z++){
   int d=x*x+z*z;
   if(d<=19){c.set(x,G-1,z,"prismarine_bricks");c.set(x,G,z,"water");}
   else if(d<=26){c.set(x,G,z,"polished_andesite");c.set(x,G+1,z,"smooth_stone_slab[type=bottom]");}
  }
  c.fill(0,G,0,0,G+2,0,"chiseled_stone_bricks");
  c.set(0,G+3,0,"water_cauldron[level=3]");
  planter(c,-8,-8);
  bench(c,-8,-3,"east");bench(c,-3,-8,"south");
  lamp(c,-11,-5);lamp(c,-5,-11);
  // low walls: cover between the pads and the corners
  c.fill(-11,G+1,-2,-10,G+1,-2,"stone_brick_wall");
  c.fill(-2,G+1,-11,-2,G+1,-10,"stone_brick_wall");
 }
 static void planter(MapCanvas c,int x,int z){
  c.walls(x-2,G+1,z-2,x+2,G+1,z+2,"stone_brick_slab[type=bottom]");
  c.fill(x-1,G,z-1,x+1,G+1,z+1,"grass_block");
  c.set(x,G+1,z,"dirt");
  tree(c,x,G+2,z,"oak",5);
 }
 /** Three seats, the sitter facing face. */
 static void bench(MapCanvas c,int x,int z,String face){
  boolean alongZ=face.equals("east")||face.equals("west");
  for(int i=-1;i<=1;i++)c.set(x+(alongZ?0:i),G+1,z+(alongZ?i:0),stairs("spruce",opposite(face),false));
 }
 static void tree(MapCanvas c,int x,int y,int z,String wood,int h){
  for(int i=0;i<h;i++)c.set(x,y+i,z,log(wood+"_log",'y'));
  String leaves=wood+"_leaves[persistent=true]";
  for(int dy=-2;dy<=1;dy++){
   int rr=dy<=-1?2:1;
   for(int dx=-rr;dx<=rr;dx++)for(int dz=-rr;dz<=rr;dz++){
    if(Math.abs(dx)==rr&&Math.abs(dz)==rr&&(dy==-1||hash(x+dx,z+dz,dy+5)%3==0))continue;
    c.soft(x+dx,y+h-1+dy,z+dz,leaves);
   }
  }
  c.soft(x,y+h,z,leaves);
 }

 // ------------------------------------------------------------------ the park, north and south of the square

 static void park(MapCanvas c){
  c.fill(-12,G,-52,0,G,-20,"grass_block");
  c.fill(-12,G,-52,0,G,-52,"polished_andesite");c.fill(-12,G,-20,0,G,-20,"polished_andesite");c.fill(-12,G,-52,-12,G,-20,"polished_andesite");
  c.fill(-2,G,-51,0,G,-21,"gravel");
  c.fill(-11,G,-37,0,G,-35,"gravel");
  c.fill(-2,G-1,-51,0,G-1,-21,"stone");c.fill(-11,G-1,-37,0,G-1,-35,"stone");
  // gazebo in the middle: a round floor, four posts, a dark roof with a lantern
  for(int x=-5;x<=0;x++)for(int z=-41;z<=-31;z++){
   int dx=-x,dz=Math.abs(z+36);
   if(dx+dz<=6&&dx<=4&&dz<=4)c.set(x,G,z,"spruce_planks");
   if(dx+dz<=7&&dx<=5&&dz<=5)c.set(x,G+4,z,"dark_oak_planks");
   if(dx+dz<=5&&dx<=3&&dz<=3)c.set(x,G+5,z,"dark_oak_slab[type=bottom]");
  }
  for(int[] p:new int[][]{{-4,-38},{-4,-34},{-2,-40},{-2,-32}})c.fill(p[0],G+1,p[1],p[0],G+3,p[1],"stripped_spruce_log");
  c.set(0,G+5,-36,"dark_oak_planks");c.set(0,G+6,-36,"lantern[hanging=false]");
  c.set(0,G+3,-36,"lantern[hanging=true]");
  // hedges, beds of flowers, trees
  for(int z=-50;z<=-22;z++)if(z<-39||z>-33)c.set(-11,G+1,z,"oak_leaves[persistent=true]");
  for(int x=-10;x<=-4;x++){c.set(x,G+1,-51,"oak_leaves[persistent=true]");c.set(x,G+1,-21,"oak_leaves[persistent=true]");}
  tree(c,-7,G+1,-46,"birch",6);
  tree(c,-7,G+1,-26,"oak",5);
  tree(c,-9,G+1,-41,"oak",4);
  String[] flowers={"poppy","dandelion","azure_bluet","oxeye_daisy","cornflower","allium","red_tulip","white_tulip"};
  for(int x=-10;x<=-3;x++)for(int z=-50;z<=-22;z++){
   if(c.air(x,G+1,z)&&c.is(x,G,z,"grass_block")){
    int h=hash(x,z,7)%11;
    if(h<2)c.set(x,G+1,z,flowers[hash(x,z,9)%flowers.length]);
    else if(h<4)c.set(x,G+1,z,"short_grass");
   }
  }
  bench(c,-4,-45,"east");bench(c,-4,-27,"east");
  lamp(c,-3,-48);lamp(c,-3,-24);
 }

 // ------------------------------------------------------------------ the station, east and west of the square

 static void station(MapCanvas c){
  // cell x -52..-20, z -12..12; the building x -50..-22, z -10..10 (drawn to z 0 and mirrored)
  c.fill(-52,G,-12,-20,G,0,"smooth_stone");
  int x1=-50,x2=-22,z1=-10,top=G+20;
  String wall="smooth_sandstone",trim="cut_sandstone";
  c.fill(x1,G,z1,x2,G,0,"polished_andesite");
  for(int y=G+1;y<=top;y++){
   for(int x=x1;x<=x2;x++)c.set(x,y,z1,wall);
   for(int z=z1;z<=0;z++){c.set(x1,y,z,wall);c.set(x2,y,z,wall);}
  }
  for(int f=1;f<=4;f++){
   int y=G+5*f;
   c.fill(x1,y,z1,x2,y,0,f==4?"smooth_stone":"spruce_planks");
   for(int x=x1;x<=x2;x++)c.set(x,y,z1,trim);
   for(int z=z1;z<=0;z++){c.set(x1,y,z,trim);c.set(x2,y,z,trim);}
  }
  // the ground floor is an arcade: openings 3 wide between piers; windows above
  for(int x=x1+1;x<x2;x++){
   if(Math.floorMod(x-x1,4)==0)continue;
   for(int y=G+1;y<=G+3;y++)c.set(x,y,z1,"air");
   for(int f=1;f<=3;f++)for(int y=G+5*f+2;y<=G+5*f+3;y++)c.set(x,y,z1,"glass_pane");
  }
  for(int z=z1+1;z<=0;z++){
   if(Math.floorMod(z-z1,4)==0)continue;
   for(int y=G+1;y<=G+3;y++){c.set(x2,y,z,"air");c.set(x1,y,z,"air");}
   for(int f=1;f<=3;f++)for(int y=G+5*f+2;y<=G+5*f+3;y++){c.set(x2,y,z,"glass_pane");c.set(x1,y,z,"glass_pane");}
  }
  // piers of the hall, benches between them, lanterns from the ceiling, an information desk
  for(int x=x1+4;x<=x2-4;x+=6)for(int z:new int[]{-6})c.fill(x,G+1,z,x,G+4,z,trim);
  for(int x=x1+5;x<=x2-6;x+=6){
   for(int i=0;i<3;i++){c.set(x+1+i,G+1,-8,stairs("spruce","north",false));c.set(x+1+i,G+1,-4,stairs("spruce","south",false));}
  }
  for(int x=x1+3;x<=x2-3;x+=6)for(int z:new int[]{-3,-8})c.set(x,G+4,z,"lantern[hanging=true]");
  c.fill(-37,G+1,-1,-35,G+1,0,"polished_andesite");c.fill(-37,G+2,-1,-35,G+2,0,"smooth_quartz_slab[type=top]");
  c.set(-36,G+3,0,"potted_fern");c.set(-36,G+1,0,"sea_lantern");
  // the floors above: desks, shelves and plants
  for(int f=1;f<=3;f++){
   int y=G+5*f;
   for(int x=x1+8;x<=x2-8;x+=5){
    c.set(x,y+1,-7,"spruce_fence");c.set(x,y+2,-7,"spruce_pressure_plate");
    c.set(x+1,y+1,-7,stairs("spruce","east",false));
   }
   for(int x=x1+2;x<=x2-2;x+=4)c.set(x,y+1,z1+1,"bookshelf");
   c.set(x1+1,y+1,-4,"potted_fern");c.set(x2-1,y+1,-4,"potted_fern");
   c.set(-36,y+4,-5,"lantern[hanging=true]");c.set(-28,y+4,-5,"lantern[hanging=true]");c.set(-44,y+4,-5,"lantern[hanging=true]");
  }
  // a wide flight of stairs up each floor along the middle (z -1..1), east then west, the last to the roof
  for(int f=0;f<4;f++){
   int y=G+5*f;boolean east=f%2==0;
   for(int i=0;i<5;i++){
    int x=east?x1+3+i:x2-3-i;
    for(int z=-1;z<=0;z++){
     c.set(x,y+1+i,z,stairs("spruce",east?"east":"west",false));
     for(int k=y+2+i;k<y+5;k++)c.set(x,k,z,"air");
     if(i<4)c.set(x,y+5,z,"air");
    }
    if(f<3&&i<4)c.set(x,y+6,-2,"spruce_fence");
   }
  }
  // roof: a parapet, flag poles and the clock tower (x -39..-33) with a lookout at y 102
  for(int x=x1;x<=x2;x++)c.set(x,top+1,z1,"sandstone_wall");
  for(int z=z1;z<=0;z++){c.set(x1,top+1,z,"sandstone_wall");c.set(x2,top+1,z,"sandstone_wall");}
  for(int x:new int[]{-48,-24}){c.fill(x,top+1,-8,x,top+5,-8,"spruce_fence");c.set(x,top+6,-8,"light_blue_wool");c.set(x+1,top+6,-8,"white_wool");}
  int tx1=-39,tx2=-33,tz1=-3,deck=G+38;
  for(int y=top+1;y<deck;y++){
   for(int x=tx1;x<=tx2;x++)c.set(x,y,tz1,y%6==0?trim:wall);
   for(int z=tz1;z<=0;z++){c.set(tx1,y,z,y%6==0?trim:wall);c.set(tx2,y,z,y%6==0?trim:wall);}
  }
  c.fill(-37,top+1,tz1,-35,top+3,tz1,"air");
  for(int y=top+1;y<=deck;y++)c.set(-34,y,-1,"ladder[facing=west]");
  c.fill(tx1,deck,tz1,tx2,deck,0,"smooth_stone");
  c.set(-34,deck,-1,"air");
  // clock faces on the north, west and east
  for(int y=deck-6;y<=deck-4;y++)for(int k=-37;k<=-35;k++)c.set(k,y,tz1,"quartz_block");
  c.set(-36,deck-5,tz1,"black_concrete");c.set(-36,deck-4,tz1,"black_concrete");c.set(-35,deck-5,tz1,"black_concrete");
  for(int y=deck-6;y<=deck-4;y++)for(int z=-1;z<=0;z++){c.set(tx1,y,z,"quartz_block");c.set(tx2,y,z,"quartz_block");}
  c.set(tx1,deck-5,0,"black_concrete");c.set(tx2,deck-5,0,"black_concrete");c.set(tx1,deck-4,0,"black_concrete");c.set(tx2,deck-4,0,"black_concrete");
  // the lookout: corner pillars, a low wall, a copper pyramid
  for(int y=deck+1;y<=deck+3;y++){c.set(tx1,y,tz1,trim);c.set(tx2,y,tz1,trim);}
  for(int x=tx1+1;x<tx2;x++)c.set(x,deck+1,tz1,"sandstone_wall");
  for(int z=tz1+1;z<=0;z++){c.set(tx1,deck+1,z,"sandstone_wall");c.set(tx2,deck+1,z,"sandstone_wall");}
  for(int i=0;i<=3;i++){
   int y=deck+4+i;
   for(int x=tx1+i;x<=tx2-i;x++)c.set(x,y,tz1+i,stairs("waxed_cut_copper","south",false));
   for(int z=tz1+i;z<=0;z++){c.set(tx1+i,y,z,stairs("waxed_cut_copper","east",false));c.set(tx2-i,y,z,stairs("waxed_cut_copper","west",false));}
   for(int x=tx1+i+1;x<tx2-i;x++)for(int z=tz1+i+1;z<=0;z++)c.set(x,y,z,"waxed_cut_copper");
  }
  c.set(-36,deck+8,0,"lightning_rod");
  c.sign(-21,G+4,0,"birch_wall_sign[facing=east]","","STELLAR","STATION","");
 }

 // ------------------------------------------------------------------ the corner blocks

 static void corner(MapCanvas c){
  // cell -52..-20 both ways: a sidewalk round it, an alley cross at -37..-35
  c.fill(-52,G,-52,-20,G,-20,"polished_andesite");
  c.fill(-50,G,-50,-22,G,-22,"stone_bricks");
  c.fill(-37,G,-51,-35,G,-21,"cobblestone");c.fill(-51,G,-37,-21,G,-35,"cobblestone");
  // A: a brick shop by the square, three floors, a striped awning
  building(c,-34,-34,-22,-22,3,5,"bricks","stone_bricks","spruce_planks","glass_pane","east south");
  awning(c,-34,-22,-21,"red_wool","white_wool");
  // B: a warehouse, two tall floors, a wide door to the ring road
  building(c,-50,-34,-38,-22,2,6,"terracotta","polished_andesite","stone","glass_pane","south east");
  c.fill(-47,G+1,-22,-41,G+4,-22,"air");
  // C: apartments, six floors, a fire escape on the alley
  building(c,-34,-50,-22,-38,6,5,"light_gray_concrete","white_concrete","birch_planks","glass_pane","east west");
  fireEscape(c,-34,-49,-45,6);
  // D: an office tower, nine floors of glass
  building(c,-50,-50,-38,-38,9,5,"polished_andesite","smooth_stone","birch_planks","light_blue_stained_glass_pane","east south");
  // alley clutter
  for(int[] p:new int[][]{{-36,-24},{-36,-31},{-24,-36},{-45,-36},{-36,-41}})c.set(p[0],G+1,p[1],hash(p[0],p[1],3)%2==0?"barrel[facing=up]":"composter");
  c.set(-35,G+1,-28,"oak_planks");c.set(-35,G+2,-28,"barrel[facing=up]");c.set(-35,G+1,-29,"oak_planks");
  for(int[] p:new int[][]{{-28,-21},{-44,-21},{-21,-28},{-21,-44}}){c.set(p[0],G,p[1],"grass_block");tree(c,p[0],G+1,p[1],"oak",4);}
 }
 /** Walls with a band at each floor, windows, floors joined by a flight of stairs (the last onto the roof), a parapet. */
 static void building(MapCanvas c,int x1,int z1,int x2,int z2,int floors,int fh,String wall,String trim,String floor,String glass,String doors){
  int top=G+floors*fh;
  c.fill(x1,G,z1,x2,G,z2,floor);
  c.walls(x1,G+1,z1,x2,top,z2,wall);
  for(int y=G+1;y<=top;y++){c.set(x1,y,z1,trim);c.set(x2,y,z1,trim);c.set(x1,y,z2,trim);c.set(x2,y,z2,trim);}
  for(int f=1;f<=floors;f++){
   int y=G+f*fh;
   c.fill(x1+1,y,z1+1,x2-1,y,z2-1,f==floors?"smooth_stone":floor);
   c.walls(x1,y,z1,x2,y,z2,trim);
  }
  for(int f=0;f<floors;f++){
   int y=G+f*fh;
   for(int x=x1+1;x<x2;x++)if(Math.floorMod(x-x1,3)!=0)for(int k=y+2;k<=y+fh-2;k++){c.set(x,k,z1,glass);c.set(x,k,z2,glass);}
   for(int z=z1+1;z<z2;z++)if(Math.floorMod(z-z1,3)!=0)for(int k=y+2;k<=y+fh-2;k++){c.set(x1,k,z,glass);c.set(x2,k,z,glass);}
  }
  int mx=(x1+x2)/2,mz=(z1+z2)/2;
  for(String d:doors.split(" "))for(int i=-1;i<=1;i++)for(int y=G+1;y<=G+3;y++){
   switch(d){
    case "north"->c.set(mx+i,y,z1,"air");
    case "south"->c.set(mx+i,y,z2,"air");
    case "west"->c.set(x1,y,mz+i,"air");
    default->c.set(x2,y,mz+i,"air");
   }
  }
  for(int f=0;f<floors;f++){
   int y=G+f*fh;boolean north=f%2==0;
   int za=north?z1+1:z2-1,zb=north?z1+2:z2-2;
   for(int i=0;i<fh;i++){
    int x=x1+2+i;
    for(int z:new int[]{za,zb}){
     c.set(x,y+1+i,z,stairs("spruce","east",false));
     for(int k=y+2+i;k<y+fh;k++)c.set(x,k,z,"air");
     if(i<fh-1)c.set(x,y+fh,z,"air");
    }
    if(f<floors-1&&i<fh-1)c.set(x,y+fh+1,north?zb+1:zb-1,"spruce_fence");
   }
  }
  String parapet=trim.equals("stone_bricks")?"stone_brick_wall":trim.equals("white_concrete")?"diorite_wall":trim.equals("smooth_stone")?"stone_brick_wall":"andesite_wall";
  c.walls(x1,top+1,z1,x2,top+1,z2,parapet);
  c.fill(x2-3,top+1,z2-3,x2-2,top+2,z2-2,"smooth_stone");
  c.set(x2-3,top+3,z2-3,"iron_trapdoor[half=bottom]");
  c.fill(mx+2,top+1,z1+2,mx+2,top+2,z1+2,"bricks");c.set(mx+2,top+3,z1+2,"campfire[lit=true,signal_fire=false]");
  for(int f=1;f<floors;f++){
   int y=G+f*fh;
   c.set(x2-2,y+1,mz,"oak_fence");c.set(x2-2,y+2,mz,"oak_pressure_plate");
   c.set(x2-3,y+1,mz,stairs("oak","east",false));
   c.set(x1+1,y+1,z2-3,"bookshelf");c.set(x1+1,y+2,z2-3,"potted_fern");
   c.set(mx,y+fh-1,mz,"lantern[hanging=true]");
  }
  c.set(mx,G+fh-1,mz,"lantern[hanging=true]");
 }
 static void awning(MapCanvas c,int x1,int x2,int z,String a,String b){
  for(int x=x1;x<=x2;x++)c.set(x,G+4,z,Math.floorMod(x,2)==0?a:b);
  for(int x=x1;x<=x2;x+=6)c.fill(x,G+1,z,x,G+3,z,"spruce_fence");
 }
 /** Landings on each floor outside the west wall and a ladder from the street to the roof. */
 static void fireEscape(MapCanvas c,int x,int z1,int z2,int floors){
  for(int f=1;f<=floors;f++){
   int y=G+f*5;
   for(int z=z1;z<=z2;z++){c.set(x-1,y,z,"iron_trapdoor[half=top]");c.set(x-2,y+1,z,"iron_bars");}
   c.set(x-1,y+1,z1,"iron_bars");c.set(x-1,y+1,z2,"iron_bars");
   c.set(x,y+1,z1+3,"air");c.set(x,y+2,z1+3,"air");
  }
  for(int y=G+1;y<=G+floors*5+1;y++)c.set(x-1,y,z1+2,"ladder[facing=west]");
 }

 // ------------------------------------------------------------------ the city's edge

 static void perimeter(MapCanvas c){
  String[][] styles={{"bricks","stone_bricks","glass_pane"},{"smooth_sandstone","cut_sandstone","glass_pane"},{"light_gray_concrete","white_concrete","light_blue_stained_glass_pane"},
   {"terracotta","white_terracotta","glass_pane"},{"deepslate_bricks","polished_deepslate","yellow_stained_glass_pane"},{"polished_andesite","smooth_stone","cyan_stained_glass_pane"}};
  for(int side=0;side<2;side++)for(int s=-64;s<=0;s+=11){
   int seg=(s+64)/11;
   String[] st=styles[(seg*7+side*3)%styles.length];
   int h=14+hash(seg,side,5)%14;
   for(int a=s;a<=Math.min(s+10,0);a++){
    for(int d=58;d<=64;d++){
     int x=side==0?a:-d,z=side==0?-d:a;
     for(int y=G;y<=G+h;y++)c.set(x,y,z,d==58||d==64?st[0]:"stone");
     c.set(x,G+h+1,z,d==58||d==64?st[1]:"air");
    }
    int x=side==0?a:-58,z=side==0?-58:a,edge=a-s;
    for(int y=G+5;y<G+h-1;y++)if(Math.floorMod(y-G,4)!=0&&edge%3!=0)c.set(x,y,z,st[2]);
    for(int y=G+4;y<=G+h;y+=4)c.set(x,y,z,st[1]);
    if(edge>=2&&edge<=8)for(int y=G+1;y<=G+3;y++)c.set(x,y,z,y==G+3?st[1]:"glass");
    if(edge==5){c.set(x,G+1,z,"air");c.set(x,G+2,z,"air");}
    c.set(x,G+h,z,st[1]);
    if(edge==0||edge==10)for(int y=G+1;y<=G+h;y++)c.set(x,y,z,st[1]);
   }
  }
  // shallow shop doorways: one block deep, closed at the back
  for(int s=-64;s<=0;s+=11){c.set(s+5,G+1,-59,"spruce_planks");c.set(s+5,G+2,-59,"spruce_planks");c.set(-59,G+1,s+5,"spruce_planks");c.set(-59,G+2,s+5,"spruce_planks");}
  c.fill(-64,G,-64,-58,G+30,-58,"stone");
  c.fill(-58,G,-64,-58,G+30,-58,"polished_andesite");c.fill(-64,G,-58,-58,G+30,-58,"polished_andesite");
  c.fill(-64,G+31,-64,-58,G+31,-58,"smooth_stone_slab[type=bottom]");
 }

 // ------------------------------------------------------------------ after mirroring

 /** Each quarter gets its own colours. */
 static void colours(MapCanvas c){
  recolour(c,1,-1,"bricks","granite","brick_wall","granite_wall","terracotta","white_terracotta","light_gray_concrete","cyan_terracotta","red_wool","blue_wool");
  recolour(c,-1,1,"bricks","mud_bricks","brick_wall","mud_brick_wall","terracotta","orange_terracotta","light_gray_concrete","light_blue_terracotta","red_wool","green_wool");
  recolour(c,1,1,"bricks","tuff_bricks","brick_wall","tuff_brick_wall","terracotta","brown_terracotta","light_gray_concrete","white_terracotta","red_wool","yellow_wool");
 }
 /** Swaps blocks in one quarter (sx, sz the signs of x and z), inside the outer street. */
 static void recolour(MapCanvas c,int sx,int sz,String... pairs){
  int x1=sx<0?-57:1,x2=sx<0?-1:57,z1=sz<0?-57:1,z2=sz<0?-1:57;
  for(int i=0;i<pairs.length;i+=2)c.swap(x1,G,z1,x2,c.ymax,z2,pairs[i],pairs[i+1]);
 }
 /** The blue pad (yours, south) and the red pad (the bot's, north). */
 static void pads(MapCanvas c){
  for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
   c.set(x,G,10+z,x==0&&z==0?"light_blue_concrete":"blue_concrete");
   c.set(x,G,-10+z,x==0&&z==0?"pink_concrete":"red_concrete");
  }
 }
}
