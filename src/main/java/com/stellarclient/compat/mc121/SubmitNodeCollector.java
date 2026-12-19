package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

// The 26.3 SubmitNodeCollector (render work queued and drawn later): on 1.21 everything is drawn at once into
// the buffer source the renderer passes down, so a "submit" writes the vertices straight away.
public final class SubmitNodeCollector {
	public interface CustomGeometryRenderer {
		void render(PoseStack.Pose pose, VertexConsumer buffer);
	}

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

	// Draw order within a frame: 1.21 draws in call order, so this is the collector itself.
	public SubmitNodeCollector order(int order) {
		return this;
	}

	public void submitCustomGeometry(PoseStack poseStack, RenderType type, CustomGeometryRenderer renderer) {
		renderer.render(poseStack.last(), buffers.getBuffer(type));
	}

	public void submitModel(net.minecraft.client.model.Model model, Object state, PoseStack poseStack, RenderType type, int light, int overlay,
		int tint, Object sprite, int outline) {
		model.renderToBuffer(poseStack, buffers.getBuffer(type), light, overlay, tint);
	}

	// The outline of a shape as lines (1.21 draws them at the window's line width).
	public void submitShapeOutline(PoseStack poseStack, net.minecraft.world.phys.shapes.VoxelShape shape, RenderType type, int argb, float width,
		boolean translucent) {
		VertexConsumer buf = buffers.getBuffer(type);
		PoseStack.Pose pose = poseStack.last();
		shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> {
			float dx = (float) (x1 - x0), dy = (float) (y1 - y0), dz = (float) (z1 - z0);
			float len = net.minecraft.util.Mth.sqrt(dx * dx + dy * dy + dz * dz);
			dx /= len;
			dy /= len;
			dz /= len;
			buf.addVertex(pose, (float) x0, (float) y0, (float) z0).setColor(argb).setNormal(pose, dx, dy, dz);
			buf.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(argb).setNormal(pose, dx, dy, dz);
		});
	}

	// Text in the world (name tags, labels).
	public void submitText(PoseStack poseStack, float x, float y, net.minecraft.util.FormattedCharSequence text, boolean dropShadow,
		net.minecraft.client.gui.Font.DisplayMode mode, int light, int color, int backgroundColor, int outlineColor) {
		net.minecraft.client.Minecraft.getInstance().font.drawInBatch(text, x, y, color, dropShadow, poseStack.last().pose(), buffers, mode,
			backgroundColor, light);
	}
}
*///?}
