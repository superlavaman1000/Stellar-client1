package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;

/** See further underwater. */
public class ClearWaterModule extends Module {
	public final ModeSetting view = add(new ModeSetting("view", "Underwater view", "Very clear", "Clearer", "Very clear", "No fog"));
	public final BooleanSetting instant = add(new BooleanSetting("instant", "Full view as soon as you dive", true));
	public final BooleanSetting hideTint = add(new BooleanSetting("hide_tint", "Hide the underwater screen tint", true));

	public ClearWaterModule() {
		super("clear_water", "Clear Water", "See much further underwater, right away, without the blue screen tint.", Category.VISUALS, false);
	}

	/** How much further you see than vanilla, or 0 for no water fog at all. */
	public float multiplier() {
		if (view.is("No fog")) return 0;
		return view.is("Clearer") ? 2 : 4;
	}

	public boolean hidesTint() {
		return enabled && hideTint.get();
	}
}
