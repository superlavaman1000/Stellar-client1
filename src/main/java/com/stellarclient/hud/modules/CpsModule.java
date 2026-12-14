package com.stellarclient.hud.modules;

import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.TextModule;
import net.minecraft.client.Minecraft;

/** Shows left and right clicks per second as "12 | 4 CPS". */
public class CpsModule extends TextModule {
	public CpsModule() {
		super("cps", "CPS", "Left and right clicks per second.", 4, 21);
	}

	@Override
	protected String value(Minecraft mc) {
		return StellarHud.LEFT_CLICKS.cps() + " | " + StellarHud.RIGHT_CLICKS.cps();
	}

	@Override
	protected String label(Minecraft mc) {
		return "CPS";
	}
}
