package com.stellarclient.emotes;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Puts a {@link Pose} on a player model. The model's six parts (head, body, arms, legs) are separate boxes
 * that Minecraft turns one by one, so this works out where each one goes when the torso bends at the hips
 * and the whole body moves: shoulders and neck travel with the torso, so nothing comes apart.
 *
 * <p>Armour is drawn with models of the same shape that get the same pose, and held items, capes and Stellar
 * cosmetics are placed from the arm, body and head parts, so they all follow.
 *
 * <p>Model space is in skin pixels with y pointing down: the neck is the origin, the hips are at y = 12 and
 * the feet at y = 24; the player faces -z and its right side is -x.
 */
final class EmoteRig {
	private static final float RAD = (float) (Math.PI / 180.0);
	private static final float HIPS = 12, FEET = 24;

	private EmoteRig() {
	}

	// Scratch objects: only ever used on the render thread.
	private static final Quaternionf ROOT = new Quaternionf(), TORSO = new Quaternionf(), UPPER = new Quaternionf();
	private static final Quaternionf LOCAL = new Quaternionf(), TARGET = new Quaternionf(), CURRENT = new Quaternionf();
	private static final Vector3f POINT = new Vector3f(), ANGLES = new Vector3f();

	/**
	 * Blends the model from the pose it already has (standing, holding an item, looking around) towards the
	 * emote's pose: weight 0 leaves it alone, 1 is the emote's pose.
	 */
	static void apply(HumanoidModel<?> model, float[] p, float weight) {
		apply(model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg, p, weight);
	}

	/** The same for six loose parts (the emote pictures pose a stand-in figure with it). */
	static void apply(ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg, float[] p, float weight) {
		if (weight <= 0) return;
		float w = Math.min(1, weight);
		ROOT.rotationZYX(p[Pose.ROOT_ROLL] * RAD, p[Pose.ROOT_YAW] * RAD, p[Pose.ROOT_PITCH] * RAD);
		TORSO.rotationZYX(p[Pose.TORSO_ROLL] * RAD, p[Pose.TORSO_YAW] * RAD, p[Pose.TORSO_PITCH] * RAD);
		ROOT.mul(TORSO, UPPER);

		// The head keeps following where the player looks (as far as the emote lets it), on top of the torso.
		float follow = 1 - Math.max(0, Math.min(1, p[Pose.HEAD_FREE]));
		float pitch = clamp(head.xRot * follow + p[Pose.HEAD_PITCH] * RAD, -1.45f, 1.45f);
		float yaw = clamp(head.yRot * follow + p[Pose.HEAD_YAW] * RAD, -1.5f, 1.5f);
		LOCAL.rotationZYX(p[Pose.HEAD_ROLL] * RAD, yaw, pitch);
		place(head, upper(head, 0, p), UPPER.mul(LOCAL, TARGET), p, w);

		place(body, upper(body, 0, p), TARGET.set(UPPER), p, w);

		float lift = p[Pose.SHOULDERS];
		arm(rightArm, p, Pose.RIGHT_ARM, lift, w);
		arm(leftArm, p, Pose.LEFT_ARM, lift, w);
		leg(rightLeg, p, Pose.RIGHT_LEG, w);
		leg(leftLeg, p, Pose.LEFT_LEG, w);
	}

	private static void arm(ModelPart arm, float[] p, int at, float lift, float w) {
		LOCAL.rotationZYX(p[at + 2] * RAD, p[at + 1] * RAD, p[at] * RAD);
		place(arm, upper(arm, lift, p), UPPER.mul(LOCAL, TARGET), p, w);
	}

	private static void leg(ModelPart leg, float[] p, int at, float w) {
		LOCAL.rotationZYX(p[at + 2] * RAD, p[at + 1] * RAD, p[at] * RAD);
		PartPose rest = leg.getInitialPose();
		place(leg, POINT.set(rest.x(), rest.y(), rest.z()), ROOT.mul(LOCAL, TARGET), p, w);
	}

	/** Where a part that rides on the torso (head, body, arm) has its joint once the torso has bent at the hips. */
	private static Vector3f upper(ModelPart part, float lift, float[] p) {
		PartPose rest = part.getInitialPose();
		POINT.set(rest.x(), rest.y() - HIPS - lift, rest.z());
		TORSO.transform(POINT);
		return POINT.add(0, HIPS, 0);
	}

	/** Moves the joint with the whole body (turning and leaning about the feet, then shifting), and blends the part there. */
	private static void place(ModelPart part, Vector3f joint, Quaternionf rotation, float[] p, float w) {
		joint.sub(0, FEET, 0);
		ROOT.transform(joint);
		joint.add(-p[Pose.MOVE_RIGHT], FEET - p[Pose.MOVE_UP], -p[Pose.MOVE_FORWARD]);
		part.x += (joint.x - part.x) * w;
		part.y += (joint.y - part.y) * w;
		part.z += (joint.z - part.z) * w;
		CURRENT.rotationZYX(part.zRot, part.yRot, part.xRot);
		if (w < 1) CURRENT.slerp(rotation, w);
		else CURRENT.set(rotation);
		CURRENT.getEulerAnglesZYX(ANGLES);
		part.xRot = ANGLES.x;
		part.yRot = ANGLES.y;
		part.zRot = ANGLES.z;
	}

	private static float clamp(float v, float min, float max) {
		return Math.max(min, Math.min(max, v));
	}
}
