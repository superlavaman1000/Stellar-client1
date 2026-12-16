package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;

/** Cleaner screen overlays: no pumpkin blur. (The lower fire and smaller totem are in PvP Optimizer.) */
public class OverlaysModule extends Module {
	public final BooleanSetting hidePumpkin = add(new BooleanSetting("hide_pumpkin", "Hide pumpkin overlay", true));

	public OverlaysModule() {
		super("overlays", "Clear Overlays", "No pumpkin blur, so you can see in fights.", Category.VISUALS, false);
	}


}
