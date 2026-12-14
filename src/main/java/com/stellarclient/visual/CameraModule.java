package com.stellarclient.visual;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Camera: custom FOV past vanilla's limit, steady FOV while sprinting, and an optional strafe roll. */
public class CameraModule extends Module {
	public final NumberSetting fov = add(new NumberSetting("fov", "Custom FOV (0 = use vanilla's)", 0, 0, 150, 1, "°"));
	public final ModeSetting fovChanges = add(new ModeSetting("fov_changes", "FOV changes", "Vanilla", "Vanilla", "Only bow and spyglass", "None"));
	public final NumberSetting roll = add(new NumberSetting("roll", "Camera roll when strafing", 0, 0, 6, 0.5, "°"));

	private float rollNow;
	private long lastFrame;

	public CameraModule() {
		super("camera", "Camera", "Custom FOV up to 150°, a steady FOV that ignores sprinting and speed, and a gentle roll when strafing.",
			Category.VISUALS, false);
	}

	/** The base FOV to use instead of the options value, or -1 to keep it. */
	public float customFov() {
		return enabled && fov.get() >= 30 ? fov.get().floatValue() : -1;
	}

	/** Replaces vanilla's FOV modifier according to the "FOV changes" setting. */
	public float fovModifier(AbstractClientPlayer player, boolean firstPerson, float effectScale, float vanilla) {
		if (!enabled || fovChanges.is("Vanilla")) return vanilla;
		if (fovChanges.is("None")) return 1.0f;
		float modifier = 1.0f;
		if (player.isUsingItem()) {
			if (player.getUseItem().is(Items.BOW)) {
				float scale = Math.min(player.getTicksUsingItem() / 20.0f, 1.0f);
				modifier = 1.0f - Mth.square(scale) * 0.15f;
			} else if (firstPerson && player.isScoping()) {
				return 0.1f;
			}
		}
		return Mth.lerp(effectScale, 1.0f, modifier);
	}

	/** Degrees to roll the camera this frame, eased toward your sideways speed. */
	public float rollDegrees() {
		long now = System.nanoTime();
		float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1e9f);
		lastFrame = now;
		float target = 0;
		Minecraft mc = Minecraft.getInstance();
		if (enabled && roll.get() > 0 && mc.player != null && mc.options.getCameraType().isFirstPerson()) {
			Vec3 v = mc.player.getDeltaMovement();
			float yaw = mc.player.getYRot() * Mth.DEG_TO_RAD;
			// Sideways speed: positive when moving to the right.
			double side = -v.x * Math.cos(yaw) - v.z * Math.sin(yaw);
			target = (float) Mth.clamp(side / 0.28, -1, 1) * roll.get().floatValue();
		}
		rollNow += (target - rollNow) * Math.min(1, dt * 10);
		return Math.abs(rollNow) < 0.001f ? 0 : rollNow;
	}
}
