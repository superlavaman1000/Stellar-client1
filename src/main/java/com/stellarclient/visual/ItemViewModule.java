package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.NumberSetting;

/** Moves, scales and rotates the item in your hand, and changes how fast the swing animation plays. */
public class ItemViewModule extends Module {
	private static final String MAIN_SHIELD = "Shield in your main hand";
	private static final String OFF_SHIELD = "Shield in your offhand";

	public final NumberSetting x = add(new NumberSetting("x", "Position X", 0, -1, 1, 0.02, ""));
	public final NumberSetting y = add(new NumberSetting("y", "Position Y", 0, -1, 1, 0.02, ""));
	public final NumberSetting z = add(new NumberSetting("z", "Position Z", 0, -1, 1, 0.02, ""));
	public final NumberSetting size = add(new NumberSetting("size", "Item size", 1, 0.3, 1.5, 0.05, "x"));
	public final NumberSetting rotX = add(new NumberSetting("rot_x", "Rotation X", 0, -180, 180, 5, "°"));
	public final NumberSetting rotY = add(new NumberSetting("rot_y", "Rotation Y", 0, -180, 180, 5, "°"));
	public final NumberSetting rotZ = add(new NumberSetting("rot_z", "Rotation Z", 0, -180, 180, 5, "°"));
	public final NumberSetting swingSpeed = add(new NumberSetting("swing_speed", "Swing animation speed", 1, 0.25, 2, 0.05, "x"));
	// A shield has its own position and size on top of the above, separately for each hand. X is outwards
	// (towards that hand's edge of the screen), like Position X.
	public final NumberSetting shieldMainX = add(new NumberSetting("shield_main_x", "Main shield X", 0, -1, 1, 0.02, "").group(MAIN_SHIELD));
	public final NumberSetting shieldMainY = add(new NumberSetting("shield_main_y", "Main shield Y", 0, -1, 1, 0.02, "").group(MAIN_SHIELD));
	public final NumberSetting shieldMainZ = add(new NumberSetting("shield_main_z", "Main shield Z", 0, -1, 1, 0.02, "").group(MAIN_SHIELD));
	public final NumberSetting shieldMainSize = add(new NumberSetting("shield_main_size", "Main shield size", 1, 0.4, 1, 0.05, "x").group(MAIN_SHIELD));
	public final NumberSetting shieldOffX = add(new NumberSetting("shield_off_x", "Offhand shield X", 0, -1, 1, 0.02, "").group(OFF_SHIELD));
	public final NumberSetting shieldOffY = add(new NumberSetting("shield_off_y", "Offhand shield Y", 0, -1, 1, 0.02, "").group(OFF_SHIELD));
	public final NumberSetting shieldOffZ = add(new NumberSetting("shield_off_z", "Offhand shield Z", 0, -1, 1, 0.02, "").group(OFF_SHIELD));
	public final NumberSetting shieldOffSize = add(new NumberSetting("shield_off_size", "Offhand shield size", 1, 0.4, 1, 0.05, "x").group(OFF_SHIELD));

	public ItemViewModule() {
		super("item_view", "Item View", "Position, size and rotation of held items, a shield placed and sized separately for each hand, and swing speed. Visual only.", Category.VISUALS, false);
	}

	/** Before each hand had its own shield settings, one "shield_size" covered both: it carries over to both. */
	@Override
	public void migrate(com.google.gson.JsonObject saved) {
		com.google.gson.JsonElement old = saved.get("shield_size");
		if (old == null || !old.isJsonPrimitive()) return;
		if (!saved.has(shieldMainSize.id())) shieldMainSize.fromJson(old);
		if (!saved.has(shieldOffSize.id())) shieldOffSize.fromJson(old);
	}

	/** The hand the item being drawn is in, set by the hands mixin. */
	public net.minecraft.world.InteractionHand drawingHand = net.minecraft.world.InteractionHand.MAIN_HAND;

	/** True while the first-person item being drawn is a shield. */
	public boolean drawingShield() {
		return drawing.is(net.minecraft.world.item.Items.SHIELD);
	}

	private boolean offhandShield() {
		return drawingHand == net.minecraft.world.InteractionHand.OFF_HAND;
	}

	/** The extra offset of the shield being drawn (X outwards), for the hand it is in. */
	public float shieldX() {
		return (offhandShield() ? shieldOffX : shieldMainX).get().floatValue();
	}

	public float shieldY() {
		return (offhandShield() ? shieldOffY : shieldMainY).get().floatValue();
	}

	public float shieldZ() {
		return (offhandShield() ? shieldOffZ : shieldMainZ).get().floatValue();
	}

	public float shieldScale() {
		return (offhandShield() ? shieldOffSize : shieldMainSize).get().floatValue();
	}

	/** The item being drawn in first person right now, set by the hands mixin. */
	public net.minecraft.world.item.ItemStack drawing = net.minecraft.world.item.ItemStack.EMPTY;

	/** Swing duration in ticks after the speed setting (only for your own first-person swing). */
	public int swingDuration(int vanilla) {
		if (!enabled) return vanilla;
		return Math.max(1, Math.round((float) (vanilla / swingSpeed.get())));
	}
}
