package com.stellarclient.practice.dojo;
import java.util.*;
import static com.stellarclient.practice.dojo.MapCanvas.*;
import static com.stellarclient.practice.dojo.OrbitCourses.*;

/**
 * The two ice-boat races (OrbitCourses):
 *  - Sakura Circuit: a lap of blue ice through a Japanese garden, red and white kerbs and a clipped hedge either
 *    side, a vermilion torii over every gate, a koi pond with a five-tier pagoda on its island and a red bridge,
 *    cherry trees, stone lanterns, bamboo and a grandstand on the start straight.
 *  - Summit Descent: from a lodge near the top of a snowy mountain, packed ice spirals down round the peak in
 *    one-block steps (a boat drops a block fine) to the finish arch and a village at its foot. Spruce rails on the
 *    open side, the rock face on the other, flags at every gate, spruce forest on the lower slopes.
 */
final class RaceMaps {
 private RaceMaps(){}

 // ================================================================== Sakura Circuit

 static final int SAKURA_X=1024,G=64,GAP=46;
 static final int[][] SAKURA={{-60,50},{-74,10},{-66,-40},{-36,-68},{0,-60},{14,-32},{40,-24},{66,-48},{80,-10},{72,34},{42,62},{12,46},{-20,64}};
 static Track sakuraTrack(){return new Track(SAKURA,true,run->G);}
 static Course sakura(){
  return race("sakura","Sakura Circuit","Drive a lap of the garden on blue ice: through every torii in order, then back over the line.",
    SAKURA_X,90,1,sakuraTrack(),GAP,9,"cherry",RaceMaps::drawSakura);
 }
 static List<double[]> gates(Track tr,double gap){
  var out=new ArrayList<double[]>();
  int n=(int)Math.max(3,Math.round(tr.length/gap));
  for(int i=0;i<n;i++)out.add(tr.at(tr.length*i/n));
  if(!tr.closed)out.add(tr.s.get(tr.s.size()-1));
  return out;
 }
 static MapCanvas drawSakura(){
  var c=new MapCanvas(90,46,110);
  var tr=sakuraTrack();
  var cells=lay(tr,8);
  int R=90;
  // the island: grass on top, earth and stone below, tapering away under the edge
  for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
   int edge=Math.max(Math.abs(x),Math.abs(z));
   int depth=5+(R-edge)/4+(int)(noise(x/7.0,z/7.0,3)*5);
   for(int y=G-depth;y<G;y++)c.set(x,y,z,y>G-4?"dirt":hash(x,y,z)%7==0?"andesite":"stone");
   c.set(x,G,z,"grass_block");
  }
  // the pond with its island, inside the lap
  for(int x=-46;x<=10;x++)for(int z=-30;z<=30;z++){
   double e=Math.pow((x+18)/26.0,2)+Math.pow(z/20.0,2)+0.12*(noise(x/4.0,z/4.0,6)-0.5);
   double isl=Math.hypot(x+18,z);
   if(e<=1&&isl>7){
    c.set(x,G-2,z,e<0.5?"mud":"clay");c.set(x,G-1,z,"water");c.set(x,G,z,"water");
   }else if(e<=1.2&&isl>7){
    int k=hash(x,z,9)%4;c.set(x,G,z,k==0?"mossy_cobblestone":k==1?"andesite":"moss_block");
   }
  }
  for(int[] p:new int[][]{{-30,-8},{-8,10},{-36,12},{-4,-14},{-26,18}})c.set(p[0],G+1,p[1],"lily_pad");
  for(int x=-25;x<=-11;x++)for(int z=-7;z<=7;z++)if(Math.hypot(x+18,z)<=7){c.set(x,G,z,Math.hypot(x+18,z)>6?"stone_bricks":"moss_block");}
  pagoda(c,-18,0);
  // a red arched bridge from the east bank to the island
  for(int x=-11;x<=4;x++){
   int rise=(int)Math.round(2.2*Math.sin(Math.PI*(x+11)/15.0));
   for(int z=-1;z<=1;z++){c.set(x,G+rise,z,"mangrove_planks");c.set(x,G+rise-1,z,rise>0?"air":"mangrove_planks");}
   c.set(x,G+rise+1,-2,"mangrove_fence");c.set(x,G+rise+1,2,"mangrove_fence");
   c.set(x,G+rise,-2,"mangrove_planks");c.set(x,G+rise,2,"mangrove_planks");
  }
  c.set(-11,G+3,-2,"lantern[hanging=false]");c.set(4,G+3,2,"lantern[hanging=false]");
  // the track: blue ice, kerbs, a hedge
  for(var e:cells.entrySet()){
   int x=kx(e.getKey()),z=kz(e.getKey());
   if(!c.in(x,G,z))continue;
   double[] v=e.getValue();double d=v[0];
   if(d<=4.6){
    c.set(x,G,z,"blue_ice");c.set(x,G-1,z,"packed_ice");
    for(int y=G+1;y<=G+5;y++)c.set(x,y,z,"air");
   }else if(d<=5.6){
    c.set(x,G,z,"stone_bricks");
    c.set(x,G+1,z,Math.floorMod((int)(v[3]/2),2)==0?"red_concrete":"white_concrete");
    for(int y=G+2;y<=G+4;y++)c.set(x,y,z,"air");
   }else if(d<=6.8){
    c.set(x,G,z,"grass_block");
    c.set(x,G+1,z,hash(x,z,13)%5==0?"flowering_azalea_leaves[persistent=true]":"azalea_leaves[persistent=true]");
    for(int y=G+2;y<=G+4;y++)c.set(x,y,z,"air");
   }else if(d<=8&&c.is(x,G,z,"grass_block")){
    c.set(x,G,z,"gravel");
   }
  }
  // torii over every gate, the first one the start and finish
  var gs=gates(tr,GAP);
  for(int i=0;i<gs.size();i++)torii(c,gs.get(i),i==0);
  // grandstand on the outside of the start straight
  var s0=gs.get(0);
  stand(c,s0,-1);
  // cherry trees, stone lanterns, bamboo, petals: only on open ground away from the track
  var rnd=new Random(2207);
  for(int i=0;i<260;i++){
   int x=-84+rnd.nextInt(168),z=-84+rnd.nextInt(168);
   var near=nearest(cells,x,z);
   if(near<9.5||!c.is(x,G,z,"grass_block")||!c.air(x,G+1,z))continue;
   int k=i%9;
   if(k<3)cherry(c,x,z,5+rnd.nextInt(3));
   else if(k==3)toro(c,x,z);
   else if(k<6&&Math.max(Math.abs(x),Math.abs(z))>70){for(int j=0;j<5;j++){int bx=x+rnd.nextInt(3)-1,bz=z+rnd.nextInt(3)-1;if(c.is(bx,G,bz,"grass_block")&&c.air(bx,G+1,bz))bamboo(c,bx,bz,7+rnd.nextInt(6));}}
   else c.set(x,G+1,z,k==6?"pink_petals[flower_amount=4,facing=east]":k==7?"short_grass":"azalea");
  }
  // the island's edge: a stone wall with a tiled cap
  for(int a=-R;a<=R;a++)for(int[] q:new int[][]{{a,-R},{a,R},{-R,a},{R,a}}){
   c.set(q[0],G+1,q[1],"stone_bricks");c.set(q[0],G+2,q[1],Math.floorMod(a,6)==0?"stone_bricks":"stone_brick_wall");
   if(Math.floorMod(a,6)==0)c.set(q[0],G+3,q[1],"lantern[hanging=false]");
  }
  c.biome(-R,-R,R,R,"minecraft:cherry_grove");
  return c;
 }
 static double nearest(Map<Long,double[]> cells,int x,int z){
  var v=cells.get(((long)x<<32)|(z&0xffffffffL));
  return v==null?99:v[0];
 }
 /** A torii across the track at a gate: vermilion posts outside the hedges, a tie beam, a black top beam that turns up. */
 static void torii(MapCanvas c,double[] g,boolean start){
  double h=g[3],nx=-Math.sin(h),nz=Math.cos(h);
  for(int s:new int[]{-1,1}){
   int px=(int)Math.floor(g[0]+nx*s*8.2),pz=(int)Math.floor(g[1]+nz*s*8.2);
   for(int y=G+1;y<=G+8;y++)c.set(px,y,pz,"red_concrete");
   c.set(px,G+1,pz,"polished_blackstone");
  }
  for(double t=-9.5;t<=9.5;t+=0.35){
   int x=(int)Math.floor(g[0]+nx*t),z=(int)Math.floor(g[1]+nz*t);
   if(Math.abs(t)<=8.6)c.set(x,G+7,z,"red_concrete");
   c.set(x,G+9,z,"red_concrete");
   c.set(x,G+10,z,Math.abs(t)>8.8?"blackstone_slab[type=bottom]":"blackstone");
  }
  int mx=(int)Math.floor(g[0]),mz=(int)Math.floor(g[1]);
  c.set(mx,G+8,mz,"red_concrete");
  if(start){
   // the start line: a chequered band over the top beam and a lantern on each post
   for(double t=-8;t<=8;t+=0.35){
    int x=(int)Math.floor(g[0]+nx*t),z=(int)Math.floor(g[1]+nz*t);
    c.set(x,G+11,z,Math.floorMod((int)Math.floor(t),2)==0?"black_concrete":"white_concrete");
   }
   for(int s:new int[]{-1,1}){int px=(int)Math.floor(g[0]+nx*s*8.2),pz=(int)Math.floor(g[1]+nz*s*8.2);c.set(px,G+11,pz,"lantern[hanging=false]");}
  }
 }
 /** Rows of seats under a red and white roof, along the track on one side of a point. */
 static void stand(MapCanvas c,double[] g,int side){
  double h=g[3],tx=Math.cos(h),tz=Math.sin(h),nx=-Math.sin(h)*side,nz=Math.cos(h)*side;
  for(double a=-16;a<=16;a+=0.5)for(int row=0;row<5;row++){
   double off=10+row;
   int x=(int)Math.floor(g[0]+tx*a+nx*off),z=(int)Math.floor(g[1]+tz*a+nz*off);
   for(int y=G+1;y<=G+row;y++)c.set(x,y,z,"stone_bricks");
   c.set(x,G+1+row,z,"dark_oak_planks");
   if(row==4){for(int y=G+2+row;y<=G+8;y++)c.set(x,y,z,Math.abs(a)%8<0.5?"dark_oak_log[axis=y]":"air");c.set(x,G+9,z,Math.floorMod((int)Math.floor(a/2),2)==0?"red_wool":"white_wool");}
  }
  for(double a=-16;a<=16;a+=0.5)for(int row=0;row<4;row++){
   int x=(int)Math.floor(g[0]+tx*a+nx*(10+row)),z=(int)Math.floor(g[1]+tz*a+nz*(10+row));
   c.set(x,G+9,z,Math.floorMod((int)Math.floor(a/2),2)==0?"red_wool":"white_wool");
  }
 }
 static void toro(MapCanvas c,int x,int z){
  c.set(x,G+1,z,"stone_brick_wall");c.set(x,G+2,z,"stone_brick_wall");
  c.set(x,G+3,z,"lantern[hanging=false]");c.set(x,G+4,z,"stone_brick_slab[type=bottom]");
 }
 static void cherry(MapCanvas c,int x,int z,int h){ParkourMaps.cherry(c,x,G,z,h);}
 static void bamboo(MapCanvas c,int x,int z,int h){
  for(int i=1;i<=h;i++)c.set(x,G+i,z,"bamboo[age=1,leaves="+(i>=h-1?"large":i==h-2?"small":"none")+",stage=0]");
 }
 /** A five-tier pagoda on a stone plinth: white walls, dark posts, deepslate-tile eaves, a spire. */
 static void pagoda(MapCanvas c,int px,int pz){
  String post="stripped_dark_oak_log[axis=y]",tile="deepslate_tile";
  for(int x=px-5;x<=px+5;x++)for(int z=pz-5;z<=pz+5;z++)c.set(x,G+1,z,"polished_andesite");
  for(int t=0;t<5;t++){
   int s=4-t/2-(t==4?1:0),y0=G+1+t*5;
   c.fill(px-s,y0,pz-s,px+s,y0,pz+s,"dark_oak_planks");
   for(int y=y0+1;y<=y0+3;y++)for(int x=px-s;x<=px+s;x++)for(int z=pz-s;z<=pz+s;z++){
    boolean edge=Math.abs(x-px)==s||Math.abs(z-pz)==s;
    if(!edge)continue;
    boolean corner=Math.abs(x-px)==s&&Math.abs(z-pz)==s;
    boolean door=(x==px||z==pz)&&y<=y0+2;
    c.set(x,y,z,corner?post:door?"air":y==y0+1?"dark_oak_planks":"white_concrete");
   }
   c.set(px,y0+3,pz,"lantern[hanging=true]");
   int e=s+2;
   for(int x=px-e;x<=px+e;x++)for(int z=pz-e;z<=pz+e;z++){
    int d=Math.max(Math.abs(x-px),Math.abs(z-pz));
    if(d<=s)c.set(x,y0+4,z,"dark_oak_planks");
    else if(d<e)c.set(x,y0+4,z,tile+"s");
    else c.set(x,y0+4,z,tile+"_slab[type=bottom]");
   }
   for(int[] k:new int[][]{{-1,-1},{1,-1},{-1,1},{1,1}})c.set(px+k[0]*e,y0+5,pz+k[1]*e,tile+"_wall");
  }
  int top=G+1+25;
  c.fill(px-1,top,pz-1,px+1,top,pz+1,tile+"s");
  for(int y=top+1;y<=top+5;y++)c.set(px,y,pz,y==top+5?"lightning_rod":"polished_blackstone_wall");
 }

 // ================================================================== Summit Descent

 static final int SUMMIT_X=2048,TOP=128,BASE=66,TURNS_DEG=630;
 static int[][] spiral(){
  var pts=new ArrayList<int[]>();
  for(int a=0;a<=TURNS_DEG;a+=24){
   double t=a/(double)TURNS_DEG,th=Math.toRadians(a+200);
   double rho=24+58*t;
   pts.add(new int[]{(int)Math.round(Math.cos(th)*rho),(int)Math.round(Math.sin(th)*rho)});
  }
  return pts.toArray(new int[0][]);
 }
 static Track summitTrack(){
  var ctl=spiral();
  double len=0;for(int i=1;i<ctl.length;i++)len+=Math.hypot(ctl[i][0]-ctl[i-1][0],ctl[i][1]-ctl[i-1][1]);
  double step=len/(TOP-BASE);
  // a flat run at the top before the first drop
  return new Track(ctl,false,run->TOP-(int)Math.max(0,Math.floor((run-12)/step)));
 }
 static Course summit(){
  return race("summit","Summit Descent","Race down the mountain: packed ice spirals to the valley one drop at a time. Pass every flag gate.",
    SUMMIT_X,96,1,summitTrack(),44,9,"spruce",RaceMaps::drawSummit);
 }
 static double mountain(int x,int z){
  double rho=Math.hypot(x,z);
  double h=152-(rho-6)*1.15+(noise(x/9.0,z/9.0,17)-0.5)*7+(noise(x/3.0,z/3.0,18)-0.5)*2;
  if(rho>86)h-=(rho-86)*2.2;
  return Math.min(158,h);
 }
 /** Rock for cut faces and the fill under the track: streaky stone, andesite and tuff with snow caught on ledges. */
 static String cliff(int x,int y,int z){
  double n=noise((x+z)/5.0,y/2.5,64);
  int k=hash(x+311,y*17+z,z-97);
  if(n>0.8)return "snow_block";
  if(n>0.62)return k%3==0?"cobblestone":"andesite";
  if(n<0.2)return k%4==0?"mossy_cobblestone":"tuff";
  return k%9==0?"cobblestone":k%5==0?"andesite":"stone";
 }
 static MapCanvas drawSummit(){
  int R=96;
  var c=new MapCanvas(R,40,165);
  var tr=summitTrack();
  var cells=lay(tr,9);
  int[][] height=new int[2*R+1][2*R+1];
  for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
   double rho=Math.hypot(x,z);
   if(rho>R)continue;
   int h=(int)Math.round(mountain(x,z));
   int bottom=rho>78?(int)(44+(rho-78)*1.6):42;
   if(h<bottom)continue;
   height[x+R][z+R]=h;
   for(int y=bottom;y<=h;y++){
    String b=y<h-3?(hash(x,y,z)%8==0?"andesite":hash(x,z,y)%13==0?"diorite":"stone"):surface(x,h,z);
    c.set(x,y,z,b);
   }
  }
  // the track: the rock cut back above it, filled up under it; rails where the mountain falls away
  for(var e:cells.entrySet()){
   int x=kx(e.getKey()),z=kz(e.getKey());
   if(!c.in(x,60,z))continue;
   double[] v=e.getValue();double d=v[0];int y=(int)v[1];
   int h=height[x+R][z+R];
   if(d<=4.6){
    for(int yy=Math.min(h,y-1);yy<y;yy++)if(yy>=40)c.set(x,yy,z,yy<y-1?cliff(x,yy,z):"snow_block");
    c.set(x,y,z,"packed_ice");
    for(int yy=y+1;yy<=y+7;yy++)c.set(x,yy,z,"air");
    height[x+R][z+R]=-1;
   }else if(d<=5.6){
    for(int yy=Math.min(h,y);yy<=y;yy++)if(yy>=40)c.set(x,yy,z,yy==y?"stone_bricks":cliff(x,yy,z));
    if(h<=y+1){c.set(x,y+1,z,Math.floorMod((int)(v[3]/3),4)==0?"stripped_spruce_log[axis=y]":"spruce_fence");for(int yy=y+2;yy<=y+7;yy++)c.set(x,yy,z,"air");}
    else{c.set(x,y+1,z,cliff(x,y+1,z));for(int yy=y+2;yy<=Math.min(h,y+7);yy++)c.set(x,yy,z,yy>=h?"snow_block":cliff(x,yy,z));}
    height[x+R][z+R]=-1;
   }else if(h>y+7&&d<=7.5){
    // a stepped rock face on the mountain side
    for(int yy=y+8;yy<=h;yy++)c.set(x,yy,z,"air");
    c.set(x,y+7,z,"snow_block");
    height[x+R][z+R]=-1;
   }
  }
  // snow on the open slopes, spruce forest lower down, boulders
  var rnd=new Random(6303);
  for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
   int h=height[x+R][z+R];
   if(h<=0||!c.air(x,h+1,z))continue;
   if(h>70&&nearest(cells,x,z)>7)c.set(x,h+1,z,"snow[layers="+(1+hash(x,z,3)%2)+"]");
  }
  for(int i=0;i<520;i++){
   int x=-R+rnd.nextInt(2*R+1),z=-R+rnd.nextInt(2*R+1);
   int h=height[x+R][z+R];
   if(h<=0||h>112||nearest(cells,x,z)<8.5)continue;
   if(i%6==0)boulder(c,x,h,z);else spruce(c,x,h,z,6+rnd.nextInt(6));
  }
  var gs=gates(tr,44);
  for(int i=1;i<gs.size()-1;i++)flags(c,gs.get(i),i);
  lodge(c,gs.get(0));
  finish(c,gs.get(gs.size()-1));
  c.biome(-R,-R,R,R,"minecraft:grove");
  return c;
 }
 static String surface(int x,int h,int z){
  if(h>128)return noise(x/5.0,z/5.0,21)>0.7?"stone":"snow_block";
  if(h>96)return noise(x/6.0,z/6.0,22)>0.62?"andesite":"snow_block";
  return noise(x/7.0,z/7.0,23)>0.66?"coarse_dirt":"grass_block[snowy=true]";
 }
 static void spruce(MapCanvas c,int x,int h,int z,int tall){
  for(int i=1;i<=tall;i++)c.set(x,h+i,z,"spruce_log[axis=y]");
  for(int i=2;i<=tall+1;i++){
   int r=Math.max(0,(tall+1-i)/2-(i%2));
   for(int dx=-r;dx<=r;dx++)for(int dz=-r;dz<=r;dz++)if(Math.abs(dx)+Math.abs(dz)<=r+1&&(dx!=0||dz!=0))c.soft(x+dx,h+i,z+dz,"spruce_leaves[persistent=true]");
  }
  c.soft(x,h+tall+1,z,"spruce_leaves[persistent=true]");c.soft(x,h+tall+2,z,"snow[layers=2]");
 }
 static void boulder(MapCanvas c,int x,int h,int z){
  for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy=0;dy<=1;dy++)if(Math.abs(dx)+Math.abs(dz)+dy<=2)c.soft(x+dx,h+1+dy,z+dz,hash(dx,dz,dy)%2==0?"andesite":"cobblestone");
  c.soft(x,h+3,z,"snow[layers=1]");
 }
 /** Two flag poles either side of a gate. */
 static void flags(MapCanvas c,double[] g,int i){
  double h=g[3],nx=-Math.sin(h),nz=Math.cos(h);int y=(int)g[2];
  String wool=i%2==0?"red_wool":"blue_wool";
  for(int s:new int[]{-1,1}){
   int px=(int)Math.floor(g[0]+nx*s*6.6),pz=(int)Math.floor(g[1]+nz*s*6.6);
   for(int yy=y+1;yy<=y+5;yy++)c.set(px,yy,pz,"spruce_fence");
   c.set(px,y,pz,"stone_bricks");
   int fx=(int)Math.floor(g[0]+nx*s*7.6),fz=(int)Math.floor(g[1]+nz*s*7.6);
   c.set(fx,y+5,fz,wool);c.set(fx,y+4,fz,wool);
  }
 }
 /** The lodge by the start: a stone and spruce cabin with a steep roof, and the start arch over the track. */
 static void lodge(MapCanvas c,double[] g){
  double h=g[3],nx=-Math.sin(h),nz=Math.cos(h);int y=(int)g[2];
  // start arch
  for(int s:new int[]{-1,1}){int px=(int)Math.floor(g[0]+nx*s*6.6),pz=(int)Math.floor(g[1]+nz*s*6.6);for(int yy=y;yy<=y+7;yy++)c.set(px,yy,pz,"spruce_log[axis=y]");}
  for(double t=-6.6;t<=6.6;t+=0.35){int x=(int)Math.floor(g[0]+nx*t),z=(int)Math.floor(g[1]+nz*t);c.set(x,y+7,z,"spruce_planks");c.set(x,y+8,z,Math.floorMod((int)Math.floor(t),2)==0?"black_wool":"white_wool");}
  // the cabin, behind the start line where the track begins
  double bx=Math.cos(h),bz=Math.sin(h);
  int cx=(int)Math.round(g[0]-bx*16),cz=(int)Math.round(g[1]-bz*16);
  for(int x=cx-5;x<=cx+5;x++)for(int z=cz-4;z<=cz+4;z++){
   for(int yy=y-4;yy<=y;yy++)c.set(x,yy,z,"stone");
   c.set(x,y,z,"spruce_planks");
   for(int yy=y+1;yy<=y+12;yy++)c.set(x,yy,z,"air");
  }
  for(int x=cx-4;x<=cx+4;x++)for(int z=cz-3;z<=cz+3;z++)for(int yy=y+1;yy<=y+4;yy++){
   boolean edge=Math.abs(x-cx)==4||Math.abs(z-cz)==3;
   if(!edge)continue;
   boolean corner=Math.abs(x-cx)==4&&Math.abs(z-cz)==3;
   c.set(x,yy,z,corner?"stripped_spruce_log[axis=y]":yy==y+1?"cobblestone":(yy==y+2||yy==y+3)&&(x==cx||z==cz)?"glass_pane":"spruce_planks");
  }
  c.set(cx,y+1,cz+3,"air");c.set(cx,y+2,cz+3,"air");
  for(int k=0;k<=4;k++)for(int x=cx-5;x<=cx+5;x++){
   c.set(x,y+5+k,cz-4+k,stairs("spruce","south",false));c.set(x,y+5+k,cz+4-k,stairs("spruce","north",false));
   if(k==4)c.set(x,y+9,cz,"spruce_slab[type=bottom]");
   c.soft(x,y+6+k,cz-4+k,"snow[layers=1]");c.soft(x,y+6+k,cz+4-k,"snow[layers=1]");
  }
  for(int z=cz-3;z<=cz+3;z++)for(int k=0;k<4&&Math.abs(z-cz)<=3-k;k++){c.set(cx-4,y+5+k,z,"spruce_planks");c.set(cx+4,y+5+k,z,"spruce_planks");}
  c.fill(cx+3,y+1,cz-2,cx+3,y+8,cz-2,"cobblestone");c.set(cx+3,y+9,cz-2,"campfire[lit=true,signal_fire=false]");
  c.set(cx,y+3,cz,"lantern[hanging=true]");c.set(cx-2,y+1,cz-1,"barrel[facing=up]");
 }
 /** The finish: a chequered arch over the track, a stand of flags and cabins in the valley. */
 static void finish(MapCanvas c,double[] g){
  double h=g[3],nx=-Math.sin(h),nz=Math.cos(h);int y=(int)g[2];
  for(int s:new int[]{-1,1}){int px=(int)Math.floor(g[0]+nx*s*6.6),pz=(int)Math.floor(g[1]+nz*s*6.6);for(int yy=y;yy<=y+8;yy++)c.set(px,yy,pz,yy%2==0?"black_concrete":"white_concrete");}
  for(double t=-6.6;t<=6.6;t+=0.35){int x=(int)Math.floor(g[0]+nx*t),z=(int)Math.floor(g[1]+nz*t);
   c.set(x,y+8,z,Math.floorMod((int)Math.floor(t),2)==0?"black_concrete":"white_concrete");c.set(x,y+9,z,Math.floorMod((int)Math.floor(t),2)==0?"white_concrete":"black_concrete");}
  // past the finish: a run-out of snow and a village of cabins
  double tx=Math.cos(h),tz=Math.sin(h);
  for(double a=1;a<=14;a+=0.5)for(double t=-4.5;t<=4.5;t+=0.5){
   int x=(int)Math.floor(g[0]+tx*a+nx*t),z=(int)Math.floor(g[1]+tz*a+nz*t);
   if(!c.in(x,y,z))continue;
   for(int yy=y-3;yy<y;yy++)c.set(x,yy,z,"stone");
   c.set(x,y,z,"snow_block");for(int yy=y+1;yy<=y+5;yy++)c.set(x,yy,z,"air");
  }
  for(int k=0;k<3;k++){
   int bx=(int)Math.round(g[0]+tx*(10+k*7)+nx*(k%2==0?12:-12)),bz=(int)Math.round(g[1]+tz*(10+k*7)+nz*(k%2==0?12:-12));
   cabin(c,bx,y,bz,k);
  }
 }
 static void cabin(MapCanvas c,int x0,int y,int z0,int k){
  for(int x=x0-3;x<=x0+3;x++)for(int z=z0-3;z<=z0+3;z++){
   for(int yy=y-4;yy<=y;yy++)c.set(x,yy,z,yy==y?"spruce_planks":"stone");
   for(int yy=y+1;yy<=y+9;yy++)c.set(x,yy,z,"air");
  }
  for(int x=x0-2;x<=x0+2;x++)for(int z=z0-2;z<=z0+2;z++)for(int yy=y+1;yy<=y+3;yy++){
   boolean edge=Math.abs(x-x0)==2||Math.abs(z-z0)==2;if(!edge)continue;
   boolean corner=Math.abs(x-x0)==2&&Math.abs(z-z0)==2;
   c.set(x,yy,z,corner?"spruce_log[axis=y]":yy==y+2&&(x==x0||z==z0)?"glass_pane":"spruce_planks");
  }
  c.set(x0,y+1,z0+2,"air");c.set(x0,y+2,z0+2,"air");
  for(int s=0;s<=3;s++)for(int x=x0-3;x<=x0+3;x++){c.set(x,y+4+s,z0-3+s,stairs("dark_oak","south",false));c.set(x,y+4+s,z0+3-s,stairs("dark_oak","north",false));c.soft(x,y+5+s,z0-3+s,"snow[layers=1]");c.soft(x,y+5+s,z0+3-s,"snow[layers=1]");}
  for(int z=z0-2;z<=z0+2;z++)for(int s=0;s<3&&Math.abs(z-z0)<=2-s;s++){c.set(x0-2,y+4+s,z,"spruce_planks");c.set(x0+2,y+4+s,z,"spruce_planks");}
  c.set(x0,y+3,z0,"lantern[hanging=true]");
  c.set(x0+3,y+1,z0+3,"spruce_fence");c.set(x0+3,y+2,z0+3,"lantern[hanging=false]");
 }
}
