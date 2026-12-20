package com.stellarclient.practice.dojo;
import static com.stellarclient.practice.dojo.MapCanvas.*;

/**
 * Desert Oasis: a walled oasis town in the dunes, 145 x 145. A turquoise pool in the middle with a footbridge
 * across it (the two pads sit on either shore), palms and reeds round the water, a covered market street to the
 * east and west, a fortified well-house to the east with a keep and a wall walk, a tall watchtower to the west
 * with a spiral stair to its balcony, sandstone houses on the edge of the dunes, and dunes rising north and
 * south to the town wall. Drawn for the north half and mirrored, so both pads have the same ground.
 * Ground level by the pool is y 64; dunes reach about 82, the watchtower 100.
 */
final class OasisMap {
 private OasisMap(){}
 static final int G=64,R=72;
 static final String[] CANVAS={"red_wool","white_wool","orange_wool","yellow_wool","cyan_wool","lime_wool","magenta_wool","blue_wool"};

 static MapCanvas draw(){
  var c=new MapCanvas(R,50,150);
  int[][] h=heights();
  terrain(c,h);
  pool(c);
  market(c);
  wellHouse(c,h);
  watchtower(c);
  houses(c,h);
  palms(c,h);
  plants(c,h);
  wall(c,h);
  slopes(c);
  c.mirrorZ();
  pads(c);
  c.biome(-R,-R,R,R,"minecraft:warm_ocean");
  return c;
 }

 static double smooth(double a,double b,double v){double t=Math.max(0,Math.min(1,(v-a)/(b-a)));return t*t*(3-2*t);}
 /** Ground height for every column of the north half (z <= 0), x -R..R. Symmetric in nothing but its own noise. */
 static int[][] heights(){
  double[][] f=new double[2*R+1][R+1];
  for(int x=-R;x<=R;x++)for(int zz=0;zz<=R;zz++){
   double X=Math.abs(x),Z=zz;
   double rr=Math.sqrt(X*X+Z*Z*1.6);
   double t=smooth(22,44,rr);
   double ripple=0.72+0.28*Math.sin(x*0.16+Z*0.05+noise(x/11.0,Z/11.0,1)*2.5);
   double amp=4+11*(0.65*noise(x/23.0,Z/17.0,2)+0.35*noise(x/9.0,Z/8.0,4));
   // the market street and the two buildings stay low: the dunes rise north (away from z 0)
   double axis=smooth(9,24,Z);
   double v=t*amp*ripple*(0.15+0.85*axis);
   // the ground rises to meet the town wall
   double edge=smooth(52,66,Math.max(X,Z));
   v=Math.max(v,7*edge+2*noise(x/6.0,Z/6.0,3)*edge);
   f[x+R][zz]=v;
  }
  // soften: two passes of a 5 x 5 average
  for(int pass=0;pass<2;pass++){
   double[][] g=new double[2*R+1][R+1];
   for(int x=-R;x<=R;x++)for(int z=0;z<=R;z++){
    double sum=0;int n=0;
    for(int dx=-2;dx<=2;dx++)for(int dz=-2;dz<=2;dz++){
     int a=x+dx,b=Math.abs(z+dz);
     if(a<-R||a>R||b>R)continue;
     sum+=f[a+R][b];n++;
    }
    g[x+R][z]=sum/n;
   }
   f=g;
  }
  int[][] h=new int[2*R+1][R+1];
  for(int x=-R;x<=R;x++)for(int z=0;z<=R;z++)h[x+R][z]=G+(int)Math.round(f[x+R][z]);
  return h;
 }
 static int height(int[][] h,int x,int z){return h[x+R][Math.min(R,Math.abs(z))];}

 static void terrain(MapCanvas c,int[][] h){
  for(int x=-R;x<=R;x++)for(int z=-R;z<=0;z++){
   int top=height(h,x,z);
   c.fill(x,50,z,x,56,z,"sandstone");
   c.fill(x,57,z,x,top-3,z,"sandstone");
   c.fill(x,Math.max(57,top-2),z,x,top,z,"sand");
   // the odd sandstone outcrop on the dunes
   if(top>G+5&&hash(x/3,z/3,11)%23==0)c.set(x,top,z,hash(x,z,4)%2==0?"sandstone":"smooth_sandstone");
  }
 }

