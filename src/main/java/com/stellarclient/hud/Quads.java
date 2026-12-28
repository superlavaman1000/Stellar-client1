package com.stellarclient.hud;

import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=1.21.6 {
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
//?}

/**
 * Many plain rectangles drawn as one GUI element. {@code g.fill} makes an element, a matrix copy and a layer
 * search for every rectangle; bars, discs and outlines made of dozens of them are much cheaper together. The
 * pixels are the same as with one fill each, in the order they were added.
 *
 * <p>Before 1.21.6 every rectangle is simply a {@code g.fill}.
 */
public final class Quads {
	private final GuiGraphicsExtractor g;
	//? if >=1.21.6 {
	/** x0, y0, x1, y1, colour of each rectangle. */
	private int[] data;
	private int size;
	private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE;
	//?}

	/** Rectangles for this screen; expected is about how many there will be. */
	public Quads(GuiGraphicsExtractor g, int expected) {
		this.g = g;
		//? if >=1.21.6
		data = new int[Math.max(1, expected) * 5];
	}

	/** Adds a rectangle from (x0, y0) to (x1, y1), like {@code g.fill}. */
	public Quads fill(int x0, int y0, int x1, int y1, int argb) {
		//? if >=1.21.6 {
		if (x0 == x1 || y0 == y1 || (argb >>> 24) == 0) return this;
		if (size + 5 > data.length) data = java.util.Arrays.copyOf(data, data.length * 2);
		int left = Math.min(x0, x1), top = Math.min(y0, y1), right = Math.max(x0, x1), bottom = Math.max(y0, y1);
		data[size++] = left;
		data[size++] = top;
		data[size++] = right;
		data[size++] = bottom;
		data[size++] = argb;
		minX = Math.min(minX, left);
		minY = Math.min(minY, top);
		maxX = Math.max(maxX, right);
		maxY = Math.max(maxY, bottom);
		//?} else
		/*g.fill(x0, y0, x1, y1, argb);*/
		return this;
	}

	/** Draws what was added, with the pose and scissor of now. Call it once, last. */
	public void draw() {
		//? if >=1.21.6 {
		if (size == 0) return;
		Matrix3x2f pose = new Matrix3x2f(g.pose());
		ScreenRectangle scissor = g.scissorStack.peek();
		ScreenRectangle bounds = new ScreenRectangle(minX, minY, maxX - minX, maxY - minY).transformMaxBounds(pose);
		if (scissor != null) bounds = scissor.intersection(bounds);
		if (bounds != null) g.guiRenderState.addGuiElement(new Element(RenderPipelines.GUI, pose, data, size, scissor, bounds));
		//?}
	}

	//? if >=1.21.6 {
	private record Element(RenderPipeline pipeline, Matrix3x2f pose, int[] data, int size, ScreenRectangle scissorArea,
		ScreenRectangle bounds) implements GuiElementRenderState {
		@Override
		public TextureSetup textureSetup() {
			return TextureSetup.noTexture();
		}

		@Override
		//? if >=1.21.9 {
		public void buildVertices(VertexConsumer v) {
		//?} else
		/*public void buildVertices(VertexConsumer v, float z) {*/
			for (int i = 0; i < size; i += 5) {
				float x0 = data[i], y0 = data[i + 1], x1 = data[i + 2], y1 = data[i + 3];
				int c = data[i + 4];
				v.addVertexWith2DPose(pose, x0, y0/*? if <1.21.9 {*//*, z*//*?}*/).setColor(c);
				v.addVertexWith2DPose(pose, x0, y1/*? if <1.21.9 {*//*, z*//*?}*/).setColor(c);
				v.addVertexWith2DPose(pose, x1, y1/*? if <1.21.9 {*//*, z*//*?}*/).setColor(c);
				v.addVertexWith2DPose(pose, x1, y0/*? if <1.21.9 {*//*, z*//*?}*/).setColor(c);
			}
		}
	}
	//?}
}
