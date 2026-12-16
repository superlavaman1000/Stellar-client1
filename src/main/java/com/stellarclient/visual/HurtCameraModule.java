package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;

/**
 * Hurt Camera: how hard the camera tilts when you take damage.
 *
 * Vanilla already has this as Accessibility > Damage Tilt (0-100%), and in 26.3 that tilt is the only camera
 * effect of taking damage: there is no separate hurt bob or red screen flash. So the slider is a handy front-end
 * that overrides Damage Tilt while the module is on, without changing your vanilla option. The one extra is the
 * slow roll the camera does when you die, which vanilla can't turn off.
 */
public class HurtCameraModule extends Module {
	public final NumberSetting strength = add(new NumberSetting("strength", "Hurt tilt strength", 0, 0, 100, 5, "%"));
	public final BooleanSetting deathRoll = add(new BooleanSetting("death_roll", "Camera roll when you die", true));

	public HurtCameraModule() {
		super("hurt_camera", "Hurt Camera", "How much the screen tilts when you take damage (0% keeps it still), "
			+ "and whether it rolls when you die. Overrides vanilla's Damage Tilt while on.", Category.VISUALS, false);
	}

	/** The tilt strength to use instead of vanilla's Damage Tilt option (0..1). */
	public double tilt(double vanilla) {
		return enabled ? strength.get() / 100.0 : vanilla;
	}

	/** Degrees of the death roll to use. */
	public float deathRoll(float vanilla) {
		return enabled && !deathRoll.get() ? 0 : vanilla;
	}

	/** Vanilla's own Damage Tilt option, shown for reference. */
	public static double vanillaTilt(Minecraft mc) {
		return mc.options.damageTiltStrength().get();
	}

	@Override
	public String description() {
		Minecraft mc = Minecraft.getInstance();
		String vanilla = mc.options == null ? "" : " (Vanilla Damage Tilt is " + Math.round(vanillaTilt(mc) * 100) + "%.)";
		return super.description() + vanilla;
	}
}
