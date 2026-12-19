package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.mojang.blaze3d.vertex.PoseStack;

// 26.x's public PoseStack.Pose.set(Pose); package-private on 1.21.5, so the matrices are copied here.
public final class PoseCopy {
	private PoseCopy() {
	}

	public static void set(PoseStack.Pose to, PoseStack.Pose from) {
		to.pose().set(from.pose());
		to.normal().set(from.normal());
	}
}
*///?}
