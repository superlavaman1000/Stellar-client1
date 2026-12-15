package com.stellarclient.practice.dojo;
import java.util.*;
import java.nio.file.*;
import java.io.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

// Save only the first state of a position, including during chain explosions.
final class Changes {
 final ServerLevel world;
 final Path path;
 boolean restoring;
 final Map<Long,BlockState> before=new LinkedHashMap<>();
 final ByteArrayOutputStream pending=new ByteArrayOutputStream();
 final DataOutputStream data=new DataOutputStream(pending);
 String token;
 Changes(ServerLevel w,Path dir){
  world=w;path=dir.resolve("arena_changes.bin");newToken();
  if(Files.exists(path))try(var in=new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))){
   while(in.available()>=12){
    long key=in.readLong();int value=in.readInt();
    if(area(BlockPos.of(key))>=0)before.putIfAbsent(key,Block.stateById(value));
   }
  }catch(IOException e){throw new UncheckedIOException(e);}
 }
 void newToken(){token="dojo."+UUID.randomUUID();}
 static int area(BlockPos p){
  if(Math.abs(p.getZ()-HubRoom.Z)>255)return -1;
  for(int i=0;i<4;i++)if(Math.abs(p.getX()-HubRoom.cx(i))<=255)return i;
  return -1;
 }
 void remember(BlockPos p,BlockState previous){
  if(restoring||previous==null||area(p)<0)return;
  long key=p.asLong();
  if(before.putIfAbsent(key,previous)==null)try{
   data.writeLong(key);data.writeInt(Block.getId(previous));
  }catch(IOException e){throw new UncheckedIOException(e);}
 }
 void flush(){
  if(pending.size()==0)return;
  try{Files.write(path,pending.toByteArray(),StandardOpenOption.APPEND,StandardOpenOption.CREATE);pending.reset();}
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
   }
   entities(true);newToken();
   Files.deleteIfExists(path);before.clear();pending.reset();
  }catch(IOException e){throw new UncheckedIOException(e);}
  finally{restoring=false;}
 }
}
