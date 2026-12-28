package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
// Debug gizmos: 1.21.11 and newer (1.21 has stand-ins). 1.21.2, 1.21.4 and 1.21.9 draw lines themselves.
//? if <1.21.2 || >=1.21.11 {
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
//?}
//? if !=1.21.5
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hitboxes: Stellar's own entity hitboxes, drawn while the module is on (no F3+B needed). You pick which
 * entities get one, the colour and line width, and whether to show the eye line and look direction.
 */
public class HitboxesModule extends Module {
	public final BooleanSetting players = add(new BooleanSetting("players", "Players", true));
	public final BooleanSetting mobs = add(new BooleanSetting("mobs", "Mobs and animals", true));
	public final BooleanSetting projectiles = add(new BooleanSetting("projectiles", "Arrows and other projectiles", true));
	public final BooleanSetting items = add(new BooleanSetting("items", "Dropped items", false));
	public final BooleanSetting others = add(new BooleanSetting("others", "Everything else (boats, crystals, minecarts)", true));
	public final ColorSetting color = add(new ColorSetting("color", "Color", 0xFFFFFFFF));
	public final BooleanSetting targetHighlight = add(new BooleanSetting("target_highlight", "Different color for what you're aiming at", true));
	public final ColorSetting targetColor = add(new ColorSetting("target_color", "Aimed-at color", 0xFF5BE37A));
	public final BooleanSetting hurtFlash = add(new BooleanSetting("hurt_flash", "Turn red while hurt", false));
	public final NumberSetting width = add(new NumberSetting("width", "Line width", 2, 1, 6, 0.5, "px"));
	public final BooleanSetting fill = add(new BooleanSetting("fill", "Filled boxes", false));
	public final NumberSetting fillOpacity = add(new NumberSetting("fill_opacity", "Fill opacity", 20, 5, 60, 5, "%"));
	public final BooleanSetting eyeLine = add(new BooleanSetting("eye_line", "Eye height line", false));
	public final BooleanSetting lookDirection = add(new BooleanSetting("look_direction", "Look direction arrow", false));
	public final NumberSetting range = add(new NumberSetting("range", "Show within", 64, 8, 128, 8, " blocks"));

	private static final int HURT = 0xFFFF4A4A, EYE = 0xFFFF4A4A, LOOK = 0xFF4A7BFF;

	public HitboxesModule() {
		super("hitboxes", "Hitboxes", "Entity hitboxes without F3+B: pick who gets one, the color, line width, fill, eye line and look direction.",
			Category.PVP, false);
		//? if >=1.21.9 && <1.21.11
		/*com.stellarclient.compat.levelhooks.LevelHooks.onSubmit(this::submitLegacy);*/
		//? if =1.21.2
		/*com.stellarclient.compat.LevelRenderEvents.COLLECT_SUBMITS.register(c -> draw(Minecraft.getInstance(), c.poseStack(), c.submitNodeCollector().buffers));*/
	}

	/** Test hook: keeps each box alive this long, so a frame drawn twice for a screenshot still has them. */
	public static int persistForTest;

	//? if <1.21.2 || >=1.21.11 {
	private static void keep(net.minecraft.gizmos.GizmoProperties gizmo) {
		if (persistForTest > 0) gizmo.persistForMillis(persistForTest);
	}
	//?}

	/** Whether this entity gets a box under the current settings. */
	public boolean shows(Entity entity) {
		if (entity instanceof Player) return players.get();
		if (entity instanceof LivingEntity) return mobs.get();
		if (entity instanceof Projectile) return projectiles.get();
		if (entity instanceof ItemEntity) return items.get();
		return others.get();
	}

	/** The outline colour for this entity right now. */
	public int colorFor(Minecraft mc, Entity entity) {
		if (hurtFlash.get() && entity instanceof LivingEntity living && living.hurtTime > 0) return HURT;
		if (targetHighlight.get() && entity == mc.crosshairPickEntity) return targetColor.get();
		return color.get();
	}

