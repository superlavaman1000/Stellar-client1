package com.stellarclient.map;

//? if >=26.2 {
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

/**
 * Quads of the minimap that share one texture, drawn by the graphics card and cut to the map's square or circle.
 * They use the UI's shape shader (core/ui_shape): it fades everything outside a rounded box around the point (0, 0),
 * and here that point is the middle of the map whatever the quad, so a turned region of terrain gets the map's soft
 * edge. {@code quads}: x, y (GUI px from the middle), u, v for each of the four corners.
 */
record MapQuads(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose, float[] quads, int[] colors,
		float half, float radius, ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {
	private static final int CORNER = 4;
	static final int QUAD = CORNER * 4;

	@Override
	public void buildVertices(VertexConsumer v) {
		int r16 = Math.round(radius * 16), h16 = Math.round(half * 16);
		for (int q = 0; q < colors.length; q++) {
			for (int c = 0; c < 4; c++) {
				int i = q * QUAD + c * CORNER;
				float x = quads[i], y = quads[i + 1];
				//? if >=26.3 {
				v.addVertexWith2DPose(pose, x, y).setColor(colors[q]).setUv(quads[i + 2], quads[i + 3]).setUv1(r16, 0).setUv2(h16, h16).setUv3(x, y);
				//?} else {
				/*v.addVertexWith2DPose(pose, x, y).setColor(colors[q]).setUv(quads[i + 2], quads[i + 3]).setUv1(r16, 0).setUv2(h16, h16);
				com.stellarclient.compat.VertexUv3.put(v, x, y);
				*///?}
			}
		}
	}
}
//?}
