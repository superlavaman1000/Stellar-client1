package com.stellarclient.emotes;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.voxel.IconRaster;
import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Voxels;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Pictures of emotes for wardrobe tiles, store cards, the emote wheel and the launcher's store: a little
 * Stellar figure frozen at the emote's best moment, drawn the same way as the 3D cosmetics' pictures.
 */
public final class EmoteIcons {
	private static final int SKIN = 0xFFE9DDF7, SKIN_SHADE = 0xFFCDBDE6, SHIRT = 0xFF8B5CF6, SHIRT_DARK = 0xFF6D3FE0;
	private static final int TROUSERS = 0xFF2A2350, SHOES = 0xFF17132E, EYES = 0xFF1B1630, STAR = 0xFFFDE68A;

	private EmoteIcons() {
	}

	/** An ARGB picture size x size of the emote, or null if c isn't an emote. */
	public static int[] draw(Cosmetic c, int size) {
		Clip clip = EmoteClips.of(c);
		if (clip == null) return null;
		float[] pose = new float[Pose.SIZE];
		clip.sample(clip.still(), pose);
		return IconRaster.render(figure(pose, EmoteExtras.of(c), clip.still()), size);
	}

	/** The figure in a pose, as a voxel model, with the emote's props and light at that moment (extras may be null). */
	static Model figure(float[] pose, EmoteExtras.Extras extras, float time) {
		ModelPart head = part(0, 0), body = part(0, 0), rightArm = part(-5, 2), leftArm = part(5, 2), rightLeg = part(-1.9f, 12), leftLeg = part(1.9f, 12);
		EmoteRig.apply(head, body, rightArm, leftArm, rightLeg, leftLeg, pose, 1);
		Model model = new Model();
		// Boxes are in the author frame around each joint: +y up, +z forward (the model's own y and z are flipped).
		Voxels h = new Voxels(1f).box(-4, 0, -4, 3, 7, 3, SKIN);
		h.box(-4, 5, -4, 3, 7, 3, SHIRT_DARK).box(-4, 3, -4, 3, 7, -3, SHIRT_DARK); // hair: top and back
		h.box(-3, 3, 3, -2, 4, 3, EYES).box(1, 3, 3, 2, 4, 3, EYES);
		add(model, h, head);
		Voxels b = new Voxels(1f).box(-4, -12, -2, 3, -1, 1, SHIRT);
		b.box(-1, -6, 1, 0, -5, 1, STAR).box(-2, -6, 1, 1, -6, 1, STAR).box(-1, -7, 1, 0, -4, 1, STAR); // a little star on the chest
		b.box(-4, -12, -2, 3, -11, 1, TROUSERS);
		add(model, b, body);
		add(model, new Voxels(1f).box(-3, -10, -2, 0, 1, 1, SHIRT_DARK).box(-3, -10, -2, 0, -8, 1, SKIN_SHADE), rightArm);
		add(model, new Voxels(1f).box(-1, -10, -2, 2, 1, 1, SHIRT_DARK).box(-1, -10, -2, 2, -8, 1, SKIN_SHADE), leftArm);
		add(model, new Voxels(1f).box(-2, -12, -2, 1, -1, 1, TROUSERS).box(-2, -12, -2, 1, -11, 1, SHOES), rightLeg);
		add(model, new Voxels(1f).box(-2, -12, -2, 1, -1, 1, TROUSERS).box(-2, -12, -2, 1, -11, 1, SHOES), leftLeg);
		// The throw an emote leaves to chance shows as scissors in its picture.
		if (extras != null) EmoteExtras.icon(extras, time, 2, model, head, body, rightArm, leftArm);
		return model.icon(-26, 12);
	}

	private static ModelPart part(float x, float y) {
		ModelPart p = new ModelPart(List.of(), Map.of());
		p.setInitialPose(PartPose.offset(x, y, 0));
		p.resetPose();
		return p;
	}

	private static void add(Model model, Voxels voxels, ModelPart at) {
		Matrix4f m = new Matrix4f().scale(1, -1, -1).translate(at.x, at.y, at.z)
			.rotate(new Quaternionf().rotationZYX(at.zRot, at.yRot, at.xRot)).scale(1, -1, -1);
		model.part(voxels, Model.Anchor.ROOT).place(m);
	}
}
