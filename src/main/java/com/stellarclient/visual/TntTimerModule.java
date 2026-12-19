package com.stellarclient.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import java.util.Locale;
//? if <1.21.9 || >=1.21.11
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.phys.Vec3;

/** TNT Timer: the seconds left on lit TNT and TNT minecarts, floating above them, turning from green to red. */
public class TntTimerModule extends Module {
	/** Vanilla's fuse for both lit TNT and TNT minecarts, in ticks. */
	public static final int FUSE = 80;

	public final BooleanSetting minecarts = add(new BooleanSetting("minecarts", "TNT minecarts", true));
	public final BooleanSetting precise = add(new BooleanSetting("precise", "Two decimals", false));
	public final BooleanSetting background = add(new BooleanSetting("background", "Background", true));
	public final NumberSetting size = add(new NumberSetting("size", "Size", 1.5, 0.5, 3, 0.25, "x"));
	public final NumberSetting range = add(new NumberSetting("range", "Range", 48, 8, 128, 8, " blocks"));

	/** Timers drawn last frame (for tests). */
	public int shown;

	public TntTimerModule() {
		super("tnt_timer", "TNT Timer", "A countdown above lit TNT and TNT minecarts, going from green to red as it runs out.",
			Category.VISUALS, false);
	}

	public static void register() {
		//? if <1.21.9 || >=1.21.11 {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> Modules.TNT_TIMER.submit(context.poseStack(), context.submitNodeCollector()));
		//?} else
		/*com.stellarclient.compat.levelhooks.LevelHooks.onSubmit(Modules.TNT_TIMER::submit);*/
	}

	/** Ticks left on this entity's fuse (with the partial tick), or -1 when it isn't a lit TNT this module shows. */
	public float fuseLeft(Entity e, float partial) {
		int fuse;
		if (e instanceof PrimedTnt tnt) fuse = tnt.getFuse();
		else if (e instanceof MinecartTNT cart && minecarts.get()) fuse = cart.getFuse();
		else return -1;
		if (fuse < 0) return -1;
		return Math.max(0, fuse - partial);
	}

	/** The countdown text, e.g. "3.4s". */
	public String label(float ticksLeft) {
		return String.format(Locale.ROOT, precise.get() ? "%.2fs" : "%.1fs", ticksLeft / 20f);
	}

	/** Green with the whole fuse left, yellow at half, red at the end. */
	public static int color(float ticksLeft) {
		float f = Math.max(0, Math.min(1, ticksLeft / FUSE));
		return f > 0.5f ? Theme.mix(0xFFFACC15, 0xFF4ADE80, (f - 0.5f) * 2) : Theme.mix(0xFFF87171, 0xFFFACC15, f * 2);
	}

	private void submit(PoseStack poseStack, SubmitNodeCollector collector) {
		shown = 0;
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null || mc.level == null) return;
		Camera camera = mc.gameRenderer.mainCamera();
		Vec3 cam = camera.position();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		double max = range.get();
		float k = 0.025f * size.get().floatValue();
		Font font = mc.font;
		for (Entity e : mc.level.entitiesForRendering()) {
			float left = fuseLeft(e, partial);
			if (left < 0 || e.distanceToSqr(cam) > max * max) continue;
			Vec3 at = e.getPosition(partial);
			String text = label(left);
			poseStack.pushPose();
			// A minecart's TNT block sits above its hitbox.
			double top = e.getBbHeight() + (e instanceof MinecartTNT ? 0.6 : 0.3) + 0.1 * size.get();
			poseStack.translate(at.x - cam.x, at.y - cam.y + top, at.z - cam.z);
			com.stellarclient.compat.Poses.rotate(poseStack, camera.rotation());
			poseStack.scale(k, -k, k);
			// Drawn like a name tag but hidden by walls, so it never shows TNT you can't see.
			collector.submitText(poseStack, -font.width(text) / 2f, 0, Component.literal(text).getVisualOrderText(), false,
				Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, color(left), background.get() ? 0x60000000 : 0, 0);
			poseStack.popPose();
			shown++;
		}
	}
}
