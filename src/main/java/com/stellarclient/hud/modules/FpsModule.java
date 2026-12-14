package com.stellarclient.hud.modules;

import com.stellarclient.hud.TextModule;
import net.minecraft.client.Minecraft;

public class FpsModule extends TextModule {
	public FpsModule() {
		super("fps", "FPS", 4, 4);
	}

	@Override
	protected String value(Minecraft mc) {
		return Integer.toString(mc.getFps());
	}

	@Override
	protected String label() {
		return "FPS";
	}
}