 // ------------------------------------------------------------------ the pool and the bridge

 static void pool(MapCanvas c){
  // the paved square round the pool (where the pads are), then grass and reeds, then the water
  for(int x=-22;x<=22;x++)for(int z=-16;z<=0;z++){
   double e=(x/18.0)*(x/18.0)+(z/13.0)*(z/13.0);
   if(e<=1){
    c.set(x,G,z,Math.floorMod(x+z,2)==0?"smooth_sandstone":"cut_sandstone");
    if(e>0.86)c.set(x,G,z,"cut_sandstone");
   }
  }
  for(int x=-16;x<=16;x++)for(int z=-9;z<=0;z++){
   double e=(x/15.0)*(x/15.0)+(z/8.5)*(z/8.5);
   if(e<=1)c.set(x,G,z,"grass_block");
  }
  for(int x=-14;x<=14;x++)for(int z=-7;z<=0;z++){
   double e=(x/13.0)*(x/13.0)+(z/6.3)*(z/6.3);
   if(e<=1){
    int depth=e<0.35?3:e<0.75?2:1;
    c.fill(x,G-depth-1,z,x,G-depth-1,z,e<0.5?"clay":"sand");
    c.fill(x,G-depth,z,x,G,z,"water");
   }else if(e<=1.25&&c.is(x,G,z,"grass_block"))c.set(x,G,z,"sand");
  }
  // lily pads and reeds
  for(int[] p:new int[][]{{-9,-3},{-6,-5},{8,-4},{11,-2},{-12,-1},{4,-5}})c.set(p[0],G+1,p[1],"lily_pad");
  for(int x=-16;x<=16;x++)for(int z=-9;z<=0;z++){
   if(!c.is(x,G,z,"sand"))continue;
   boolean byWater=c.is(x+1,G,z,"water")||c.is(x-1,G,z,"water")||c.is(x,G,z+1,"water")||c.is(x,G,z-1,"water");
   if(byWater&&hash(x,z,21)%3==0&&Math.abs(x)>2){c.set(x,G+1,z,"sugar_cane");c.set(x,G+2,z,"sugar_cane");if(hash(x,z,22)%2==0)c.set(x,G+3,z,"sugar_cane");}
  }
  // the footbridge: steps at each end, a deck one block up, low walls, a lantern post at each corner
  for(int x=-1;x<=1;x++){
   for(int z=-6;z<=0;z++){c.set(x,G+1,z,"smooth_sandstone");}
   c.set(x,G+1,-7,stairs("smooth_sandstone","south",false));
   c.set(x,G,-7,"cut_sandstone");
  }
  for(int z=-6;z<=0;z++){c.set(-2,G+1,z,"cut_sandstone");c.set(2,G+1,z,"cut_sandstone");c.set(-2,G+2,z,"sandstone_wall");c.set(2,G+2,z,"sandstone_wall");}
  for(int x:new int[]{-2,2}){c.set(x,G+3,-6,"sandstone_wall");c.set(x,G+4,-6,"lantern[hanging=false]");}
  for(int x=-2;x<=2;x++)c.fill(x,G-3,0,x,G,0,"cut_sandstone");
  c.set(-1,G-1,0,"water");c.set(0,G-1,0,"water");c.set(1,G-1,0,"water");c.set(-1,G,0,"water");c.set(0,G,0,"water");c.set(1,G,0,"water");
 }

 // ------------------------------------------------------------------ the market street

