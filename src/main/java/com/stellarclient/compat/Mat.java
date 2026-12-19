package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import org.joml.Matrix4f;

// Read-only 2D view of the GUI pose. Newer versions keep the GUI pose as a Matrix3x2f; on 1.21.2 it is the
// PoseStack's 4x4 matrix, whose translation column is m30/m31.
public record Mat(Matrix4f p) {
	public static Mat of(PoseStack pose) {
		return new Mat(pose.last().pose());
	}

	public float m00() {
		return p.m00();
	}

	public float m01() {
		return p.m01();
	}

	public float m10() {
		return p.m10();
	}

	public float m11() {
		return p.m11();
	}

	public float m20() {
		return p.m30();
	}

	public float m21() {
		return p.m31();
	}
}
*///?}
