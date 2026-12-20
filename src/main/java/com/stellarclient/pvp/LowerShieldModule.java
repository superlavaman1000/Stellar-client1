package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;

/** Lower Shield: draws your first-person shield lower, so it covers less of the screen. */
public class LowerShieldModule extends Module {
	public final NumberSetting amount = add(new NumberSetting("amount", "Shield lowered by", 0.15, 0, 0.5, 0.01, ""));

	public LowerShieldModule() {
		super("lower_shield", "Lower Shield",
			"Draws the shield in your hand lower, so it covers less of the screen while you block.",
			Category.PVP, false);
	}

	/** How far to lower your shield in first person. */
	public float offset() {
		return enabled ? amount.get().floatValue() : 0;
	}
}
