//? if <1.21.9 && !=1.21.2 {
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
