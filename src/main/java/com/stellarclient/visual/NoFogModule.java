package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;

/** Removes world, lava and powder snow fog. Blindness and Darkness keep theirs: hiding them would be cheating. */
public class NoFogModule extends Module {
	public final BooleanSetting world = add(new BooleanSetting("world", "World fog (rain, Nether, End, boss fights)", true));
	public final BooleanSetting lava = add(new BooleanSetting("lava", "Lava fog", true));
	public final BooleanSetting snow = add(new BooleanSetting("snow", "Powder snow fog", true));

	/** Whether lava is cleared now: not on servers that forbid seeing through it (the clear_lava rule). */
	public boolean clearsLava() {
		return enabled && lava.get() && com.stellarclient.data.ServerRules.allows("clear_lava");
	}

	public NoFogModule() {
		super("no_fog", "No Fog", "See all the way to your render distance: no rain, Nether, lava or powder snow fog.", Category.VISUALS, false);
	}
}
