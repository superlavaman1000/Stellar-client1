package com.stellarclient.waypoints;

import com.stellarclient.StellarClient;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
//? if <1.21.9 || >=1.21.11
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Waypoints shown in the world: an icon with the name and distance, visible through walls, and a beacon beam
 * in the waypoint's colour you can see from far away. Each waypoint can switch its beam and marker off too.
 */
public class WaypointMarkersModule extends Module {
	public final BooleanSetting beams = add(new BooleanSetting("beams", "Beacon beams", true));
	public final NumberSetting beamWidth = add(new NumberSetting("beam_width", "Beam width", 1, 0.5, 3, 0.25, "x"));
	public final BooleanSetting areas = add(new BooleanSetting("areas", "Show trap areas on the ground", true));
	public final BooleanSetting distance = add(new BooleanSetting("distance", "Show distance", true));
	public final BooleanSetting names = add(new BooleanSetting("names", "Show names", true));
	public final NumberSetting maxDistance = add(new NumberSetting("max_distance", "Hide past (0 = never)", 0, 0, 5000, 100, "m"));
	public final NumberSetting scale = add(new NumberSetting("scale", "Size", 1, 0.5, 2, 0.1, "x"));

	public WaypointMarkersModule() {
		super("waypoint_markers", "Waypoint Markers", "Your waypoints in the world: a beacon beam in their colour, and their name and distance through walls.",
			Category.WORLD, true);
	}

