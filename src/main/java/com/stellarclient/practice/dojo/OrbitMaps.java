package com.stellarclient.practice.dojo;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The fight maps: City, Desert Oasis and Dojo, arenas 5 to 7 (areas 4, 5 and 6) in the row of arenas east of
 * the four biome arenas, at HubRoom.cx(area), z 768. They are not in the hub data: each is drawn by its builder
 * (CityMap, OasisMap, DojoMap) and placed into the world the first time you travel there, a few chunks a tick,
 * with a progress line. stellar_maps.txt in the world folder lists the maps placed and their version; a newer
 * version rebuilds its map in place. A map is only placed where the world is still empty flat ground, so it
 * never covers anything someone built there.
 *
 * Inside, a map is an arena like the others: the bot, the two pads, /resetarena and the journal that puts every
 * changed block back. Its outer ring, the ground below the floor and the dock pillars can't be broken.
 */
public final class OrbitMaps {
 private OrbitMaps(){}
 static final int FIRST=4;
 static final String[] NAMES={"city","oasis","dojo"};
 static final String[] TITLES={"City","Desert Oasis","Dojo"};
 /** Raise a map's number when its design changes: worlds that have the older one rebuild it. */
 static final int[] VERSIONS={1,1,1};
 /** Half the width of each map's square (the builders draw -r..r). */
 static final int[] RADIUS={64,72,60};
 /** Beyond this distance from the centre (either axis) a map's blocks are fixed: its outer ring. */
 static final int[] INNER={57,66,54};
 /** Blocks at or below this height are fixed (the ground under the play floor). */
 static final int FLOOR=56;
 static final String FILE="stellar_maps.txt";
 private static final Map<Training,Job> jobs=Collections.synchronizedMap(new WeakHashMap<>());
 /** Tests: maps to build again even when the world has them (names; each is taken once). */
 public static final Set<String> REBUILD=java.util.concurrent.ConcurrentHashMap.newKeySet();

 static boolean map(int area){return area>=FIRST&&area<FIRST+NAMES.length;}
 static int count(){return NAMES.length;}
 static MapCanvas draw(int area){
  return switch(area-FIRST){
   case 0->CityMap.draw();
   case 1->OasisMap.draw();
   default->DojoMap.draw();
  };
 }
 /** Locked blocks of a map, x and z from its centre (Arena.locked). */
 static boolean locked(int area,int x,int y,int z){
  int i=area-FIRST;
  return y<=FLOOR||Math.abs(x)>INNER[i]||Math.abs(z)>INNER[i];
 }
 /** The dock pillars' blocks for a map: base and light. Null keeps the arenas' prismarine and sea lantern. */
 static Block[] dock(int area){
  return switch(area-FIRST){
   case 0->new Block[]{Blocks.POLISHED_ANDESITE,Blocks.SEA_LANTERN};
   case 1->new Block[]{Blocks.CUT_SANDSTONE,Blocks.SHROOMLIGHT};
   case 2->new Block[]{Blocks.STRIPPED_DARK_OAK_LOG,Blocks.SHROOMLIGHT};
   default->null;
  };
 }
 static String bar(int area){return TITLES[area-FIRST]+"  /  Breakable  /  /resetarena restores it  /  /hub";}
 /** The action-bar name, the command and a one-line description for menus. */
 static String[][] menu(){
  return new String[][]{{"arena city","City: streets, alleys and rooftops."},{"arena oasis","Desert Oasis: dunes, palms and a well-house."},
    {"arena dojo","Dojo: the hall, a koi pond and two pagodas."}};
 }

 // ------------------------------------------------------------------ the hub's signs

