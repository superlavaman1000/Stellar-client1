package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/** Hold the zoom key (C by default) to zoom in. Smooth, scroll-adjustable, with lower mouse sensitivity. */
public class ZoomModule extends Module {
	public final NumberSetting factor = add(new NumberSetting("factor", "Zoom", 4, 1.5, 50, 0.5, "x"));
	public final BooleanSetting smooth = add(new BooleanSetting("smooth", "Smooth zoom", true));
	public final BooleanSetting scroll = add(new BooleanSetting("scroll", "Scroll to adjust", true));
	public final BooleanSetting lowerSensitivity = add(new BooleanSetting("lower_sensitivity", "Lower mouse sensitivity", true));

	/** Set by StellarClient once the key mapping is registered. */
	public KeyMapping key;
	private double scrollFactor = 1;
	private double current = 1;
	private double previous = 1;

	public ZoomModule() {
		super("zoom", "Zoom", "Hold the zoom key (C) to zoom in. Scroll while zooming to adjust.", Category.VISUALS, true);
	}

	public boolean zooming() {
		return enabled && key != null && key.isDown() && Minecraft.getInstance().gui.screen() == null;
	}

	@Override
	public void tick(Minecraft mc) {
		previous = current;
		double target = zooming() ? Math.max(1, factor.get() * scrollFactor) : 1;
		if (!zooming()) scrollFactor = 1;
		current = smooth.get() ? current + (target - current) * 0.5 : target;
		if (Math.abs(current - target) < 0.01) current = target;
	}

	/** Zoom multiplier this frame (1 = no zoom). */
	public double amount(float partialTick) {
		return previous + (current - previous) * partialTick;
	}

	/** Scroll while zooming; returns true when the scroll was used. */
	public boolean onScroll(int wheel) {
		if (!zooming() || !scroll.get()) return false;
		scrollFactor = Math.max(0.25, Math.min(10, scrollFactor * (wheel > 0 ? 1.25 : 0.8)));
		return true;
	}
}
