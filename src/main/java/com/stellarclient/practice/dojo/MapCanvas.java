package com.stellarclient.practice.dojo;
import java.util.*;
import com.stellarclient.practice.hub.HubItems;
import com.stellarclient.practice.hub.HubTerrain;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A map drawn in memory before it goes into the world (OrbitMaps places it). Coordinates are local: x and z
 * from the map's centre (-r to r), y as in the world. Blocks are named as in commands ("oak_stairs[facing=north]");
 * a name this Minecraft version doesn't know falls back like the hub data does (HubTerrain.state), so builders
 * stick to blocks every supported version has. Unset cells are air.
 */
final class MapCanvas {
 final int r,ymin,ymax,side,tall;
 final short[] grid;
 final List<BlockState> palette=new ArrayList<>();
 final Map<String,Short> names=new HashMap<>();
 final List<HubItems.Removed> removed=new ArrayList<>();
 /** Wall signs to write after placing: x, y, z, then the text lines. */
 final List<Object[]> signs=new ArrayList<>();
 /** The biome per area, painted after placing: {x1,z1,x2,z2} local, and the biome id. */
 final List<Object[]> biomes=new ArrayList<>();
 MapCanvas(int r,int ymin,int ymax){
  this.r=r;this.ymin=ymin;this.ymax=ymax;side=2*r+1;tall=ymax-ymin+1;
  grid=new short[side*side*tall];
  palette.add(HubTerrain.state("minecraft:air",removed));names.put("air",(short)0);
 }
 short id(String name){
  Short k=names.get(name);
  if(k!=null)return k;
  var st=HubTerrain.state(name.indexOf(':')<0?"minecraft:"+name:name,removed);
  int i=palette.indexOf(st);
  if(i<0){palette.add(st);i=palette.size()-1;}
  names.put(name,(short)i);return (short)i;
 }
 boolean in(int x,int y,int z){return x>=-r&&x<=r&&z>=-r&&z<=r&&y>=ymin&&y<=ymax;}
 int index(int x,int y,int z){return ((y-ymin)*side+(z+r))*side+(x+r);}
 void set(int x,int y,int z,String b){if(in(x,y,z))grid[index(x,y,z)]=id(b);}
 void set(int x,int y,int z,short b){if(in(x,y,z))grid[index(x,y,z)]=b;}
 short raw(int x,int y,int z){return in(x,y,z)?grid[index(x,y,z)]:0;}
 BlockState at(int x,int y,int z){return palette.get(raw(x,y,z));}
 boolean air(int x,int y,int z){return at(x,y,z).isAir();}
 boolean is(int x,int y,int z,String b){return raw(x,y,z)==id(b);}
 /** Sets only where the cell is still air. */
 void soft(int x,int y,int z,String b){if(air(x,y,z))set(x,y,z,b);}
 void fill(int x1,int y1,int z1,int x2,int y2,int z2,String b){
  short k=id(b);
  for(int y=Math.min(y1,y2);y<=Math.max(y1,y2);y++)for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)set(x,y,z,k);
 }
 void softFill(int x1,int y1,int z1,int x2,int y2,int z2,String b){
  for(int y=Math.min(y1,y2);y<=Math.max(y1,y2);y++)for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)soft(x,y,z,b);
 }
 /** The four sides of a box, open top and bottom. */
 void walls(int x1,int y1,int z1,int x2,int y2,int z2,String b){
  fill(x1,y1,z1,x2,y2,z1,b);fill(x1,y1,z2,x2,y2,z2,b);fill(x1,y1,z1,x1,y2,z2,b);fill(x2,y1,z1,x2,y2,z2,b);
 }
 /** Replaces one block with another inside a box. */
 void swap(int x1,int y1,int z1,int x2,int y2,int z2,String from,String to){
  short a=id(from),b=id(to);
  for(int y=Math.min(y1,y2);y<=Math.max(y1,y2);y++)for(int z=Math.min(z1,z2);z<=Math.max(z1,z2);z++)for(int x=Math.min(x1,x2);x<=Math.max(x1,x2);x++)
   if(in(x,y,z)&&grid[index(x,y,z)]==a)grid[index(x,y,z)]=b;
 }
 /** Copies the north half (z<0) onto the south half, mirrored (stairs and doors turn round). */
 void mirrorZ(){mirror(true);}
 /** Copies the west half (x<0) onto the east half, mirrored. */
 void mirrorX(){mirror(false);}
 private void mirror(boolean z){
  Map<Short,Short> turned=new HashMap<>();
  Mirror m=z?Mirror.LEFT_RIGHT:Mirror.FRONT_BACK;
  for(int y=ymin;y<=ymax;y++)for(int a=-r;a<0;a++)for(int b=-r;b<=r;b++){
   int x=z?b:a,zz=z?a:b;
   short k=grid[index(x,y,zz)];
   short t=turned.computeIfAbsent(k,q->{
    var st=palette.get(q).mirror(m);int i=palette.indexOf(st);
    if(i<0){palette.add(st);i=palette.size()-1;}
    return (short)i;
   });
   if(z)grid[index(x,y,-zz)]=t;else grid[index(-x,y,zz)]=t;
  }
  for(var s:new ArrayList<>(signs)){
   int sx=(int)s[0],sz=(int)s[2];
   if(z?sz<0:sx<0){var m2=s.clone();m2[0]=z?sx:-sx;m2[2]=z?-sz:sz;signs.add(m2);}
  }
 }
 /** A wall sign (the block must be a wall sign) with up to four lines. */
 void sign(int x,int y,int z,String block,String... lines){set(x,y,z,block);signs.add(new Object[]{x,y,z,lines});}
 /** A wall sign with glowing text in a dye colour ("light_blue"). */
 void signIn(String color,int x,int y,int z,String block,String... lines){set(x,y,z,block);signs.add(new Object[]{x,y,z,lines,color});}
 void biome(int x1,int z1,int x2,int z2,String id){biomes.add(new Object[]{x1,z1,x2,z2,id});}

 // ------------------------------------------------------------------ naming helpers

 static String stairs(String wood,String facing,boolean top){return wood+"_stairs[facing="+facing+",half="+(top?"top":"bottom")+"]";}
 static String slab(String wood,boolean top){return wood+"_slab[type="+(top?"top":"bottom")+"]";}
 static String log(String wood,char axis){return wood+"[axis="+axis+"]";}
 static String facing(String block,String facing){return block+"[facing="+facing+"]";}
 static final String[] SIDES={"north","east","south","west"};
 static final int[][] STEP={{0,-1},{1,0},{0,1},{-1,0}};
 static String opposite(String f){return switch(f){case "north"->"south";case "south"->"north";case "east"->"west";default->"east";};}
 /** A small deterministic hash for scattering details: the same map every time. */
 static int hash(int x,int z,int salt){
  int h=x*73856093^z*19349663^salt*83492791;
  h^=h>>>13;h*=0x5bd1e995;h^=h>>>15;return h&0x7fffffff;
 }
 /** Smooth value noise in 0..1 for dunes and ground. */
 static double noise(double x,double z,int salt){
  int x0=(int)Math.floor(x),z0=(int)Math.floor(z);
  double fx=x-x0,fz=z-z0;
  fx=fx*fx*(3-2*fx);fz=fz*fz*(3-2*fz);
  double a=hash(x0,z0,salt)/(double)Integer.MAX_VALUE,b=hash(x0+1,z0,salt)/(double)Integer.MAX_VALUE;
  double c=hash(x0,z0+1,salt)/(double)Integer.MAX_VALUE,d=hash(x0+1,z0+1,salt)/(double)Integer.MAX_VALUE;
  return (a+(b-a)*fx)+((c+(d-c)*fx)-(a+(b-a)*fx))*fz;
 }
}