	//? if =1.21.2 {
	/*// 1.21.2 has no gizmos: the boxes are lines (and an optional see-through fill) drawn after the entities.
	// Line width is the game's; the look direction is a short line.
	private void draw(Minecraft mc, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers) {
		if (!enabled || mc.level == null || mc.player == null) return;
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		double maxSq = range.get() * range.get();
		var lines = buffers.getBuffer(net.minecraft.client.renderer.RenderType.lines());
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity.isInvisible() || !shows(entity)) continue;
			if (entity == mc.getCameraEntity() && mc.options.getCameraType() == CameraType.FIRST_PERSON) continue;
			if (entity.distanceToSqr(cam) > maxSq) continue;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(entity));
			Vec3 now = entity.getPosition(partial);
			AABB box = entity.getBoundingBox().move(now.subtract(entity.position())).move(cam.reverse());
			int c = colorFor(mc, entity);
			float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
			if (fill.get()) {
				float a = fillOpacity.get().floatValue() / 100f;
				net.minecraft.client.renderer.ShapeRenderer.addChainedFilledBoxVertices(pose, buffers.getBuffer(net.minecraft.client.renderer.RenderType.debugFilledBox()),
					box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ, r, g, b, a);
			}
			net.minecraft.client.renderer.ShapeRenderer.renderLineBox(pose, lines, box, r, g, b, 1f);
			if (entity instanceof LivingEntity) {
				double eyeY = box.minY + entity.getEyeHeight();
				if (eyeLine.get()) net.minecraft.client.renderer.ShapeRenderer.renderLineBox(pose, lines, box.minX, eyeY - 0.01, box.minZ, box.maxX, eyeY + 0.01, box.maxZ, 1f, 0.29f, 0.29f, 1f);
				if (lookDirection.get()) {
					Vec3 eye = now.add(0, entity.getEyeHeight(), 0).subtract(cam);
					net.minecraft.client.renderer.ShapeRenderer.renderVector(pose, lines, eye.toVector3f(), entity.getViewVector(partial).scale(2), LOOK);
				}
			}
		}
	}
	*///?} else if =1.21.5 {
	/*// Before gizmos (1.21.11) the boxes are drawn straight into the debug renderer's buffers, camera-relative.
	// The line width is the game's own there (the Line width setting has no effect on this version).
	public void emit(Minecraft mc, Frustum frustum, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers,
		double camX, double camY, double camZ) {
		if (mc.level == null || mc.player == null) return;
		double maxSq = range.get() * range.get();
		var lines = buffers.getBuffer(net.minecraft.client.renderer.RenderType.lines());
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity.isInvisible() || !shows(entity)) continue;
			if (entity == mc.getCameraEntity() && mc.options.getCameraType() == CameraType.FIRST_PERSON) continue;
			if (entity.distanceToSqr(camX, camY, camZ) > maxSq) continue;
			if (!mc.getEntityRenderDispatcher().shouldRender(entity, frustum, camX, camY, camZ)) continue;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(entity));
			Vec3 now = entity.getPosition(partial);
			AABB box = entity.getBoundingBox().move(now.subtract(entity.position())).move(-camX, -camY, -camZ);
			int c = colorFor(mc, entity);
			float r = (c >> 16 & 255) / 255f, g = (c >> 8 & 255) / 255f, b = (c & 255) / 255f;
			if (fill.get()) {
				float a = fillOpacity.get().floatValue() / 100f;
				net.minecraft.client.renderer.debug.DebugRenderer.renderFilledBox(pose, buffers, box, r, g, b, a);
				lines = buffers.getBuffer(net.minecraft.client.renderer.RenderType.lines());
			}
			net.minecraft.client.renderer.ShapeRenderer.renderLineBox(pose, lines, box, r, g, b, 1f);
			if (entity instanceof LivingEntity) {
				double eyeY = box.minY + entity.getEyeHeight();
				if (eyeLine.get()) net.minecraft.client.renderer.ShapeRenderer.renderLineBox(pose, lines,
					new AABB(box.minX, eyeY - 0.01, box.minZ, box.maxX, eyeY + 0.01, box.maxZ), 1f, 0.29f, 0.29f, 1f);
				if (lookDirection.get()) {
					Vec3 eye = now.add(0, entity.getEyeHeight(), 0).subtract(camX, camY, camZ);
					net.minecraft.client.renderer.ShapeRenderer.renderVector(pose, lines, eye.toVector3f(), entity.getViewVector(partial).scale(2), LOOK);
				}
			}
		}
	}
	*///?} elif >1.21.4 && <1.21.11 && !=1.21.6 {
	/*/^* 1.21.10 and older have no debug gizmos: the boxes are submitted as lines (and quads for the fill) with the world. ^/
	public void emit(Minecraft mc, Frustum frustum, double camX, double camY, double camZ) {
	}

	private void submitLegacy(com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.SubmitNodeCollector collector) {
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.level == null || mc.player == null) return;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		double maxSq = range.get() * range.get();
		java.util.List<AABB> boxes = new java.util.ArrayList<>(), fills = new java.util.ArrayList<>(), eyes = new java.util.ArrayList<>();
		java.util.List<Integer> colors = new java.util.ArrayList<>(), fillColors = new java.util.ArrayList<>();
		java.util.List<Vec3[]> looks = new java.util.ArrayList<>();
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity.isInvisible() || !shows(entity)) continue;
			if (entity == mc.getCameraEntity() && mc.options.getCameraType() == CameraType.FIRST_PERSON) continue;
			if (entity.distanceToSqr(cam) > maxSq) continue;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(entity));
			Vec3 now = entity.getPosition(partial);
			AABB box = entity.getBoundingBox().move(now.subtract(entity.position())).move(cam.reverse());
			int c = colorFor(mc, entity);
			boxes.add(box);
			colors.add(c);
			if (fill.get()) {
				int a = Math.round(fillOpacity.get().floatValue() / 100f * 255);
				fills.add(box);
				fillColors.add((a << 24) | (c & 0xFFFFFF));
			}
			if (entity instanceof LivingEntity) {
				double eyeY = box.minY + entity.getEyeHeight();
				if (eyeLine.get()) eyes.add(new AABB(box.minX, eyeY - 0.01, box.minZ, box.maxX, eyeY + 0.01, box.maxZ));
				if (lookDirection.get()) {
					Vec3 eye = now.subtract(cam).add(0, entity.getEyeHeight(), 0);
					looks.add(new Vec3[] {eye, eye.add(entity.getViewVector(partial).scale(2))});
				}
			}
		}
		if (boxes.isEmpty()) return;
		if (!fills.isEmpty()) collector.submitCustomGeometry(poseStack, net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads(), (pose, buffer) -> {
			for (int i = 0; i < fills.size(); i++) quads(buffer, pose.pose(), fills.get(i), fillColors.get(i));
		});
		collector.submitCustomGeometry(poseStack, net.minecraft.client.renderer.rendertype.RenderTypes.lines(), (pose, buffer) -> {
			for (int i = 0; i < boxes.size(); i++) lineBox(pose, buffer, boxes.get(i), colors.get(i));
			for (AABB eye : eyes) lineBox(pose, buffer, eye, EYE);
			for (Vec3[] look : looks) {
				Vec3 d = look[1].subtract(look[0]).normalize();
				buffer.addVertex(pose, (float) look[0].x, (float) look[0].y, (float) look[0].z).setColor(LOOK).setNormal(pose, (float) d.x, (float) d.y, (float) d.z);
				buffer.addVertex(pose, (float) look[1].x, (float) look[1].y, (float) look[1].z).setColor(LOOK).setNormal(pose, (float) d.x, (float) d.y, (float) d.z);
			}
		});
	}

	private static void lineBox(com.mojang.blaze3d.vertex.PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer buffer, AABB box, int c) {
		net.minecraft.client.renderer.ShapeRenderer.renderLineBox(pose, buffer, box,
			(c >> 16 & 0xFF) / 255f, (c >> 8 & 0xFF) / 255f, (c & 0xFF) / 255f, (c >>> 24) / 255f);
	}

	private static void quads(com.mojang.blaze3d.vertex.VertexConsumer b, org.joml.Matrix4f m, AABB a, int c) {
		float x0 = (float) a.minX, y0 = (float) a.minY, z0 = (float) a.minZ, x1 = (float) a.maxX, y1 = (float) a.maxY, z1 = (float) a.maxZ;
		float[][] faces = {
			{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1}, {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0},
			{x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0}, {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1},
			{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0}, {x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1}};
		for (float[] f : faces) for (int i = 0; i < 12; i += 3) b.addVertex(m, f[i], f[i + 1], f[i + 2]).setColor(c);
	}
	*///?} else {
	//? if !=1.21.4 && !=1.21.6 {
	/** Draws the boxes. Called from the debug renderer, where gizmos are being collected. */
	public void emit(Minecraft mc, Frustum frustum, double camX, double camY, double camZ) {
	//?} else {
	/*public void render(Minecraft mc, com.mojang.blaze3d.vertex.PoseStack pose, net.minecraft.client.renderer.MultiBufferSource buffers, Frustum frustum,
			double camX, double camY, double camZ) {
	*///?}
		if (mc.level == null || mc.player == null) return;
		//? if >=26.3
		long fade = Util.toMillis(mc.options.chunkSectionFadeInTime().get());
		double maxSq = range.get() * range.get();
		//? if !=1.21.4 && !=1.21.6 {
		float w = width.get().floatValue();
		//?} else {
		/*com.mojang.blaze3d.vertex.VertexConsumer lines = buffers.getBuffer(net.minecraft.client.renderer.RenderType.lines());
		*///?}
		for (Entity entity : mc.level.entitiesForRendering()) {
			if (entity.isInvisible() || !shows(entity)) continue;
			if (entity == mc.getCameraEntity() && mc.options.getCameraType() == CameraType.FIRST_PERSON) continue;
			if (entity.distanceToSqr(camX, camY, camZ) > maxSq) continue;
			//? if !=1.21.4 && !=1.21.6 {
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(entity));
			//? if >=26.3 {
			if (!mc.levelExtractor.isEntityVisible(entity, frustum, camX, camY, camZ, partial, fade)) continue;
			//?} else if >=26.2 {
			/*if (!mc.levelExtractor.isEntityVisible(entity, frustum, camX, camY, camZ)) continue;
			*///?} else if >=1.21.2 {
			/*if (!mc.getEntityRenderDispatcher().shouldRender(entity, frustum, camX, camY, camZ)) continue;
			*///?} else {
			/*if (frustum != null && !frustum.isVisible(entity.getBoundingBoxForCulling())) continue;
			*///?}
			//?} else {
			/*if (!mc.getEntityRenderDispatcher().shouldRender(entity, frustum, camX, camY, camZ)) continue;
			float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(!mc.level.tickRateManager().isEntityFrozen(entity));
			*///?}
			Vec3 now = entity.getPosition(partial);
			//? if !=1.21.4 && !=1.21.6 {
			AABB box = entity.getBoundingBox().move(now.subtract(entity.position()));
			//?} else {
			/*AABB box = entity.getBoundingBox().move(now.subtract(entity.position())).move(-camX, -camY, -camZ);
			*///?}
			int c = colorFor(mc, entity);
			//? if =1.21.4 || =1.21.6 {
			/*float r = (c >> 16 & 0xFF) / 255f, g = (c >> 8 & 0xFF) / 255f, b = (c & 0xFF) / 255f;
			*///?}
			if (fill.get()) {
				//? if !=1.21.4 && !=1.21.6 {
				int a = Math.round(fillOpacity.get().floatValue() / 100f * 255);
				keep(Gizmos.cuboid(box, GizmoStyle.strokeAndFill(c, w, (a << 24) | (c & 0xFFFFFF))));
			} else {
				keep(Gizmos.cuboid(box, GizmoStyle.stroke(c, w)));
				//?} else {
				/*float a = fillOpacity.get().floatValue() / 100f;
				net.minecraft.client.renderer.debug.DebugRenderer.renderFilledBox(pose, buffers, box, r, g, b, a);
				lines = buffers.getBuffer(net.minecraft.client.renderer.RenderType.lines());
				*///?}
			}
			//? if =1.21.4 || =1.21.6 {
			/*net.minecraft.client.renderer.ShapeRenderer.renderLineBox(pose, lines, box, r, g, b, 1f);
			*///?}
			if (entity instanceof LivingEntity) {
				double eyeY = box.minY + entity.getEyeHeight();
				//? if !=1.21.4 && !=1.21.6 {
				if (eyeLine.get()) keep(Gizmos.cuboid(new AABB(box.minX, eyeY - 0.01, box.minZ, box.maxX, eyeY + 0.01, box.maxZ), GizmoStyle.stroke(EYE, w)));
				//?} else {
				/*if (eyeLine.get()) net.minecraft.client.renderer.ShapeRenderer.renderLineBox(pose, lines,
					new AABB(box.minX, eyeY - 0.01, box.minZ, box.maxX, eyeY + 0.01, box.maxZ), 1f, 0.29f, 0.29f, 1f);
				*///?}
				if (lookDirection.get()) {
					//? if !=1.21.4 && !=1.21.6 {
					Vec3 eye = now.add(0, entity.getEyeHeight(), 0);
					keep(Gizmos.arrow(eye, eye.add(entity.getViewVector(partial).scale(2)), LOOK, w));
					//?} else {
					/*Vec3 eye = now.add(-camX, entity.getEyeHeight() - camY, -camZ);
					net.minecraft.client.renderer.ShapeRenderer.renderVector(pose, lines, eye.toVector3f(), entity.getViewVector(partial).scale(2), LOOK);
					*///?}
				}
			}
		}
	}
	//?}
}
