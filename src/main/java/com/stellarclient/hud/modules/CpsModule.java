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
	/** The last two numbers written out, and their text. */
	private int shownLeft, shownRight;
	private String text;

	public CpsModule() {
		super("cps", "CPS", "Left and right clicks per second.", com.stellarclient.module.Category.HUD, 4, 21, false);
	}

	@Override
	protected String value(Minecraft mc) {
		float ms = smooth.get() ? 110f : 0f;
		int l = left.next(StellarHud.LEFT_CLICKS.cps(), ms), r = right.next(StellarHud.RIGHT_CLICKS.cps(), ms);
		if (text == null || l != shownLeft || r != shownRight) {
			shownLeft = l;
			shownRight = r;
			text = l + " | " + r;
		}
		return text;
	}

	@Override
	protected String label(Minecraft mc) {
		return "CPS";
	}
}
