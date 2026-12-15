package com.stellarclient.visual;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.input.Keybind;
import com.stellarclient.input.Keybind.Mode;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Zoom in the style of Zoomify: hold (or toggle) the zoom key for a smooth, eased zoom, scroll to zoom
 * further in steps, and turn slower while zoomed so aim stays steady.
 *
 * Everything animates per frame against the clock, so the zoom is smooth at any frame rate.
 */
public class ZoomModule extends Module {
	private static final int SCROLL_STEPS = 10;
	/** Each scroll step adds this share of the starting zoom (Zoomify's default, 150%). */
	private static final double STEP_SHARE = 1.5;

	public final NumberSetting factor = add(new NumberSetting("factor", "Zoom", 4, 1.5, 20, 0.5, "x"));
	public final NumberSetting transition = add(new NumberSetting("transition", "Zoom speed", 0.25, 0, 1, 0.05, "s"));
	public final BooleanSetting scroll = add(new BooleanSetting("scroll", "Scroll to zoom further", true));
	public final NumberSetting relativeSensitivity = add(new NumberSetting("relative_sensitivity", "Slower aim while zoomed", 50, 0, 100, 5, "%"));
	public final BooleanSetting cinematic = add(new BooleanSetting("cinematic", "Cinematic camera while zoomed", false));
	public final BooleanSetting zoomHand = add(new BooleanSetting("zoom_hand", "Zoom your hand too", true));

	/** The zoom key, shared with Minecraft's Controls screen. */
	public final KeyMapping key = Keybinds.controls("key.stellar.zoom", InputConstants.KEY_C);

	private boolean toggled;
	private int steps;
	private double smoothSteps;

	/** How far into the zoom we are (0 = none, 1 = fully zoomed), eased. */
	private double from;
	private double to;
	private long changedAt;
	private long lastFrame;
	private double zoom = 1;

	public ZoomModule() {
		super("zoom", "Zoom", "Zoom in smoothly; scroll while zooming to zoom further.", Category.VISUALS, true);
	}

	@Override
	protected Keybind createBind() {
		return new Keybind(key, true, m -> m == Mode.HOLD ? "zooms while held" : "press to zoom, press again to stop", Mode.HOLD, Mode.TOGGLE);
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
		if (k == null) return "No zoom key set (Controls). Zooms in smoothly; scroll while zooming to zoom further.";
		return (toggleMode() ? "Press " : "Hold ") + k + " to zoom smoothly; scroll while zooming to zoom further.";
	}

	/** Whether the zoom key is held (or toggled on) right now. */
	public boolean zooming() {
		if (!enabled || Minecraft.getInstance().gui.screen() != null) return false;
		return toggleMode() ? toggled : key.isDown();
	}

	@Override
	public void tick(Minecraft mc) {
		// Minecraft counts every press of the key for us, even quick taps between ticks.
		int presses = 0;
		while (key.consumeClick()) presses++;
		if (!toggleMode() || mc.gui.screen() != null) toggled = false;
		else if (presses % 2 == 1) toggled = !toggled;
	}

	@Override
	protected void onDisable() {
		toggled = false;
	}

	private static double easeOutExpo(double t) {
		return t >= 1 ? 1 : 1 - Math.pow(2, -10 * t);
	}

	/** Advances the animation; called once per frame from the camera. */
	private void update() {
		long now = System.nanoTime();
		double dt = lastFrame == 0 ? 0 : Math.min(0.25, (now - lastFrame) / 1e9);
		lastFrame = now;

		double target = zooming() ? 1 : 0;
		if (target != to) {
			from = progress(now);
			to = target;
			changedAt = now;
		}
		double p = progress(now);

		// Scroll steps glide instead of jumping; they reset once fully zoomed out.
		smoothSteps += (steps - smoothSteps) * (1 - Math.exp(-dt * 18));
		if (p <= 0.0001 && to == 0) {
			steps = 0;
			smoothSteps = 0;
		}
		double full = factor.get() * (1 + smoothSteps * STEP_SHARE);
		zoom = 1 + (full - 1) * p;
	}

	private double progress(long now) {
		double seconds = transition.get();
		if (seconds <= 0) return to;
		double t = (now - changedAt) / 1e9 / seconds;
		return from + (to - from) * easeOutExpo(Math.min(1, t));
	}

	/** Zoom multiplier this frame (1 = no zoom). Advances the animation, so call it once per frame. */
	public double frameZoom() {
		update();
		return zoom;
	}

	/** The multiplier from the last frame, without advancing it. */
	public double current() {
		return zoom;
	}

	/** How much to scale mouse turning by while zoomed. */
	public double turnScale() {
		if (zoom <= 1.0001) return 1;
		return 1 / (1 + (zoom - 1) * relativeSensitivity.get() / 100);
	}

	public boolean cinematicNow() {
		return cinematic.get() && zoom > 1.0001;
	}

	/** Scroll while zooming; returns true when the scroll was used. */
	public boolean onScroll(int wheel) {
		if (!zooming() || !scroll.get() || wheel == 0) return false;
		steps = Math.max(0, Math.min(SCROLL_STEPS, steps + (wheel > 0 ? 1 : -1)));
		return true;
	}
}
