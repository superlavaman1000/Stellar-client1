package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;

/** Moves, scales and rotates the item in your hand, and changes how fast the swing animation plays. */
public class ItemViewModule extends Module {
	public final NumberSetting x = add(new NumberSetting("x", "Position X", 0, -1, 1, 0.02, ""));
	public final NumberSetting y = add(new NumberSetting("y", "Position Y", 0, -1, 1, 0.02, ""));
	public final NumberSetting z = add(new NumberSetting("z", "Position Z", 0, -1, 1, 0.02, ""));
	public final NumberSetting size = add(new NumberSetting("size", "Item size", 1, 0.3, 1.5, 0.05, "x"));
	public final NumberSetting rotX = add(new NumberSetting("rot_x", "Rotation X", 0, -180, 180, 5, "°"));
	public final NumberSetting rotY = add(new NumberSetting("rot_y", "Rotation Y", 0, -180, 180, 5, "°"));
	public final NumberSetting rotZ = add(new NumberSetting("rot_z", "Rotation Z", 0, -180, 180, 5, "°"));
	public final NumberSetting shieldSize = add(new NumberSetting("shield_size", "Shield size", 1, 0.4, 1, 0.05, "x"));
	public final NumberSetting shieldLower = add(new NumberSetting("shield_lower", "Shield lowered by", 0, 0, 0.5, 0.02, ""));
	public final NumberSetting swingSpeed = add(new NumberSetting("swing_speed", "Swing animation speed", 1, 0.25, 2, 0.05, "x"));

	public ItemViewModule() {
		super("item_view", "Item View", "Position, size and rotation of held items, a smaller or lower shield, and swing speed. Visual only.", Category.VISUALS, false);
	}

	/** The item being drawn in first person right now, set by the hands mixin. */
	public net.minecraft.world.item.ItemStack drawing = net.minecraft.world.item.ItemStack.EMPTY;

	/** Swing duration in ticks after the speed setting (only for your own first-person swing). */
	public int swingDuration(int vanilla) {
		if (!enabled) return vanilla;
		return Math.max(1, Math.round((float) (vanilla / swingSpeed.get())));
	}
}