 static void market(MapCanvas c){
  // paved street along z 0 from the square to each building, stalls on its north side (mirrored to the south)
  for(int s:new int[]{-1,1}){
   for(int a=18;a<=33;a++)for(int z=-4;z<=0;z++)c.set(s*a,G,z,Math.floorMod(a+z,3)==0?"cut_sandstone":"smooth_sandstone");
   int k=0;
   for(int a=20;a<=31;a+=4){
    stall(c,s*a-1,-9,s*a+1,-6,CANVAS[(k+(s>0?3:0))%CANVAS.length],CANVAS[(k+5)%CANVAS.length],k+(s>0?7:0));
    k++;
   }
  }
 }
 /** A market stall: four posts, a striped canvas roof, a counter with goods facing the street (south). */
 static void stall(MapCanvas c,int x1,int z1,int x2,int z2,String a,String b,int kind){
  for(int x=x1;x<=x2;x++)for(int z=z1;z<=z2;z++)c.set(x,G,z,"smooth_sandstone");
  for(int[] p:new int[][]{{x1,z1},{x2,z1},{x1,z2},{x2,z2}})c.fill(p[0],G+1,p[1],p[0],G+3,p[1],"stripped_jungle_log");
  for(int x=x1;x<=x2;x++)for(int z=z1;z<=z2+1;z++)c.set(x,z==z2+1?G+3:G+4,z,Math.floorMod(x,2)==0?a:b);
  // counter along the front
  for(int x=x1+1;x<x2;x++){c.set(x,G+1,z2,"spruce_slab[type=top]");}
  String[] goods={"melon","pumpkin","hay_block","barrel[facing=up]","decorated_pot","flower_pot","cake","bookshelf"};
  c.set(x1+1,G+2,z2,kind%3==0?"potted_cactus":kind%3==1?"potted_dead_bush":"potted_dandelion");
  c.set(x1+1,G+1,z1+1,goods[kind%goods.length]);
  c.set(x2-1,G+1,z1+1,goods[(kind+3)%goods.length]);
  c.set(x1+1,G+1,z1+2,goods[(kind+5)%goods.length].equals("cake")?"cake":"barrel[facing=up]");
  c.set(x2-1,G+1,z2-1,"spruce_trapdoor[half=bottom,facing=south]");
 }

 // ------------------------------------------------------------------ the fortified well-house (east)

