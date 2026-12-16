package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudCounter;
import com.stellarclient.hud.TextModule;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;

public class FpsModule extends TextModule {
	public final BooleanSetting smooth = add(new BooleanSetting("smooth_numbers", "Count smoothly", true));
	private final HudCounter counter = new HudCounter();

	public FpsModule() {
		super("fps", "FPS", "Shows your current frames per second.", 4, 4);
	}

	@Override
	protected String value(Minecraft mc) {
		return Integer.toString(counter.next(mc.getFps(), smooth.get() ? 160f : 0f));
	}

	@Override
	protected String label(Minecraft mc) {
		return "FPS";
	}
}
