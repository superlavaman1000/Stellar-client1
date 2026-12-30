package com.stellarclient.qol;

import com.stellarclient.data.ServerRules;
import com.stellarclient.hud.TextModule;
import com.stellarclient.module.Category;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Death Timer: after you die with items on you, how long they still lie there (Minecraft clears dropped items after
 * five minutes) and which way they are. Goes away when you're back at the spot or the time is up, and never shows when
 * you kept your things.
 */
public class DeathTimerModule extends TextModule {
	/** How long dropped items last, in ticks. */
	public static final int LIFE = 6000;
	private static final String[] POINTS = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};

	public final BooleanSetting way = add(new BooleanSetting("way", "Distance and direction", true));

	/** Ticks left, or 0 when there's nothing to go back for. */
	private int left;
	private double x, y, z;
	private ResourceKey<Level> dimension;
	private boolean wasDead;
	/** How many items you carry, and how many you died with. */
	private int carrying, lost;
	/** Ticks near the spot, and since the respawn (-1 before it). */
	private int near, back;

	public DeathTimerModule() {
		super("death_timer", "Death Timer", "Counts down the five minutes your dropped items last after you die, and points the way back to them.",
			Category.WORLD, 4, 90, false);
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) {
			left = 0;
			wasDead = false;
			return;
		}
		boolean dead = mc.player.isDeadOrDying();
		if (dead && !wasDead) {
			left = enabled && carrying > 0 ? LIFE : 0;
			lost = carrying;
			x = mc.player.getX();
			y = mc.player.getY();
			z = mc.player.getZ();
			dimension = mc.level.dimension();
			back = -1;
			near = 0;
		} else if (!dead) {
			// what you carry just before dying; read while alive, as the server may already have emptied it by then
			int items = 0;
			for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) items += mc.player.getInventory().getItem(i).getCount();
			if (wasDead) back = 0;
			else if (back >= 0) back++;
			// kept (or given back) your things; a few starter items on respawning don't count
			if (left > 0 && back >= 0 && back < 40 && items * 2 >= lost) left = 0;
			carrying = items;
		}
		wasDead = dead;
		if (left > 0 && !mc.isPaused()) {
			left--;
			boolean here = !dead && mc.level.dimension() == dimension && mc.player.distanceToSqr(x, y, z) < 36;
			near = here ? near + 1 : 0;
			if (near > 60) left = 0;
		}
	}

	/** Ticks left on the countdown, 0 when it isn't running. (For tests.) */
	public int ticksLeft() {
		return left;
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && left > 0;
	}

	@Override
	protected String value(Minecraft mc) {
		int s = (left + 19) / 20;
		return s / 60 + ":" + String.format(Locale.ROOT, "%02d", s % 60);
	}

	@Override
	protected String label(Minecraft mc) {
		String text = "to get your items";
		// a server that hides coordinates, and Streamer Mode, keep the way to it hidden too
		if (!way.get() || mc.player == null || mc.player.isDeadOrDying() || ServerRules.hidesCoordinates(mc) || Modules.STREAMER.hidesCoords()) return text;
		if (mc.level.dimension() != dimension) return text + " · in another dimension";
		double dx = x - mc.player.getX(), dz = z - mc.player.getZ();
		long far = Math.round(Math.sqrt(dx * dx + dz * dz));
		int up = (int) Math.round(y - mc.player.getY());
		String height = Math.abs(up) < 6 ? "" : up > 0 ? ", " + up + " up" : ", " + -up + " down";
		if (far < 3) return text + " · here" + height;
		// yaw 0 is south (+z), growing towards the west (-x)
		double yaw = Math.toDegrees(Math.atan2(-dx, dz));
		return text + " · " + far + " blocks " + POINTS[Math.floorMod((int) Math.round(yaw / 45), 8)] + height;
	}
}
