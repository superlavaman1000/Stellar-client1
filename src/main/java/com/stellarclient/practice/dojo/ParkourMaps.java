package com.stellarclient.practice.dojo;
import java.util.*;
import static com.stellarclient.practice.dojo.MapCanvas.*;
import static com.stellarclient.practice.dojo.OrbitCourses.*;

/**
 * The four parkour courses (OrbitCourses), each a floating map of its own:
 *  - Starfall: a spiral of crystal pads round a tall crystal spire over a garden island in the clouds, ladders up
 *    the steep parts, an observatory deck and a star at the top.
 *  - Outer Space: a closed starfield (black, with stars, a galaxy and nebulae), a space station at the start,
 *    an asteroid belt, launch pads, a ringed planet with the finish on its pole. Jump Boost and Night Vision.
 *  - Rooftops: a city block; you run over its roofs, past air vents and water towers, across alleys and plank
 *    beams and up fire-escape ladders to a helipad on the tallest tower.
 *  - Ancient City: a deepslate city in a domed cavern lit by soul fire, a column at every jump, up to the top of
 *    the great reinforced-deepslate gate.
 * Every jump is laid by OrbitCourses.Line within sprint reach; the scenery goes in first and the line clears its
 * own path of air, so nothing stands in a jump.
 */
final class ParkourMaps {
 private ParkourMaps(){}

 // ================================================================== Starfall

