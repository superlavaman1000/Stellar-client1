package com.stellarclient.practice.dojo;
import static com.stellarclient.practice.dojo.MapCanvas.*;

/**
 * The Orbit Concourse, block by block: a floating island (a rounded square, 117 blocks across) with a fountain
 * plaza under an orbit sculpture, four avenues with glowing stripes in their wing's colour, a pavilion of station
 * bays at the end of each, gardens with rotundas in the corners and a balustrade round the rim. One quarter is
 * drawn and turned four times, so every pavilion is built the same way (the west one has the Hall portal).
 * The stations (buttons, signs) sit where OrbitConcourse expects them.
 */
final class ConcourseMap {
 private ConcourseMap(){}
 static final int G=64,R=60,EDGE=58;
 static final int F=OrbitConcourse.FLOOR,BACK=OrbitConcourse.BACK;

 /** A quarter turn: local north-side coordinates and block states turned to side k. */
 static final class Turn {
  final MapCanvas c;final int k;
  Turn(MapCanvas c,int k){this.c=c;this.k=k;}
  int[] p(int x,int z){return OrbitConcourse.rot(x,z,k);}
  String b(String s){
   int i=s.indexOf('[');if(i<0||k==0)return s;
   String props=s.substring(i+1,s.length()-1);
   var out=new StringBuilder();
   for(String kv:props.split(",")){
    int e=kv.indexOf('=');String key=kv.substring(0,e),v=kv.substring(e+1);
    if(key.equals("facing")){int d=java.util.Arrays.asList(SIDES).indexOf(v);if(d>=0)v=SIDES[(d+k)%4];}
    else if(key.equals("axis")&&k%2==1&&!v.equals("y"))v=v.equals("x")?"z":"x";
    else if(key.equals("rotation"))v=String.valueOf((Integer.parseInt(v)+4*k)%16);
    if(out.length()>0)out.append(',');
    out.append(key).append('=').append(v);
   }
   return s.substring(0,i)+"["+out+"]";
  }
  void set(int x,int y,int z,String s){int[] q=p(x,z);c.set(q[0],y,q[1],b(s));}
  void soft(int x,int y,int z,String s){int[] q=p(x,z);c.soft(q[0],y,q[1],b(s));}
  boolean air(int x,int y,int z){int[] q=p(x,z);return c.air(q[0],y,q[1]);}
  void fill(int x1,int y1,int z1,int x2,int y2,int z2,String s){
   for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)for(int y=Math.min(y1,y2);y<=Math.max(y1,y2);y++)set(x,y,z,s);
  }
  void sign(String color,int x,int y,int z,String block,String... lines){int[] q=p(x,z);c.signIn(color,q[0],y,q[1],b(block),lines);}
 }

 static double edge(int x,int z){return Math.pow(Math.pow(Math.abs(x),4)+Math.pow(Math.abs(z),4),.25);}

 static MapCanvas draw(){
  var c=new MapCanvas(R,14,100);
  island(c);
  for(int k=0;k<4;k++){
   var t=new Turn(c,k);
   avenue(t,OrbitConcourse.COLORS[k]);
   garden(t);
   pavilion(t,k);
  }
  plaza(c);
  rim(c);
  c.biome(-R,-R,R,R,"meadow");
  return c;
 }

 // ------------------------------------------------------------------ the island

 static void island(MapCanvas c){
  for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
   double s=edge(x,z);
   if(s>EDGE)continue;
   double n=noise(x/6.0,z/6.0,41),m=noise(x/3.0,z/3.0,42);
   int depth=(int)(5+(EDGE-s)*.62+n*6+(s<EDGE-3?m*3:0));
   for(int i=0;i<=depth;i++){
    int y=G-i;
    boolean rimCell=s>EDGE-2.5;
    int hz=hash(x+517,y*31+z,z-211);
    String b=i==0?"grass_block":rimCell?(i==1?"moss_block":hz%4==0?"calcite":hz%4==1?"tuff":"stone"):i<3?"dirt":i<5?"coarse_dirt":
     i>depth-3?(hz%3==0?"calcite":"tuff"):
     (noise(x/5.0+z/9.0,y/4.0,43)>.62?"calcite":hz%9==0?"amethyst_block":y>45?"stone":"deepslate");
    c.set(x,y,z,b);
   }
   // a few glowing crystals and roots hang under the island
   if(hash(x,z,44)%53==0&&s<EDGE-6){
    int y=G-depth-1;
    c.set(x,y,z,"amethyst_block");c.set(x,y-1,z,"amethyst_cluster[facing=down]");
   }else if(hash(x,z,45)%71==0&&s<EDGE-2)c.set(x,G-depth-1,z,"hanging_roots");
  }
 }

 // ------------------------------------------------------------------ the plaza

 static void plaza(MapCanvas c){
  for(int x=-18;x<=18;x++)for(int z=-18;z<=18;z++){
   double d=Math.hypot(x,z);
   if(d>17.5)continue;
   double a=Math.atan2(z,x),ray=Math.abs(d*Math.sin(a-Math.round(a/(Math.PI/4))*(Math.PI/4)));
   String b=d>16.3?"polished_deepslate":d>15.4?"deepslate_tiles":
    Math.abs(d-11.5)<.55?"polished_deepslate":ray<.55&&d>6?"deepslate_tiles":
    (int)(d/2)%2==0?"smooth_quartz":"calcite";
   if(Math.abs(d-11.5)<.55&&ray<.6)b="sea_lantern";
   c.set(x,G,z,b);
   c.set(x,G-1,z,"stone");
  }
  // the fountain: a round basin with a raised rim and a crystal column
  for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++){
   double d=Math.hypot(x,z);
   if(d<=5.2){c.set(x,G-1,z,Math.abs(d-3.6)<.6&&hash(x,z,46)%2==0?"sea_lantern":"prismarine_bricks");c.set(x,G,z,"water");}
   else if(d<=6.4){c.set(x,G,z,"polished_deepslate");c.set(x,G+1,z,"smooth_quartz_slab[type=bottom]");}
  }
  c.fill(-1,G-1,-1,1,G,1,"polished_deepslate");
  c.fill(0,G+1,0,0,G+7,0,"purpur_pillar[axis=y]");
  for(var f:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
   c.set(f[0],G+1,f[1],"amethyst_block");c.set(f[0],G+2,f[1],"purpur_stairs[facing="+(f[0]==1?"west":f[0]==-1?"east":f[1]==1?"north":"south")+",half=bottom]");
  }
  c.set(0,G+8,0,"amethyst_block");
  c.set(0,G+9,0,"sea_lantern");
  c.set(0,G+10,0,"amethyst_block");
  c.set(0,G+11,0,"end_rod[facing=up]");
  // the orbit sculpture: three tilted rings round the column, each with a little planet
  ring(c,6.5,0,.55,"light_blue_stained_glass","smooth_quartz",0);
  ring(c,7.5,Math.PI/3,.55,"magenta_stained_glass","polished_deepslate",1);
  ring(c,8.5,-Math.PI/3,.55,"lime_stained_glass","calcite",2);
  // benches round the plaza between the avenues, facing the fountain
  for(int q=0;q<4;q++){
   double a=Math.PI/4+q*Math.PI/2;
   int bx=(int)Math.round(Math.cos(a)*13.2),bz=(int)Math.round(Math.sin(a)*13.2);
   int sx=Integer.signum(bx),sz=Integer.signum(bz);
   c.set(bx,G+1,bz-sz,stairs("dark_oak",sz>0?"north":"south",false));
   c.set(bx-sx,G+1,bz,stairs("dark_oak",sx>0?"west":"east",false));
   c.set(bx,G+1,bz,"dark_oak_slab[type=bottom]");
   c.set(bx+sx,G+1,bz+sz,"flowering_azalea_leaves[persistent=true]");
   c.set(bx+sx,G+2,bz+sz,"azalea_leaves[persistent=true]");
  }
 }
 /** A ring of radius r tilted by tilt about an axis at angle yaw; glass with solid beads, at the column's middle. */
 static void ring(MapCanvas c,double r,double yaw,double tilt,String glass,String bead,int salt){
  double cy=G+8;
  int n=(int)(r*12);
  for(int i=0;i<n;i++){
   double a=2*Math.PI*i/n;
   double x=Math.cos(a)*r,y=Math.sin(a)*r*Math.sin(tilt),z=Math.sin(a)*r*Math.cos(tilt);
   double rx=x*Math.cos(yaw)-z*Math.sin(yaw),rz=x*Math.sin(yaw)+z*Math.cos(yaw);
   int bx=(int)Math.round(rx),by=(int)Math.round(cy+y),bz=(int)Math.round(rz);
   if(Math.hypot(bx,bz)<1.5)continue;
   boolean beadHere=i%(n/6)==0;
   c.set(bx,by,bz,beadHere?bead:glass);
  }
  // the planet on the ring
  double a=salt*2.1+.7;
  double x=Math.cos(a)*r,y=Math.sin(a)*r*Math.sin(tilt),z=Math.sin(a)*r*Math.cos(tilt);
  int px=(int)Math.round(x*Math.cos(yaw)-z*Math.sin(yaw)),py=(int)Math.round(cy+y),pz=(int)Math.round(x*Math.sin(yaw)+z*Math.cos(yaw));
  String[] planets={"pearlescent_froglight","ochre_froglight","verdant_froglight"};
  c.set(px,py,pz,planets[salt%3]);
  for(var d:new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}})c.soft(px+d[0],py+d[1],pz+d[2],salt==1?"purpur_block":salt==2?"moss_block":"prismarine");
 }

 // ------------------------------------------------------------------ avenues and gardens (north side)

 static void avenue(Turn t,String color){
  for(int z=-37;z>=-18;z--)for(int x=-4;x<=4;x++){
   String b=Math.abs(x)==4?"polished_deepslate":Math.abs(x)==2?color+"_stained_glass":
    Math.floorMod(z,6)==0?"quartz_bricks":x==0?"chiseled_quartz_block":"smooth_quartz";
   if(Math.abs(x)==2)t.set(x,G-1,z,"sea_lantern");
   t.set(x,G,z,b);
  }
  // hedges and lamp posts along both sides
  for(int z=-36;z>=-19;z--)for(int sx=-1;sx<=1;sx+=2){
   int x=5*sx;
   t.set(x,G,z,"grass_block");
   if(Math.floorMod(z,7)==0){
    t.set(x,G+1,z,"polished_deepslate");
    t.fill(x,G+2,z,x,G+3,z,"polished_deepslate_wall");
    t.set(x,G+4,z,"pearlescent_froglight");
    t.set(x,G+5,z,"polished_deepslate_slab[type=bottom]");
   }else{
    t.set(x,G+1,z,hash(x,z,51)%4==0?"flowering_azalea_leaves[persistent=true]":"azalea_leaves[persistent=true]");
   }
  }
 }
 /** The north-east garden: lawns, trees, flower beds, a path to a rotunda in the corner. */
 static void garden(Turn t){
  int rx=33,rz=-33;
  for(int x=6;x<=45;x++)for(int z=-45;z<=-6;z++){
   if(edge(x,z)>EDGE-2.5)continue;
   if(Math.hypot(x,z)<=17.6)continue;
   if(z<=-37&&x<=23)continue; // the pavilions
   if(x>=37&&z>=-23)continue;
   double toRot=Math.hypot(x-rx,z-rz);
   // a winding path from the plaza to the rotunda
   double along=(x-z)/2.0,off=(x+z)/Math.sqrt(2)+Math.sin(along/5)*2.2;
   if(Math.abs(off)<1.6&&toRot>6){t.set(x,G,z,hash(x,z,52)%5==0?"moss_block":"dirt_path");continue;}
   if(toRot<=6.6)continue;
   int h=hash(x,z,53);
   String flower=new String[]{"allium","azure_bluet","oxeye_daisy","cornflower","lily_of_the_valley","pink_tulip","blue_orchid","white_tulip"}[h%8];
   if(h%11==0&&t.air(x,G+1,z))t.soft(x,G+1,z,flower);
   else if(h%7==0)t.soft(x,G+1,z,"short_grass");
  }
  // trees in the lawns
  int[][] trees={{12,-24},{22,-14},{27,-28},{14,-34},{36,-16},{40,-30},{30,-41},{19,-44}};
  for(int i=0;i<trees.length;i++){
   int x=trees[i][0],z=trees[i][1];
   if(edge(x,z)>EDGE-4)continue;
   if(i%3==0)cherryTree(t,x,z,5+i%2);
   else if(i%3==1)tree(t,x,z,"birch",6);
   else tree(t,x,z,"oak",5);
  }
  // the rotunda: eight columns on a round step, a dome of glass and quartz, a planter with a cherry tree
  for(int x=-7;x<=7;x++)for(int z=-7;z<=7;z++){
   double d=Math.hypot(x,z);
   if(d<=6.6){t.set(rx+x,G,rz+z,d>5.6?"polished_deepslate":(Math.floorMod(x+z,2)==0?"smooth_quartz":"calcite"));}
   if(d<=5.5&&d>4.5)t.set(rx+x,G+1,rz+z,"smooth_quartz_slab[type=bottom]");
  }
  for(int i=0;i<8;i++){
   double a=i*Math.PI/4+Math.PI/8;
   int x=rx+(int)Math.round(Math.cos(a)*5),z=rz+(int)Math.round(Math.sin(a)*5);
   t.set(x,G+1,z,"polished_deepslate");
   t.fill(x,G+2,z,x,G+5,z,"quartz_pillar[axis=y]");
   t.set(x,G+6,z,"chiseled_quartz_block");
  }
  for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){
   double d=Math.hypot(x,z);
   if(d<=5.8){
    int y=G+7+(int)Math.round(Math.sqrt(Math.max(0,36-d*d))*.55);
    t.set(rx+x,y,rz+z,d>4.8?"smooth_quartz":d>2.5?"light_blue_stained_glass":"sea_lantern");
    if(d>4.8)t.set(rx+x,G+7,rz+z,"smooth_quartz");
   }
  }
  t.fill(rx-1,G+1,rz-1,rx+1,G+1,rz+1,"polished_deepslate");
  t.fill(rx-1,G+1,rz,rx+1,G+1,rz,"moss_block");t.set(rx,G+1,rz-1,"moss_block");t.set(rx,G+1,rz+1,"moss_block");
  t.set(rx,G+1,rz,"moss_block");
  t.set(rx-1,G+2,rz,"pink_petals");t.set(rx+1,G+2,rz,"pink_petals");
  t.set(rx,G+2,rz,"flowering_azalea");
  // benches facing the planter
  t.set(rx,G+1,rz+3,stairs("dark_oak","south",false));t.set(rx,G+1,rz-3,stairs("dark_oak","north",false));
  t.set(rx+3,G+1,rz,stairs("dark_oak","east",false));t.set(rx-3,G+1,rz,stairs("dark_oak","west",false));
 }
 static void tree(Turn t,int x,int z,String wood,int h){
  for(int i=1;i<=h;i++)t.set(x,G+i,z,wood+"_log[axis=y]");
  String leaves=wood+"_leaves[persistent=true]";
  for(int dy=-2;dy<=1;dy++){
   int rr=dy<=-1?2:1;
   for(int dx=-rr;dx<=rr;dx++)for(int dz=-rr;dz<=rr;dz++){
    if(Math.abs(dx)==rr&&Math.abs(dz)==rr&&(dy==-1||hash(x+dx,z+dz,dy+5)%3==0))continue;
    t.soft(x+dx,G+h+dy,z+dz,leaves);
   }
  }
 }
 static void cherryTree(Turn t,int x,int z,int h){
  for(int i=1;i<=h;i++)t.set(x,G+i,z,"cherry_log[axis=y]");
  for(int dx=-3;dx<=3;dx++)for(int dz=-3;dz<=3;dz++)for(int dy=-1;dy<=2;dy++){
   double d=Math.sqrt(dx*dx+dz*dz+dy*dy*2.2);
   if(d>3.3||hash(x+dx,z+dz,dy+60)%9==0)continue;
   t.soft(x+dx,G+h+dy,z+dz,"cherry_leaves[persistent=true]");
  }
  for(int i=0;i<6;i++){
   int dx=hash(x,z,i+70)%7-3,dz=hash(x,z,i+80)%7-3;
   if(t.air(x+dx,G+1,z+dz))t.soft(x+dx,G+1,z+dz,"pink_petals");
  }
 }

 // ------------------------------------------------------------------ the pavilion (north side)

 static void pavilion(Turn t,int k){
  String color=OrbitConcourse.COLORS[k];
  int top=F+10; // ceiling block
  String glow=new String[]{"sea_lantern","shroomlight","verdant_froglight","pearlescent_froglight"}[k];
  // the platform, three blocks deep under the floor, and the steps up from the avenue
  t.fill(-22,G-2,-56,22,F,-38,"polished_deepslate");
  for(int x=-21;x<=21;x++)for(int z=-51;z<=-39;z++)t.set(x,F,z,Math.floorMod(x+2,4)==0?"smooth_quartz":z==-39?"quartz_bricks":"polished_deepslate");
  for(int x=-22;x<=22;x++)t.set(x,F,-37,"quartz_stairs[facing=north,half=bottom]");
  // the back wall (three thick) and the side walls
  t.fill(-22,F+1,-55,22,top,-53,"deepslate_tiles");
  t.fill(-22,F+1,-53,22,F+1,-53,"polished_deepslate");
  t.fill(-22,top-1,-53,22,top-1,-53,"quartz_bricks");
  for(int sx=-1;sx<=1;sx+=2){
   int x=22*sx;
   t.fill(x,F+1,-55,x,top,-41,"quartz_bricks");
   t.fill(x,F+1,-55,x,F+1,-41,"polished_deepslate");
   t.fill(x,F+3,-50,x,F+7,-44,color+"_stained_glass");
   t.fill(x,F+3,-51,x,F+7,-51,"quartz_pillar[axis=y]");t.fill(x,F+3,-43,x,F+7,-43,"quartz_pillar[axis=y]");
   t.fill(x,F+8,-51,x,F+8,-43,"chiseled_quartz_block");
  }
  // pilasters between the bays
  for(int x=-20;x<=20;x+=4){
   t.set(x,F+1,-52,"polished_deepslate");
   t.fill(x,F+2,-52,x,top-2,-52,"quartz_pillar[axis=y]");
   t.set(x,top-1,-52,"chiseled_quartz_block");
  }
  // the bays: an emblem at the foot, a button, a sign, a glowing window in the wing's colour
  for(var st:OrbitConcourse.STATIONS){
   if(st.side()!=k)continue;
   int c=OrbitConcourse.bayX(st.bay());
   t.fill(c-1,F+1,-53,c+1,top-2,-53,"smooth_quartz");
   t.set(c,F+1,-53,st.emblem());
   t.set(c-1,F+1,-53,"polished_deepslate");t.set(c+1,F+1,-53,"polished_deepslate");
   t.fill(c-1,F+2,-53,c-1,F+3,-53,color+"_concrete");t.fill(c+1,F+2,-53,c+1,F+3,-53,color+"_concrete");
   t.set(c,F+2,-53,"polished_deepslate");t.set(c,F+3,-53,"polished_deepslate");
   t.fill(c-1,F+4,-53,c+1,F+7,-53,color+"_stained_glass");
   t.fill(c-1,F+4,-54,c+1,F+7,-54,glow);
   t.set(c,F+8,-53,"chiseled_quartz_block");
   if(st.cmd()!=null)t.set(c,F+2,-52,"stone_button[face=wall,facing=south,powered=false]");
   else t.set(c,F+2,-52,"lectern[facing=south]");
   String[] lines=st.lines().clone();
   t.sign(color,c,F+3,-52,"dark_oak_wall_sign[facing=south]",lines);
   for(int x=c-1;x<=c+1;x++)for(int z=-51;z<=-50;z++)t.set(x,F+1,z,color+"_carpet");
  }
  // the front colonnade
  for(int x:new int[]{-21,-14,-6,6,14,21}){
   t.set(x,F+1,-39,"polished_deepslate");
   t.fill(x,F+2,-39,x,top-1,-39,"quartz_pillar[axis=y]");
   t.set(x,F+2,-40,"quartz_stairs[facing=south,half=top]");
  }
  // the ceiling with a skylight strip, the roof and a pediment over the entrance
  t.fill(-22,top,-55,22,top,-38,"smooth_quartz");
  t.fill(-18,top,-48,18,top,-45,color+"_stained_glass");
  t.fill(-22,top-1,-39,22,top-1,-38,"quartz_bricks");
  t.fill(-22,top-1,-38,22,top-1,-38,"chiseled_quartz_block");
  for(int x=-18;x<=18;x+=4){
   t.set(x,top-1,-42,"lantern[hanging=true]");
   t.set(x,top-1,-50,"lantern[hanging=true]");
  }
  for(int x=-22;x<=22;x++){
   t.set(x,top+1,-55,"quartz_slab[type=bottom]");t.set(x,top+1,-38,"quartz_slab[type=bottom]");
  }
  for(int z=-55;z<=-38;z++){t.set(-22,top+1,z,"quartz_slab[type=bottom]");t.set(22,top+1,z,"quartz_slab[type=bottom]");}
  for(int i=0;i<=4;i++){
   int w=12-3*i;
   t.fill(-w,top+1+i,-39,w,top+1+i,-38,"quartz_bricks");
   t.set(-w-1,top+1+i,-38,"quartz_stairs[facing=east,half=bottom]");
   t.set(w+1,top+1+i,-38,"quartz_stairs[facing=west,half=bottom]");
  }
  t.fill(-10,top+2,-38,10,top+2,-38,color+"_glazed_terracotta");
  t.fill(-6,top+2,-38,6,top+2,-38,"quartz_bricks");
  t.set(0,top+6,-38,"end_rod[facing=up]");
  t.set(-22,top+2,-38,"lantern[hanging=false]");t.set(22,top+2,-38,"lantern[hanging=false]");
  // the floor lights by the steps
  for(int x:new int[]{-18,-10,10,18})t.set(x,F,-40,"sea_lantern");
  // the back, outside: quartz pilasters with lanterns between, a cornice; finials on the roof's corners
  for(int x=-22;x<=22;x+=4){
   t.set(x,F+1,-56,"polished_deepslate");
   t.fill(x,F+2,-56,x,top-1,-56,"quartz_pillar[axis=y]");
   t.set(x,top,-56,"chiseled_quartz_block");
   if(x<22){t.set(x+2,F+5,-56,"lantern[hanging=false]");t.set(x+2,F+4,-56,"polished_deepslate_slab[type=top]");}
  }
  for(int x=-22;x<=22;x++)t.set(x,top-2,-56,Math.floorMod(x+2,4)==0?"quartz_pillar[axis=y]":"quartz_slab[type=top]");
  for(int sx=-1;sx<=1;sx+=2)for(int z:new int[]{-55,-38}){
   t.set(22*sx,top+1,z,"chiseled_quartz_block");t.set(22*sx,top+2,z,"end_rod[facing=up]");
  }
  if(k==3)portal(t);
 }
 /** The west pavilion's portal back to the Orbit Hall: a purple glowing doorway in a crying obsidian frame. */
 static void portal(Turn t){
  // clear the two middle bays' pilaster and carpets
  t.fill(-3,F+1,-52,3,F+7,-50,"air");
  t.fill(-3,F+1,-51,3,F+1,-50,"air");
  t.fill(-1,F+1,-53,1,F+5,-53,"purple_stained_glass");
  t.fill(-1,F+1,-54,1,F+5,-54,"pearlescent_froglight");
  for(int sx=-1;sx<=1;sx+=2){
   t.fill(2*sx,F+1,-53,2*sx,F+6,-52,"crying_obsidian");
   t.fill(3*sx,F+1,-53,3*sx,F+7,-52,"purpur_pillar[axis=y]");
   t.set(3*sx,F+8,-52,"end_rod[facing=up]");
  }
  t.fill(-1,F+6,-53,1,F+6,-52,"crying_obsidian");
  t.fill(-2,F+7,-53,2,F+7,-52,"purpur_block");
  t.set(0,F+7,-52,"amethyst_block");
  t.fill(-1,F,-52,1,F,-50,"crying_obsidian");
  t.set(0,F,-51,"amethyst_block");
  t.sign("magenta",0,F+8,-52,"dark_oak_wall_sign[facing=south]","","ORBIT HALL","walk through","");
  t.fill(-3,F+8,-53,3,F+8,-53,"purpur_block");
 }

 // ------------------------------------------------------------------ the rim

 static void rim(MapCanvas c){
  for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
   double s=edge(x,z);
   if(s>EDGE||s<EDGE-1.6)continue;
   boolean outer=false;
   for(var d:STEP)if(edge(x+d[0],z+d[1])>EDGE)outer=true;
   if(!outer)continue;
   if(!c.air(x,G+1,z))continue;
   c.set(x,G,z,"polished_deepslate");
   int along=Math.abs(x)>Math.abs(z)?z:x;
   if(Math.floorMod(along,6)==0&&Math.abs(Math.abs(x)-Math.abs(z))>2){
    c.set(x,G+1,z,"quartz_pillar[axis=y]");c.set(x,G+2,z,"lantern[hanging=false]");
   }else c.set(x,G+1,z,"polished_deepslate_wall");
  }
 }
}
