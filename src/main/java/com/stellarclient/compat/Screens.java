package com.stellarclient.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;

/** Vanilla screens whose constructors changed. 26.2's OptionsScreen also takes whether a world is open (1.21.x does not). */
public final class Screens {
	private Screens() {}

	public static OptionsScreen options(Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		//? if >=26.3 {
		return new OptionsScreen(parent, mc.options);
		//?} elif >=26.1 {
		/*return new OptionsScreen(parent, mc.options, mc.level != null);
		*///?} else
		/*return new OptionsScreen(parent, mc.options);*/
	}
}
