package com.stellarclient.map;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * Hold the player list key and players and mobs around you glow (the Spectral arrow outline, seen through walls):
 * players blue, hostile mobs red, other creatures green. A Minimap option, and singleplayer only (your own world
 * and Stellar Orbit): on a server, outlines through walls would be a cheat.
 */
public final class EntityOutlines {
	public static final int PLAYER = 0x5AB4FF, HOSTILE = 0xFF5A5A, CREATURE = 0x6BE36B;

	private EntityOutlines() {
	}

	/** Whether outlines are showing right now. */
	public static boolean active() {
		Minecraft mc = Minecraft.getInstance();
		// Asked for every entity in every frame: the key comes first, which is nearly always up.
		if (!mc.options.keyPlayerList.isDown() || mc.player == null || !mc.hasSingleplayerServer()) return false;
		MinimapModule mm = MapScanner.minimap();
		return mm != null && mm.enabled && mm.tabOutlines.get();
	}

	/** Whether this entity gets an outline from Stellar. */
	public static boolean outlines(Entity e) {
		return active() && e instanceof LivingEntity && e.isAlive() && e != Minecraft.getInstance().player;
	}

	/** The outline's colour for this entity. */
	public static int color(Entity e) {
		return e instanceof Player ? PLAYER : e instanceof Enemy ? HOSTILE : CREATURE;
	}
}
