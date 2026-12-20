package com.stellarclient.practice.dojo;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.nbt.*;
import net.minecraft.util.ProblemReporter;
//? if =1.21.2
/*import net.minecraft.world.level.storage.TagValueInput;*/
//? if >=1.21.6 || =1.21.4
import net.minecraft.world.level.storage.TagValueInput;

// Save only the first state of a position, including during chain explosions. A chest (or any block
// entity) is saved with its contents, so a chest broken in a fight comes back full.
final class Changes {
 final ServerLevel world;
 final Path path;
 /** Block entity contents of journalled positions, kept beside the journal in arena_blocks.bin. */
 final Path blocksPath;
 final Map<Long,CompoundTag> blocks=new HashMap<>();
 final ByteArrayOutputStream pendingBlocks=new ByteArrayOutputStream();
 final DataOutputStream blockData=new DataOutputStream(pendingBlocks);
 boolean restoring;
 final Map<Long,BlockState> before=new LinkedHashMap<>();
 final ByteArrayOutputStream pending=new ByteArrayOutputStream();
 final DataOutputStream data=new DataOutputStream(pending);
 String token;
 Changes(ServerLevel w,Path dir){
  world=w;path=dir.resolve("arena_changes.bin");blocksPath=dir.resolve("arena_blocks.bin");newToken();
  if(Files.exists(path))try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))){
   while(in.available()>=12){
    long key=in.readLong();int value=in.readInt();
    if(area(BlockPos.of(key))>=0)before.putIfAbsent(key,Block.stateById(value));
   }
  }catch(IOException e){throw new UncheckedIOException(e);}
  if(Files.exists(blocksPath))try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(blocksPath)))){
   while(in.available()>=8){
    long key=in.readLong();var tag=NbtIo.read(in,NbtAccounter.unlimitedHeap());
    if(before.containsKey(key))blocks.putIfAbsent(key,tag);
   }
  }catch(IOException e){com.stellarclient.StellarClient.LOGGER.warn("Arena chest journal unreadable, chests restore empty",e);}
 }
 void newToken(){token="dojo."+UUID.randomUUID();}
 static int area(BlockPos p){
  if(Math.abs(p.getZ()-HubRoom.Z)>255)return -1;
  for(int i=0;i<HubRoom.ARENAS.length;i++)if(Math.abs(p.getX()-HubRoom.cx(i))<=255)return i;
  return -1;
 }
 /** Called before a block changes: keeps the contents of a block entity that is about to go. */
 void capture(BlockPos p,BlockState next){
  if(restoring||area(p)<0)return;
  long key=p.asLong();
  if(before.containsKey(key))return;
  var be=world.getBlockEntity(p);
  if(be==null||world.getBlockState(p)==next){blocks.remove(key);return;}
  blocks.put(key,be.saveWithFullMetadata(world.registryAccess()));
 }
 void remember(BlockPos p,BlockState previous){
  if(restoring||previous==null||area(p)<0)return;
  long key=p.asLong();
  if(before.putIfAbsent(key,previous)==null)try{
   data.writeLong(key);data.writeInt(Block.getId(previous));
   var tag=blocks.get(key);
   if(tag!=null){blockData.writeLong(key);NbtIo.write(tag,blockData);}
  }catch(IOException e){throw new UncheckedIOException(e);}
 }
 void flush(){
  if(pending.size()==0)return;
  try{
   // The chest contents first: the journal never names a position whose contents aren't on disk yet.
   if(pendingBlocks.size()>0){Files.write(blocksPath,pendingBlocks.toByteArray(),StandardOpenOption.APPEND,StandardOpenOption.CREATE);pendingBlocks.reset();}
   Files.write(path,pending.toByteArray(),StandardOpenOption.APPEND,StandardOpenOption.CREATE);pending.reset();
  }
  catch(IOException e){throw new UncheckedIOException(e);}
 }
 void entities(boolean clear){
  var discard=new ArrayList<Entity>();
  for(Entity e:world.getAllEntities()){
   if(e instanceof ServerPlayer||area(e.blockPosition())<0)continue;
   if(clear||(!e.entityTags().contains(token)&&e.entityTags().stream().anyMatch(t->t.startsWith("dojo."))))discard.add(e);
   else if(!e.entityTags().contains(token))e.addTag(token);
  }
  for(Entity e:discard)e.discard();
 }
 void reset(){
  restoring=true;
  try{
   entities(true);
   for(var entry:before.entrySet()){
    var pos=BlockPos.of(entry.getKey());
    if(world.getBlockEntity(pos)!=null)world.removeBlockEntity(pos);
    world.setBlock(pos,entry.getValue(),Block.UPDATE_CLIENTS|Block.UPDATE_SKIP_ALL_SIDEEFFECTS);
    var tag=blocks.get(entry.getKey());
    var be=tag==null?null:world.getBlockEntity(pos);
    if(be!=null){
     //? if <1.21.2 {
     /*be.loadWithComponents(tag,world.registryAccess());
     *///?} else if =1.21.5 {
     /*be.loadWithComponents(tag,world.registryAccess());
     *///?} else
     be.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING,world.registryAccess(),tag));
     be.setChanged();world.sendBlockUpdated(pos,entry.getValue(),entry.getValue(),Block.UPDATE_CLIENTS);
    }
   }
   entities(true);newToken();
   Files.deleteIfExists(path);Files.deleteIfExists(blocksPath);before.clear();pending.reset();blocks.clear();pendingBlocks.reset();
  }catch(IOException e){throw new UncheckedIOException(e);}
  finally{restoring=false;}
 }
}
