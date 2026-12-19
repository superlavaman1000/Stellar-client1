package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

// 26.3's GUI pose is a 2D Matrix3x2fStack (from 1.21.6 on); 1.21.5's GuiGraphics.pose() is a PoseStack. These are
// the Matrix3x2fStack calls Stellar makes, on PoseStack (injected by Loom, added at runtime by mixin.compat.PoseStackCompatMixin).
public interface PoseStackCompat {
	private PoseStack self() {
		return (PoseStack) (Object) this;
	}

	default PoseStack pushMatrix() {
		self().pushPose();
		return self();
	}

	default PoseStack popMatrix() {
		self().popPose();
		return self();
	}

	default PoseStack translate(float x, float y) {
		self().translate(x, y, 0f);
		return self();
	}

	default PoseStack scale(float x, float y) {
		self().scale(x, y, 1f);
		return self();
	}

	default PoseStack rotate(float radians) {
		self().mulPose(Axis.ZP.rotation(radians));
		return self();
	}

	// 26.3's 3D PoseStack calls (1.21.5's mulPose)
	default PoseStack rotate(org.joml.Quaternionfc rotation) {
		self().mulPose(new org.joml.Quaternionf(rotation));
		return self();
	}

	default PoseStack rotateDegrees(Axis axis, float degrees) {
		self().mulPose(axis.rotationDegrees(degrees));
		return self();
	}
}
*///?}
