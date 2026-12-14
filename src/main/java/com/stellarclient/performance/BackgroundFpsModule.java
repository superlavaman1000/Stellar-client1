package com.stellarclient.performance;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;

/** Caps FPS while Minecraft isn't the focused window, so it stops heating your PC in the background. */
public class BackgroundFpsModule extends Module {
	public final NumberSetting fps = add(new NumberSetting("fps", "FPS in the background", 30, 5, 120, 5, ""));

	public BackgroundFpsModule() {
		super("background_fps", "Background FPS Limit", "Lowers FPS while you're tabbed out, to save power and keep your PC cool.",
			Category.PERFORMANCE, true);
	}

	/** The limit to use now, given the limit Minecraft picked. */
	public int limit(int vanilla, boolean focused) {
		if (!enabled || focused) return vanilla;
		return Math.min(vanilla, fps.get().intValue());
	}
}
