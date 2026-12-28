package com.stellarclient.visual;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
//? if !=1.21.6
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
//? else
//import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
//? if !=1.21.6
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;

/^* Block Outline: your own colour and thickness for the outline around the block you're looking at, and an optional fill. ^/
public class BlockOutlineModule extends Module {
	public final ColorSetting color = add(new ColorSetting("color", "Outline color", 0xFFA78BFA));
	public final NumberSetting opacity = add(new NumberSetting("opacity", "Outline opacity", 90, 10, 100, 5, "%"));
	public final NumberSetting thickness = add(new NumberSetting("thickness", "Thickness", 2, 0.5, 6, 0.25, "x"));
	public final BooleanSetting fill = add(new BooleanSetting("fill", "Fill the block", false));
	public final ColorSetting fillColor = add(new ColorSetting("fill_color", "Fill color", 0xFFA78BFA));
	public final NumberSetting fillOpacity = add(new NumberSetting("fill_opacity", "Fill opacity", 20, 5, 80, 5, "%"));

	/^* The block outlined last frame, or null (for tests). ^/
	public BlockPos lastDrawn;

	public BlockOutlineModule() {
		super("block_outline", "Block Outline", "Your own color and thickness for the outline around the block you're looking at, "
			+ "with an optional see-through fill.", Category.VISUALS, false);
	}