 static void wellHouse(MapCanvas c,int[][] h){
  int x1=34,x2=52,z1=-9;   // to z 9 by the mirror
  for(int x=x1-1;x<=x2+1;x++)for(int z=z1-1;z<=0;z++){
   for(int y=G+1;y<=height(h,x,z)+1;y++)c.set(x,y,z,"air");
   c.fill(x,57,z,x,G,z,"sandstone");
   c.set(x,G,z,Math.floorMod(x*3+z,5)==0?"smooth_sandstone":"sandstone");
  }
  String wall="sandstone",trim="cut_sandstone";
  // curtain walls 6 high, a wall walk at G+5 behind crenellations
  for(int y=G+1;y<=G+5;y++){
   for(int x=x1;x<=x2;x++){c.set(x,y,z1,wall);}
   for(int z=z1;z<=0;z++){c.set(x1,y,z,wall);c.set(x2,y,z,wall);}
  }
  for(int x=x1;x<=x2;x++){c.set(x,G+5,z1+1,"smooth_sandstone");c.set(x,G+6,z1,x%2==0?"sandstone_wall":"air");}
  for(int z=z1;z<=0;z++){c.set(x1+1,G+5,z,"smooth_sandstone");c.set(x1,G+6,z,z%2==0?"sandstone_wall":"air");c.set(x2-1,G+5,z,"smooth_sandstone");c.set(x2,G+6,z,z%2==0?"sandstone_wall":"air");}
  // gates: west (towards the pool) on z 0, north in the middle
  for(int y=G+1;y<=G+3;y++){for(int z=-1;z<=0;z++)c.set(x1,y,z,"air");for(int x=42;x<=44;x++)c.set(x,y,z1,"air");}
  c.set(x1,G+4,-1,stairs("smooth_sandstone","north",true));c.set(x1,G+4,0,"cut_sandstone");
  c.set(42,G+4,z1,stairs("smooth_sandstone","east",true));c.set(44,G+4,z1,stairs("smooth_sandstone","west",true));c.set(43,G+4,z1,trim);
  // corner towers 4 x 4 up to G+9 with crenellations, a ladder inside each
  for(int[] t:new int[][]{{x1-1,z1-1},{x2-2,z1-1}}){
   int tx=t[0],tz=t[1];
   for(int y=G+1;y<=G+8;y++)c.walls(tx,y,tz,tx+3,y,tz+3,y==G+8?trim:wall);
   c.fill(tx+1,G+1,tz+1,tx+2,G+7,tz+2,"air");
   c.fill(tx,G+8,tz,tx+3,G+8,tz+3,"smooth_sandstone");
   for(int i=0;i<4;i++){c.set(tx+i,G+9,tz,i%3==0?trim:"sandstone_wall");c.set(tx+i,G+9,tz+3,i%3==0?trim:"sandstone_wall");c.set(tx,G+9,tz+i,i%3==0?trim:"sandstone_wall");c.set(tx+3,G+9,tz+i,i%3==0?trim:"sandstone_wall");}
   for(int y=G+1;y<=G+8;y++)c.set(tx+1,y,tz+2,"ladder[facing=north]");
   c.set(tx+1,G+8,tz+2,"ladder[facing=north]");
   // doors from the wall walk into the tower
   boolean west=tx<x1;
   c.set(west?tx+3:tx,G+6,tz+2,"air");c.set(west?tx+3:tx,G+7,tz+2,"air");
   c.set(tx+2,G+6,tz+3,"air");c.set(tx+2,G+7,tz+3,"air");
   c.set(tx+2,G+1,tz+3,"air");c.set(tx+2,G+2,tz+3,"air");
  }
  // stairs up to the wall walk inside the north wall
  for(int i=0;i<4;i++)c.set(37+i,G+1+i,z1+1,stairs("sandstone","east",false));
  // the well in the middle of the courtyard: a round rim, deep water, a little roof on four posts
  int wx=41,wz=0;
  for(int x=wx-2;x<=wx+2;x++)for(int z=-2;z<=0;z++){
   int d=(x-wx)*(x-wx)+z*z;
   if(d<=2){c.fill(x,G-6,z,x,G-1,z,"water");c.fill(x,G-7,z,x,G-7,z,"sandstone");}
   else if(d<=5){c.fill(x,G-6,z,x,G,z,"smooth_sandstone");c.set(x,G+1,z,"sandstone_wall");}
  }
  for(int x:new int[]{wx-2,wx+2}){c.fill(x,G+1,-2,x,G+3,-2,"stripped_jungle_log");}
  for(int x=wx-3;x<=wx+3;x++)for(int z=-3;z<=0;z++){
   int dx=Math.abs(x-wx),dz=-z;
   c.set(x,G+4,z,Math.max(dx,dz)==3?slab("jungle",false):"jungle_planks");
  }
  c.set(wx,G+5,0,slab("jungle",false));c.set(wx,G+3,0,"lantern[hanging=true]");
  // the keep against the east wall: two floors, stairs, a roof terrace at G+11
  int k1=45,k2=x2-1,kz=-6;
  for(int y=G+1;y<=G+10;y++){
   for(int x=k1;x<=k2;x++)c.set(x,y,kz,wall);
   for(int z=kz;z<=0;z++)c.set(k1,y,z,wall);
  }
  c.fill(k1+1,G+5,kz+1,k2,G+5,0,"jungle_planks");
  c.fill(k1,G+10,kz,k2,G+10,0,"smooth_sandstone");
  for(int x=k1;x<=k2;x++)c.set(x,G+11,kz,x%2==1?"sandstone_wall":trim);
  for(int z=kz;z<=0;z++)c.set(k1,G+11,z,z%2==0?"sandstone_wall":trim);
  for(int y=G+1;y<=G+3;y++){c.set(k1,y,-1,"air");c.set(k1,y,0,"air");}
  for(int y=G+6;y<=G+8;y++)for(int z=-4;z<=-2;z++)if(z!=-3)c.set(k1,y,z,"air");
  // inside the keep: stairs to the first floor along the north wall, a ladder to the terrace
  for(int i=0;i<4;i++){c.set(k1+1+i,G+1+i,kz+1,stairs("jungle","east",false));c.set(k1+1+i,G+5,kz+1,"air");}
  c.set(k1+5,G+5,kz+1,"air");c.set(k1+5,G+5,kz+2,"jungle_planks");
  for(int y=G+6;y<=G+10;y++)c.set(k2,y,-2,"ladder[facing=west]");
  c.set(k2,G+10,-2,"air");
  c.set(k1+2,G+6,-1,"barrel[facing=up]");
  c.set(k1+3,G+1,-1,"crafting_table");c.set(k1+1,G+6,-4,"lantern[hanging=false]");
  // awnings on the keep's terrace
  for(int x=k1+1;x<=k2-1;x++)c.set(x,G+13,-5,x%2==0?"red_wool":"white_wool");
  for(int[] p:new int[][]{{k1+1,-5},{k2-1,-5}})c.fill(p[0],G+11,p[1],p[0],G+12,p[1],"jungle_fence");
 }

