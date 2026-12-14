package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;

/** Lights up dark areas the way night vision does, without the potion. */
public class FullbrightModule extends Module {
	public final NumberSetting strength = add(new NumberSetting("strength", "Strength", 100, 10, 100, 5, "%"));

	public FullbrightModule() {
		super("fullbright", "Fullbright", "See in the dark: everything lit like night vision.", Category.VISUALS, false);
	}
}