	public static void register() {
		//? if !=1.21.6
		LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> Modules.BLOCK_OUTLINE.draw(context, outline));
		//? else
		//LevelRenderEvents.BLOCK_OUTLINE.register((context, outline) -> Modules.BLOCK_OUTLINE.draw(context, outline));
	}

	/^* Draws our outline in place of vanilla's; returns true to let vanilla draw its own. ^/
	//? if !=1.21.6 {
	private boolean draw(LevelRenderContext context, BlockOutlineRenderState outline) {
		lastDrawn = null;
		if (!enabled || outline == null) return true;
		Minecraft mc = Minecraft.getInstance();
		VoxelShape shape = outline.shape();
	//?} else {
	/^// 1.21.6 to 1.21.8: Fabric's older block outline event hands over the block state, not its shape.
	private boolean draw(WorldRenderContext context, WorldRenderContext.BlockOutlineContext outline) {
		lastDrawn = null;
		if (!enabled || outline == null) return true;
		Minecraft mc = Minecraft.getInstance();
		VoxelShape shape = outline.blockState().getShape(mc.level, outline.blockPos(), net.minecraft.world.phys.shapes.CollisionContext.of(outline.entity()));
	^///?}
		if (shape == null || shape.isEmpty()) return true;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		//? if !=1.21.6 {
		BlockPos pos = outline.pos();
		PoseStack poseStack = context.poseStack();
		//?} else {
		/^BlockPos pos = outline.blockPos();
		PoseStack poseStack = context.matrixStack();
		^///?}
		// 1.21.4 to 1.21.11 draw outlines straight to the buffers; 1.21.2 has Stellar's stand-in collector.
		//? if !=1.21.4 {
		//? if =1.21.6 {
		/^SubmitNodeCollector collector = SubmitNodeCollector.of(context.consumers());
		^///?} else if >=1.21.4 <26.1 {
		/^net.minecraft.client.renderer.MultiBufferSource buffers = context.consumers();
		^///?} else
		SubmitNodeCollector collector = context.submitNodeCollector();
		//?} else {
		/^SubmitNodeCollector collector = context.submitNodeCollector();
		^///?}
		poseStack.pushPose();
		poseStack.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);

		if (fill.get()) {
			int fillArgb = ((int) Math.round(fillOpacity.get() * 2.55) << 24) | (fillColor.get() & 0xFFFFFF);
			//? if !=1.21.4 {
			//? if >=1.21.4 && <26.1 && !=1.21.6 {
			/^VertexConsumer buffer = buffers.getBuffer(RenderTypes.debugQuads());
			Matrix4f m = poseStack.last().pose();
			for (AABB box : shape.toAabbs()) cube(buffer, m, box.inflate(0.002), fillArgb);
			^///?} else {
			collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
				Matrix4f m = pose.pose();
				for (AABB box : shape.toAabbs()) cube(buffer, m, box.inflate(0.002), fillArgb);
			});
			//?}
			//?} else {
			/^collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
				Matrix4f m = pose.pose();
				for (AABB box : shape.toAabbs()) cube(buffer, m, box.inflate(0.002), fillArgb);
			});
			^///?}
		}

		// Pushed out a hair past the fill so the fill never covers the lines.
		AABB bounds = shape.bounds();
		float cx = (float) (bounds.minX + bounds.maxX) / 2, cy = (float) (bounds.minY + bounds.maxY) / 2, cz = (float) (bounds.minZ + bounds.maxZ) / 2;
		poseStack.translate(cx, cy, cz);
		poseStack.scale(1.006f, 1.006f, 1.006f);
		poseStack.translate(-cx, -cy, -cz);
		int lineArgb = ((int) Math.round(opacity.get() * 2.55) << 24) | (color.get() & 0xFFFFFF);
		//? if =1.21.2 {
		/^// 1.21.2 lines have the game's width (thickness is not applied).
		collector.submitShapeOutline(poseStack, shape, net.minecraft.client.renderer.RenderType.lines(), lineArgb, 1f, outline.isTranslucent());
		^///?} else {
		//? if !=1.21.4 {
		//? if =1.21.6 {
		/^float width = thickness.get().floatValue();
		collector.submitShapeOutline(poseStack, shape, RenderTypes.lines(), lineArgb, width, false);
		^///?} else {
		float width = mc.getWindow().getAppropriateLineWidth() * thickness.get().floatValue();
		//? if >=26.3 {
		var type = mc.gameRenderer.useImprovedTransparency() ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.linesTranslucent();
		collector.submitShapeOutline(poseStack, shape, type, lineArgb, width, outline.isTranslucent());
		//?} else if >=26.1 || <1.21.2 {
		/^collector.submitShapeOutline(poseStack, shape, RenderTypes.linesTranslucent(), lineArgb, width, outline.isTranslucent());
		^///?} else
		/^net.minecraft.client.renderer.ShapeRenderer.renderShape(poseStack, buffers.getBuffer(RenderTypes.lines()), shape, 0, 0, 0, lineArgb, width);^/
		//?}
		//?} else {
		/^float width = Math.max(2.5F, mc.getWindow().getWidth() / 1920.0F * 2.5F) * thickness.get().floatValue();
		var type = RenderTypes.lines();
		collector.submitShapeOutline(poseStack, shape, type, lineArgb, width, outline.isTranslucent());
		^///?}
		//?}
		poseStack.popPose();
		lastDrawn = pos.immutable();
		return false;
	}

	/^* The six faces of a box. ^/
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
}
*///?} else {
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.NumberSetting;
//? if <1.21.9 || >=1.21.11 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
//?}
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
		//? if <1.21.9 || >=1.21.11 {
		LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register((context, outline) -> Modules.BLOCK_OUTLINE.draw(context, outline));
		//?} else
		/*com.stellarclient.compat.levelhooks.LevelHooks.onOutline(Modules.BLOCK_OUTLINE::draw);*/
	}

	/** Draws our outline in place of vanilla's; returns true to let vanilla draw its own. */
	//? if <1.21.9 || >=1.21.11 {
	private boolean draw(LevelRenderContext context, BlockOutlineRenderState outline) {
	//?} else
	/*private boolean draw(com.stellarclient.compat.levelhooks.LevelHooks.Context context, BlockOutlineRenderState outline) {*/
		lastDrawn = null;
		if (!enabled || outline == null) return true;
		Minecraft mc = Minecraft.getInstance();
		VoxelShape shape = outline.shape();
		if (shape == null || shape.isEmpty()) return true;
		Vec3 cam = mc.gameRenderer.mainCamera().position();
		BlockPos pos = outline.pos();
		PoseStack poseStack = context.poseStack();
		// 1.21.5 to 26.1 draw outlines straight to the buffers (on 26.1 the frame's submitted geometry is already drawn
		// when the outline event runs, so a submit would be lost); 1.21.2 has Stellar's stand-in collector.
		//? if !=1.21.4 {
		//? if =26.1 {
		/*net.minecraft.client.renderer.MultiBufferSource buffers = context.bufferSource();
		*///?} else if >=1.21.4 <26.1 && !=1.21.5 {
		/*net.minecraft.client.renderer.MultiBufferSource buffers = context.consumers();
		*///?} else
		SubmitNodeCollector collector = context.submitNodeCollector();
		//?} else {
		/*SubmitNodeCollector collector = context.submitNodeCollector();
		*///?}
		poseStack.pushPose();
		poseStack.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);

		if (fill.get()) {
			int fillArgb = ((int) Math.round(fillOpacity.get() * 2.55) << 24) | (fillColor.get() & 0xFFFFFF);
			//? if !=1.21.4 {
			//? if >=1.21.4 <26.2 && !=1.21.5 {
			/*VertexConsumer buffer = buffers.getBuffer(RenderTypes.debugQuads());
			Matrix4f m = poseStack.last().pose();
			for (AABB box : shape.toAabbs()) cube(buffer, m, box.inflate(0.002), fillArgb);
			*///?} else {
			collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
				Matrix4f m = pose.pose();
				for (AABB box : shape.toAabbs()) cube(buffer, m, box.inflate(0.002), fillArgb);
			});
			//?}
			//?} else {
			/*collector.submitCustomGeometry(poseStack, RenderTypes.debugQuads(), (pose, buffer) -> {
				Matrix4f m = pose.pose();
				for (AABB box : shape.toAabbs()) cube(buffer, m, box.inflate(0.002), fillArgb);
			});
			*///?}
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
		collector.submitShapeOutline(poseStack, shape, net.minecraft.client.renderer.RenderType.lines(), lineArgb, 1f, outline.isTranslucent());
		*///?} else {
		//? if !=1.21.4 && !=1.21.5 {
		//? if !=1.21.9
		float width = mc.getWindow().getAppropriateLineWidth() * thickness.get().floatValue();
		//? if >=26.3 {
		var type = mc.gameRenderer.useImprovedTransparency() ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.linesTranslucent();
		collector.submitShapeOutline(poseStack, shape, type, lineArgb, width, outline.isTranslucent());
		//?} else if >=26.2 || <1.21.2 {
		/*collector.submitShapeOutline(poseStack, shape, RenderTypes.linesTranslucent(), lineArgb, width, outline.isTranslucent());
		*///?} else if =26.1 {
		/*net.minecraft.client.renderer.ShapeRenderer.renderShape(poseStack, buffers.getBuffer(RenderTypes.linesTranslucent()), shape, 0, 0, 0, lineArgb, width);
		*///?} else if >=1.21.11 {
		/*net.minecraft.client.renderer.ShapeRenderer.renderShape(poseStack, buffers.getBuffer(RenderTypes.lines()), shape, 0, 0, 0, lineArgb, width);
		*///?} else
		/*net.minecraft.client.renderer.ShapeRenderer.renderShape(poseStack, buffers.getBuffer(RenderTypes.lines()), shape, 0, 0, 0, lineArgb); // 1.21.10 and older: vanilla line width (no Thickness)*/
		//?} else if =1.21.5 {
		/*float width = thickness.get().floatValue(); // 1.21.5 lines have the game's own width
		var type = RenderTypes.lines();
		collector.submitShapeOutline(poseStack, shape, type, lineArgb, width, outline.isTranslucent());
		*///?} else {
		/*float width = Math.max(2.5F, mc.getWindow().getWidth() / 1920.0F * 2.5F) * thickness.get().floatValue();
		var type = RenderTypes.lines();
		collector.submitShapeOutline(poseStack, shape, type, lineArgb, width, outline.isTranslucent());
		*///?}
		//?}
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
}
//?}