 // ------------------------------------------------------------------ the watchtower (west)

 static void watchtower(MapCanvas c){
  int cx=-42,top=G+30;
  // clear the ground round it and pave a little forecourt
  for(int x=cx-7;x<=cx+7;x++)for(int z=-7;z<=0;z++){
   c.fill(x,G+1,z,x,G+20,z,"air");c.fill(x,57,z,x,G-1,z,"sandstone");
   c.set(x,G,z,Math.floorMod(x+z,2)==0?"smooth_sandstone":"cut_sandstone");
  }
  // a 7 x 7 shaft (x -45..-39, z -3..3), banded every 6
  for(int y=G+1;y<=top;y++){
   String w=(y-G)%6==0?"cut_sandstone":"smooth_sandstone";
   for(int x=cx-3;x<=cx+3;x++)c.set(x,y,-3,w);
   for(int z=-3;z<=0;z++){c.set(cx-3,y,z,w);c.set(cx+3,y,z,w);}
  }
  // buttresses at the base
  for(int x:new int[]{cx-4,cx+4})for(int y=G+1;y<=G+4;y++)c.set(x,y,-3,y==G+4?stairs("sandstone",x<cx?"east":"west",false):"sandstone");
  // the spiral stair: round the 5 x 5 inside, a solid 3 x 3 core
  c.fill(cx-1,G+1,-1,cx+1,top-1,0,"sandstone");
  int[][] ring=new int[16][];
  int n=0;
  for(int x=cx-2;x<=cx+2;x++)ring[n++]=new int[]{x,-2,1,0};
  for(int z=-1;z<=2;z++)ring[n++]=new int[]{cx+2,z,0,1};
  for(int x=cx+1;x>=cx-2;x--)ring[n++]=new int[]{x,2,-1,0};
  for(int z=1;z>=-1;z--)ring[n++]=new int[]{cx-2,z,0,-1};
  // the spiral is not symmetric: it is drawn on both halves and the mirror only copies z < 0, so z >= 0 steps are kept here
  for(int i=0;i<top-G-1;i++){
   int[] q=ring[i%16];
   String f=q[2]>0?"east":q[2]<0?"west":q[3]>0?"south":"north";
   if(q[1]<=0){
    c.set(q[0],G+1+i,q[1],stairs("smooth_sandstone",f,false));
    for(int k=1;k<=3;k++)if(G+1+i+k<top)c.set(q[0],G+1+i+k,q[1],"air");
   }
  }
  // doors on the east (to the pool) and north
  for(int y=G+1;y<=G+3;y++){c.set(cx+3,y,0,"air");c.set(cx,y,-3,"air");}
  c.set(cx+3,G+4,0,"chiseled_sandstone");c.set(cx,G+4,-3,"chiseled_sandstone");
  // arrow slits
  for(int y=G+8;y<top;y+=6){c.set(cx,y,-3,"air");c.set(cx,y+1,-3,"air");c.set(cx-3,y,0,"air");c.set(cx+3,y,0,"air");}
  // the balcony: a wider deck at top, a low wall, four pillars and a dome
  for(int x=cx-5;x<=cx+5;x++)for(int z=-5;z<=0;z++){
   int d=Math.max(Math.abs(x-cx),-z);
   c.set(x,top,z,d==5?"cut_sandstone":"smooth_sandstone");
   if(d==5)c.set(x,top+1,z,"sandstone_wall");
   if(d==4)c.set(x,top-1,z,stairs("smooth_sandstone",x-cx==-4&&z>-4?"east":x-cx==4&&z>-4?"west":"south",true));
  }
  c.set(cx-2,top,-2,"air");
  for(int[] p:new int[][]{{cx-3,-3},{cx+3,-3}}){c.fill(p[0],top+1,p[1],p[0],top+4,p[1],"cut_sandstone");}
  for(int x=cx-3;x<=cx+3;x++)for(int z=-3;z<=0;z++)c.set(x,top+5,z,"smooth_sandstone");
  for(int x=cx-2;x<=cx+2;x++)for(int z=-2;z<=0;z++)c.set(x,top+6,z,"smooth_sandstone");
  for(int x=cx-1;x<=cx+1;x++)for(int z=-1;z<=0;z++)c.set(x,top+7,z,"orange_terracotta");
  c.set(cx,top+8,0,"orange_terracotta");c.set(cx,top+9,0,"lightning_rod");
  for(int x=cx-3;x<=cx+3;x++)c.set(x,top+4,-3,x==cx-3||x==cx+3?"cut_sandstone":stairs("smooth_sandstone","south",true));
  for(int z=-2;z<=0;z++){c.set(cx-3,top+4,z,stairs("smooth_sandstone","east",true));c.set(cx+3,top+4,z,stairs("smooth_sandstone","west",true));}
  c.set(cx,top+4,0,"smooth_sandstone");
  c.set(cx,top+3,-1,"lantern[hanging=true]");
 }

