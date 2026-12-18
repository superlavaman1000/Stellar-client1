package com.stellarclient.world;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.social.Notifications;
import com.stellarclient.waypoints.Waypoints;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Drops a "Death" waypoint where you die, so you can find your things again. */
public class DeathWaypointsModule extends Module {
	public static final String NAME = "Death";

	public final BooleanSetting chat = add(new BooleanSetting("chat", "Say where you died in chat", true));
	public final BooleanSetting keepOld = add(new BooleanSetting("keep_old", "Keep earlier death waypoints", false));

	public final BooleanSetting card = add(new BooleanSetting("card", "Stellar card on the death screen", true));

	private boolean wasDead;

	public DeathWaypointsModule() {
		super("death_waypoints", "Death Waypoints", "Marks the spot where you die with a waypoint, and adds where you died and how long you lived to the death screen.", Category.WORLD, true);
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.player == null || mc.level == null) {
			wasDead = false;
			return;
		}
		boolean dead = mc.player.isDeadOrDying();
		if (dead && !wasDead && enabled) onDeath(mc);
		wasDead = dead;
	}

	/** Whether a "Death" waypoint is set when you die (not where the server hides coordinates). */
	public boolean keepsWaypoint() {
		return enabled && !com.stellarclient.data.ServerRules.hidesCoordinates(Minecraft.getInstance());
	}

	private void onDeath(Minecraft mc) {
		// Reduced debug info: the server hides coordinates, so no waypoint (and no coordinates in chat).
		if (com.stellarclient.data.ServerRules.hidesCoordinates(mc)) return;
		if (!keepOld.get()) Waypoints.remove(mc, NAME);
		int x = mc.player.getBlockX(), y = mc.player.getBlockY(), z = mc.player.getBlockZ();
		Waypoints.add(mc, NAME, x, y, z);
		if (chat.get()) {
			String where = Modules.STREAMER.hidesCoords() ? "a hidden spot" : x + ", " + y + ", " + z;
			Notifications.chat(Component.literal("You died at " + where + ". A ").withStyle(ChatFormatting.GRAY)
				.append(Component.literal(NAME).withStyle(ChatFormatting.RED))
				.append(Component.literal(" waypoint marks the spot.").withStyle(ChatFormatting.GRAY)));
		}
	}
}
