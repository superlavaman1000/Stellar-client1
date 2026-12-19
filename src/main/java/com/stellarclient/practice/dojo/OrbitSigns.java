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
  Set<String> seen=new HashSet<>();
  for(Entity item:level.getAllEntities())if(item instanceof Display.TextDisplay)seen.addAll(item.entityTags());
  String[] titles=g.titles;
  for(int i=0;i<titles.length;i++){
   String tag=(g.legacy?"orbit.title":"orbit.hall")+i;
   if(seen.contains(tag))continue;
   Title t=new Title(level);
   String color=i%2==0?"#87E7FF":"#CEA7FF";
   //? if !=1.21.4 {
   //? if <1.21.2 {
   /*String data="{alignment:'center',text:'{\"text\":\""+titles[i]+"\",\"bold\":true,\"color\":\""+color+"\"}',background:0,shadow:0b,brightness:{block:15,sky:15},line_width:300,transformation:{translation:[0f,0f,0f],scale:["+(g.legacy?"2.5f,2.5f,2.5f":"1.6f,1.6f,1.6f")+"],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}"; // 1.21: the text is a JSON string
   *///?} else
   String data="{text:{text:'"+titles[i]+"',bold:true,color:'"+color+"'},background:0,shadow:0b,brightness:{block:15,sky:15},line_width:300,transformation:{translation:[0f,0f,0f],scale:["+(g.legacy?"2.5f,2.5f,2.5f":"1.6f,1.6f,1.6f")+"],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}";
   //?} else {
   /*String data="{alignment:'center',text:'{\"text\":\""+titles[i]+"\",\"bold\":true,\"color\":\""+color+"\"}',background:0,shadow:0b,brightness:{block:15,sky:15},line_width:300,transformation:{translation:[0f,0f,0f],scale:["+(g.legacy?"2.5f,2.5f,2.5f":"1.6f,1.6f,1.6f")+"],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}"; // up to 1.21.4: the text is a JSON string
   *///?}
   //? if <1.21.2 {
   /*try{t.load(TagParser.parseTag(data));}
   *///?} else if =1.21.5 {
   /*try{t.load(TagParser.parseCompoundFully(data));}
   *///?} else
   try{t.load(TagValueInput.create(ProblemReporter.DISCARDING,level.registryAccess(),TagParser.parseCompoundFully(data)));}
   catch(com.mojang.brigadier.exceptions.CommandSyntaxException ex){throw new IllegalStateException(ex);}
   var at=g.titleAt[i];
   t.snapTo(at[0],at[1],at[2],(float)at[3],0);t.addTag(tag);level.addFreshEntity(t);
  }
 }
}
