package com.stellarclient.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Hitboxes: the outline of each entity's hitbox, like F3 + B but styled, with a colour per kind of entity and
 * an optional line showing where living things are looking. Plain outlines only: the colour never changes with
 * distance or whether you could hit something, invisible entities stay hidden, and walls still hide hitboxes.
 */
public class HitboxesModule extends Module {
	public final BooleanSetting players = add(new BooleanSetting("players", "Players", true));
	public final ColorSetting playerColor = add(new ColorSetting("player_color", "Player color", 0xFFFFFFFF));
	public final BooleanSetting mobs = add(new BooleanSetting("mobs", "Mobs and animals", true));
	public final ColorSetting mobColor = add(new ColorSetting("mob_color", "Mob color", 0xFFFACC15));
	public final BooleanSetting items = add(new BooleanSetting("items", "Dropped items and XP", false));
	public final ColorSetting itemColor = add(new ColorSetting("item_color", "Item color", 0xFF4ADE80));
	public final BooleanSetting projectiles = add(new BooleanSetting("projectiles", "Projectiles", true));
	public final ColorSetting projectileColor = add(new ColorSetting("projectile_color", "Projectile color", 0xFF38BDF8));
	public final BooleanSetting others = add(new BooleanSetting("others", "Everything else (boats, minecarts, TNT...)", false));
	public final ColorSetting otherColor = add(new ColorSetting("other_color", "Everything else color", 0xFFA1A1AA));
	public final NumberSetting width = add(new NumberSetting("width", "Line width", 1.5, 0.5, 4, 0.25, "x"));
	public final NumberSetting opacity = add(new NumberSetting("opacity", "Opacity", 85, 10, 100, 5, "%"));
	public final BooleanSetting lookLine = add(new BooleanSetting("look_line", "Look direction line", true));
	public final BooleanSetting self = add(new BooleanSetting("self", "Your own in third person", false));
	public final NumberSetting range = add(new NumberSetting("range", "Range", 64, 8, 128, 8, " blocks"));

	/** Hitboxes drawn last frame (for tests). */
	public int shown;

	public HitboxesModule() {
		super("hitboxes", "Hitboxes", "Outlines around entity hitboxes, like F3 + B but styled: a color per kind of entity, "
			+ "line width and a look direction line.", Category.VISUALS, false);
	}

	public static void register() {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> Modules.HITBOXES.submit(context.poseStack(), context.submitNodeCollector()));
	}

	/** The colour for this entity, or 0 when its kind is switched off. */
	public int colorFor(Entity e) {
		if (e instanceof Player) return players.get() ? playerColor.get() : 0;
		if (e instanceof LivingEntity) return mobs.get() ? mobColor.get() : 0;
		if (e instanceof ItemEntity || e instanceof ExperienceOrb) return items.get() ? itemColor.get() : 0;
		if (e instanceof Projectile) return projectiles.get() ? projectileColor.get() : 0;
		return others.get() ? otherColor.get() : 0;
	}

	private void submit(PoseStack poseStack, SubmitNodeCollector collector) {
		shown = 0;
		Minecraft mc = Minecraft.getInstance();
		if (!enabled || mc.player == null || mc.level == null) return;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		double max = range.get();
		float lineWidth = mc.getWindow().getAppropriateLineWidth() * width.get().floatValue();
		int alpha = (int) Math.round(opacity.get() * 2.55);
		boolean firstPerson = mc.options.getCameraType() == CameraType.FIRST_PERSON;

		// Collected first, then drawn in one batch.
		java.util.List<Entity> list = new java.util.ArrayList<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			// Invisible entities stay invisible, like vanilla's F3 + B.
			if (e.isInvisible() || e.isRemoved()) continue;
			if (e == mc.getCameraEntity() && (firstPerson || !self.get())) continue;
			if (colorFor(e) == 0) continue;
			if (e.distanceToSqr(cam) > max * max) continue;
			list.add(e);
		}
		if (list.isEmpty()) return;
		shown = list.size();
		collector.submitCustomGeometry(poseStack, RenderTypes.linesTranslucent(), (pose, buffer) -> {
			for (Entity e : list) {
				int color = (alpha << 24) | (colorFor(e) & 0xFFFFFF);
				Vec3 at = e.getPosition(partial);
				// The hitbox where the entity is drawn this frame, not where it was last tick.
				AABB box = e.getBoundingBox().move(at.subtract(e.position())).move(-cam.x, -cam.y, -cam.z);
				box(buffer, pose, box, color, lineWidth);
				if (lookLine.get() && e instanceof LivingEntity) {
					Vec3 eye = new Vec3(at.x, at.y + e.getEyeHeight(), at.z).subtract(cam);
					Vec3 look = e.getViewVector(partial);
					Vec3 end = eye.add(look.scale(2));
					int lookColor = (alpha << 24) | 0x3B82F6;
					line(buffer, pose, eye.x, eye.y, eye.z, end.x, end.y, end.z, lookColor, lineWidth);
				}
			}
		});
	}

	/** The 12 edges of a box. */
	static void box(VertexConsumer b, PoseStack.Pose pose, AABB box, int color, float width) {
		double x0 = box.minX, y0 = box.minY, z0 = box.minZ, x1 = box.maxX, y1 = box.maxY, z1 = box.maxZ;
		line(b, pose, x0, y0, z0, x1, y0, z0, color, width);
		line(b, pose, x0, y0, z1, x1, y0, z1, color, width);
		line(b, pose, x0, y1, z0, x1, y1, z0, color, width);
		line(b, pose, x0, y1, z1, x1, y1, z1, color, width);
		line(b, pose, x0, y0, z0, x0, y1, z0, color, width);
		line(b, pose, x1, y0, z0, x1, y1, z0, color, width);
		line(b, pose, x0, y0, z1, x0, y1, z1, color, width);
		line(b, pose, x1, y0, z1, x1, y1, z1, color, width);
		line(b, pose, x0, y0, z0, x0, y0, z1, color, width);
		line(b, pose, x1, y0, z0, x1, y0, z1, color, width);
		line(b, pose, x0, y1, z0, x0, y1, z1, color, width);
		line(b, pose, x1, y1, z0, x1, y1, z1, color, width);
	}

	/** One line segment in the lines vertex format (position, colour, normal = direction, width). */
	static void line(VertexConsumer b, PoseStack.Pose pose, double xa, double ya, double za, double xb, double yb, double zb,
		int color, float width) {
		float dx = (float) (xb - xa), dy = (float) (yb - ya), dz = (float) (zb - za);
		float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
		if (len < 1e-6f) return;
		dx /= len;
		dy /= len;
		dz /= len;
		b.addVertex(pose, (float) xa, (float) ya, (float) za).setColor(color).setNormal(pose, dx, dy, dz).setLineWidth(width);
		b.addVertex(pose, (float) xb, (float) yb, (float) zb).setColor(color).setNormal(pose, dx, dy, dz).setLineWidth(width);
	}
}
