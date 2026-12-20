package com.stellarclient.practice.dojo;
import static com.stellarclient.practice.dojo.MapCanvas.*;

/**
 * Dojo: a walled training dojo, 121 x 121. In the middle the hall: dark timber posts, white shoji panels, a tatami
 * floor (the two pads are mats at either end), wide doors on every side, a two-tier tiled roof with turned-up
 * eaves. North and south of it a garden with a koi pond, a red arched bridge, cherry trees, stone lanterns and a
 * torii on the path to the gate. East and west a four-tier pagoda you can climb inside. In the corners a training
 * yard with straw targets and a small tea house. A plastered wall with a tiled cap closes it in, with bamboo and
 * cherry trees beyond. Drawn in the north-west quarter and mirrored both ways. The hall floor is y 64, the
 * garden y 63.
 */
final class DojoMap {
 private DojoMap(){}
 static final int G=64,Y=63,R=60;
 static final String POST="stripped_dark_oak_log[axis=y]",TILE="deepslate_tile",LEAF="cherry_leaves[persistent=true]";

 static MapCanvas draw(){
  var c=new MapCanvas(R,50,150);
  ground(c);
  hall(c);
  garden(c);
  pagoda(c,-38,0);
  yard(c);
  wall(c);
  c.mirrorX();c.mirrorZ();
  pads(c);
  c.biome(-R,-R,R,R,"minecraft:cherry_grove");
  return c;
 }

 static void ground(MapCanvas c){
  c.fill(-R,50,-R,0,58,0,"stone");
  c.fill(-R,59,-R,0,Y-1,0,"dirt");
  c.fill(-R,Y,-R,0,Y,0,"grass_block");
  // paths: the axis to the gates and to the pagodas, stepping stones
  c.fill(-2,Y,-54,0,Y,-18,"stone_bricks");
  c.fill(-54,Y,-2,-21,Y,0,"stone_bricks");
  for(int a=-54;a<=-18;a++){c.set(-3,Y,a,"mossy_stone_bricks");c.set(a,Y,-3,"mossy_stone_bricks");}
  for(int a=-54;a<=-18;a+=3){c.set(-2,Y,a,"chiseled_stone_bricks");c.set(a,Y,-2,"chiseled_stone_bricks");}
 }

 // ------------------------------------------------------------------ the hall

