package com.stellarclient.qol;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
import java.util.ArrayList;
import java.util.List;
//? if <1.21.9 || >=1.21.11
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

/**
 * Light Overlay: a cross on every block around you where monsters can spawn, so you know where a torch is missing. Red
 * where they can right now, yellow where only the daylight keeps them away. The look around is spread over half a second.
 */
public class LightOverlayModule extends Module {
	public final NumberSetting range = add(new NumberSetting("range", "Range", 12, 4, 24, 2, " blocks"));
	public final BooleanSetting night = add(new BooleanSetting("night", "Also where they only spawn at night", true));
	public final ColorSetting now = add(new ColorSetting("now_color", "Can spawn now", 0xFFF87171));
	public final ColorSetting later = add(new ColorSetting("night_color", "Only at night", 0xFFFACC15));

	/** How far above and below you is looked at, and over how many ticks one look is spread. */
	private static final int UP = 4, DOWN = 8, TICKS = 10;

	private record Mark(int x, float y, int z, boolean night) {
	}

	private List<Mark> marks = List.of();
	private List<Mark> next = new ArrayList<>();
	private int step;
	private BlockPos from;

	public LightOverlayModule() {
		super("light_overlay", "Light Overlay", "Marks the blocks around you that are dark enough for monsters to spawn on.", Category.WORLD, false);
	}

	public static void register() {
		//? if <1.21.9 || >=1.21.11 {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> Modules.LIGHT_OVERLAY.submit(context.poseStack(), context.submitNodeCollector()));
		//?} else
		/*com.stellarclient.compat.levelhooks.LevelHooks.onSubmit(Modules.LIGHT_OVERLAY::submit);*/
	}

	@Override
	protected void onDisable() {
		marks = List.of();
		next.clear();
		step = 0;
	}

	@Override
	public void tick(Minecraft mc) {
		if (!enabled) return;
		if (mc.level == null || mc.player == null) {
			onDisable();
			return;
		}
		if (step == 0) from = mc.player.blockPosition();
		int r = range.get().intValue(), wide = r * 2 + 1;
		BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
		for (int i = wide * step / TICKS; i < wide * (step + 1) / TICKS; i++)
			for (int k = -r; k <= r; k++) {
				int dx = i - r;
				if (dx * dx + k * k > r * r + r) continue;
				for (int dy = -DOWN; dy <= UP; dy++) look(mc, pos.set(from.getX() + dx, from.getY() + dy, from.getZ() + k));
			}
		if (++step < TICKS) return;
		step = 0;
		marks = next;
		next = new ArrayList<>();
	}

	private void look(Minecraft mc, BlockPos.MutableBlockPos pos) {
		var level = mc.level;
		BlockState state = level.getBlockState(pos);
		if (!state.isAir() && !state.getCollisionShape(level, pos).isEmpty()) return;
		if (level.getBrightness(LightLayer.BLOCK, pos) > level.dimensionType().monsterSpawnBlockLightLimit()) return;
		boolean onlyNight = level.dimensionType().hasSkyLight() && level.getBrightness(LightLayer.SKY, pos) > 7 && !dark(mc);
		if (onlyNight && !night.get()) return;
		if (!NaturalSpawner.isValidEmptySpawnBlock(level, pos, state, state.getFluidState(), EntityTypes.ZOMBIE)) return;
		BlockPos below = pos.below(), above = pos.above();
		BlockState ground = level.getBlockState(below), head = level.getBlockState(above);
		if (!ground.isValidSpawn(level, below, EntityTypes.ZOMBIE)
			|| !NaturalSpawner.isValidEmptySpawnBlock(level, above, head, head.getFluidState(), EntityTypes.ZOMBIE)) return;
		// on top of carpets and thin snow rather than under them
		VoxelShape shape = state.getShape(level, pos);
		float lift = shape.isEmpty() ? 0 : (float) shape.max(Direction.Axis.Y);
		next.add(new Mark(pos.getX(), pos.getY() + (lift < 0.3f ? lift : 0), pos.getZ(), onlyNight));
	}

	/** Whether it's night (or a thunderstorm keeps the day dark enough). */
	private static boolean dark(Minecraft mc) {
		long t = Math.floorMod(mc.level.getOverworldClockTime(), 24000L);
		return t >= 13188 && t < 22812 || mc.level.isThundering();
	}

	/** Marks found by the last look: {can spawn now, only at night}. (For tests.) */
	public int[] countForTest() {
		int nights = (int) marks.stream().filter(Mark::night).count();
		return new int[] {marks.size() - nights, nights};
	}

	private void submit(PoseStack poseStack, SubmitNodeCollector collector) {
		Minecraft mc = Minecraft.getInstance();
		List<Mark> shown = marks;
		if (!enabled || shown.isEmpty() || mc.level == null) return;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		int red = now.get(), yellow = later.get();
		int baseX = shown.get(0).x, baseZ = shown.get(0).z;
		poseStack.pushPose();
		poseStack.translate(baseX - cam.x, -cam.y, baseZ - cam.z);
		collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
			Matrix4f m = pose.pose();
			for (Mark k : shown) {
				int c = 0xD0000000 | (k.night ? yellow : red) & 0xFFFFFF;
				float x = k.x - baseX, z = k.z - baseZ, y = k.y + 0.015f;
				// two strips corner to corner
				bar(buffer, m, x + 0.22f, z + 0.16f, x + 0.84f, z + 0.78f, x + 0.78f, z + 0.84f, x + 0.16f, z + 0.22f, y, c);
				bar(buffer, m, x + 0.78f, z + 0.16f, x + 0.84f, z + 0.22f, x + 0.22f, z + 0.84f, x + 0.16f, z + 0.78f, y + 0.001f, c);
			}
		});
		poseStack.popPose();
	}

	private static void bar(VertexConsumer b, Matrix4f m, float x1, float z1, float x2, float z2, float x3, float z3, float x4, float z4, float y, int c) {
		b.addVertex(m, x1, y, z1).setColor(c);
		b.addVertex(m, x2, y, z2).setColor(c);
		b.addVertex(m, x3, y, z3).setColor(c);
		b.addVertex(m, x4, y, z4).setColor(c);
	}
}
