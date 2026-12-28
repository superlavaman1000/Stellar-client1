package com.stellarclient.ui.render;

// The GUI render-state system this needs exists from 1.21.6 on; 1.21.2 draws each shape straight away and 1.21.5 draws Paint's fallback shapes.
//? if >=1.21.6 {
//? if !=1.21.4 {
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

/**
 * One SDF shape: a single quad, padded by {@code spread} for shadows and glows. Its bounds include the
 * spread, so GUI layering puts later overlapping elements above it (vanilla sorts by bounds).
 */
public record ShapeState(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose,
		float x0, float y0, float x1, float y1, float radius, float param, float spread,
		int cTL, int cBL, int cBR, int cTR, float u0, float v0, float u1, float v1,
		ScreenRectangle scissorArea, ScreenRectangle bounds) implements GuiElementRenderState {

	/** Builds the state, or returns null when it is completely clipped away. */
	public static ShapeState of(GuiGraphicsExtractor g, RenderPipeline p, TextureSetup tex,
			float x0, float y0, float x1, float y1, float radius, float param, float spread,
			int cTL, int cBL, int cBR, int cTR, float u0, float v0, float u1, float v1) {
		Matrix3x2f pose = new Matrix3x2f(g.pose());
		ScreenRectangle scissor = g.scissorStack.peek();
		ScreenRectangle b = new ScreenRectangle((int) Math.floor(x0 - spread), (int) Math.floor(y0 - spread),
			(int) Math.ceil(x1 - x0 + 2 * spread) + 1, (int) Math.ceil(y1 - y0 + 2 * spread) + 1).transformMaxBounds(pose);
		if (scissor != null) {
			b = scissor.intersection(b);
			if (b == null) return null;
		}
		return new ShapeState(p, tex, pose, x0, y0, x1, y1, radius, param, spread,
			cTL, cBL, cBR, cTR, u0, v0, u1, v1, scissor, b);
	}

	@Override
	//? if !=1.21.6
	public void buildVertices(VertexConsumer v) {
	//? else
	//public void buildVertices(VertexConsumer v, float z) {
		float hw = (x1 - x0) / 2f;
		float hh = (y1 - y0) / 2f;
		float s = spread;
		int r16 = q(radius);
		int p16 = q(param);
		int hw16 = q(hw);
		int hh16 = q(hh);
		float du = (x1 - x0) == 0 ? 0 : (u1 - u0) / (x1 - x0);
		float dv = (y1 - y0) == 0 ? 0 : (v1 - v0) / (y1 - y0);
		// Vanilla quad order: (x0,y0) (x0,y1) (x1,y1) (x1,y0).
		vert(v, x0 - s, y0 - s, cTL, -hw - s, -hh - s, u0 - s * du, v0 - s * dv/*? if =1.21.6 {*//*, z*//*?}*/, r16, p16, hw16, hh16);
		vert(v, x0 - s, y1 + s, cBL, -hw - s, hh + s, u0 - s * du, v1 + s * dv/*? if =1.21.6 {*//*, z*//*?}*/, r16, p16, hw16, hh16);
		vert(v, x1 + s, y1 + s, cBR, hw + s, hh + s, u1 + s * du, v1 + s * dv/*? if =1.21.6 {*//*, z*//*?}*/, r16, p16, hw16, hh16);
		vert(v, x1 + s, y0 - s, cTR, hw + s, -hh - s, u1 + s * du, v0 - s * dv/*? if =1.21.6 {*//*, z*//*?}*/, r16, p16, hw16, hh16);
	}

	private void vert(VertexConsumer v, float x, float y, int c, float lx, float ly, float u, float w/*? if =1.21.6 {*//*, float z*//*?}*/,
			int r16, int p16, int hw16, int hh16) {
		//? if >=26.3 {
		v.addVertexWith2DPose(pose, x, y).setColor(c).setUv(u, w).setUv1(r16, p16).setUv2(hw16, hh16).setUv3(lx, ly);
		//?} else if >=26.2 {
		/*v.addVertexWith2DPose(pose, x, y).setColor(c).setUv(u, w).setUv1(r16, p16).setUv2(hw16, hh16);
		com.stellarclient.compat.VertexUv3.put(v, lx, ly);
		*///?} else if =1.21.6 {
		/*// 1.21.6 to 1.21.8: GUI vertices still take their layer's z.
		v.addVertexWith2DPose(pose, x, y, z).setColor(c).setUv(u, w).setUv1(r16, p16)
			.setUv2((lx < 0 ? -1 : 1) * (Math.min(hw16, 32766) + 1), (ly < 0 ? -1 : 1) * (Math.min(hh16, 32766) + 1));
		*///?} else {
		/*// No UV3 before 26.2: UV2 carries the half size + 1, signed by the corner (see ui_shape.vsh, STELLAR_SIGNED_UV2).
		v.addVertexWith2DPose(pose, x, y).setColor(c).setUv(u, w).setUv1(r16, p16)
			.setUv2((lx < 0 ? -1 : 1) * (Math.min(hw16, 32766) + 1), (ly < 0 ? -1 : 1) * (Math.min(hh16, 32766) + 1));
		*///?}
	}

	private static int q(float px) {
		return Math.max(0, Math.min(32767, Math.round(px * 16f)));
	}
}
//?}
//?} elif =1.21.2 {
/*import com.stellarclient.compat.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import org.joml.Matrix4f;

// 1.21.2: one SDF shape, drawn straight away with the GUI pose it was made with (see UiPipelines).
public record ShapeState(RenderPipeline pipeline, TextureSetup textureSetup, Matrix4f pose,
		float x0, float y0, float x1, float y1, float radius, float param, float spread,
		int cTL, int cBL, int cBR, int cTR, float u0, float v0, float u1, float v1) {

	public static ShapeState of(GuiGraphicsExtractor g, RenderPipeline p, TextureSetup tex,
			float x0, float y0, float x1, float y1, float radius, float param, float spread,
			int cTL, int cBL, int cBR, int cTR, float u0, float v0, float u1, float v1) {
		return new ShapeState(p, tex, new Matrix4f(g.pose().last().pose()), x0, y0, x1, y1, radius, param, spread,
			cTL, cBL, cBR, cTR, u0, v0, u1, v1);
	}

	public void draw(GuiGraphicsExtractor g) {
		UiPipelines.draw(g, this);
	}
}
*///?}