 static void hall(MapCanvas c){
  int hx=18,hz=15;
  // stone footing and the veranda round it
  c.fill(-hx-2,Y-1,-hz-2,0,Y,0,"cobblestone");
  c.fill(-hx-2,G,-hz-2,0,G,0,"spruce_planks");
  for(int a=-hx-2;a<=0;a++){c.set(a,G,-hz-2,log("stripped_spruce_log",'x'));}
  for(int a=-hz-2;a<=0;a++){c.set(-hx-2,G,a,log("stripped_spruce_log",'z'));}
  // tatami inside: 2 x 4 mats, turning every 4 x 4, two weaves of bamboo
  for(int x=-hx+1;x<=0;x++)for(int z=-hz+1;z<=0;z++){
   int bx=Math.floorDiv(x,4),bz=Math.floorDiv(z,4);
   boolean turn=Math.floorMod(bx+bz,2)==0;
   int half=turn?Math.floorMod(x,4)/2:Math.floorMod(z,4)/2;
   c.set(x,G,z,(half+bx+bz)%2==0?"bamboo_mosaic":"bamboo_planks");
  }
  // walls: posts every 4, a dark plinth, white panels, a beam on top
  for(int y=G+1;y<=G+6;y++){
   for(int x=-hx;x<=0;x++)wallBlock(c,x,y,-hz,Math.floorMod(x+hx,4)==0,'x');
   for(int z=-hz;z<=0;z++)wallBlock(c,-hx,y,z,Math.floorMod(z+hz,4)==0,'z');
  }
  // doors: the middle three bays on every side are open (sliding panels pushed aside)
  for(int y=G+1;y<=G+5;y++){
   for(int x=-6;x<=0;x++)if(Math.floorMod(x+hx,4)!=0||x==0)c.set(x,y,-hz,"air");
   for(int z=-6;z<=0;z++)if(Math.floorMod(z+hz,4)!=0||z==0)c.set(-hx,y,z,"air");
  }
  for(int x=-6;x<=0;x++)if(Math.floorMod(x+hx,4)==0)for(int y=G+1;y<=G+5;y++)c.set(x,y,-hz,POST);
  for(int z=-6;z<=0;z++)if(Math.floorMod(z+hz,4)==0)for(int y=G+1;y<=G+5;y++)c.set(-hx,y,z,POST);
  // steps down to the garden at the doors
  for(int x=-6;x<=0;x++)c.set(x,G,-hz-2,stairs("spruce","south",false));
  for(int z=-6;z<=0;z++)c.set(-hx-2,G,z,stairs("spruce","east",false));
  // inside: two rows of pillars (cover), lanterns from the beams, a shelf of scrolls, straw targets
  for(int x:new int[]{-12,-6})for(int z:new int[]{-6})c.fill(x,G+1,z,x,G+6,z,POST);
  c.fill(-hx+1,G+7,-hz+1,0,G+7,0,"dark_oak_planks");
  for(int x=-hx+1;x<=0;x+=4)c.fill(x,G+7,-hz+1,x,G+7,0,log("stripped_dark_oak_log",'z'));
  for(int[] p:new int[][]{{-12,-11},{-6,-11},{-12,-2},{-3,-6}})c.set(p[0],G+6,p[1],"lantern[hanging=true]");
  for(int z=-12;z<=-8;z+=2){c.set(-hx+1,G+1,z,"oak_fence");c.set(-hx+1,G+2,z,"hay_block");c.set(-hx+1,G+3,z,"target");}
  c.fill(-4,G+3,-hz+1,0,G+3,-hz+1,"dark_oak_slab[type=top]");
  c.set(-2,G+4,-hz+1,"potted_bamboo");c.set(0,G+4,-hz+1,"candle[candles=3,lit=true]");
  c.set(-8,G+5,-hz+1,"red_wall_banner[facing=south]");c.set(-14,G+5,-hz+1,"white_wall_banner[facing=south]");
  // the roof: a deep first tier over the veranda, a clerestory, a second tier, a ridge with ornaments
  roof(c,-hx-4,-hz-4,G+7,6);
  for(int y=G+12;y<=G+14;y++){
   for(int x=-hx+5;x<=0;x++)wallBlock(c,x,y,-hz+5,Math.floorMod(x+hx,4)==1,'x');
   for(int z=-hz+5;z<=0;z++)wallBlock(c,-hx+5,y,z,Math.floorMod(z+hz,4)==1,'z');
  }
  c.fill(-hx+6,G+12,-hz+6,0,G+12,0,"dark_oak_planks");
  roof(c,-hx+3,-hz+3,G+15,20);
 }
 static void wallBlock(MapCanvas c,int x,int y,int z,boolean post,char axis){
  if(post){c.set(x,y,z,POST);return;}
  int k=(y-G)%6;
  c.set(x,y,z,k==1?"dark_oak_planks":k==0?log("stripped_dark_oak_log",axis):k==4?"birch_planks":"white_concrete");
 }
 /**
  * A hipped roof of deepslate tiles over the box from (x1,z1) to the centre lines, rising one block per step in,
  * starting at y, for steps rings; the corners of the eaves turn up and a ridge of slabs closes it.
  */
 static void roof(MapCanvas c,int x1,int z1,int y,int steps){
  int s=0;
  for(;s<steps;s++){
   int ax=x1+s,az=z1+s,yy=y+s;
   if(az>=0||ax>=0)break;
   for(int x=ax;x<=0;x++)c.set(x,yy,az,stairs(TILE,"south",false));
   for(int z=az;z<=0;z++)c.set(ax,yy,z,stairs(TILE,"east",false));
   if(s==0){
    for(int x=ax+1;x<=0;x++)c.set(x,yy-1,az,stairs(TILE,"north",true));
    for(int z=az+1;z<=0;z++)c.set(ax,yy-1,z,stairs(TILE,"west",true));
   }
  }
  int ax=x1+s,az=z1+s,top=y+s-1;
  if(az>=0){
   // closed: a ridge along the middle, capped with slabs, walls at its ends
   c.fill(ax,top,0,0,top,0,TILE+"s");
   c.fill(ax-1,top+1,0,0,top+1,0,"polished_blackstone_slab[type=bottom]");
   c.set(ax-1,top+1,0,"polished_blackstone_wall");c.set(ax-1,top+2,0,"polished_blackstone_wall");
  }else c.fill(ax,top,az,0,top,0,TILE+"s");
  // the eave's corner turns up
  c.set(x1,y+1,z1,stairs(TILE,"south",false));
  c.set(x1-1,y,z1-1,TILE+"_slab[type=top]");
  c.set(x1-1,y+1,z1-1,stairs(TILE,"south",false));
 }

