package com.stellarclient.stats;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.gui.screens.Screen;

/** Stellar Statistics: opens the statistics screen; its settings switch tracking and the session summary. */
public class StatisticsModule extends Module {
	public final BooleanSetting track = add(new BooleanSetting("track", "Track statistics", true));
	public final BooleanSetting summary = add(new BooleanSetting("summary", "Session summary when you leave", false));

	public StatisticsModule() {
		super("statistics", "Stellar Statistics", "Kills, deaths, combos, accuracy, playtime and performance, all-time and per session.",
			Category.STATISTICS, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new StatisticsScreen(parent);
	}

	@Override
	public void tick(net.minecraft.client.Minecraft mc) {
		StellarStats.tick(mc);
	}
}
