package com.stellarclient.performance;

import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.social.Notifications;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Performance tweaks: how far entities draw, a particle cap, and a warning when a frame stutters. */
public class TweaksModule extends Module {
	public final NumberSetting entityDistance = add(new NumberSetting("entity_distance", "Entity render distance (0 = vanilla)", 0, 0, 128, 8, " blocks"));
	public final BooleanSetting alwaysPlayers = add(new BooleanSetting("always_players", "Always draw players", true));
	public final NumberSetting maxParticles = add(new NumberSetting("max_particles", "Particle limit (0 = vanilla)", 0, 0, 8000, 250, ""));
	public final BooleanSetting dynamicDistance = add(new BooleanSetting("dynamic_distance", "Dynamic render distance", false));
	public final NumberSetting targetFps = add(new NumberSetting("target_fps", "Keep FPS above", 60, 30, 240, 10, ""));
	public final BooleanSetting stutterAlerts = add(new BooleanSetting("stutter_alerts", "Tell me when a frame stutters", false));
	public final NumberSetting stutterMs = add(new NumberSetting("stutter_ms", "Stutter means a frame over", 150, 50, 1000, 25, " ms"));

	private long lastFrame;
	/** The render distance you chose, while dynamic render distance is lowering it; -1 when it isn't. */
	private int chosenDistance = -1;
	private long lastAdjust;
	private int framesSince;
	private long windowStart;
	private long lastAlert;
	private int stutters;
	private long worst;

	public TweaksModule() {
		super("performance_tweaks", "Performance Tweaks", "Draw entities only nearby, cap particles, lower render distance when FPS drops, and spot stutters.", Category.PERFORMANCE, false);
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "stutter_watch"), (g, delta) -> Modules.TWEAKS.frame());
		// Never leave a lowered render distance saved in options.txt.
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> Modules.TWEAKS.restoreDistance(mc));
	}

	/** Whether an entity is too far away to draw. */
	public boolean hides(Entity entity, double camX, double camY, double camZ) {
		if (!enabled || entityDistance.get() <= 0) return false;
		if (alwaysPlayers.get() && entity instanceof Player) return false;
		if (entity == Minecraft.getInstance().getCameraEntity()) return false;
		double d = entityDistance.get();
		return entity.distanceToSqr(camX, camY, camZ) > d * d;
	}

	/** The particle cap, or 0 for none. */
	public int particleLimit() {
		return enabled ? maxParticles.get().intValue() : 0;
	}

	/** Stutters seen this session, and the slowest frame in milliseconds. */
	public int stutters() {
		return stutters;
	}

	public long worstFrameMs() {
		return worst;
	}

	@Override
	public void tick(Minecraft mc) {
		boolean active = enabled && dynamicDistance.get() && mc.level != null;
		if (!active) {
			restoreDistance(mc);
			return;
		}
		long now = System.currentTimeMillis();
		if (windowStart == 0) windowStart = now;
		if (now - windowStart < 3000) return;
		double fps = framesSince * 1000.0 / (now - windowStart);
		framesSince = 0;
		windowStart = now;
		if (mc.gui.screen() != null || !mc.isWindowActive() || now - lastAdjust < 3000) return;
		var option = mc.options.renderDistance();
		int current = option.get();
		// Raising it yourself becomes the new ceiling.
		if (chosenDistance < 0 || current > chosenDistance) chosenDistance = current;
		int target = targetFps.get().intValue();
		if (fps < target - 5 && current > 4) {
			option.set(current - 1);
			lastAdjust = now;
		} else if (fps > target * 1.3 && current < chosenDistance) {
			option.set(current + 1);
			lastAdjust = now;
		}
	}

	/** Puts the render distance back to what you chose. */
	private void restoreDistance(Minecraft mc) {
		if (chosenDistance < 0) return;
		if (mc.options.renderDistance().get() != chosenDistance) mc.options.renderDistance().set(chosenDistance);
		chosenDistance = -1;
		windowStart = 0;
		framesSince = 0;
	}

	/** The render distance you set, which dynamic render distance returns to. */
	public int chosenDistance() {
		return chosenDistance;
	}

	private void frame() {
		framesSince++;
		long now = System.nanoTime();
		long ms = lastFrame == 0 ? 0 : (now - lastFrame) / 1_000_000;
		lastFrame = now;
		Minecraft mc = Minecraft.getInstance();
		// Loading screens and paused windows aren't stutters.
		if (!enabled || !stutterAlerts.get() || mc.player == null || mc.gui.screen() != null || !mc.isWindowActive()) return;
		if (ms >= stutterMs.get()) {
			stutters++;
			worst = Math.max(worst, ms);
			if (System.currentTimeMillis() - lastAlert > 15_000) {
				lastAlert = System.currentTimeMillis();
				Notifications.toast("Stutter", "A frame took " + ms + " ms (" + stutters + " this session)", Theme.BAD);
			}
		}
	}
}
