package com.stellarclient.qol;

import com.stellarclient.hud.Remembered;
import com.stellarclient.hud.TextModule;
import com.stellarclient.module.Category;
import net.minecraft.client.Minecraft;

/** Air Timer: the seconds of breath you have left under water. */
public class AirTimerModule extends TextModule {
	private final Remembered.Decimal seconds = new Remembered.Decimal(1, "s");

	public AirTimerModule() {
		super("air_timer", "Air Timer", "Seconds of breath left while you're under water.", Category.HUD, 4, 140, false);
	}

	@Override
	public boolean shouldRender(Minecraft mc) {
		return mc.player != null && mc.player.getAirSupply() < mc.player.getMaxAirSupply();
	}

	@Override
	protected String value(Minecraft mc) {
		int air = mc.player == null ? 0 : mc.player.getAirSupply();
		return air <= 0 ? "Drowning" : seconds.of(air / 2 / 10.0);
	}

	@Override
	protected String label(Minecraft mc) {
		return mc.player != null && mc.player.getAirSupply() <= 0 ? "" : "of air";
	}
}