 /**
  * The Orbit Hall's PLAY wall gets a row of three signs over the first three arena gates (x 3, 2, 1 at y 68,
  * on the wall's face just above the gate signs): clicking one travels to that map. A sign is only put into empty air in front of the wall, so a hall someone
  * changed keeps its builds; a sign that is already ours (its last line is the command) gets fresh text.
  */
 static void hubSigns(OrbitHub s){
  if(s.g.legacy)return;
  var w=s.t.w;
  for(int i=0;i<NAMES.length;i++){
   String cmd="/arena "+NAMES[i];
   var p=sign(w,i);
   if(p==null){
    for(int y:SIGN_Y){
     var q=new BlockPos(3-i,y,12);
     if(w.getBlockState(q).isAir()&&!w.getBlockState(q.south()).isAir()){p=q;break;}
    }
    if(p==null)continue;
    w.setBlock(p,Blocks.WARPED_WALL_SIGN.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,net.minecraft.core.Direction.NORTH),3);
   }
   if(!(w.getBlockEntity(p) instanceof SignBlockEntity sign))continue;
   var lines=new ArrayList<Component>();
   lines.add(Component.literal(""));
   lines.add(Component.literal(TITLES[i]).withStyle(v->v.withClickEvent(new ClickEvent.RunCommand(cmd))));
   lines.add(Component.literal("Map 0"+(i+5)));
   lines.add(Component.literal(cmd));
   com.stellarclient.compat.Signs.set(sign,com.stellarclient.compat.Signs.of(lines,net.minecraft.world.item.DyeColor.YELLOW,true),true);
   sign.setWaxed(true);sign.setChanged();
   w.sendBlockUpdated(p,w.getBlockState(p),w.getBlockState(p),3);
  }
 }

 private static final int[] SIGN_Y={68,69};
 /** Where map i's hub sign is (a sign whose last line is its command), or null. */
 public static BlockPos sign(net.minecraft.world.level.Level w,int i){
  for(int y:SIGN_Y){
   var p=new BlockPos(3-i,y,12);
   if(w.getBlockState(p).getBlock() instanceof WallSignBlock&&w.getBlockEntity(p) instanceof SignBlockEntity old
     &&com.stellarclient.compat.Signs.lines(com.stellarclient.compat.Signs.get(old,true),false).get(3).getString().equals("/arena "+NAMES[i]))return p;
  }
  return null;
 }

 /** The hub keeps signs from being used (RoomHook): a click on a map's sign travels there. */
 public static boolean click(net.minecraft.server.level.ServerPlayer p,BlockPos pos){
  if(pos.getZ()!=12||pos.getY()<68||pos.getY()>69||pos.getX()<1||pos.getX()>3)return false;
  int i=3-pos.getX();
  if(!pos.equals(sign(p.level(),i)))return false;
  var server=p.level().getServer();
  server.getCommands().performPrefixedCommand(p.createCommandSourceStack(),"arena "+NAMES[i]);
  return true;
 }

 // ------------------------------------------------------------------ placing

 static Path file(Training t){return t.file.getParent().resolve(FILE);}
 static Map<String,Integer> placed(Training t){
  var out=new HashMap<String,Integer>();
  try{
   var f=file(t);
   if(Files.isRegularFile(f))for(String line:Files.readAllLines(f,StandardCharsets.UTF_8)){
    var p=line.trim().split("\\s+");
    if(p.length>=2)try{out.put(p[0],Integer.parseInt(p[1]));}catch(NumberFormatException e){}
   }
  }catch(IOException e){com.stellarclient.StellarClient.LOGGER.warn("Couldn't read {}",FILE,e);}
  return out;
 }
 static boolean built(Training t,int area){return built(t,site(area));}
 static boolean built(Training t,Site s){
  Integer v=placed(t).get(s.name());
  return v!=null&&v>=s.version()&&!REBUILD.contains(s.name());
 }
 /**
  * Something placed on empty ground the first time you go there: a fight map, the Concourse or a course
  * (OrbitConcourse, OrbitCourses). name and version go in stellar_maps.txt; then runs once it is placed,
  * if you are still in the hub by then.
  */
 record Site(String name,String title,int version,int cx,int cz,java.util.function.Supplier<MapCanvas> draw,java.util.function.Consumer<Training> then){}
 static Site site(int area){
  int i=area-FIRST;
  return new Site(NAMES[i],TITLES[i],VERSIONS[i],HubRoom.cx(area),HubRoom.Z,()->draw(area),t->t.travel(area));
 }
 /** Training.travel to a map: true when it is there; otherwise starts placing it (travel follows when done). */
 static boolean ready(Training t,int area){return ready(t,site(area));}
 static boolean ready(Training t,Site s){
  if(built(t,s))return true;
  var job=jobs.get(t);
  if(job!=null){t.say(job.s.title()+" is still being built. "+job.percent()+"%");return false;}
  var old=placed(t).get(s.name());
  t.say("Building "+s.title()+" for the first time. A few seconds...");
  REBUILD.remove(s.name());
  jobs.put(t,new Job(t,s,old!=null));
  return false;
 }
 /** Every server tick (Arena.tick): places a little of a map that is being built. */
 static void tick(Training t){
  var job=jobs.get(t);
  if(job==null)return;
  try{
   if(job.step()){
    jobs.remove(t);
    if(job.blocked!=null){t.say(job.blocked);return;}
    if(t.p!=null&&t.p.isAlive()&&t.area<0)job.s.then().accept(t);
   }else if(t.p!=null&&job.ticks++%5==0)t.bar("Building "+job.s.title()+"   "+job.percent()+"%");
  }catch(RuntimeException e){
   jobs.remove(t);t.journal.restoring=false;
   com.stellarclient.StellarClient.LOGGER.error("Couldn't build the {} map",job.s.name(),e);
   if(t.p!=null)t.say("Couldn't build "+job.s.title()+": "+e);
  }
 }
 static boolean building(Training t){return jobs.containsKey(t);}
 /** Tests: true while a map is being placed in this server's world. */
 public static boolean busy(net.minecraft.server.MinecraftServer s){var t=Arena.training(s);return t!=null&&jobs.containsKey(t);}

 /** One map being placed: check the ground, then whole chunk columns, then water, connections, signs and biomes. */
 static final class Job {
  final Training t;final Site s;final int cx,cz;final boolean ours;
  final MapCanvas c;
  /** The map's biome, painted into every chunk it touches. */
  final net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> biome;
  final List<long[]> chunks=new ArrayList<>();
  final List<BlockPos> later=new ArrayList<>(),shapes=new ArrayList<>();
  int stage,next,ticks,failures;
  String blocked;
  Job(Training t,Site s,boolean ours){
   this.t=t;this.s=s;this.ours=ours;cx=s.cx();cz=s.cz();
   long start=System.currentTimeMillis();
   c=s.draw().get();
   if(!c.removed.isEmpty())com.stellarclient.StellarClient.LOGGER.info("Map {}: {} blocks built as stand-ins on this version",s.name(),c.removed.size());
   com.stellarclient.StellarClient.LOGGER.info("Map {} drawn in {} ms",s.name(),System.currentTimeMillis()-start);
   biome=c.biomes.isEmpty()?null:t.w.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BIOME)
     .get(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.BIOME,com.stellarclient.practice.hub.HubItems.id((String)c.biomes.get(0)[4])))
     .map(h->(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome>)h).orElse(null);
   for(int x=(cx-c.r)>>4;x<=(cx+c.r)>>4;x++)for(int z=(cz-c.r)>>4;z<=(cz+c.r)>>4;z++)chunks.add(new long[]{x,z});
  }
  int percent(){return stage==0?Math.min(9,next*10/chunks.size()):stage==1?10+next*85/chunks.size():97;}
  /** One tick's work; true when finished. */
  boolean step(){
   long until=System.nanoTime()+25_000_000L;
   var w=t.w;
   if(stage==0){
    // A world that never had this map: the ground must be the empty flat world (nothing above y 4).
    while(next<chunks.size()&&System.nanoTime()<until){
     long[] k=chunks.get(next++);
     var chunk=w.getChunk((int)k[0],(int)k[1]);
     if(ours)continue;
     for(int x=0;x<16;x++)for(int z=0;z<16;z++){
      int wx=((int)k[0]<<4)+x,wz=((int)k[1]<<4)+z;
      if(Math.abs(wx-cx)>c.r||Math.abs(wz-cz)>c.r)continue;
      if(chunk.getHeight(Heightmap.Types.WORLD_SURFACE,x,z)>8){
       blocked=s.title()+" wasn't built: something is already standing at "+wx+" "+wz+", where the map goes.";
       return true;
      }
     }
    }
    if(next>=chunks.size()){
     // From here the ground is this map's: an interrupted build carries on next time (version 0 = unfinished).
     if(!ours)save(0);
     stage=1;next=0;
    }
    return false;
   }
   if(stage==1){
    t.journal.restoring=true;
    try{
     while(next<chunks.size()&&System.nanoTime()<until)column(chunks.get(next++));
    }finally{t.journal.restoring=false;}
    if(next>=chunks.size())stage=2;
    return false;
   }
   t.journal.restoring=true;
   try{
    for(var p:later)w.setBlock(p,c.at(p.getX()-cx,p.getY(),p.getZ()-cz),Block.UPDATE_CLIENTS);
    for(var p:shapes){
     var st=w.getBlockState(p);
     var shaped=Block.updateFromNeighbourShapes(st,w,p);
     if(shaped!=st)w.setBlock(p,shaped,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
    signs();
   }finally{t.journal.restoring=false;}
   save(s.version());
   com.stellarclient.StellarClient.LOGGER.info("Placed the {} map at {} {}",s.name(),cx,cz);
   return true;
  }
  /** One chunk column of the map, bottom to top so sand always has its support. Water waits for the end. */
  void column(long[] k){
   var w=t.w;
   paint(w.getChunk((int)k[0],(int)k[1]));
   var pos=new BlockPos.MutableBlockPos();
   for(int x=0;x<16;x++)for(int z=0;z<16;z++){
    int wx=((int)k[0]<<4)+x,wz=((int)k[1]<<4)+z,lx=wx-cx,lz=wz-cz;
    if(Math.abs(lx)>c.r||Math.abs(lz)>c.r)continue;
    for(int y=c.ymin;y<=c.ymax;y++){
     BlockState want=c.at(lx,y,lz);
     pos.set(wx,y,wz);
     if(!want.getFluidState().isEmpty()){
      later.add(pos.immutable());
      if(!w.getBlockState(pos).isAir())w.setBlock(pos,Blocks.AIR.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
      continue;
     }
     if(w.getBlockState(pos)!=want)try{w.setBlock(pos,want,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);}
     catch(RuntimeException e){if(failures++==0)com.stellarclient.StellarClient.LOGGER.warn("Map {}: couldn't place {} at {}",s.name(),want,pos,e);}
     if(connects(want))shapes.add(pos.immutable());
    }
   }
  }
  static boolean connects(BlockState s){
   var b=s.getBlock();
   return b instanceof net.minecraft.world.level.block.CrossCollisionBlock||b instanceof net.minecraft.world.level.block.WallBlock
     ||b instanceof net.minecraft.world.level.block.StairBlock||b instanceof net.minecraft.world.level.block.FenceGateBlock;
  }
  void signs(){
   for(var s:c.signs){
    var p=new BlockPos(cx+(int)s[0],(int)s[1],cz+(int)s[2]);
    if(!(t.w.getBlockState(p).getBlock() instanceof WallSignBlock)||!(t.w.getBlockEntity(p) instanceof SignBlockEntity sign))continue;
    String[] lines=(String[])s[3];
    var list=new ArrayList<Component>();
    for(int i=0;i<4;i++)list.add(Component.literal(i<lines.length?lines[i]:""));
    var color=s.length>4?net.minecraft.world.item.DyeColor.byName((String)s[4],net.minecraft.world.item.DyeColor.WHITE):net.minecraft.world.item.DyeColor.WHITE;
    com.stellarclient.compat.Signs.set(sign,com.stellarclient.compat.Signs.of(list,color,true),true);
    sign.setWaxed(true);sign.setChanged();
    t.w.sendBlockUpdated(p,t.w.getBlockState(p),t.w.getBlockState(p),3);
   }
  }
  /** The map's biome through the whole chunk (before the player's client has it, so nothing to resend). */
  void paint(net.minecraft.world.level.chunk.LevelChunk chunk){
   if(biome==null)return;
   var b=biome;
   //? if >=26.4 {
   /*chunk.fillBiomes((bx,by,bz)->b);
   *///?} else if >=26.3 {
   chunk.fillBiomesFromNoise((qx,qy,qz)->b);
   //?} else
   /*chunk.fillBiomesFromNoise((qx,qy,qz,sampler)->b,null);*/
   //? if <1.21.2 {
   /*chunk.setUnsaved(true);
   *///?} else
   chunk.markUnsaved();
  }
  void save(int version){
   var all=placed(t);all.put(s.name(),version);
   var lines=new ArrayList<String>();
   lines.add("# Maps Stellar placed in this world: fight maps, the Concourse and courses (name and version). Delete a line to rebuild that map.");
   for(var e:new TreeMap<>(all).entrySet())lines.add(e.getKey()+" "+e.getValue());
   try{Files.write(file(t),lines,StandardCharsets.UTF_8);}catch(IOException e){throw new UncheckedIOException(e);}
  }
 }
}
