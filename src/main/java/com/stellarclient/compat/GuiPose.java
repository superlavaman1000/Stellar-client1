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
*///?}
