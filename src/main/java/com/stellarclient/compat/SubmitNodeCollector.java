package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.shapes.VoxelShape;

// 26.3 (from 1.21.9 on) renders the world by collecting "submits" that are drawn later; 1.21.5 draws straight into
// a MultiBufferSource. This stand-in has the submit calls Stellar makes and draws each one immediately into the
// buffers it wraps (the build points net.minecraft.client.renderer.SubmitNodeCollector here on 1.21.5).
public final class SubmitNodeCollector {
	private final MultiBufferSource buffers;

	private SubmitNodeCollector(MultiBufferSource buffers) {
		this.buffers = buffers;
	}

	public static SubmitNodeCollector of(MultiBufferSource buffers) {
		return new SubmitNodeCollector(buffers);
	}

	public MultiBufferSource buffers() {
		return buffers;
	}

	// 26.3 orders submits in layers; drawn immediately, paint order already is the order
	public SubmitNodeCollector order(int order) {
		return this;
	}

	public void submitCustomGeometry(PoseStack poseStack, RenderType type, CustomGeometryRenderer renderer) {
		renderer.render(poseStack.last(), buffers.getBuffer(type));
	}

	public void submitModel(Model model, Object state, PoseStack poseStack, RenderType type, int light, int overlay, int tint,
			Object sprite, int outlineColor, Object crumbling) {
		model.renderToBuffer(poseStack, buffers.getBuffer(type), light, overlay, tint);
	}

	public void submitModel(Model model, Object state, PoseStack poseStack, RenderType type, int light, int overlay, int tint,
			Object sprite, int outlineColor) {
		model.renderToBuffer(poseStack, buffers.getBuffer(type), light, overlay, tint);
	}

	public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence text, boolean dropShadow,
			Font.DisplayMode displayMode, int light, int color, int backgroundColor, int outlineColor) {
		Minecraft.getInstance().font.drawInBatch(text, x, y, color, dropShadow, poseStack.last().pose(), buffers, displayMode,
			backgroundColor, light);
	}

	// 1.21.5 lines have one width (the window's); the render type and width are 26.3's and unused here
	public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType type, int color, float width, boolean afterTerrain) {
		ShapeRenderer.renderShape(poseStack, buffers.getBuffer(RenderType.lines()), shape, 0, 0, 0, color);
	}

	public interface CustomGeometryRenderer {
		void render(PoseStack.Pose pose, VertexConsumer buffer);
	}
}
*///?}
