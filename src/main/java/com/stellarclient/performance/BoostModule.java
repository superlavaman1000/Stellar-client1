package com.stellarclient.performance;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Stellar Boost: performance presets, hardware-based recommendations and a built-in benchmark. */
public class BoostModule extends Module {
	public final NumberSetting seconds = add(new NumberSetting("benchmark_seconds", "Benchmark length", 10, 5, 30, 1, "s"));
	public final BooleanSetting rotate = add(new BooleanSetting("rotate_camera", "Turn the camera while measuring", true));

	public BoostModule() {
		super("boost", "Stellar Boost", "One-click optimization: performance presets, a benchmark and before-and-after results.", Category.PERFORMANCE, false);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new BoostScreen(parent);
	}

	@Override
	public void tick(Minecraft mc) {
		StellarBoost.tick(mc);
	}
}
