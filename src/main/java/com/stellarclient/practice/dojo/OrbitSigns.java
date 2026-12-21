package com.stellarclient.practice.dojo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.storage.*;
import net.minecraft.util.ProblemReporter;
import net.minecraft.nbt.TagParser;
import java.util.*;

/**
 * The floating titles over the Orbit hub's walls. They are never saved with the world (so exports and
 * copies stay entity free); the hub puts back any that are missing whenever you return to it.
 */
final class OrbitSigns {
 private OrbitSigns(){}
 private static final class Title extends Display.TextDisplay {
  Title(ServerLevel level){super(EntityTypes.TEXT_DISPLAY,level);}
  @Override public boolean shouldBeSaved(){return false;}
  //? if <1.21.2 {
  /*@Override public boolean save(net.minecraft.nbt.CompoundTag out){return false;}
  *///?} else if =1.21.5 {
  /*@Override public boolean save(net.minecraft.nbt.CompoundTag out){return false;}
  *///?} else
  @Override public boolean save(ValueOutput out){return false;}
 }
 static void show(ServerLevel level,OrbitGallery g){
  Set<String> seen=seen(level);
  String[] titles=g.titles;
  for(int i=0;i<titles.length;i++){
   String tag=(g.legacy?"orbit.title":"orbit.hall")+i;
   if(seen.contains(tag))continue;
   var at=g.titleAt[i];
   put(level,tag,titles[i],i%2==0?"#87E7FF":"#CEA7FF",g.legacy?"2.5f":"1.6f","",at[0],at[1],at[2],(float)at[3]);
  }
 }
 static Set<String> seen(ServerLevel level){
  Set<String> seen=new HashSet<>();
  for(Entity item:level.getAllEntities())if(item instanceof Display.TextDisplay)seen.addAll(item.entityTags());
  return seen;
 }
 /** The Concourse's titles: one on each pavilion's pediment, the name over the fountain. */
 static void concourse(ServerLevel level){
  Set<String> seen=seen(level);
  int cx=OrbitConcourse.CX,cz=OrbitConcourse.CZ,y=OrbitConcourse.FLOOR;
  String[] colors={"#87E7FF","#FFB45E","#9CFF7A","#FF8CF0"};
  for(int k=0;k<4;k++){
   String tag="orbit.concourse"+k;
   if(seen.contains(tag))continue;
   // in front of the pediment (local z -38), turned to the side; the text faces the plaza
   double lx=.5,lz=-36.95;
   for(int i=0;i<k;i++){double q=lx;lx=-lz+1;lz=q;}
   float yaw=new float[]{0,90,180,-90}[k];
   put(level,tag,OrbitConcourse.WINGS[k],colors[k],"2.5f","",cx+lx,y+11.15,cz+lz,yaw);
  }
  if(!seen.contains("orbit.concourse4"))put(level,"orbit.concourse4","S T E L L A R   C O N C O U R S E","#CEA7FF","2.0f","billboard:'vertical',",cx+.5,y+14.5,cz+.5,0);
 }
 static void put(ServerLevel level,String tag,String text,String color,String scale,String extra,double x,double y,double z,float yaw){
  Title t=new Title(level);
  //? if !=1.21.4 {
  //? if <1.21.2 {
  /*String data="{"+extra+"alignment:'center',text:'{\"text\":\""+text+"\",\"bold\":true,\"color\":\""+color+"\"}',background:0,shadow:0b,brightness:{block:15,sky:15},line_width:300,transformation:{translation:[0f,0f,0f],scale:["+scale+","+scale+","+scale+"],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}"; // 1.21: the text is a JSON string
  *///?} else
  String data="{"+extra+"text:{text:'"+text+"',bold:true,color:'"+color+"'},background:0,shadow:0b,brightness:{block:15,sky:15},line_width:300,transformation:{translation:[0f,0f,0f],scale:["+scale+","+scale+","+scale+"],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}";
  //?} else {
  /*String data="{"+extra+"alignment:'center',text:'{\"text\":\""+text+"\",\"bold\":true,\"color\":\""+color+"\"}',background:0,shadow:0b,brightness:{block:15,sky:15},line_width:300,transformation:{translation:[0f,0f,0f],scale:["+scale+","+scale+","+scale+"],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}"; // up to 1.21.4: the text is a JSON string
  *///?}
  //? if <1.21.2 {
  /*try{t.load(TagParser.parseTag(data));}
  *///?} else if =1.21.5 {
  /*try{t.load(TagParser.parseCompoundFully(data));}
  *///?} else
  try{t.load(TagValueInput.create(ProblemReporter.DISCARDING,level.registryAccess(),TagParser.parseCompoundFully(data)));}
  catch(com.mojang.brigadier.exceptions.CommandSyntaxException ex){throw new IllegalStateException(ex);}
  t.snapTo(x,y,z,yaw,0);t.addTag(tag);level.addFreshEntity(t);
 }
}