 // ------------------------------------------------------------------ houses on the edge of the dunes

 static void houses(MapCanvas c,int[][] h){
  int[][] at={{-24,-30,7,6,2},{-8,-34,6,7,1},{10,-30,7,7,2},{24,-24,6,6,1},{-34,-20,6,6,1},{20,-40,6,6,1}};
  int k=0;
  for(int[] a:at)house(c,h,a[0],a[1],a[2],a[3],a[4],k++);
 }
 static void house(MapCanvas c,int[][] h,int x,int z,int w,int d,int floors,int k){
  // set on the lowest ground under it, dug in where the dune is higher
  int base=999;
  for(int i=0;i<w;i++)for(int j=0;j<d;j++)base=Math.min(base,height(h,x+i,z+j));
  int top=base+4*floors;
  for(int i=-1;i<=w;i++)for(int j=-1;j<=d;j++){
   c.fill(x+i,base+1,z+j,x+i,base+12,z+j,"air");
   c.fill(x+i,57,z+j,x+i,base,z+j,"sandstone");
   if(i>=0&&i<w&&j>=0&&j<d)c.set(x+i,base,z+j,"smooth_sandstone");
   else c.set(x+i,base,z+j,"sand");
  }
  String wall=k%3==0?"smooth_sandstone":k%3==1?"sandstone":"cut_sandstone";
  c.walls(x,base+1,z,x+w-1,top,z+d-1,wall);
  for(int f=1;f<=floors;f++)c.fill(x+1,base+4*f,z+1,x+w-2,base+4*f,z+d-2,f==floors?"smooth_sandstone":"jungle_planks");
  c.walls(x,top+1,z,x+w-1,top+1,z+d-1,"sandstone_wall");
  // door (south, towards the pool), windows with shutters
  int mx=x+w/2;
  c.set(mx,base+1,z+d-1,"air");c.set(mx,base+2,z+d-1,"air");c.set(mx,base+3,z+d-1,"chiseled_sandstone");
  for(int f=0;f<floors;f++){
   int y=base+4*f+2;
   c.set(x,y,z+d/2,"air");c.set(x+w-1,y,z+d/2,"air");
   c.set(x+1,y,z,"air");c.set(x+w-2,y,z,"air");
   if(f>0)c.set(mx,y,z+d-1,"air");
  }
  // a ladder to the roof inside the north-west corner, a canvas shade and pots on the roof
  for(int y=base+1;y<=top;y++)c.set(x+1,y,z+1,"ladder[facing=south]");
  for(int i=1;i<w-1;i++)c.set(x+i,top+3,z+d-2,i%2==0?CANVAS[k%CANVAS.length]:"white_wool");
  c.fill(x+1,top+1,z+d-2,x+1,top+2,z+d-2,"jungle_fence");c.fill(x+w-2,top+1,z+d-2,x+w-2,top+2,z+d-2,"jungle_fence");
  c.set(x+w-2,top+1,z+1,"decorated_pot");
  c.set(x+w-2,base+1,z+1,"barrel[facing=up]");c.set(x+w-3,base+1,z+1,"flower_pot");
 }

