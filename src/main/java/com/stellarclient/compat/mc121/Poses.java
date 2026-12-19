package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;

// PoseStack.Pose.set (26.3) on 1.21: copies the position and normal matrices.
public final class Poses {
	private Poses() {
	}

	public static void set(PoseStack.Pose to, PoseStack.Pose from) {
		to.pose().set(from.pose());
		to.normal().set(from.normal());
	}
}
*///?}
