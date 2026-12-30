package com.stellarclient.qol;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybind.Mode;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.social.Notifications;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Auto Walk: a key that keeps you walking forward until you press it again, walk back or get hurt. You still steer. */
public class AutoWalkModule extends Module {
	public final BooleanSetting stopHurt = add(new BooleanSetting("stop_hurt", "Stop when you take damage", true));

	public final KeyMapping key = Keybinds.controls("key.stellar.auto_walk", InputConstants.UNKNOWN.getValue());
	private boolean walking;

	public AutoWalkModule() {
		super("auto_walk", "Auto Walk", "Keeps you walking forward without holding the key.", Category.MOVEMENT, true);
	}

	@Override
	protected Keybind createBind() {
		return new Keybind(key, true, m -> "press to walk, press again to stop", Mode.PRESS);
	}

	@Override
	public boolean handlesOwnKey() {
		return true;
	}

	@Override
	public String description() {
		String k = boundKey(key);
		return k == null ? "Keeps you walking forward without holding the key. Set its key first: it has none yet."
			: "Press " + k + " to keep walking forward; press it again, walk back or get hurt to stop.";
	}

	public boolean walking() {
		return walking;
	}

	private void stop(Minecraft mc) {
		if (!walking) return;
		walking = false;
		if (mc.options != null) mc.options.keyUp.setDown(false);
	}

	@Override
	protected void onDisable() {
		stop(Minecraft.getInstance());
	}

	@Override
	public void tick(Minecraft mc) {
		boolean pressed = false;
		while (key.consumeClick()) pressed = true;
		if (!enabled || mc.player == null || !mc.player.isAlive()) {
			stop(mc);
			return;
		}
		if (mc.gui.screen() != null) return;
		if (pressed) {
			if (walking) stop(mc);
			else walking = true;
			Notifications.toast(name(), walking ? "On" : "Off", walking ? 0xFF4ADE80 : 0xFFF87171);
		} else if (walking && (mc.options.keyDown.isDown() || stopHurt.get() && mc.player.hurtTime > 0)) {
			stop(mc);
			Notifications.toast(name(), "Off", 0xFFF87171);
		}
		if (walking) mc.options.keyUp.setDown(true);
	}
}
