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
  @Override public boolean save(ValueOutput out){return false;}
 }
 static final String[] TITLES={"K I T   G A L L E R Y","B O T   L A B","P L A Y","S U P P L I E S","ORBIT    /    32 KITS","S U P P L I E S"};
 static void show(ServerLevel level){
  Set<String> seen=new HashSet<>();
  for(Entity item:level.getAllEntities())if(item instanceof Display.TextDisplay)seen.addAll(item.entityTags());
  double[] x={.5,12.85,.5,-11.85,.5,-31.8},z={-8.5,.5,10.85,.5,-29.8,.5};
  int[] yaw={0,90,180,270,0,270};
  for(int i=0;i<TITLES.length;i++){
   String tag="orbit.title"+i;
   if(seen.contains(tag))continue;
   Title t=new Title(level);
   String color=i%2==0?"#87E7FF":"#CEA7FF";
   String data="{text:{text:'"+TITLES[i]+"',bold:true,color:'"+color+"'},background:0,shadow:0b,brightness:{block:15,sky:15},line_width:300,transformation:{translation:[0f,0f,0f],scale:[2.5f,2.5f,2.5f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}";
   try{t.load(TagValueInput.create(ProblemReporter.DISCARDING,level.registryAccess(),TagParser.parseCompoundFully(data)));}
   catch(com.mojang.brigadier.exceptions.CommandSyntaxException ex){throw new IllegalStateException(ex);}
   t.snapTo(x[i],69.12,z[i],yaw[i],0);t.addTag(tag);level.addFreshEntity(t);
  }
 }
}
