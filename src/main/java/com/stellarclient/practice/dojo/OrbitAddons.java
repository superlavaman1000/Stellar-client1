package com.stellarclient.practice.dojo;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Stellar Orbit used to be four separate add-on jars on top of this package. It is built in now, but a
 * player may still have the jars installed (their mixins target Training, Workshop, HubRoom, Arena and
 * Rival). When one is loaded, the matching built-in part steps aside so nothing runs twice.
 *
 * Keep the add-ons' injection points intact while they are in use: Training.<init>(MinecraftServer,Path),
 * register, tick, travel, command, help, say, bar and the fields area, initialized and p; a single 40.0 in
 * Training.tick; Workshop.edit, equip(I)Z and visit; HubRoom.indicators, headers and the field w;
 * Arena.protectedBlock, permanent, record, inHub, openChest and a single 48 in locked(Training,int,BlockPos);
 * Rival.<init>(ServerLevel,Vec3,float). Don't add overloads with those names either.
 */
public final class OrbitAddons {
 private OrbitAddons(){}
 /** Stellar-Orbit-26.3.jar: hub, gallery, supplies, courses, builder, export, pearl reload. */
 public static final boolean SUMMIT=loaded("fixzy_summit");
 /** Fixzy-Hearts-26.3.jar: health on the bot's name tag. */
 public static final boolean HEARTS=loaded("fixzy_hearts");
 /** Fixzy-Deep-26.3.jar: dig to deepslate in the biome arenas. */
 public static final boolean DEEP=loaded("fixzy_deep");
 /** Fixzy-Orbit-26.3.jar: the bot wears your skin, shorter practice messages. */
 public static final boolean LOOK=loaded("fixzy_orbit");
 private static boolean loaded(String id){
  try{return FabricLoader.getInstance().isModLoaded(id);}catch(Throwable t){return false;}
 }
}