	@Override
	public String description() {
		String key = boundKey(TrapAreas.MARK);
		String mark = key == null || key.isEmpty() || TrapAreas.MARK.isUnbound()
			? " Set a Mark area key in Controls to mark trap areas in first person."
			: " Press " + key + ", then right-click two corners, to mark a trap area.";
		return super.description() + mark;
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "waypoint_markers"),
			(g, delta) -> Modules.WAYPOINT_MARKERS.render(g, delta));
		//? if <1.21.9 || >=1.21.11 {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> Modules.WAYPOINT_MARKERS.submitBeams(context.poseStack(), context.submitNodeCollector()));
		//?} else
		/*com.stellarclient.compat.levelhooks.LevelHooks.onSubmit(Modules.WAYPOINT_MARKERS::submitBeams);*/
	}

	/** Whether beams are being drawn now (for tests). */
	public int beamsShown;

	/**
	 * A beacon beam at each waypoint, like a real beacon's. Beams past the fog are drawn closer in and scaled
	 * down by the same amount, so they keep their place and size on screen but never get cut off.
	 */
	private void submitBeams(PoseStack poseStack, SubmitNodeCollector collector) {
		beamsShown = 0;
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || !beams.get() || mc.player == null || mc.level == null) return;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		float time = Math.floorMod(mc.level.getGameTime(), 40) + partial;
		double reach = Math.max(48, mc.options.getEffectiveRenderDistance() * 16 * 0.55);
		double max = maxDistance.get();
		int top = mc.level.getMaxY() + 64;
		float width = beamWidth.get().floatValue();
		for (Waypoints.Waypoint wp : Waypoints.nearby(mc)) {
			if (!Waypoints.beam(wp)) continue;
			double dx = Waypoints.centerX(wp) - cam.x, dz = Waypoints.centerZ(wp) - cam.z;
			double flat = Math.sqrt(dx * dx + dz * dz);
			if (max > 0 && flat > max) continue;
			double k = flat > reach ? reach / flat : 1;
			// Wider far away (like a beacon), so a distant beam is still easy to spot.
			float radius = (float) Math.max(1, flat / 96) * width;
			poseStack.pushPose();
			poseStack.translate((Waypoints.centerX(wp) - 0.5 - cam.x) * k, (wp.y - cam.y) * k, (Waypoints.centerZ(wp) - 0.5 - cam.z) * k);
			poseStack.scale((float) k, (float) k, (float) k);
			//? if <1.21.2 {
			/*BeaconRenderer.renderBeaconBeam(poseStack, collector.buffers(), BeaconRenderer.BEAM_LOCATION, time, 1.0F, 0L, 0, top - wp.y,
				0xFF000000 | (wp.color & 0xFFFFFF), 0.2F * radius, 0.25F * radius);
			*///?} else if >=1.21.9 || =1.21.2 || =1.21.4 {
			//? if !=1.21.4 {
			BeaconRenderer.submitBeaconBeam(poseStack, collector, BeaconRenderer.BEAM_LOCATION, 1.0F, time, 0, top - wp.y,
			//?} else {
			/*BeaconRenderer.renderBeaconBeam(poseStack, collector.buffers(), BeaconRenderer.BEAM_LOCATION, partial, 1.0F, mc.level.getGameTime(), 0, top - wp.y,
			*///?}
				0xFF000000 | (wp.color & 0xFFFFFF), 0.2F * radius, 0.25F * radius);
			//?} else {
			/*BeaconRenderer.renderBeaconBeam(poseStack, collector.buffers(), BeaconRenderer.BEAM_LOCATION, partial, 1.0F, mc.level.getGameTime(), 0,
				top - wp.y, 0xFF000000 | (wp.color & 0xFFFFFF), 0.2F * radius, 0.25F * radius);
			*///?}
			poseStack.popPose();
			beamsShown++;
		}
	}

	private void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null || mc.level == null) return; // F1 already hides HUD elements
		Camera camera = mc.gameRenderer.mainCamera();
		Vec3 eye = camera.position();
		Vector3fc forward = camera.forwardVector(), up = camera.upVector(), left = camera.leftVector();
		//? if !=1.21.6
		double tanHalf = Math.tan(Math.toRadians(camera.getFov()) / 2);
		//? else
		//double tanHalf = Math.tan(Math.toRadians(mc.options.fov().get()) / 2);
		int w = g.guiWidth(), h = g.guiHeight();
		double aspect = (double) w / h;
		double max = maxDistance.get();
		float size = scale.get().floatValue();
		// Farthest first, so nearer markers are drawn on top.
		java.util.List<Waypoints.Waypoint> list = new java.util.ArrayList<>(Waypoints.nearby(mc));
		java.util.Collections.reverse(list);
		for (Waypoints.Waypoint wp : list) {
			if (!Waypoints.marker(wp)) continue;
			double dist = Waypoints.distance(mc, wp);
			if (dist < 2 || max > 0 && dist > max) continue;
			double rx = Waypoints.centerX(wp) - eye.x, ry = wp.y + 1.2 - eye.y, rz = Waypoints.centerZ(wp) - eye.z;
			double z = rx * forward.x() + ry * forward.y() + rz * forward.z();
			if (z < 0.1) continue; // behind you
			double x = -(rx * left.x() + ry * left.y() + rz * left.z());
			double y = rx * up.x() + ry * up.y() + rz * up.z();
			double sx = (x / (z * tanHalf * aspect) + 1) / 2 * w;
			double sy = (1 - y / (z * tanHalf)) / 2 * h;
			if (sx < -50 || sx > w + 50 || sy < -50 || sy > h + 50) continue;
			// Brighter and bigger near the crosshair.
			boolean focus = Math.abs(sx - w / 2.0) < 40 && Math.abs(sy - h / 2.0) < 40;
			int alpha = focus ? 0xFF : 0xC0;
			g.pose().pushMatrix();
			g.pose().translate((float) sx, (float) sy);
			g.pose().scale(size * (focus ? 1.1f : 0.9f), size * (focus ? 1.1f : 0.9f));
			WaypointIcon.draw(g, mc.font, wp, 5, alpha);
			String label = (names.get() ? wp.name : "") + (distance.get() ? (names.get() ? "  " : "") + Math.round(dist) + "m" : "");
			if (!label.isEmpty()) {
				int lw = mc.font.width(label);
				Theme.rounded(g, -lw / 2 - 3, 7, lw + 6, 11, 2, (alpha * 2 / 3) << 24);
				g.text(mc.font, label, -lw / 2, 9, (alpha << 24) | 0xFFFFFF, false);
			}
			g.pose().popMatrix();
		}
	}
}
