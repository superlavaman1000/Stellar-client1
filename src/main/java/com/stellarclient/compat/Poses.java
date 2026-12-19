package com.stellarclient.compat;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import org.joml.Quaternionfc;

/** PoseStack rotations. 26.3: rotateDegrees(axis, degrees) and rotate(quaternion). 26.2: mulPose. */
public final class Poses {
	private Poses() {}

	public static void rotateDegrees(PoseStack poseStack, Axis axis, float degrees) {
		//? if >=26.3 {
		poseStack.rotateDegrees(axis, degrees);
		//?} else
		/*poseStack.mulPose(axis.rotationDegrees(degrees));*/
	}

	public static void rotate(PoseStack poseStack, Quaternionfc rotation) {
		//? if !=1.21.4 {
		//? if >=26.3 {
		poseStack.rotate(rotation);
		//?} elif >=1.21.2 {
		/*poseStack.mulPose(rotation);
		*///?} else {
		/*poseStack.mulPose(new org.joml.Quaternionf(rotation));
		*///?}
		//?} else {
		/*poseStack.mulPose(new org.joml.Quaternionf(rotation));
	}
	public static void copy(PoseStack.Pose to, PoseStack.Pose from) {
		to.pose().set(from.pose());
		to.normal().set(from.normal());
		*///?}
	}

	//? if =1.21.2 {
	/*// PoseStack.Pose.set(other): copy both matrices (1.21.2 has no Pose.set).
	public static void set(PoseStack.Pose to, PoseStack.Pose from) {
		to.pose().set(from.pose());
		to.normal().set(from.normal());
	}
	*///?}
}
