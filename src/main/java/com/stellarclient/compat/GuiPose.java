package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

// 1.21.5: the 2D part of the GUI PoseStack as the Matrix3x2f 26.3's code reads (scale, rotation and translation in x/y).
public final class GuiPose {
	private GuiPose() {
	}

	public static Matrix3x2f of(GuiGraphics g) {
		Matrix4f m = g.pose().last().pose();
		return new Matrix3x2f(m.m00(), m.m01(), m.m10(), m.m11(), m.m30(), m.m31());
	}
}
*///?} else if =1.21.4 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

// GuiGraphics.pose() is a 2D Matrix3x2fStack from 1.21.6 on and a 3D PoseStack before. Stellar's code uses the
// 2D one; on older Minecraft "g.pose()" becomes "GuiPose.of(g)" (a build replacement, docs/port/1.21.4.md): a
// Matrix3x2f snapshot of the current transform whose push, pop, translate, scale and rotate also move the
// PoseStack, so drawing that follows lands in the same place.
public final class GuiPose extends Matrix3x2f {
	private final PoseStack stack;

	private GuiPose(PoseStack stack) {
		this.stack = stack;
		sync();
	}

	public static GuiPose of(GuiGraphicsExtractor graphics) {
		return new GuiPose(graphics.pose());
	}

	public PoseStack stack() {
		return stack;
	}

	private void sync() {
		Matrix4f m = stack.last().pose();
		set(m.m00(), m.m01(), m.m10(), m.m11(), m.m30(), m.m31());
	}

	public GuiPose pushMatrix() {
		stack.pushPose();
		return this;
	}

	public GuiPose popMatrix() {
		stack.popPose();
		sync();
		return this;
	}

	@Override
	public GuiPose translate(float x, float y) {
		stack.translate(x, y, 0f);
		super.translate(x, y, this);
		return this;
	}

	@Override
	public GuiPose scale(float x, float y) {
		stack.scale(x, y, 1f);
		super.scale(x, y, this);
		return this;
	}

	@Override
	public GuiPose scale(float xy) {
		return scale(xy, xy);
	}

	@Override
	public GuiPose rotate(float angle) {
		stack.mulPose(Axis.ZP.rotation(angle));
		super.rotate(angle, this);
		return this;
	}
}
*///?}
