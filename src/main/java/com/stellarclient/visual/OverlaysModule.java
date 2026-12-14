package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;

/** Cleaner screen overlays: a lower fire overlay and no pumpkin blur. */
public class OverlaysModule extends Module {
	public final NumberSetting fireHeight = add(new NumberSetting("fire_height", "Fire overlay lowered by", 30, 0, 60, 5, "%"));
	public final NumberSetting totemSize = add(new NumberSetting("totem_size", "Totem pop animation size (0 hides it)", 100, 0, 100, 5, "%"));
	public final BooleanSetting hidePumpkin = add(new BooleanSetting("hide_pumpkin", "Hide pumpkin overlay", true));

	public OverlaysModule() {
		super("overlays", "Clear Overlays", "Lower fire overlay, a smaller totem pop and no pumpkin blur, so you can see in fights.", Category.VISUALS, false);
	}

	/** How big to draw the totem pop animation: 1 is vanilla, 0 hides it. */
	public float totemScale() {
		return enabled ? totemSize.get().floatValue() / 100f : 1;
	}

	/** How far to move the fire overlay down, in its own units (0.3 is about a third of the screen). */
	public float fireOffset() {
		return enabled ? fireHeight.get().floatValue() / 100f : 0;
	}
}