 static final int STARFALL_X=-3072;
 static Line starfallLine(){
  var L=new Line(7041,13,65,0,0);
  L.every=7;
  double R=13;int off=0;
  for(int k=1;k<=20;k++){
   double th=k*Math.PI/4;
   int y=65+(int)Math.round(k*2.3)+off;
   L.through(new int[]{(int)Math.round(R*Math.cos(th)),y,(int)Math.round(R*Math.sin(th))});
   if(k==7||k==14){L.ladder(4);off+=4;}
  }
  double th=21*Math.PI/4;
  L.finish(new int[]{(int)Math.round(9*Math.cos(th)),L.last()[1],(int)Math.round(9*Math.sin(th))});
  return L;
 }
 static Course starfall(){
  return parkour("starfall","Starfall","Climb the crystal spiral to the star. Green-lit platforms save your progress, gold is the finish.",
    STARFALL_X,48,1,starfallLine(),4,0,false,ParkourMaps::drawStarfall);
 }
 static MapCanvas drawStarfall(){
  var c=new MapCanvas(48,38,150);
  var L=starfallLine();
  int deck=L.last()[1];
  island(c,0,0,22,64,"grass_block");
  garden(c,22,64);
  spire(c,deck);
  for(int i=0;i<26;i++){
   double a=hash(i,3,901)%360*Math.PI/180,rr=24+hash(i,5,902)%20;
   cloud(c,(int)(Math.cos(a)*rr),48+hash(i,7,903)%12,(int)(Math.sin(a)*rr),4+hash(i,9,904)%4);
  }
  for(int i=0;i<7;i++){
   double a=(i*51+20)*Math.PI/180;
   star(c,(int)(Math.cos(a)*38),80+i*8,(int)(Math.sin(a)*38),i);
  }
  clearAir(c,L);
  // the observatory deck round the spire, after the air so the last jumps land on it
  for(int x=-10;x<=10;x++)for(int z=-10;z<=10;z++){
   double d=Math.hypot(x,z);
   if(d>=1.5&&d<=10.2){
    c.set(x,deck,z,d>8&&d<9?"purpur_block":Math.floorMod(x+z,2)==0?"smooth_quartz":"quartz_bricks");
    c.set(x,deck-1,z,d>9.2?"purpur_stairs[facing="+(Math.abs(x)>Math.abs(z)?(x>0?"west":"east"):(z>0?"north":"south"))+",half=top]":"purpur_block");
   }
  }
  for(int[] q:new int[][]{{7,0},{-7,0},{0,7},{0,-7}}){c.set(q[0],deck+1,q[1],"purpur_pillar[axis=y]");c.set(q[0],deck+2,q[1],"sea_lantern");}
  for(int i=0;i<L.pads.size();i++){
   var p=L.pads.get(i);
   switch(p[3]){
    case START,CHECK->{
     for(var q:cells(p)){boolean mid=q[0]==p[0]&&q[1]==p[2];boolean corner=q[0]!=p[0]&&q[1]!=p[2];c.set(q[0],p[1],q[1],mid?"verdant_froglight":corner?"amethyst_block":"purpur_block");}
     for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)c.set(p[0]+dx,p[1]-1,p[2]+dz,"calcite");
     c.set(p[0],p[1]-2,p[2],"amethyst_block");c.set(p[0],p[1]-3,p[2],"amethyst_cluster[facing=down]");
     flag(c,L,i,"purpur_pillar[axis=y]","end_rod[facing=up]");
    }
    case FINISH->{
     for(var q:cells(p)){boolean mid=q[0]==p[0]&&q[1]==p[2];c.set(q[0],p[1],q[1],mid?"sea_lantern":"gold_block");}
    }
    case WIDE->{
     for(var q:cells(p))c.set(q[0],p[1],q[1],Math.floorMod(q[0]+q[1],2)==0?"amethyst_block":"smooth_quartz");
     c.set(p[0],p[1]-1,p[2],"amethyst_block");c.set(p[0]+1,p[1]-1,p[2]+1,"purple_stained_glass");
     c.set(p[0],p[1]-2,p[2],"amethyst_cluster[facing=down]");
    }
    case LADDER->{ladder(c,p,"calcite");c.set(p[0],p[1],p[2],"amethyst_block");}
    default->{
     String[] tops={"amethyst_block","purpur_block","light_blue_concrete","calcite","purple_concrete"};
     c.set(p[0],p[1],p[2],tops[hash(p[0],p[2],p[1])%tops.length]);
     c.set(p[0],p[1]-1,p[2],hash(p[0],p[2],7)%2==0?"amethyst_cluster[facing=down]":"purple_stained_glass");
    }
   }
  }
  c.biome(-48,-48,48,48,"minecraft:meadow");
  return c;
 }
 /** The crystal spire: calcite and amethyst, light-blue glass slits, narrowing up to a crown and a star. */
 static void spire(MapCanvas c,int deck){
  int top=deck+14;
  for(int y=58;y<=top;y++){
   double rr=Math.max(1.2,4.6-(y-64)*3.2/(top-64));
   for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
    double d=Math.hypot(x,z);
    if(d>rr)continue;
    double ang=Math.atan2(z,x);
    boolean shell=d>rr-1.1;
    String b;
    if(!shell)b="purpur_block";
    else if(Math.floorMod(y,9)==0)b="amethyst_block";
    else if(Math.floorMod((int)Math.round(ang*4/Math.PI)+y/3,8)==0)b="light_blue_stained_glass";
    else b=Math.floorMod(y,9)==1?"purpur_pillar[axis=y]":"calcite";
    c.set(x,y,z,b);
   }
  }
  for(int y=top+1;y<=top+6;y++)c.set(0,y,0,y>top+4?"end_rod[facing=up]":"amethyst_block");
  int s=top+8;
  c.set(0,s,0,"sea_lantern");
  for(int[] d:new int[][]{{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}}){
   c.set(d[0],s+d[1],d[2],"sea_lantern");
   String f=d[1]==1?"up":d[1]==-1?"down":d[0]==1?"east":d[0]==-1?"west":d[2]==1?"south":"north";
   c.set(d[0]*2,s+d[1]*2,d[2]*2,"end_rod[facing="+f+"]");
  }
 }
 /** The island's garden: a path from the start to the spire, flowers, azaleas, two cherries and a pond. */
 static void garden(MapCanvas c,int r,int top){
  for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
   if(!c.is(x,top,z,"grass_block")||!c.air(x,top+1,z))continue;
   int k=hash(x,z,321)%23;
   c.set(x,top+1,z,k<4?"short_grass":k==4?"allium":k==5?"cornflower":k==6?"lily_of_the_valley":k==7?"pink_petals[flower_amount=3,facing=north]":k==8?"azalea":"air");
  }
  for(int x=5;x<=12;x++){c.set(x,top,0,"gravel");c.set(x,top,1,"gravel");c.set(x,top+1,0,"air");c.set(x,top+1,1,"air");}
  for(int x=-9;x<=-3;x++)for(int z=6;z<=12;z++){double e=Math.hypot(x+6,(z-9)*1.2);if(e<3.3){c.set(x,top,z,"water");c.set(x,top-1,z,e<1.5?"sea_lantern":"clay");c.set(x,top+1,z,"air");}}
  cherry(c,-12,top,-8,6);cherry(c,8,top,-12,5);cherry(c,-4,top,14,5);
  for(int[] q:new int[][]{{-16,4},{14,10},{3,-17},{-10,-15}}){c.set(q[0],top+1,q[1],"flowering_azalea_leaves[persistent=true]");c.set(q[0]+1,top+1,q[1],"azalea_leaves[persistent=true]");c.set(q[0],top+2,q[1],"azalea_leaves[persistent=true]");}
 }

 // ================================================================== Outer Space

 static final int SPACE_X=-2048;
 static Line spaceLine(){
  var L=new Line(7302,-61,80,0,1);
  L.every=6;
  L.through(new int[]{-48,81,-8},new int[]{-36,83,6},new int[]{-24,82,-6},new int[]{-14,84,4});
  L.lift(6,9,0);
  L.through(new int[]{2,95,-8},new int[]{14,94,6},new int[]{24,90,-6},new int[]{32,86,6},new int[]{40,84,-4});
  L.finish(new int[]{50,84,0});
  return L;
 }
 static Course space(){
  return parkour("space","Outer Space","Low gravity: Jump Boost carries you farther. Green pads launch you. Reach the planet's pole.",
    SPACE_X,88,1,spaceLine(),5,2,true,ParkourMaps::drawSpace);
 }
 static final String[] ROCK={"tuff","andesite","cobbled_deepslate","smooth_basalt","deepslate","stone"};
 static MapCanvas drawSpace(){
  var c=new MapCanvas(90,34,142);
  var L=spaceLine();
  // the starfield: a black box with stars, nebulae on the ceiling and a galaxy on the north wall
  int lo=36,hi=140,R=88;
  for(int x=-R;x<=R;x++)for(int z=-R;z<=R;z++){
   c.set(x,lo,z,starry(x,z,1));c.set(x,lo-1,z,"black_concrete");
   double n=noise(x/18.0,z/18.0,31);
   c.set(x,hi,z,n>0.72?(hash(x,z,5)%3==0?"magenta_concrete":"purple_concrete"):n>0.66?"blue_concrete":starry(x,z,2));
  }
  for(int y=lo;y<=hi;y++)for(int a=-R;a<=R;a++){
   c.set(a,y,-R,galaxy(a,y-88));c.set(a,y,R,starry(a,y,3));c.set(-R,y,a,starry(a,y,4));c.set(R,y,a,starry(a,y,5));
  }
  // the station at the start: a white cylinder with windows and solar wings, a gangway to the start pad
  for(int x=-84;x<=-66;x++)for(int y=78;y<=86;y++)for(int z=-4;z<=4;z++){
   double d=Math.hypot(y-82,z);
   if(d>3.6)continue;
   boolean shell=d>2.6||x==-84||x==-66;
   c.set(x,y,z,!shell?"air":Math.floorMod(x,6)==0?"light_gray_concrete":d<=3.2&&Math.abs(y-82)<=1&&Math.floorMod(x,3)!=0?"light_blue_stained_glass":"white_concrete");
  }
  for(int x=-82;x<=-68;x+=4)c.set(x,85,0,"sea_lantern");
  for(int s:new int[]{-1,1})for(int z=5;z<=17;z++)for(int x=-78;x<=-71;x++)c.set(x,82,s*z,x==-78||x==-71||z==11?"iron_block":"blue_stained_glass");
  for(int s:new int[]{-1,1})c.fill(-75,82,s*4,-74,82,s*5,"iron_block");
  c.fill(-66,80,-1,-63,80,1,"iron_block");c.fill(-66,81,0,-66,82,0,"air");c.fill(-66,81,-1,-66,82,1,"air");
  c.set(-84,82,0,"redstone_lamp");c.set(-85,82,0,"end_rod[facing=west]");
  // the ringed planet, a moon, a blue world and a sun
  sphere(c,56,66,0,16,(x,y,z)->{
   int band=Math.floorMod((y-50)/3+(int)(noise(x/6.0,z/6.0,41)*2),6);
   if(Math.hypot(x-62,(y-62)*1.6)<4&&z<-8)return "red_terracotta";
   return new String[]{"orange_terracotta","yellow_terracotta","white_terracotta","brown_terracotta","light_gray_terracotta","orange_terracotta"}[band];
  });
  for(int x=56-30;x<=56+30;x++)for(int z=-30;z<=30;z++){
   double d=Math.hypot(x-56,z);
   if(d>=21&&d<=29&&hash(x,z,51)%7!=0)c.set(x,66,z,d<23?"smooth_sandstone":d<26?"light_gray_concrete":"sandstone");
  }
  sphere(c,-34,112,-52,7,(x,y,z)->hash(x,y+z,61)%9==0?"andesite":noise(x/2.0,z/2.0,62)>0.7?"gray_concrete":"light_gray_concrete");
  sphere(c,-62,58,58,10,(x,y,z)->Math.abs(y-58)>8?"white_concrete":noise(x/5.0,z/5.0+y/7.0,71)>0.55?"lime_concrete":noise(x/3.0,z/3.0,72)>0.8?"white_concrete":"blue_concrete");
  sphere(c,70,122,-70,7,(x,y,z)->hash(x,y,z)%5==0?"glowstone":hash(x,z,y)%3==0?"ochre_froglight":"shroomlight");
  // asteroids, a comet with its tail, wisps of nebula
  for(int i=0;i<60;i++){
   int ax=-80+hash(i,1,81)%160,ay=44+hash(i,2,82)%88,az=-80+hash(i,3,83)%160;
   if(Math.hypot(ax-56,az)<32&&Math.abs(ay-66)<20)continue;
   asteroid(c,ax,ay,az,1.5+hash(i,4,84)%30/10.0,i);
  }
  for(int k=0;k<22;k++){
   int x=-40+k*2,y=124-k/2,z=40+k;
   c.set(x,y,z,k==0?"sea_lantern":k<4?"packed_ice":k<10?"light_blue_stained_glass":"white_stained_glass");
   if(k<8)for(int[] d:new int[][]{{0,1,0},{0,-1,0},{0,0,1}})c.soft(x+d[0],y+d[1],z+d[2],k<3?"packed_ice":"light_blue_stained_glass");
  }
  for(int i=0;i<5;i++){
   int nx=-60+hash(i,7,91)%120,ny=60+hash(i,8,92)%60,nz=-60+hash(i,9,93)%120;
   for(int x=-7;x<=7;x++)for(int y=-3;y<=3;y++)for(int z=-7;z<=7;z++)
    if(x*x/49.0+y*y/9.0+z*z/49.0<1&&noise((nx+x)/3.0,(nz+z)/3.0+y,94)>0.62)c.soft(nx+x,ny+y,nz+z,i%2==0?"magenta_stained_glass":"purple_stained_glass");
  }
  clearAir(c,L);
  for(int i=0;i<L.pads.size();i++){
   var p=L.pads.get(i);
   switch(p[3]){
    case START,CHECK->{
     for(var q:cells(p)){boolean mid=q[0]==p[0]&&q[1]==p[2];boolean corner=q[0]!=p[0]&&q[1]!=p[2];c.set(q[0],p[1],q[1],mid?"sea_lantern":corner?"light_blue_concrete":"white_concrete");}
     for(var q:cells(p))c.set(q[0],p[1]-1,q[1],"iron_block");
     for(int[] d:new int[][]{{-1,-1},{1,1},{-1,1},{1,-1}})c.set(p[0]+d[0],p[1]-2,p[2]+d[1],"end_rod[facing=down]");
     if(p[4]==1){
      // a satellite dish beside the lift's landing
      for(int a=-2;a<=2;a++)for(int b=0;b<=2;b++)if(a*a+b*b<=5)c.soft(p[0]+a,p[1]+1+b,p[2]+3+(b==0?0:1)-(Math.abs(a)==2?1:0),"light_gray_concrete");
      c.set(p[0],p[1]+2,p[2]+2,"lightning_rod[facing=north]");
     }
    }
    case FINISH->{
     for(var q:cells(p)){boolean mid=q[0]==p[0]&&q[1]==p[2];c.set(q[0],p[1],q[1],mid?"sea_lantern":"gold_block");}
     c.set(p[0]+1,p[1]+1,p[2]+1,"white_concrete");for(int y=1;y<=4;y++)c.set(p[0]+1,p[1]+1+y,p[2]+1,"iron_bars");
     c.set(p[0]+1,p[1]+5,p[2]+2,"red_wool");c.set(p[0]+1,p[1]+4,p[2]+2,"white_wool");c.set(p[0]+1,p[1]+5,p[2]+3,"white_wool");c.set(p[0]+1,p[1]+4,p[2]+3,"blue_wool");
    }
    case LIFT->{
     c.set(p[0],p[1],p[2],"verdant_froglight");
     for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)if(dx!=0||dz!=0)c.set(p[0]+dx,p[1],p[2]+dz,"lime_stained_glass");
     c.set(p[0],p[1]-1,p[2],"iron_block");c.set(p[0],p[1]-2,p[2],"end_rod[facing=down]");
    }
    case WIDE->{
     for(var q:cells(p))c.set(q[0],p[1],q[1],ROCK[hash(q[0],q[1],5)%ROCK.length]);
     for(int dx=-1;dx<=2;dx++)for(int dz=-1;dz<=2;dz++)for(int dy=1;dy<=3;dy++)
      if((dx-0.5)*(dx-0.5)+(dz-0.5)*(dz-0.5)+dy*dy*0.9<4.5)c.set(p[0]+dx,p[1]-dy,p[2]+dz,ROCK[hash(dx+p[0],dz+p[2],dy)%ROCK.length]);
    }
    default->{
     c.set(p[0],p[1],p[2],ROCK[hash(p[0],p[2],3)%ROCK.length]);
     for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)for(int dy=1;dy<=2;dy++)
      if(dx*dx+dz*dz+dy*dy<=2+hash(dx+p[0],dz,dy)%2)c.set(p[0]+dx,p[1]-dy,p[2]+dz,ROCK[hash(dx,dz+p[2],dy)%ROCK.length]);
    }
   }
  }
  c.biome(-90,-90,90,90,"minecraft:the_end");
  return c;
 }
 static String starry(int a,int b,int salt){
  int h=hash(a,b,salt*977);
  return h%113==0?"sea_lantern":h%113==1?"white_concrete":h%331==2?"pearlescent_froglight":h%419==3?"glowstone":"black_concrete";
 }
 /** A spiral galaxy on the north wall, centred high up. */
 static String galaxy(int x,int y){
  double gx=x+20,gy=y-18;
  double r=Math.hypot(gx,gy*1.4),a=Math.atan2(gy*1.4,gx);
  if(r<4)return r<2?"sea_lantern":"white_concrete";
  if(r<30){
   double arm=Math.cos(2*(a-Math.log(r)*1.6));
   if(arm>0.72)return r<12?"pearlescent_froglight":hash(x,y,11)%3==0?"white_concrete":"light_blue_concrete";
   if(arm>0.55)return r<16?"purple_concrete":"blue_concrete";
  }
  return starry(x,y,6);
 }
 interface Shade{String at(int x,int y,int z);}
 static void sphere(MapCanvas c,int cx,int cy,int cz,int r,Shade s){
  for(int x=-r;x<=r;x++)for(int y=-r;y<=r;y++)for(int z=-r;z<=r;z++){
   double d=x*x+y*y+z*z;
   if(d<=r*r+r*0.8&&d>=(r-2)*(r-2))c.set(cx+x,cy+y,cz+z,s.at(cx+x,cy+y,cz+z));
  }
 }
 static void asteroid(MapCanvas c,int ax,int ay,int az,double r,int seed){
  int n=(int)Math.ceil(r)+1;
  for(int x=-n;x<=n;x++)for(int y=-n;y<=n;y++)for(int z=-n;z<=n;z++){
   double d=Math.sqrt(x*x+y*y*1.3+z*z)+noise((ax+x)/2.0,(az+z)/2.0+y,seed)*1.2;
   if(d<=r)c.soft(ax+x,ay+y,az+z,ROCK[hash(ax+x,az+z,ay+y)%ROCK.length]);
  }
  if(r>3)c.set(ax,ay+(int)r,az,"air");
 }

 // ================================================================== Rooftops

 static final int ROOF_X=-1024,STREET=64;
 /** One roof on the route: {x1, z1, x2, z2, top, how you get on it (0 jump, 1 ladder, 2 beam), style}. */
 static List<int[]> roofs(){
  var out=new ArrayList<int[]>();
  var rnd=new Random(8817);
  int[] first={-52,-52,-45,-45,76,0,0};
  out.add(first);
  int dir=1; // east
  int top=76;
  int[][] D={{0,-1},{1,0},{0,1},{-1,0}};
  for(int i=1;i<16&&out.size()<15;i++){
   var a=out.get(out.size()-1);
   boolean placed=false;
   for(int tries=0;tries<60&&!placed;tries++){
    int nd=tries<20?dir:tries<40?Math.floorMod(dir+(rnd.nextBoolean()?1:-1),4):Math.floorMod(dir+(tries%2==0?1:3),4);
    int kind=rnd.nextInt(10)<2?1:rnd.nextInt(10)<2?2:0;
    int dy=kind==1?3+rnd.nextInt(3):kind==2?rnd.nextInt(2):rnd.nextInt(10)<4?1:rnd.nextInt(10)<5?0:-(1+rnd.nextInt(2));
    if(top+dy>118)dy=-2;
    int gap=kind==1?1:kind==2?5+rnd.nextInt(2):dy>0?2:2+rnd.nextInt(2);
    int len=5+rnd.nextInt(5),wid=5+rnd.nextInt(4);
    int[] d=D[nd];
    int ax1=a[0],az1=a[1],ax2=a[2],az2=a[3];
    int x1,z1,x2,z2;
    // lateral: overlap the previous roof by at least 4
    if(d[0]!=0){
     int start=d[0]>0?ax2+gap+1:ax1-gap-len;
     x1=start;x2=start+len-1;
     int mz=(az1+az2)/2+rnd.nextInt(5)-2;
     z1=mz-wid/2;z2=z1+wid-1;
     if(Math.min(z2,az2)-Math.max(z1,az1)<3)continue;
    }else{
     int start=d[1]>0?az2+gap+1:az1-gap-len;
     z1=start;z2=start+len-1;
     int mx=(ax1+ax2)/2+rnd.nextInt(5)-2;
     x1=mx-wid/2;x2=x1+wid-1;
     if(Math.min(x2,ax2)-Math.max(x1,ax1)<3)continue;
    }
    if(Math.max(Math.abs(x1),Math.abs(x2))>54||Math.max(Math.abs(z1),Math.abs(z2))>54)continue;
    boolean clash=false;
    for(int j=0;j<out.size()-1;j++){
     var b=out.get(j);
     if(x1<=b[2]+3&&x2>=b[0]-3&&z1<=b[3]+3&&z2>=b[1]-3){clash=true;break;}
    }
    if(clash)continue;
    top+=dy;
    out.add(new int[]{x1,z1,x2,z2,top,kind,rnd.nextInt(6),nd});
    dir=nd;placed=true;
   }
   if(!placed)break;
  }
  // the last roof is the tower with the helipad: raise it so it stands out
  return out;
 }
 static Course rooftops(){
  var rs=roofs();
  int n=rs.size();
  var cps=new ArrayList<int[]>();
  for(int i=0;i<n;i++){
   if(i!=0&&i!=n-1&&i%3!=0)continue;
   var r=rs.get(i);
   int cx=(r[0]+r[2])/2,cz=(r[1]+r[3])/2;
   int to=Math.min(n-1,i+3),low=r[4];
   for(int j=i;j<=to;j++)low=Math.min(low,rs.get(j)[4]);
   var nx=rs.get(Math.min(n-1,i+1));
   float yaw=(float)Math.toDegrees(Math.atan2((nx[1]+nx[3])/2.0-cz,(nx[0]+nx[2])/2.0-cx))-90;
   int rad=Math.max(1,Math.min(r[2]-r[0],r[3]-r[1])/2-1);
   cps.add(new int[]{cx+ROOF_X,r[4]+1,cz+Z,Math.round(yaw),low-5,rad});
  }
  return new Course("rooftops","Rooftops","parkour","Run the city's roofs: hop the vents, cross the alleys and beams, climb the fire escapes to the helipad.",
    false,ROOF_X,64,1,cps.toArray(new int[0][]),0,false,new int[0][],"oak",ParkourMaps::drawRooftops);
 }
 static final String[][] FACADE={{"bricks","stone_bricks","gray_stained_glass"},{"light_gray_concrete","white_concrete","light_blue_stained_glass"},
  {"white_terracotta","light_gray_terracotta","cyan_stained_glass"},{"polished_andesite","smooth_stone","black_stained_glass"},
  {"deepslate_bricks","polished_deepslate","yellow_stained_glass"},{"cyan_terracotta","white_concrete","light_blue_stained_glass"},
  {"smooth_sandstone","cut_sandstone","brown_stained_glass"},{"red_terracotta","bricks","gray_stained_glass"}};
 static MapCanvas drawRooftops(){
  var c=new MapCanvas(64,44,150);
  var rs=roofs();
  // the island and the streets
  for(int x=-64;x<=64;x++)for(int z=-64;z<=64;z++){
   int edge=Math.max(Math.abs(x),Math.abs(z));
   int depth=6+(64-edge)/3+(int)(noise(x/6.0,z/6.0,11)*4);
   c.fill(x,STREET-depth,z,x,STREET-1,z,edge>60?"stone":"andesite");
   c.set(x,STREET,z,edge>=60?"stone_bricks":"gray_concrete");
  }
  boolean[][] used=new boolean[129][129];
  for(var r:rs)mark(used,r[0]-2,r[1]-2,r[2]+2,r[3]+2);
  // route buildings first, then the city round them
  for(int i=0;i<rs.size();i++){
   var r=rs.get(i);
   tower(c,r[0],r[1],r[2],r[3],r[4],FACADE[r[6]%FACADE.length],i==rs.size()-1);
  }
  var rnd=new Random(4411);
  for(int gx=-58;gx<=50;gx+=12)for(int gz=-58;gz<=50;gz+=12){
   int x1=gx+rnd.nextInt(3),z1=gz+rnd.nextInt(3),x2=gx+7+rnd.nextInt(3),z2=gz+7+rnd.nextInt(3);
   if(any(used,x1-1,z1-1,x2+1,z2+1))continue;
   mark(used,x1,z1,x2,z2);
   // a building beside the route stays well below its roofs, so a fall there is a fall (back to the checkpoint)
   int near=99,cap=999;
   for(var r:rs){
    int d=Math.max(Math.max(r[0]-x2,x1-r[2]),Math.max(r[1]-z2,z1-r[3]));
    near=Math.min(near,d);
    if(d<12)cap=Math.min(cap,r[4]-12);
   }
   int top=Math.min(cap,STREET+10+rnd.nextInt(near<6?14:34));
   if(top<STREET+6)continue;
   tower(c,x1,z1,x2,z2,top,FACADE[rnd.nextInt(FACADE.length)],false);
  }
  // street life: lamps, cars and trees on free ground
  for(int i=0;i<60;i++){
   int x=-58+rnd.nextInt(116),z=-58+rnd.nextInt(116);
   if(any(used,x-1,z-1,x+4,z+2))continue;
   int k=i%4;
   if(k==0)CityMap.lamp(c,x,z);
   else if(k==1){CityMap.car(c,x,z,false,new String[]{"red_concrete","light_blue_concrete","white_concrete","lime_concrete","orange_concrete"}[rnd.nextInt(5)]);}
   else if(k==2){c.set(x,STREET,z,"grass_block");CityMap.tree(c,x,STREET+1,z,"oak",4);}
   else{c.set(x,STREET,z,"white_concrete");c.set(x+1,STREET,z,"white_concrete");c.set(x+2,STREET,z,"white_concrete");}
   mark(used,x-1,z-1,x+4,z+2);
  }
  // the route's connections: fire-escape ladders and plank beams
  for(int i=1;i<rs.size();i++){
   var a=rs.get(i-1);var b=rs.get(i);
   int[] d={Integer.signum(((b[0]+b[2])-(a[0]+a[2]))*(b[7]%2==1?1:0)),Integer.signum(((b[1]+b[3])-(a[1]+a[3]))*(b[7]%2==0?1:0))};
   int ox1=Math.max(a[0],b[0]),ox2=Math.min(a[2],b[2]),oz1=Math.max(a[1],b[1]),oz2=Math.min(a[3],b[3]);
   if(b[5]==1){
    // a ladder up the new building's near wall, in the gap, from below the old roof to the new roof
    String face=d[0]>0?"west":d[0]<0?"east":d[1]>0?"north":"south";
    int lx=d[0]>0?b[0]-1:d[0]<0?b[2]+1:(ox1+ox2)/2,lz=d[1]>0?b[1]-1:d[1]<0?b[3]+1:(oz1+oz2)/2;
    for(int k=-1;k<=1;k++){
     int px=lx+(d[0]==0?k:0),pz=lz+(d[1]==0?k:0);
     for(int y=a[4]-2;y<=b[4];y++)c.set(px,y,pz,"ladder[facing="+face+"]");
    }
   }else if(b[5]==2){
    int y=Math.min(a[4],b[4]);
    if(d[0]!=0){int z=(oz1+oz2)/2;for(int x=Math.min(a[2],b[2])+1;x<Math.max(a[0],b[0]);x++)c.set(x,y,z,"stripped_spruce_log[axis=x]");}
    else{int x=(ox1+ox2)/2;for(int z=Math.min(a[3],b[3])+1;z<Math.max(a[1],b[1]);z++)c.set(x,y,z,"stripped_spruce_log[axis=z]");}
   }
  }
  // the island's edge: a low wall with lamps
  for(int a=-64;a<=64;a++)for(int[] q:new int[][]{{a,-64},{a,64},{-64,a},{64,a}}){
   c.set(q[0],STREET+1,q[1],Math.floorMod(a,8)==0?"stone_bricks":"stone_brick_wall");
   if(Math.floorMod(a,8)==0){c.set(q[0],STREET+2,q[1],"stone_brick_wall");c.set(q[0],STREET+3,q[1],"lantern[hanging=false]");}
  }
  c.biome(-64,-64,64,64,"minecraft:plains");
  return c;
 }
 static void mark(boolean[][] u,int x1,int z1,int x2,int z2){
  for(int x=Math.max(-64,x1);x<=Math.min(64,x2);x++)for(int z=Math.max(-64,z1);z<=Math.min(64,z2);z++)u[x+64][z+64]=true;
 }
 static boolean any(boolean[][] u,int x1,int z1,int x2,int z2){
  if(x1<-62||z1<-62||x2>62||z2>62)return true;
  for(int x=x1;x<=x2;x++)for(int z=z1;z<=z2;z++)if(u[x+64][z+64])return true;
  return false;
 }
 /**
  * A tower from the street to a flat roof at top (you stand at top + 1): walls with a grid of windows, a trim band
  * every floor, lit floors inside, a ground-floor shop front with an awning. On the roof: a slab parapet, an air
  * vent or two to hop, a water tower in a corner, an antenna; the last roof gets a helipad instead.
  */
 static void tower(MapCanvas c,int x1,int z1,int x2,int z2,int top,String[] st,boolean helipad){
  String wall=st[0],trim=st[1],glass=st[2];
  for(int y=STREET+1;y<top;y++){
   int f=(y-STREET)%4;
   for(int x=x1;x<=x2;x++)for(int z=z1;z<=z2;z++){
    boolean edge=x==x1||x==x2||z==z1||z==z2;
    if(!edge){
     if(f==0)c.set(x,y,z,"smooth_stone");
     else if(f==3&&Math.floorMod(x-x1,4)==2&&Math.floorMod(z-z1,4)==2)c.set(x,y,z,"sea_lantern");
     continue;
    }
    boolean corner=(x==x1||x==x2)&&(z==z1||z==z2);
    int along=(x==x1||x==x2)?z-z1:x-x1;
    String b=corner||f==0?trim:(f==1||f==2)&&Math.floorMod(along,3)!=0?glass:wall;
    c.set(x,y,z,b);
   }
  }
  c.fill(x1,top,z1,x2,top,z2,"smooth_stone");
  c.walls(x1,top,z1,x2,top,z2,trim);
  // shop front: big windows and an awning on the street side
  for(int x=x1+1;x<x2;x++){c.set(x,STREET+2,z2,"glass");c.set(x,STREET+3,z2,"glass");c.set(x,STREET+5,z2+1,Math.floorMod(x,2)==0?"red_wool":"white_wool");}
  c.set((x1+x2)/2,STREET+1,z2,"air");c.set((x1+x2)/2,STREET+2,z2,"air");
  int w=x2-x1,d=z2-z1;
  if(helipad){
   for(int x=x1+1;x<x2;x++)for(int z=z1+1;z<z2;z++)c.set(x,top,z,"gray_concrete");
   int mx=(x1+x2)/2,mz=(z1+z2)/2;
   for(int k=-2;k<=2;k++){c.set(mx-1,top,mz+k,"yellow_concrete");c.set(mx+1,top,mz+k,"yellow_concrete");}
   c.set(mx,top,mz,"yellow_concrete");
   for(int[] q:new int[][]{{x1,z1},{x2,z1},{x1,z2},{x2,z2}})c.set(q[0],top+1,q[1],"sea_lantern");
   return;
  }
  // parapet of slabs (you can step over it), a vent to hop, a water tower in the far corner, an antenna
  for(int z=z1;z<=z2;z++){c.set(x1,top+1,z,"smooth_stone_slab[type=bottom]");c.set(x2,top+1,z,"smooth_stone_slab[type=bottom]");}
  for(int x=x1;x<=x2;x++)c.set(x,top+1,z1,"smooth_stone_slab[type=bottom]");
  int h=hash(x1,z1,77);
  if(w>=5&&d>=5){
   int vx=x1+2+h%Math.max(1,w-4),vz=z1+2+(h/7)%Math.max(1,d-4);
   c.set(vx,top+1,vz,"light_gray_concrete");c.set(vx,top+2,vz,"iron_trapdoor[half=bottom]");
  }
  if(w>=6&&d>=6&&h%3!=0){
   int tx=x2-2,tz=z1+1;
   for(int[] q:new int[][]{{0,0},{1,0},{0,1},{1,1}})for(int y=top+1;y<=top+3;y++)c.set(tx+q[0]-(q[0]==1?0:0),y,tz+q[1],"spruce_fence");
   for(int y=top+4;y<=top+7;y++)for(int a=0;a<=1;a++)for(int b=0;b<=1;b++)c.set(tx+a,y,tz+b,y==top+7?"dark_oak_slab[type=bottom]":"spruce_planks");
  }
  if(h%4==1){c.set(x1+1,top+1,z2-1,"iron_bars");c.set(x1+1,top+2,z2-1,"iron_bars");c.set(x1+1,top+3,z2-1,"lightning_rod");}
 }

 // ================================================================== Ancient City

 static final int ANCIENT_X=0,FLOOR=40;
 static Line ancientLine(){
  var L=new Line(7713,0,41,46,0);
  L.every=7;
  L.through(new int[]{14,43,40},new int[]{28,45,26},new int[]{34,47,8},new int[]{24,49,-8},new int[]{8,50,-2},
   new int[]{-10,52,6},new int[]{-26,54,2},new int[]{-36,56,-14},new int[]{-26,58,-28},new int[]{-14,59,-26});
  L.finish(new int[]{-2,60,-30});
  return L;
 }
 static Course ancient(){
  return parkour("ancient","Ancient City","Climb the deepslate columns of a city under the earth, up to the top of the great gate.",
    ANCIENT_X,64,1,ancientLine(),4,0,false,ParkourMaps::drawAncient);
 }
 static MapCanvas drawAncient(){
  var c=new MapCanvas(64,26,124);
  var L=ancientLine();
  int F=FLOOR;
  // the cavern: walls, a dome with an oculus, the paved city floor with sculk
  for(int x=-64;x<=64;x++)for(int z=-64;z<=64;z++){
   double rho=Math.hypot(x,z);
   if(rho>64.5)continue;
   double wall=53+noise(x/5.0,z/5.0,21)*5;
   // the hill tapers underneath and its outside is rough rock
   double out=60.5+noise(Math.atan2(z,x)*9,0,26)*2.5;
   for(int y=27;y<F;y++)if(rho<=33+(y-27)*2.4+noise(x/6.0,z/6.0,25)*5)c.set(x,y,z,hash(x,z,22)%5==0?"tuff":"deepslate");
   if(rho>out+noise(Math.atan2(z,x)*9,F/6.0,27)*2)continue;
   if(rho>=wall){
    for(int y=F;y<=110;y++)if(rho<=out+noise(Math.atan2(z,x)*9,y/6.0,27)*2.5)c.set(x,y,z,cave(x,y,z));
    continue;
   }
   int k=hash(x,z,23);
   boolean grid=Math.floorMod(x,8)==0||Math.floorMod(z,8)==0;
   c.set(x,F,z,noise(x/7.0,z/7.0,24)>0.68?"sculk":grid?"deepslate_bricks":k%7==0?"polished_deepslate":"deepslate_tiles");
   double dome=100+(53-rho)*0.35;
   if(rho>13)for(int y=(int)dome;y<=(int)dome+4;y++)c.set(x,y,z,cave(x,y,z));
   else if(rho>11)c.set(x,(int)dome,z,"reinforced_deepslate");
  }
  // light from above through the oculus, and soul lanterns hanging from the dome on chains
  for(int i=0;i<18;i++){
   double a=i*20*Math.PI/180,rr=18+hash(i,1,31)%28;
   int x=(int)(Math.cos(a)*rr),z=(int)(Math.sin(a)*rr);
   int y0=(int)(100+(53-Math.hypot(x,z))*0.35)-1;
   int len=4+hash(i,2,32)%9;
   for(int y=y0;y>y0-len;y--)c.set(x,y,z,"iron_chain");
   c.set(x,y0-len,z,"soul_lantern[hanging=true]");
  }
  gate(c,0,-30);
  // towers, houses and colonnades: only where they stand clear of the line
  int[][] towers={{-40,30},{40,-36},{-44,-38},{20,-46},{44,22},{-16,30},{-48,10},{48,-6},{10,22},{-30,-46}};
  for(int i=0;i<towers.length;i++){
   int tx=towers[i][0],tz=towers[i][1];
   int half=i<5?4:3;
   if(clear(L,tx,tz,half+4))ancientTower(c,tx,tz,half,F+(i<5?20+i*2:9+i),i);
  }
  for(int i=0;i<24;i++){
   double a=i*15*Math.PI/180;
   int x=(int)Math.round(Math.cos(a)*48),z=(int)Math.round(Math.sin(a)*48);
   if(!clear(L,x,z,4))continue;
   c.fill(x,F+1,z,x,F+8,z,"deepslate_tiles");c.set(x,F+1,z,"chiseled_deepslate");c.set(x,F+9,z,"polished_deepslate");
   c.set(x,F+10,z,"soul_lantern[hanging=false]");
  }
  for(int i=0;i<70;i++){
   int x=-50+hash(i,4,41)%100,z=-50+hash(i,5,42)%100;
   if(!c.air(x,F+1,z)||Math.hypot(x,z)>50||!clear(L,x,z,2))continue;
   int k=i%7;
   c.set(x,F+1,z,k==0?"sculk_catalyst":k==1?"sculk_sensor":k==2?"sculk_shrieker":k==3?"soul_campfire[lit=true]":k==4?"candle[candles=3,lit=true]":k==5?"sculk":"soul_lantern[hanging=false]");
  }
  clearAir(c,L);
  // columns: every pad stands on a deepslate column from the floor, a soul torch on its far side
  for(int i=0;i<L.pads.size();i++){
   var p=L.pads.get(i);
   if(p[3]==LADDER){ladder(c,p,"deepslate_tiles");}
   for(var q:cells(p)){
    for(int y=F+1;y<p[1];y++)c.set(q[0],y,q[1],Math.floorMod(y-F,6)==0?"chiseled_deepslate":(q[0]+q[1])%2==0?"deepslate_tiles":"polished_deepslate");
    c.set(q[0],F+1,q[1],"deepslate_bricks");
   }
   switch(p[3]){
    case START,CHECK->{for(var q:cells(p))c.set(q[0],p[1],q[1],q[0]==p[0]&&q[1]==p[2]?"sculk_catalyst":"polished_deepslate");flag(c,L,i,"deepslate_tile_wall","soul_lantern[hanging=false]");}
    case FINISH->{for(var q:cells(p))c.set(q[0],p[1],q[1],q[0]==p[0]&&q[1]==p[2]?"sea_lantern":"gold_block");}
    case WIDE->{for(var q:cells(p))c.set(q[0],p[1],q[1],"chiseled_deepslate");}
    default->c.set(p[0],p[1],p[2],hash(p[0],p[2],1)%3==0?"reinforced_deepslate":"polished_deepslate");
   }
   if(p[3]==PAD||p[3]==WIDE){
    // a soul torch on the column's side away from the next pad, just under the top
    var n=L.pads.get(Math.min(i+1,L.pads.size()-1));
    int sx=Line.cx(n)>Line.cx(p)?-1:1;
    int tx=p[0]+(sx<0?-1:(p[3]==WIDE?2:1));
    if(c.air(tx,p[1]-1,p[2]))c.set(tx,p[1]-1,p[2],"soul_wall_torch[facing="+(sx<0?"west":"east")+"]");
   }
  }
  // moss and azaleas over the top of the hill
  for(int x=-64;x<=64;x++)for(int z=-64;z<=64;z++){
   if(Math.hypot(x,z)<13)continue;
   for(int y=123;y>96;y--){
    if(c.air(x,y,z))continue;
    c.set(x,y,z,"moss_block");
    int h=hash(x,z,28);
    if(h%9==0)c.soft(x,y+1,z,h%2==0?"azalea":"flowering_azalea");
    else if(h%4==0)c.soft(x,y+1,z,"moss_carpet");
    break;
   }
  }
  c.biome(-64,-64,64,64,"minecraft:deep_dark");
  return c;
 }
 static boolean clear(Line L,int x,int z,double r){
  for(var p:L.pads)if(Math.hypot(Line.cx(p)-x-.5,Line.cz(p)-z-.5)<r+Line.half(p[3])+1.5)return false;
  return true;
 }
 static String cave(int x,int y,int z){
  double n=noise(x/4.0+y/9.0,z/4.0,25);
  int k=hash(x,z,y);
  return n>0.75?"sculk":n<0.18?"tuff":k%11==0?"cobbled_deepslate":k%17==0?"smooth_basalt":"deepslate";
 }
 /** The great gate: two legs and a lintel of reinforced deepslate, tile and brick dressing, soul lanterns. */
 static void gate(MapCanvas c,int gx,int gz){
  int F=FLOOR,top=F+20;
  for(int x=gx-13;x<=gx+13;x++)for(int z=gz-3;z<=gz+3;z++)c.set(x,F,z,"polished_deepslate");
  for(int s:new int[]{-1,1}){
   int lx=gx+s*9;
   for(int x=lx-2;x<=lx+2;x++)for(int z=gz-2;z<=gz+2;z++)for(int y=F+1;y<=top;y++){
    boolean edge=Math.abs(x-lx)==2||Math.abs(z-gz)==2;
    c.set(x,y,z,edge&&Math.floorMod(y-F,5)!=0?"deepslate_bricks":edge?"chiseled_deepslate":"reinforced_deepslate");
   }
   for(int z=gz-2;z<=gz+2;z++){c.set(lx-3,F+1,z,stairs("deepslate_brick","east",false));c.set(lx+3,F+1,z,stairs("deepslate_brick","west",false));}
   c.set(lx-s*3,F+12,gz-3,"soul_lantern[hanging=false]");c.set(lx-s*3,F+12,gz+3,"soul_lantern[hanging=false]");
   c.set(lx-s*3,F+11,gz-3,"deepslate_tile_slab[type=top]");c.set(lx-s*3,F+11,gz+3,"deepslate_tile_slab[type=top]");
  }
  for(int x=gx-12;x<=gx+12;x++)for(int z=gz-2;z<=gz+2;z++)for(int y=top-3;y<=top;y++){
   boolean face=Math.abs(z-gz)==2;
   c.set(x,y,z,y==top?"polished_deepslate":face&&y==top-3?"deepslate_tile_slab[type=top]":face?"deepslate_tiles":"reinforced_deepslate");
  }
  // the inner frame: tiles stepping in, the opening of deep blue
  for(int x=gx-6;x<=gx+6;x++){c.set(x,top-4,gz,stairs("deepslate_tile","north",true));}
  for(int y=F+1;y<top-4;y++){c.set(gx-6,y,gz,"deepslate_tile_wall");c.set(gx+6,y,gz,"deepslate_tile_wall");}
  for(int x=gx-5;x<=gx+5;x++)c.set(x,F+1,gz,"sculk");
  c.set(gx,top-5,gz,"soul_lantern[hanging=true]");
 }
 static void ancientTower(MapCanvas c,int tx,int tz,int half,int top,int k){
  int F=FLOOR;
  for(int x=tx-half;x<=tx+half;x++)for(int z=tz-half;z<=tz+half;z++)for(int y=F+1;y<=top;y++){
   boolean edge=Math.abs(x-tx)==half||Math.abs(z-tz)==half;
   boolean corner=Math.abs(x-tx)==half&&Math.abs(z-tz)==half;
   if(!edge){if(Math.floorMod(y-F,6)==0)c.set(x,y,z,"deepslate_tiles");continue;}
   int along=Math.abs(x-tx)==half?z-tz:x-tx;
   boolean window=!corner&&Math.floorMod(y-F,6)>=2&&Math.floorMod(y-F,6)<=3&&along==0;
   c.set(x,y,z,corner?"polished_deepslate":window?"air":Math.floorMod(y-F,6)==0?"chiseled_deepslate":"deepslate_bricks");
  }
  for(int y=F+3;y<top;y+=6)c.set(tx,y,tz,"soul_lantern[hanging=false]");
  for(int x=tx-half-1;x<=tx+half+1;x++)for(int z=tz-half-1;z<=tz+half+1;z++){
   boolean rim=Math.abs(x-tx)==half+1||Math.abs(z-tz)==half+1;
   c.set(x,top+1,z,rim?"deepslate_tile_slab[type=bottom]":"deepslate_tiles");
   if(rim&&(x+z)%2==0)c.set(x,top+2,z,"deepslate_brick_wall");
  }
  c.set(tx,top+2,tz,"soul_campfire[lit=true]");
  for(int x=tx-half;x<=tx+half;x++){c.set(x,F+1,tz-half-1,stairs("deepslate_brick","south",false));}
 }

 // ================================================================== shared scenery

 /** A floating island: a flat top of `surface` (radius r, ragged), a rocky underside tapering down. */
 static void island(MapCanvas c,int ix,int iz,int r,int top,String surface){
  for(int x=-r-2;x<=r+2;x++)for(int z=-r-2;z<=r+2;z++){
   double d=Math.hypot(x,z)+noise((ix+x)/4.0,(iz+z)/4.0,11)*3-1.5;
   if(d>r)continue;
   int depth=3+(int)((r-d)*0.9)+(int)(noise((ix+x)/3.0,(iz+z)/3.0,12)*4);
   for(int y=top-depth;y<=top;y++){
    String b=y==top?surface:y>top-3?"dirt":hash(x,y,z)%6==0?"andesite":hash(x,z,y)%9==0?"tuff":"stone";
    c.set(ix+x,y,iz+z,b);
   }
  }
 }
 static void cloud(MapCanvas c,int x,int y,int z,int s){
  for(int dx=-s*2;dx<=s*2;dx++)for(int dz=-s;dz<=s;dz++)for(int dy=-1;dy<=1;dy++){
   double e=dx*dx/(4.0*s*s)+dz*dz/(double)(s*s)+dy*dy/1.5;
   if(e<1&&noise((x+dx)/2.0,(z+dz)/2.0,dy+5)>0.25)c.soft(x+dx,y+dy,z+dz,dy<0?"white_concrete_powder":"white_wool");
  }
 }
 /** A falling star: a glowing head and a tail of rods and glass, diving down and in. */
 static void star(MapCanvas c,int x,int y,int z,int k){
  c.set(x,y,z,"sea_lantern");
  for(String f:new String[]{"up","down","east","west","north","south"}){
   int[] d=f.equals("up")?new int[]{0,1,0}:f.equals("down")?new int[]{0,-1,0}:f.equals("east")?new int[]{1,0,0}:f.equals("west")?new int[]{-1,0,0}:f.equals("north")?new int[]{0,0,-1}:new int[]{0,0,1};
   c.soft(x+d[0],y+d[1],z+d[2],"end_rod[facing="+f+"]");
  }
  int sx=x>0?1:-1,sz=z>0?1:-1;
  for(int i=2;i<11;i++)c.soft(x+sx*i,y+i,z+sz*(i/2),i<5?"white_stained_glass":i<8?"light_blue_stained_glass":"purple_stained_glass");
 }
 static void cherry(MapCanvas c,int x,int top,int z,int h){
  for(int i=1;i<=h;i++)c.set(x,top+i,z,"cherry_log[axis=y]");
  c.set(x+1,top+h-1,z,"cherry_log[axis=x]");c.set(x+2,top+h,z,"cherry_log[axis=y]");
  for(int dx=-4;dx<=4;dx++)for(int dz=-4;dz<=4;dz++)for(int dy=-1;dy<=2;dy++){
   double d=dx*dx/16.0+dz*dz/16.0+(dy-0.3)*(dy-0.3)/3.2;
   if(d<1&&hash(x+dx,z+dz,dy+40)%7!=0)c.soft(x+dx,top+h+dy,z+dz,"cherry_leaves[persistent=true]");
  }
 }
}
