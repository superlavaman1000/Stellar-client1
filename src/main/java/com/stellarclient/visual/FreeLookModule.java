package com.stellarclient.visual;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybind.Mode;
import com.stellarclient.input.Keybinds;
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

	public final ModeSetting view = add(new ModeSetting("view", "View", "Behind", "Behind", "In front", "First person"));

	/** The freelook key, shared with Minecraft's Controls screen. */
	public final KeyMapping key = Keybinds.controls("key.stellar.freelook", InputConstants.KEY_LALT);

	private boolean active;
	private boolean toggled;
	private CameraType previous;
	private float yaw, pitch;

	public FreeLookModule() {
		super("freelook", "Freelook", "Look around without turning.", Category.VISUALS, true);
	}

	@Override
	protected Keybind createBind() {
		return new Keybind(key, true, m -> m == Mode.HOLD ? "looks around while held" : "press to look around, press again to stop", Mode.HOLD, Mode.TOGGLE);
	}

	@Override
	public boolean handlesOwnKey() {
		return true;
	}

	private boolean toggleMode() {
		return bind().is(Mode.TOGGLE);
	}

	@Override
	public String description() {
		String k = boundKey(key);
		if (k == null) return "No freelook key set (Controls). Looks around without turning.";
		return (toggleMode() ? "Press " : "Hold ") + k + " to look around without turning.";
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
		// Minecraft counts every press of the key for us, even quick taps between ticks.
		int presses = 0;
		while (key.consumeClick()) presses++;
		if (toggleMode()) {
			if (presses % 2 == 1 && mc.gui.screen() == null) toggled = !toggled;
		} else {
			toggled = key.isDown() && mc.gui.screen() == null;
		}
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
