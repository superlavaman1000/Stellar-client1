package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.ModeSetting;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

/**
 * Freelook: hold Left Alt to look around your player in third person without turning,
 * then let go to snap back. Off on servers known to forbid it.
 */
public class FreeLookModule extends Module {
	/** Servers whose rules forbid freelook. */
	private static final String[] BLOCKED = {"hypixel.net"};

	public final ModeSetting keyMode = add(new ModeSetting("key_mode", "Freelook key", "Hold", "Hold", "Toggle"));
	public final ModeSetting view = add(new ModeSetting("view", "View", "Behind", "Behind", "In front", "First person"));

	/** Set by StellarClient once the key mapping is registered. */
	public KeyMapping key;

	private boolean active;
	private boolean toggled;
	private boolean wasDown;
	private CameraType previous;
	private float yaw, pitch;

	public FreeLookModule() {
		super("freelook", "Freelook", "Look around without turning.", Category.VISUALS, true);
	}

	@Override
	public String description() {
		String k = boundKey(key);
		if (k == null) return "No freelook key set (Controls). Looks around without turning.";
		return (keyMode.is("Toggle") ? "Press " : "Hold ") + k + " to look around without turning.";
	}

	public boolean active() {
		return active;
	}

	public float yaw() {
		return yaw;
	}

	public float pitch() {
		return pitch;
	}

	private static boolean allowed(Minecraft mc) {
		if (mc.getCurrentServer() == null) return true;
		String ip = mc.getCurrentServer().ip.toLowerCase(Locale.ROOT);
		for (String b : BLOCKED) if (ip.equals(b) || ip.endsWith("." + b) || ip.startsWith(b + ":")) return false;
		return true;
	}

	@Override
	public void tick(Minecraft mc) {
		boolean down = key != null && key.isDown() && mc.gui.screen() == null;
		if (keyMode.is("Toggle")) {
			if (down && !wasDown) toggled = !toggled;
		} else {
			toggled = down;
		}
		wasDown = down;
		boolean want = enabled && toggled && mc.player != null && allowed(mc);
		if (want && !active) start(mc);
		else if (!want && active) stop(mc);
	}

	private void start(Minecraft mc) {
		active = true;
		yaw = mc.player.getYRot();
		pitch = mc.player.getXRot();
		previous = mc.options.getCameraType();
		CameraType type = view.is("In front") ? CameraType.THIRD_PERSON_FRONT : view.is("First person") ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK;
		mc.options.setCameraType(type);
	}

	private void stop(Minecraft mc) {
		active = false;
		toggled = false;
		if (previous != null) mc.options.setCameraType(previous);
		previous = null;
	}

	@Override
	protected void onDisable() {
		if (active) stop(Minecraft.getInstance());
	}

	/** Mouse movement while freelooking turns the camera instead of the player (same scale as Entity.turn). */
	public void turn(double dx, double dy) {
		yaw += (float) dx * 0.15F;
		pitch = Mth.clamp(pitch + (float) dy * 0.15F, -90, 90);
	}
}
