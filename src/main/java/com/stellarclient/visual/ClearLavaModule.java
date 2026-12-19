package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.ModeSetting;

/** See while you're in lava instead of a dark orange wall: lava fog thinned to a faint haze, or gone. */
public class ClearLavaModule extends Module {
	/** Where the thin haze is fully orange, in blocks. Vanilla's lava fog ends after about one block. */
	public static final float HAZE_END = 48f;

	public final ModeSetting view = add(new ModeSetting("view", "View in lava", "Faint orange haze", "Faint orange haze", "No fog"));

	public ClearLavaModule() {
		super("clear_lava", "Clear Lava", "See clearly while you're in lava: its thick fog becomes a faint orange haze, so you still know you're in it.",
			Category.VISUALS, true);
	}

	public boolean noFog() {
		return view.is("No fog");
	}
}
