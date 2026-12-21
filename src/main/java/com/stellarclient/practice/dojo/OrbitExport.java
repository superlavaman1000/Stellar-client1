package com.stellarclient.practice.dojo;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * /exportmap: a shareable ZIP of this Orbit world in the game folder's exports. It keeps the overworld
 * blocks (signs and chest contents included), the markers, training.cfg, restock.cfg and the icon. It
 * leaves out player files, Ender Chest contents, stats, best times, the arena journal and loose entities.
 * The Orbit features are part of Stellar Client, so the ZIP needs no extra mods.
 */
final class OrbitExport {
 private OrbitExport(){}
 static final String NAME="Stellar Orbit";
 static final String PREFIX="saves/"+NAME+"/";
 static final List<String> FILES=List.of("combat_hub.txt","orbit_hub.txt","summit.txt","deepslate.txt","restock.cfg","training.cfg","icon.png","stellar_maps.txt",
   "data/minecraft/world_gen_settings.dat","data/minecraft/game_rules.dat","data/minecraft/weather.dat","data/minecraft/world_clocks.dat");
 static void entry(ZipOutputStream z,String name,Path file)throws IOException{
  if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))throw new IOException("Missing file "+file.getFileName());
  z.putNextEntry(new ZipEntry(name));Files.copy(file,z);z.closeEntry();
 }
 /** The ZIP's path, or null when it couldn't be written (the reason was told to the player). */
 static Path save(OrbitHub s){
  if(s.build||s.t.area>=0||s.trial.mode!=0){s.tell("Return with /hub (and /builder off) before exporting.");return null;}
  var dest=FabricLoader.getInstance().getGameDir().resolve("exports");
  String file=NAME+" "+LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))+".zip";
  Path tmp=dest.resolve(file+".part");
  try{
   s.t.p.closeContainer();s.supply.save();
   s.t.server.saveEverything(false,true,true);
   var src=s.dir;Files.createDirectories(dest);
   try(var z=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp,StandardOpenOption.CREATE_NEW)))){
    z.setLevel(2);
    var tag=NbtIo.readCompressed(src.resolve("level.dat"),NbtAccounter.unlimitedHeap());
    var data=tag.getCompoundOrEmpty("Data");
    for(String k:List.of("Player","singleplayer_uuid","WanderingTraderId","LastPlayed"))data.remove(k);
    data.putString("LevelName",NAME);data.putInt("GameType",2);
    var b=new ByteArrayOutputStream();NbtIo.writeCompressed(tag,b);
    z.putNextEntry(new ZipEntry(PREFIX+"level.dat"));z.write(b.toByteArray());z.closeEntry();
    for(var name:FILES)if(Files.isRegularFile(src.resolve(name)))entry(z,PREFIX+name,src.resolve(name));
    // 1.21.11 and older keep the overworld's region files at the top of the world folder.
    //? if !=1.21.4 {
    String region=Files.isDirectory(src.resolve("dimensions/minecraft/overworld/region"))?"dimensions/minecraft/overworld/region/":"region/";
    //?} else {
    /*String region="region/"; // 1.21.4 keeps the overworld region files at the save root
    *///?}
    try(var stream=Files.newDirectoryStream(src.resolve(region),"r.*.*.mca")){
     for(Path r:stream)entry(z,PREFIX+region+r.getFileName(),r);
    }
    try(var in=OrbitExport.class.getResourceAsStream("/assets/stellar/practice/orbit-guide.txt")){
     if(in!=null){z.putNextEntry(new ZipEntry("READ ME.txt"));in.transferTo(z);z.closeEntry();}
    }
   }
   Path out=dest.resolve(file);
   Files.move(tmp,out);
   s.tell("Saved exports/"+file+"   Check the signs and chest contents before you share it.");
   return out;
  }catch(Exception ex){
   s.tell("Export failed. Check the game log.");
   com.stellarclient.StellarClient.LOGGER.error("Orbit export failed",ex);
   try{Files.deleteIfExists(tmp);}catch(Exception ignored){}
   return null;
  }
 }
}
