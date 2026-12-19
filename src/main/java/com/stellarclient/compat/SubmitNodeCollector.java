package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.shapes.VoxelShape;

// Minecraft 1.21.9's SubmitNodeCollector for 1.21.2, where entities and the world draw straight into a
// MultiBufferSource: each "submit" draws at once. The methods Stellar uses, with their 1.21.9 parameters.
public final class SubmitNodeCollector {
	@FunctionalInterface
	public interface CustomGeometryRenderer {
		void render(PoseStack.Pose pose, VertexConsumer buffer);
	}

	public final MultiBufferSource buffers;

	public SubmitNodeCollector(MultiBufferSource buffers) {
		this.buffers = buffers;
	}

	// Draw order inside one frame: 1.21.2 draws in call order (translucent buffers are sorted by Minecraft).
	public SubmitNodeCollector order(int order) {
		return this;
	}

	public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, CustomGeometryRenderer renderer) {
		renderer.render(poseStack.last(), buffers.getBuffer(renderType));
	}

	public <S> void submitModel(net.minecraft.client.model.Model model, S state, PoseStack poseStack, RenderType renderType,
			int lightCoords, int overlayCoords, int tintedColor, Object uvMapping, int outlineColor) {
		model.renderToBuffer(poseStack, buffers.getBuffer(renderType), lightCoords, overlayCoords, tintedColor);
	}

	public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow,
			Font.DisplayMode displayMode, int lightCoords, int color, int backgroundColor, int outlineColor) {
		Minecraft.getInstance().font.drawInBatch(string, x, y, color, dropShadow, poseStack.last().pose(), buffers, displayMode,
			backgroundColor, lightCoords);
	}

	public void submitShapeOutline(PoseStack poseStack, VoxelShape shape, RenderType renderType, int color, float width,
			boolean afterTerrain) {
		ShapeRenderer.renderShape(poseStack, buffers.getBuffer(renderType), shape, 0, 0, 0, color);
	}
}
*///?}
