package com.stellarclient.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

/** Block Outline: your own colour and thickness for the outline around the block you're looking at, and an optional fill. */
public class BlockOutlineModule extends Module {
	public final ColorSetting color = add(new ColorSetting("color", "Outline color", 0xFFA78BFA));
	public final NumberSetting opacity = add(new NumberSetting("opacity", "Outline opacity", 90, 10, 100, 5, "%"));
	public final NumberSetting thickness = add(new NumberSetting("thickness", "Thickness", 2, 0.5, 6, 0.25, "x"));
	public final BooleanSetting fill = add(new BooleanSetting("fill", "Fill the block", false));
	public final ColorSetting fillColor = add(new ColorSetting("fill_color", "Fill color", 0xFFA78BFA));
	public final NumberSetting fillOpacity = add(new NumberSetting("fill_opacity", "Fill opacity", 20, 5, 80, 5, "%"));

	/** The block outlined last frame, or null (for tests). */
	public BlockPos lastDrawn;

	public BlockOutlineModule() {
		super("block_outline", "Block Outline", "Your own color and thickness for the outline around the block you're looking at, "
			+ "with an optional see-through fill.", Category.VISUALS, false);
	}

	public static void register() {
		LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> Modules.BLOCK_OUTLINE.draw(context, outline));
	}

	/** Draws our outline in place of vanilla's; returns true to let vanilla draw its own. */
	private boolean draw(LevelRenderContext context, BlockOutlineRenderState outline) {
		lastDrawn = null;
		if (!enabled || outline == null) return true;
		Minecraft mc = Minecraft.getInstance();
		VoxelShape shape = outline.shape();
		if (shape == null || shape.isEmpty()) return true;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		BlockPos pos = outline.pos();
		PoseStack poseStack = context.poseStack();
		//? if !=26.1 {
		SubmitNodeCollector collector = context.submitNodeCollector();
		//?} else
		/*Direct collector = new Direct(context.bufferSource());*/
		poseStack.pushPose();
		poseStack.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);

		if (fill.get()) {
			int fillArgb = ((int) Math.round(fillOpacity.get() * 2.55) << 24) | (fillColor.get() & 0xFFFFFF);
			collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
				Matrix4f m = pose.pose();
				for (AABB box : shape.toAabbs()) cube(buffer, m, box.inflate(0.002), fillArgb);
			});
		}

		// Pushed out a hair past the fill so the fill never covers the lines.
		AABB bounds = shape.bounds();
		float cx = (float) (bounds.minX + bounds.maxX) / 2, cy = (float) (bounds.minY + bounds.maxY) / 2, cz = (float) (bounds.minZ + bounds.maxZ) / 2;
		poseStack.translate(cx, cy, cz);
		poseStack.scale(1.006f, 1.006f, 1.006f);
		poseStack.translate(-cx, -cy, -cz);
		int lineArgb = ((int) Math.round(opacity.get() * 2.55) << 24) | (color.get() & 0xFFFFFF);
		//? if =1.21.2 {
		/*// 1.21.2 lines have the game's width (thickness is not applied).
		float width = 1f;
		var type = net.minecraft.client.renderer.RenderType.lines();
		*///?} else {
		float width = mc.getWindow().getAppropriateLineWidth() * thickness.get().floatValue();
		//?}
		//? if >=26.3
		var type = mc.gameRenderer.useImprovedTransparency() ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.linesTranslucent();
		//? if !=1.21.2 <26.3
		/*var type = RenderTypes.linesTranslucent();*/
		//? if !=26.1 {
		collector.submitShapeOutline(poseStack, shape, type, lineArgb, width, outline.isTranslucent());
		//?} else {
		/*// No shape outline submit before 26.2: the edges as lines, the way vanilla's ShapeRenderer draws them.
		collector.submitCustomGeometry(poseStack, type, (pose, buffer) -> shape.forAllEdges((x1, y1, z1, x2, y2, z2) -> {
			org.joml.Vector3f n = new org.joml.Vector3f((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
			buffer.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(lineArgb).setNormal(pose, n).setLineWidth(width);
			buffer.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(lineArgb).setNormal(pose, n).setLineWidth(width);
		}));
		*///?}
		poseStack.popPose();
		lastDrawn = pos.immutable();
		return false;
	}

	/** The six faces of a box. */
	private static void cube(VertexConsumer b, Matrix4f m, AABB a, int c) {
		float x0 = (float) a.minX, y0 = (float) a.minY, z0 = (float) a.minZ, x1 = (float) a.maxX, y1 = (float) a.maxY, z1 = (float) a.maxZ;
		quad(b, m, c, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
		quad(b, m, c, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
		quad(b, m, c, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0);
		quad(b, m, c, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
		quad(b, m, c, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
		quad(b, m, c, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1);
	}

	private static void quad(VertexConsumer b, Matrix4f m, int c, float x1, float y1, float z1, float x2, float y2, float z2,
		float x3, float y3, float z3, float x4, float y4, float z4) {
		b.addVertex(m, x1, y1, z1).setColor(c);
		b.addVertex(m, x2, y2, z2).setColor(c);
		b.addVertex(m, x3, y3, z3).setColor(c);
		b.addVertex(m, x4, y4, z4).setColor(c);
	}

	//? if =26.1 {
	/*// Before 26.2 the block outline is drawn after the frame's submitted geometry has been rendered, so anything
	// submitted here would be lost: draw straight into the level's buffers instead, as vanilla's outline does.
	private record Direct(net.minecraft.client.renderer.MultiBufferSource.BufferSource source) {
		void submitCustomGeometry(PoseStack poseStack, net.minecraft.client.renderer.rendertype.RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry) {
			geometry.render(poseStack.last(), source.getBuffer(type));
		}
	}
	*///?}
}