 // ------------------------------------------------------------------ the gardens, north and south

 static void garden(MapCanvas c){
  // koi pond (x -14..14, z -41..-27) with a ragged stone edge, lilies, a red arched bridge on the path
  for(int x=-16;x<=0;x++)for(int z=-43;z<=-25;z++){
   double e=(x/13.0)*(x/13.0)+((z+34)/6.5)*((z+34)/6.5);
   e+=0.18*(noise(x/3.0,z/3.0,6)-0.5);
   if(e<=1){
    int depth=e<0.5?2:1;
    c.fill(x,Y-depth-1,z,x,Y-depth-1,z,e<0.6?"mud":"clay");
    c.fill(x,Y-depth,z,x,Y,z,"water");
   }else if(e<=1.35){
    int k=hash(x,z,13)%5;
    c.set(x,Y,z,k==0?"mossy_cobblestone":k==1?"andesite":k==2?"stone":"moss_block");
    if(hash(x,z,14)%9==0)c.set(x,Y+1,z,k<2?"mossy_cobblestone_slab[type=bottom]":"moss_carpet");
   }
  }
  for(int[] p:new int[][]{{-9,-36},{-6,-31},{-11,-33},{-4,-38},{-8,-29}})c.set(p[0],Y+1,p[1],"lily_pad");
  // the bridge: steps up from each bank, a raised arch in the middle, a red railing with lanterns
  for(int x=-2;x<=0;x++)for(int z=-42;z<=-34;z++){
   int d=-34-z;
   if(d==8)c.set(x,Y+1,z,stairs("mangrove","south",false));
   else if(d>=6)c.set(x,Y+1,z,"mangrove_planks");
   else if(d==5){c.set(x,Y+1,z,"mangrove_planks");c.set(x,Y+2,z,stairs("mangrove","south",false));}
   else{c.set(x,Y+2,z,"mangrove_planks");c.set(x,Y+1,z,"air");}
  }
  for(int z=-41;z<=-34;z++){int d=-34-z;c.set(-3,d>=6?Y+2:Y+3,z,"mangrove_fence");if(d==5)c.set(-3,Y+2,z,"mangrove_planks");if(d>=6)c.set(-3,Y+1,z,"mangrove_planks");}
  c.set(-3,Y+3,-41,"mangrove_fence");c.set(-3,Y+4,-41,"lantern[hanging=false]");
  // torii on the path near the gate: red posts and tie beam, a black top beam with turned-up ends
  int tz=-48;
  c.fill(-4,Y+1,tz,-4,Y+6,tz,"red_concrete");
  c.fill(-5,Y+4,tz,0,Y+4,tz,"red_concrete");
  c.set(0,Y+5,tz,"red_concrete");
  c.fill(-5,Y+6,tz,0,Y+6,tz,"red_concrete");
  c.fill(-6,Y+7,tz,0,Y+7,tz,"blackstone");
  c.set(-7,Y+7,tz,stairs("blackstone","east",true));c.set(-7,Y+8,tz,stairs("blackstone","east",false));
  c.set(-4,Y+1,tz-1,"stone_brick_slab[type=bottom]");c.set(-4,Y+1,tz+1,"stone_brick_slab[type=bottom]");
  // stone lanterns along the path and round the pond
  for(int[] p:new int[][]{{-5,-22},{-5,-45},{-17,-30},{-17,-38},{-22,-5},{-30,-5}})toro(c,p[0],p[1]);
  // cherry trees, bamboo, a rock garden of raked gravel and mossy stones
  cherry(c,-20,-46,6);cherry(c,-12,-22,5);cherry(c,-24,-26,7);cherry(c,-9,-50,5);
  for(int x=-30;x<=-19;x++)for(int z=-21;z<=-17;z++)if(!c.is(x,Y,z,"stone_bricks")){
   c.set(x,Y,z,"gravel");c.set(x,Y-1,z,"stone");
  }
  for(int[] p:new int[][]{{-27,-19},{-22,-18}}){c.set(p[0],Y+1,p[1],"mossy_cobblestone");c.set(p[0]+1,Y+1,p[1],"mossy_cobblestone_slab[type=bottom]");c.set(p[0],Y+2,p[1],"moss_carpet");}
  // flowers and grass in the garden
  for(int x=-30;x<=-4;x++)for(int z=-54;z<=-18;z++){
   if(!c.is(x,Y,z,"grass_block")||!c.air(x,Y+1,z))continue;
   int k=hash(x,z,51)%14;
   if(k<3)c.set(x,Y+1,z,"short_grass");else if(k==3)c.set(x,Y+1,z,"pink_petals[flower_amount=3,facing=north]");else if(k==4)c.set(x,Y+1,z,"azalea");
  }
 }
 static void toro(MapCanvas c,int x,int z){
  c.set(x,Y+1,z,"stone_brick_wall");c.set(x,Y+2,z,"stone_brick_wall");
  c.set(x,Y+3,z,"lantern[hanging=false]");
  c.set(x,Y+4,z,"stone_brick_slab[type=bottom]");
 }
 static void cherry(MapCanvas c,int x,int z,int h){
  for(int i=1;i<=h;i++)c.set(x,Y+i,z,"cherry_log[axis=y]");
  c.set(x+1,Y+h-1,z,"cherry_log[axis=x]");c.set(x+2,Y+h,z,"cherry_log[axis=y]");
  c.set(x-1,Y+h-2,z-1,"cherry_log[axis=y]");
  for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++)for(int dy=-1;dy<=2;dy++){
   double d=dx*dx/16.0+dz*dz/16.0+(dy-0.3)*(dy-0.3)/3.2;
   if(d<1&&hash(x+dx,z+dz,dy+40)%7!=0)c.soft(x+dx,Y+h+dy,z+dz,LEAF);
  }
  for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)if(hash(x+dx,z+dz,61)%5==0&&c.is(x+dx,Y,z+dz,"grass_block")&&c.air(x+dx,Y+1,z+dz))c.set(x+dx,Y+1,z+dz,"pink_petals[flower_amount=4,facing=east]");
 }

 // ------------------------------------------------------------------ the pagodas, east and west

 static void pagoda(MapCanvas c,int px,int pz){
  // a stone plinth, then four tiers, each smaller, with a roof of tiles and a balcony; a post and ladder up the middle
  c.fill(px-7,Y,pz-7,px+7,Y,0,"stone_bricks");
  c.fill(px-6,G,pz-6,px+6,G,0,"polished_andesite");
  for(int a=px-6;a<=px+6;a++)c.set(a,G,pz-7,stairs("stone_brick","south",false));
  for(int z=pz-6;z<=0;z++){c.set(px+7,G,z,stairs("stone_brick","west",false));c.set(px-7,G,z,stairs("stone_brick","east",false));}
  for(int t=0;t<4;t++){
   int s=5-t,y0=G+t*5;
   // floor
   c.fill(px-s,y0,pz-s,px+s,y0,0,t==0?"polished_andesite":"dark_oak_planks");
   // walls with posts at the corners and openings in the middle of each side
   for(int y=y0+1;y<=y0+3;y++){
    for(int x=px-s;x<=px+s;x++)c.set(x,y,pz-s,Math.abs(x-px)==s?POST:y==y0+1?"dark_oak_planks":"white_concrete");
    for(int z=pz-s;z<=0;z++){c.set(px-s,y,z,Math.abs(z-pz)==s?POST:y==y0+1?"dark_oak_planks":"white_concrete");c.set(px+s,y,z,Math.abs(z-pz)==s?POST:y==y0+1?"dark_oak_planks":"white_concrete");}
   }
   for(int y=y0+1;y<=y0+2;y++){c.set(px,y,pz-s,"air");c.set(px-s,y,0,"air");c.set(px+s,y,0,"air");}
   if(t>0)for(int y=y0+1;y<=y0+2;y++){c.set(px-1,y,pz-s,"air");c.set(px+1,y,pz-s,"air");}
   c.fill(px-s,y0+4,pz-s,px+s,y0+4,0,"dark_oak_planks");
   // the tier's roof: eaves two out, turned-up corners, it is also the balcony of the tier above
   int e=s+2;
   for(int x=px-e;x<=px+e;x++)for(int z=pz-e;z<=0;z++){
    int d=Math.max(Math.abs(x-px),Math.abs(z-pz));
    if(d>s&&d<=e)c.set(x,y0+4,z,d==e?TILE+"_slab[type=bottom]":TILE+"s");
   }
   for(int x=px-e;x<=px+e;x++)if(Math.abs(x-px)<e)c.set(x,y0+3,pz-e,TILE+"_slab[type=top]");
   for(int sx:new int[]{-1,1}){c.set(px+sx*e,y0+5,pz-e,TILE+"_wall");c.set(px+sx*e,y0+4,pz-e,TILE+"s");}
   for(int z=pz-e+1;z<=0;z++)for(int sx:new int[]{-1,1})c.set(px+sx*e,y0+3,z,TILE+"_slab[type=top]");
  }
  // the spire
  int top=G+20;
  c.fill(px-1,top,pz-1,px+1,top,0,TILE+"s");
  c.fill(px,top+1,0,px,top+4,0,"polished_blackstone_wall");
  c.set(px,top+5,0,"lightning_rod");
  // the middle post and a ladder on its north face from the ground to the top tier
  c.fill(px,G+1,0,px,top-1,0,POST);
  for(int y=G+1;y<top;y++)c.set(px,y,-1,"ladder[facing=north]");
  for(int t=1;t<4;t++){c.set(px,G+t*5,-1,"ladder[facing=north]");}
 }

 // ------------------------------------------------------------------ the training yards and tea houses (corners)

 static void yard(MapCanvas c){
  // a sand yard with straw targets and a rack, fenced with bamboo
  for(int x=-50;x<=-26;x++)for(int z=-50;z<=-24;z++){c.set(x,Y,z,"sand");c.set(x,Y-1,z,"sandstone");}
  for(int x=-50;x<=-26;x++){c.set(x,Y+1,-24,x>=-40&&x<=-36?"air":"bamboo_fence");}
  for(int z=-50;z<=-24;z++){c.set(-26,Y+1,z,z>=-39&&z<=-35?"air":"bamboo_fence");}
  for(int[] p:new int[][]{{-44,-30},{-40,-30},{-36,-30},{-44,-34},{-32,-30}}){c.set(p[0],Y+1,p[1],"oak_fence");c.set(p[0],Y+2,p[1],"hay_block");c.set(p[0],Y+3,p[1],"target");}
  for(int x=-48;x<=-46;x++){c.set(x,Y+1,-28,"target");c.set(x,Y+2,-28,"target");}
  // a weapon rack: a roofed shelf with barrels and a grindstone
  c.fill(-34,Y+1,-48,-29,Y+1,-48,"spruce_planks");
  c.set(-33,Y+2,-48,"grindstone[face=floor,facing=south]");c.set(-31,Y+2,-48,"barrel[facing=up]");c.set(-30,Y+2,-48,"barrel[facing=up]");
  for(int x:new int[]{-34,-29})c.fill(x,Y+1,-47,x,Y+3,-47,"bamboo_fence");
  for(int x=-35;x<=-28;x++){c.set(x,Y+4,-47,stairs("bamboo","south",false));c.set(x,Y+4,-48,"bamboo_planks");}
  // tea house: a little hut with a veranda in the far corner
  int tx1=-50,tz1=-50,tx2=-44,tz2=-44;
  c.fill(tx1-1,Y,tz1-1,tx2+1,Y,tz2+1,"cobblestone");
  c.fill(tx1-1,G,tz1-1,tx2+1,G,tz2+1,"spruce_planks");
  for(int y=G+1;y<=G+3;y++){
   for(int x=tx1;x<=tx2;x++){c.set(x,y,tz1,x==tx1||x==tx2?POST:y==G+1?"dark_oak_planks":"white_concrete");c.set(x,y,tz2,x==tx1||x==tx2?POST:y==G+1?"dark_oak_planks":"white_concrete");}
   for(int z=tz1;z<=tz2;z++){c.set(tx1,y,z,z==tz1||z==tz2?POST:y==G+1?"dark_oak_planks":"white_concrete");c.set(tx2,y,z,z==tz1||z==tz2?POST:y==G+1?"dark_oak_planks":"white_concrete");}
  }
  for(int y=G+1;y<=G+2;y++){c.set(-47,y,tz2,"air");c.set(tx2,y,-47,"air");}
  c.set(-47,G+1,-47,"dark_oak_slab[type=bottom]");c.set(-48,G+1,-47,"flower_pot");
  for(int s=0;s<3;s++){
   int y=G+4+s;
   for(int x=tx1-2+s;x<=tx2+2-s;x++){c.set(x,y,tz1-2+s,stairs(TILE,"south",false));c.set(x,y,tz2+2-s,stairs(TILE,"north",false));}
   for(int z=tz1-2+s;z<=tz2+2-s;z++){c.set(tx1-2+s,y,z,stairs(TILE,"east",false));c.set(tx2+2-s,y,z,stairs(TILE,"west",false));}
  }
  c.fill(tx1+1,G+7,tz1+1,tx2-1,G+7,tz2-1,TILE+"_slab[type=bottom]");
  c.fill(tx1,G+4,tz1,tx2,G+4,tz2,"dark_oak_planks");
  c.fill(tx1+1,G+4,tz1+1,tx2-1,G+4,tz2-1,"dark_oak_planks");
  c.set(-47,G+3,-47,"lantern[hanging=true]");
  // bamboo groves along the wall
  for(int x=-52;x<=-6;x++)for(int z=-53;z<=-52;z++)if(hash(x,z,71)%3!=0&&c.is(x,Y,z,"grass_block"))bamboo(c,x,z,6+hash(x,z,72)%5);
  for(int z=-52;z<=-6;z++)for(int x=-53;x<=-52;x++)if(hash(x,z,73)%3!=0&&c.is(x,Y,z,"grass_block"))bamboo(c,x,z,6+hash(x,z,74)%5);
 }
 static void bamboo(MapCanvas c,int x,int z,int h){
  for(int i=1;i<=h;i++)c.set(x,Y+i,z,"bamboo[age=1,leaves="+(i>=h-1?"large":i==h-2?"small":"none")+",stage=0]");
 }

 // ------------------------------------------------------------------ the wall

 static void wall(MapCanvas c){
  for(int x=-R;x<=0;x++)for(int z=-R;z<=0;z++){
   int d=Math.max(-x,-z);
   if(d<55)continue;
   if(d<=57){
    int along=d==-z?x:z;
    boolean post=Math.floorMod(along,6)==0;
    for(int y=Y;y<=G+4;y++){
     String b=y<=G?(hash(x,z+y,81)%4==0?"mossy_stone_bricks":"stone_bricks"):post?POST:y==G+4?"dark_oak_planks":"white_concrete";
     c.set(x,y,z,d==56?"stone":b);
    }
    c.set(x,G+5,z,d==56?TILE+"s":d==55?(d==-z?stairs(TILE,"north",false):stairs(TILE,"west",false)):(d==-z?stairs(TILE,"south",false):stairs(TILE,"east",false)));
    if(d==56)c.set(x,G+6,z,TILE+"_slab[type=bottom]");
   }else{
    // beyond the wall: grass, bamboo and cherries seen over it
    if(hash(x,z,91)%2==0)bamboo(c,x,z,9+hash(x,z,92)%6);
   }
  }
  for(int[] p:new int[][]{{-40,-59},{-12,-59},{-59,-24},{-59,-48}})cherry(c,p[0],p[1],8);
  // the north gate: a roofed gatehouse, doors closed
  for(int x=-4;x<=0;x++)for(int y=Y+1;y<=G+5;y++)c.set(x,y,-56,y<=G+2&&x>=-2?"spruce_planks":y<=G+2?"stone_bricks":"dark_oak_planks");
  for(int x=-4;x<=0;x++){c.set(x,G+3,-55,"dark_oak_planks");}
  for(int x=-2;x<=0;x++)for(int y=Y+1;y<=G+2;y++)c.set(x,y,-55,y==G+2?"dark_oak_trapdoor[facing=south,half=top]":"air");
  for(int y=Y+1;y<=G+6;y++){c.set(-4,y,-55,POST);c.set(-4,y,-54,POST);}
  for(int s=0;s<3;s++)for(int x=-7+s;x<=0;x++){c.set(x,G+7+s,-58+s,stairs(TILE,"south",false));c.set(x,G+7+s,-52-s,stairs(TILE,"north",false));}
  for(int x=-5;x<=0;x++)for(int z=-55;z<=-54;z++)c.set(x,G+9,z,TILE+"s");
  c.fill(-5,G+10,-55,0,G+10,-54,TILE+"_slab[type=bottom]");
  c.fill(-4,G+6,-57,0,G+6,-53,"dark_oak_planks");
 }

 /** Mats for the pads: blue for you (south), red for the bot (north). */
 static void pads(MapCanvas c){
  for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
   c.set(x,G+1,10+z,"blue_carpet");
   c.set(x,G+1,-10+z,"red_carpet");
  }
 }
}
