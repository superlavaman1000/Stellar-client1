package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;

// PoseStack helpers newer Minecraft has and 1.21.2 doesn't.
public final class Poses {
	private Poses() {
	}

	// PoseStack.Pose.set(other): copy both matrices.
	public static void set(PoseStack.Pose to, PoseStack.Pose from) {
		to.pose().set(from.pose());
		to.normal().set(from.normal());
	}
}
*///?}
