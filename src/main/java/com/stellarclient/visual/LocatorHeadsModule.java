package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;

/**
 * Locator Heads: on Minecraft's locator bar, each player is drawn as their skin's face (with the hat layer)
 * instead of a coloured dot, in the same place and with the same up and down arrows. A thin outline keeps the
 * dot's colour. Shows nothing the bar doesn't already show; drawn by LocatorBarMixin.
 */
public class LocatorHeadsModule extends Module {
	public final BooleanSetting outline = add(new BooleanSetting("outline", "Coloured outline", true));

	public LocatorHeadsModule() {
		super("locator_heads", "Locator Heads", "Shows players' faces instead of coloured dots on the locator bar.", Category.VISUALS, false);
	}
}
