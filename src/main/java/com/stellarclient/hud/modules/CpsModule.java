package com.stellarclient.hud.modules;

import com.stellarclient.hud.HudCounter;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.hud.TextModule;
import net.minecraft.client.Minecraft;

/** Shows left and right clicks per second as "12 | 4 CPS". */
public class CpsModule extends TextModule {
	public final BooleanSetting smooth = add(new BooleanSetting("smooth_numbers", "Count smoothly", true));
	private final HudCounter left = new HudCounter();
	private final HudCounter right = new HudCounter();

	public CpsModule() {
		super("cps", "CPS", "Left and right clicks per second.", com.stellarclient.module.Category.HUD, 4, 21, false);
	}

	@Override
	protected String value(Minecraft mc) {
		float ms = smooth.get() ? 110f : 0f;
		return left.next(StellarHud.LEFT_CLICKS.cps(), ms) + " | " + right.next(StellarHud.RIGHT_CLICKS.cps(), ms);
	}

	@Override
	protected String label(Minecraft mc) {
		return "CPS";
	}
}
