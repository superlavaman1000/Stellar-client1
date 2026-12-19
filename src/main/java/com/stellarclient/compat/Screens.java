package com.stellarclient.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;

/** Vanilla screens whose constructors changed. 26.2's OptionsScreen also takes whether a world is open. */
public final class Screens {
	private Screens() {}

	public static OptionsScreen options(Screen parent) {
		Minecraft mc = Minecraft.getInstance();
		//? if !=1.21.4 {
		//? if >=26.3 {
		return new OptionsScreen(parent, mc.options);
		//?} else if <=1.21.2 {
		/*return new OptionsScreen(parent, mc.options);
		*///?} else {
		/*return new OptionsScreen(parent, mc.options, mc.level != null);
		*///?}
		//?} else {
		/*return new OptionsScreen(parent, mc.options);
		*///?}
	}
}
