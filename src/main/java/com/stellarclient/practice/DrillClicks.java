package com.stellarclient.practice;

import com.stellarclient.hud.StellarHud;
import com.stellarclient.practice.dojo.DrillInput;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/**
 * The Aim Trainer's eyes (practice.dojo.DrillAim). Only while a drill asks for it (DrillInput.clicks or
 * DrillInput.track).
 *
 * Clicks: each attack the game takes (Minecraft.startAttack, see mixin.DrillAttackMixin) is one click, so clicks
 * shorter than a frame still count. The frame that first saw the button go down gives the exact time and look of
 * the click; a click too short for any frame to see uses the time and look of the tick that took it. Clicks with a
 * screen open (chat, inventory) don't count.
 *
 * Tracking: each frame's time counts as on or off the target.
 */
public final class DrillClicks {
	private static long seen = -1;
	private static long last;
	/** The last press a frame saw and no attack has used yet: time (0 = none) and look. */
	private static long pressNanos;
	private static Vec3 pressEye, pressLook;
	/** Whether that press was already sent by the frame (before the first attack showed the hook works). */
	private static boolean pressSent;
	/** Whether startAttack reaches us at all; if not, frames send the clicks themselves. */
	private static boolean hooked;

	private DrillClicks() {
	}

	private static boolean armed(Minecraft mc) {
		return (DrillInput.clicks || DrillInput.track >= 0) && mc.player != null && mc.level != null
			&& mc.getSingleplayerServer() != null;
	}

	/** Called every frame from StellarHud.frame. */
	public static void frame(Minecraft mc) {
		long clicks = StellarHud.LEFT_CLICKS.total();
		long now = System.nanoTime();
		long previous = last;
		last = now;
		if (!armed(mc)) {
			seen = clicks;
			pressNanos = 0;
			return;
		}
		boolean free = mc.gui.screen() == null;
		Vec3 eye = mc.player.getEyePosition();
		Vec3 look = mc.player.getViewVector(1f);
		if (seen >= 0 && clicks != seen && free && DrillInput.clicks) {
			pressNanos = now;
			pressEye = eye;
			pressLook = look;
			pressSent = !hooked;
			if (pressSent) DrillInput.click(new DrillInput.Click(eye.x, eye.y, eye.z, look.x, look.y, look.z, now));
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

	/** Called for every attack click the game takes (mixin.DrillAttackMixin). */
	public static void attack(Minecraft mc) {
		hooked = true;
		DrillHoldClient.attacked(mc);
		if (!armed(mc) || !DrillInput.clicks || mc.gui.screen() != null) return;
		long now = System.nanoTime();
		Vec3 eye = mc.player.getEyePosition();
		Vec3 look = mc.player.getViewVector(1f);
		boolean recent = pressNanos != 0 && now - pressNanos < 150_000_000L;
		if (recent && pressSent) {
			pressNanos = 0;
			return;
		}
		if (recent) {
			now = pressNanos;
			eye = pressEye;
			look = pressLook;
		}
		pressNanos = 0;
		DrillInput.click(new DrillInput.Click(eye.x, eye.y, eye.z, look.x, look.y, look.z, now));
	}
}
