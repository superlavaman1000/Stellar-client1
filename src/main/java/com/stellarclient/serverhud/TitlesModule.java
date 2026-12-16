package com.stellarclient.serverhud;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;

/** The big title and subtitle servers put in the middle of the screen: smaller, bigger, or off. */
public class TitlesModule extends Module {
	public final NumberSetting scale = add(new NumberSetting("scale", "Scale", 1.0, 0.25, 1.5, 0.05, "x"));

	public TitlesModule() {
		super("titles", "Titles", "Resize the title and subtitle in the middle of the screen. Turn off to hide them.", Category.HUD, true);
	}

	public float scaleFactor() {
		return scale.get().floatValue();
	}
}
