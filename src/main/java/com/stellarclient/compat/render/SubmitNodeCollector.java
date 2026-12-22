//? if >=1.21.6 && <1.21.9 {
/*package com.stellarclient.compat.render;

// Before 1.21.9 entities and world overlays draw straight into a MultiBufferSource; 1.21.9 queues "submits" on a
// SubmitNodeCollector instead. This stand-in has the submit methods Stellar calls, drawing into the buffers at once,
// so the cosmetics, waypoint, TNT and outline code is the same on every version. build.gradle points
// net.minecraft.client.renderer.SubmitNodeCollector here for those families; the mixins wrap vanilla's buffers with of().
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SubmitNodeCollector {
	private final MultiBufferSource buffers;

	private SubmitNodeCollector(MultiBufferSource buffers) {
		this.buffers = buffers;
	}

	public static SubmitNodeCollector of(MultiBufferSource buffers) {
		return new SubmitNodeCollector(buffers);
	}

	// The world's buffers, for the frame's own drawing outside an entity
	public static SubmitNodeCollector world() {
		return of(Minecraft.getInstance().renderBuffers().bufferSource());
	}

	public MultiBufferSource buffers() {
		return buffers;
	}

	// Draw order inside one entity: buffers keep the order things are drawn in, so nothing to do
	public SubmitNodeCollector order(int order) {
		return this;
	}

	public interface CustomGeometryRenderer {
		void render(PoseStack.Pose pose, VertexConsumer buffer);
	}

	public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer renderer) {
		renderer.render(poseStack.last(), buffers.getBuffer(renderType));
	}

	public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence text, boolean dropShadow,
			Font.DisplayMode displayMode, int light, int color, int backgroundColor, int outlineColor) {
		Font font = Minecraft.getInstance().font;
		if (outlineColor != 0) {
			font.drawInBatch8xOutline(text, x, y, color, outlineColor, poseStack.last().pose(), buffers, light);
		} else {
			font.drawInBatch(text, x, y, color, dropShadow, poseStack.last().pose(), buffers, displayMode, backgroundColor, light);
		}
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public <S> void submitModel(Model model, S state, PoseStack poseStack, RenderType renderType, int light, int overlay,
			int tint, Object sprite, int outlineColor) {
		if (model instanceof EntityModel entityModel && state instanceof net.minecraft.client.renderer.entity.state.EntityRenderState) {
			entityModel.setupAnim((net.minecraft.client.renderer.entity.state.EntityRenderState) state);
		}
		model.renderToBuffer(poseStack, buffers.getBuffer(renderType), light, overlay, tint);
	}

	// 1.21.9 to 26.2 also pass the block-breaking overlay (never used by Stellar)
	public <S> void submitModel(Model model, S state, PoseStack poseStack, RenderType renderType, int light, int overlay,
			int tint, Object sprite, int outlineColor, Object crumbling) {
		submitModel(model, state, poseStack, renderType, light, overlay, tint, sprite, outlineColor);
	}

	public <S> void submitModel(Model model, S state, PoseStack poseStack, RenderType renderType, int light, int overlay, int outlineColor) {
		submitModel(model, state, poseStack, renderType, light, overlay, -1, null, outlineColor);
	}

	public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width, boolean afterTerrain) {
		ShapeRenderer.renderShape(poseStack, buffers.getBuffer(renderType), shape, 0, 0, 0, color);
	}
}
*///?} else if =1.21.4 {
/*package com.stellarclient.compat.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.shapes.VoxelShape;

// 1.21.9's SubmitNodeCollector for older Minecraft: what Stellar submits is drawn straight into the frame's
// MultiBufferSource, the way renderers did it before render submission.
public final class SubmitNodeCollector {
	private final MultiBufferSource buffers;

	public SubmitNodeCollector(MultiBufferSource buffers) {
		this.buffers = buffers;
	}

	public static SubmitNodeCollector of(MultiBufferSource buffers) {
		return new SubmitNodeCollector(buffers);
	}

	public MultiBufferSource buffers() {
		return buffers;
	}

	// Draw order inside one RenderType follows the call order here.
	public SubmitNodeCollector order(int order) {
		return this;
	}

	@FunctionalInterface
	public interface CustomGeometryRenderer {
		void render(PoseStack.Pose pose, VertexConsumer buffer);
	}

	public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer renderer) {
		renderer.render(poseStack.last(), buffers.getBuffer(renderType));
	}

	public <S> void submitModel(Model model, S state, PoseStack poseStack, RenderType renderType, int light, int overlay, int tint,
			TextureAtlasSprite sprite, int outlineColor) {
		model.renderToBuffer(poseStack, buffers.getBuffer(renderType), light, overlay, tint);
	}

	public <S> void submitModel(Model model, S state, PoseStack poseStack, RenderType renderType, int light, int overlay, int tint,
			TextureAtlasSprite sprite, int outlineColor, Object crumbling) {
		submitModel(model, state, poseStack, renderType, light, overlay, tint, sprite, outlineColor);
	}

	public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence text, boolean dropShadow, Font.DisplayMode mode,
			int light, int color, int backgroundColor, int outlineColor) {
		Minecraft.getInstance().font.drawInBatch(text, x, y, color, dropShadow, poseStack.last().pose(), buffers, mode, backgroundColor, light);
	}

	public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width, boolean afterTerrain) {
		ShapeRenderer.renderShape(poseStack, buffers.getBuffer(renderType), shape, 0, 0, 0, color);
	}
}
*///?}
