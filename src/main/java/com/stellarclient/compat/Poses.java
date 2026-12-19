//? if <1.21.5 {
/*package com.stellarclient.compat;

import com.mojang.blaze3d.vertex.PoseStack;

// PoseStack.Pose.set(Pose) (1.21.5) for 1.21.4.
public final class Poses {
	private Poses() {
	}

	public static void copy(PoseStack.Pose to, PoseStack.Pose from) {
		to.pose().set(from.pose());
		to.normal().set(from.normal());
	}
}
*///?}
