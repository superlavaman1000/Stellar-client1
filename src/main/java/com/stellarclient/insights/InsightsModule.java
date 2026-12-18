package com.stellarclient.insights;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.gui.screens.Screen;

/** Stellar Insights: a report after every fight, with tips and how it compares to your usual. */
public class InsightsModule extends Module {
	public final BooleanSetting record = add(new BooleanSetting("record", "Record fights", true));
	public final BooleanSetting report = add(new BooleanSetting("report", "Fight summary in chat", false));
	public final NumberSetting minSeconds = add(new NumberSetting("min_seconds", "Shortest fight to keep", 3, 1, 30, 1, " s"));

	public InsightsModule() {
		super("insights", "Stellar Insights", "Reports on your fights against other players: hits, misses, crits, lost combos, a timeline and tips, compared to your usual.",
			Category.STATISTICS, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new InsightsScreen(parent);
	}
}