 // ------------------------------------------------------------------ palms, cacti, grass

 static void palms(MapCanvas c,int[][] h){
  int[][] at={{-13,-9,8},{-18,-5,9},{13,-9,9},{18,-4,8},{-7,-12,7},{7,-13,10},{-26,-12,8},{27,-11,7},{-3,-24,9},{16,-22,8},{-16,-21,10},{-48,-16,8},{48,-18,9},{-30,-44,7},{34,-48,9},{0,-48,8}};
  for(int[] p:at){
   int base=height(h,p[0],p[1]);
   if(!c.air(p[0],base+1,p[1]))continue;
   palm(c,p[0],base+1,p[1],p[2],hash(p[0],p[1],5)%4);
  }
 }
 static void palm(MapCanvas c,int x,int y,int z,int tall,int lean){
  int[] dir=STEP[lean];
  int px=x,pz=z;
  if(c.is(x,y-1,z,"sand")||c.is(x,y-1,z,"grass_block"))c.set(x,y-1,z,"grass_block");
  for(int i=0;i<tall;i++){
   if(i==tall/2||i==tall-2){px+=dir[0];pz+=dir[1];}
   c.set(px,y+i,pz,"jungle_log[axis=y]");
  }
  int ty=y+tall;
  String leaf="jungle_leaves[persistent=true]";
  c.set(px,ty,pz,leaf);c.set(px,ty-1,pz,"jungle_log[axis=y]");
  for(int[] s:new int[][]{{1,0},{-1,0},{0,1},{0,-1},{1,1},{-1,-1},{1,-1},{-1,1}}){
   boolean diag=s[0]!=0&&s[1]!=0;
   int len=diag?3:4;
   for(int i=1;i<=len;i++){
    int dy=i>=len-1?-1:0;
    c.soft(px+s[0]*i,ty+dy,pz+s[1]*i,leaf);
   }
  }
  c.soft(px+1,ty-1,pz,"cocoa[age=2,facing=west]");
  c.soft(px-1,ty-2,pz,"cocoa[age=2,facing=east]");
 }
 static void plants(MapCanvas c,int[][] h){
  for(int x=-R+4;x<=R-4;x++)for(int z=-R+4;z<=-2;z++){
   int top=height(h,x,z);
   if(!c.is(x,top,z,"sand")||!c.air(x,top+1,z))continue;
   int k=hash(x,z,31)%160;
   if(k==0&&top>G+2&&c.air(x+1,top+1,z)&&c.air(x-1,top+1,z)&&c.air(x,top+1,z+1)&&c.air(x,top+1,z-1)){
    int t=2+hash(x,z,32)%2;
    for(int i=1;i<=t;i++)c.set(x,top+i,z,"cactus");
   }else if(k<4)c.set(x,top+1,z,"dead_bush");
  }
  // grass and ferns round the water
  for(int x=-16;x<=16;x++)for(int z=-9;z<=0;z++){
   if(!c.is(x,G,z,"grass_block")||!c.air(x,G+1,z))continue;
   int k=hash(x,z,41)%9;
   if(k<3)c.set(x,G+1,z,"short_grass");else if(k==3)c.set(x,G+1,z,"fern");else if(k==4&&Math.abs(x)>3)c.set(x,G+1,z,hash(x,z,42)%2==0?"orange_tulip":"allium");
  }
 }

