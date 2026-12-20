package com.stellarclient.practice;

import com.stellarclient.hud.StellarHud;
import com.stellarclient.practice.dojo.DrillInput;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The Aim Trainer's eyes (practice.dojo.DrillAim), called every frame from StellarHud.frame. Only while a drill
 * asks for it (DrillInput.clicks or DrillInput.track): each attack click goes to the drill with the exact look of
 * that frame, and in tracking each frame's time counts as on or off the target. Clicks with a screen open (chat,
 * inventory) don't count.
 */
public final class DrillClicks {
	private static long seen = -1;
	private static long last;

	private DrillClicks() {
	}

	public static void frame(Minecraft mc) {
		long clicks = StellarHud.LEFT_CLICKS.total();
		long now = System.nanoTime();
		long previous = last;
		last = now;
		boolean armed = DrillInput.clicks || DrillInput.track >= 0;
		if (!armed || mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) {
			seen = clicks;
			return;
		}
		boolean free = mc.gui.screen() == null;
		Vec3 eye = mc.player.getEyePosition();
		Vec3 look = mc.player.getViewVector(1f);
		if (seen >= 0 && clicks != seen && free && DrillInput.clicks) {
			DrillInput.click(new DrillInput.Click(eye.x, eye.y, eye.z, look.x, look.y, look.z, now));
		}
		seen = clicks;
		int id = DrillInput.track;
		if (id >= 0 && free && previous > 0) {
			Entity target = mc.level.getEntity(id);
			if (target != null) {
				boolean on = target.getBoundingBox().inflate(0.1).clip(eye, eye.add(look.scale(64))).isPresent();
				DrillInput.frame(on, Math.min(now - previous, 100_000_000L));
			}
		}
	}
}