 /** Half steps of sandstone slab where open sand rises by one, so the dunes walk without jumping. */
 static void slopes(MapCanvas c){
  int[][] top=new int[2*R+1][R+1];
  for(int x=-R;x<=R;x++)for(int z=-R;z<=0;z++){
   int y=c.ymax;
   while(y>c.ymin&&c.air(x,y,z))y--;
   top[x+R][-z]=c.is(x,y,z,"sand")?y:-1;
  }
  for(int x=-R+1;x<R;x++)for(int z=-R+1;z<=0;z++){
   int y=top[x+R][-z];
   if(y<0)continue;
   boolean up=false;
   for(int[] s:STEP){
    int nx=x+s[0],nz=z+s[1];
    if(nz>0)continue;
    if(top[nx+R][-nz]==y+1)up=true;
   }
   if(up&&c.air(x,y+1,z)&&c.air(x,y+2,z))c.set(x,y+1,z,"sandstone_slab[type=bottom]");
  }
 }

 // ------------------------------------------------------------------ the town wall

 static void wall(MapCanvas c,int[][] h){
  for(int x=-R;x<=R;x++)for(int z=-R;z<=0;z++){
   int d=Math.max(Math.abs(x),-z);
   if(d<67)continue;
   int ground=Math.max(height(h,Math.max(-66,Math.min(66,x)),Math.max(-66,z)),G);
   int top=ground+8;
   if(d<=69){
    c.fill(x,57,z,x,top,z,d==67?"sandstone":"cut_sandstone");
    if(d==67){for(int y=ground+2;y<top;y+=3)c.set(x,y,z,"smooth_sandstone");c.set(x,top+1,z,Math.floorMod(x+z,2)==0?"sandstone_wall":"air");}
    if(d==69)c.set(x,top+1,z,Math.floorMod(x+z,2)==0?"cut_sandstone":"air");
   }else c.fill(x,50,z,x,G-2,z,"sandstone");
  }
  // towers on the corners and the middles, gates (closed) in the middle of each side
  for(int[] t:new int[][]{{-R+2,-R+2},{0,-R+2},{R-2,-R+2},{-R+2,-24},{R-2,-24}}){
   int ground=G+8;
   for(int x=t[0]-3;x<=t[0]+3;x++)for(int z=t[1]-3;z<=Math.min(0,t[1]+3);z++){
    if(Math.abs(x)>R||z<-R)continue;
    c.fill(x,57,z,x,ground+6,z,Math.max(Math.abs(x-t[0]),Math.abs(z-t[1]))==3?"cut_sandstone":"sandstone");
    if(Math.max(Math.abs(x-t[0]),Math.abs(z-t[1]))==3)c.set(x,ground+7,z,Math.floorMod(x+z,2)==0?"sandstone_wall":"air");
    else c.set(x,ground+6,z,"smooth_sandstone");
   }
  }
  // the north gate: a great door you can't open, under an arch
  for(int x=-2;x<=2;x++)for(int y=G+8;y<=G+11;y++)c.set(x,y,-67,"dark_oak_planks");
  for(int x=-2;x<=2;x++)c.set(x,G+12,-67,stairs("sandstone","south",true));
 }

 /** Mosaic pads: blue for you (south), red for the bot (north). */
 static void pads(MapCanvas c){
  for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
   c.set(x,G,10+z,x==0&&z==0?"light_blue_glazed_terracotta":"blue_terracotta");
   c.set(x,G,-10+z,x==0&&z==0?"red_glazed_terracotta":"red_terracotta");
  }
 }
}
