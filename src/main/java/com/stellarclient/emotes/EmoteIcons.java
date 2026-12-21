package com.stellarclient.emotes;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.voxel.IconRaster;
import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Voxels;
import java.util.ArrayList;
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
		ModelPart head = part(0, 0), body = part(0, 0), rightArm = part(-5, 2), leftArm = part(5, 2), rightLeg = part(-1.9f, 12), leftLeg = part(1.9f, 12);
		EmoteRig.apply(head, body, rightArm, leftArm, rightLeg, leftLeg, pose, 1);
		ModelPart[] parts = {head, body, rightArm, leftArm, rightLeg, leftLeg};
		Model model = new Model();
		// The emote's props (a phone, a ride, copies of you) around the figure, at the same moment.
		List<Matrix4f> figures = new ArrayList<>();
		figures.add(new Matrix4f());
		boolean[] white = {false};
		EmoteStage.icon(c, clip.still(), pose, head, body, rightArm, leftArm, new EmoteStage.IconSink() {
			@Override
			public void part(Voxels voxels, Matrix4f at) {
				model.part(voxels, Model.Anchor.ROOT).place(at);
			}

			@Override
			public void figure(Matrix4f at, boolean glowing) {
				if (glowing) white[0] = true;
				else figures.add(at);
			}
		});
		for (Matrix4f at : figures) figure(model, parts, at, white[0]);
		// The throw an emote leaves to chance shows as scissors in its picture.
		EmoteExtras.Extras extras = EmoteExtras.of(c);
		if (extras != null) EmoteExtras.icon(extras, clip.still(), 2, pose, model, head, body, rightArm, leftArm);
		return IconRaster.render(model.icon(-26, 12), size);
	}

	/** The figure in its posed parts, as voxels placed by at (white: glowing white all over). */
	private static void figure(Model model, ModelPart[] parts, Matrix4f at, boolean white) {
		// Boxes are in the author frame around each joint: +y up, +z forward (the model's own y and z are flipped).
		int skin = white ? Voxels.glow(0xFFFFFFFF) : SKIN, skinShade = white ? Voxels.glow(0xFFF2F4FF) : SKIN_SHADE;
		int shirt = white ? Voxels.glow(0xFFF7F8FF) : SHIRT, shirtDark = white ? Voxels.glow(0xFFE6E9FA) : SHIRT_DARK;
		int trousers = white ? Voxels.glow(0xFFDDE1F4) : TROUSERS, shoes = white ? Voxels.glow(0xFFCFD4EC) : SHOES;
		Voxels h = new Voxels(1f).box(-4, 0, -4, 3, 7, 3, skin);
		h.box(-4, 5, -4, 3, 7, 3, shirtDark).box(-4, 3, -4, 3, 7, -3, shirtDark); // hair: top and back
		h.box(-3, 3, 3, -2, 4, 3, EYES).box(1, 3, 3, 2, 4, 3, EYES);
		add(model, h, parts[0], at);
		Voxels b = new Voxels(1f).box(-4, -12, -2, 3, -1, 1, shirt);
		b.box(-1, -6, 1, 0, -5, 1, STAR).box(-2, -6, 1, 1, -6, 1, STAR).box(-1, -7, 1, 0, -4, 1, STAR); // a little star on the chest
		b.box(-4, -12, -2, 3, -11, 1, trousers);
		add(model, b, parts[1], at);
		add(model, new Voxels(1f).box(-3, -10, -2, 0, 1, 1, shirtDark).box(-3, -10, -2, 0, -8, 1, skinShade), parts[2], at);
		add(model, new Voxels(1f).box(-1, -10, -2, 2, 1, 1, shirtDark).box(-1, -10, -2, 2, -8, 1, skinShade), parts[3], at);
		add(model, new Voxels(1f).box(-2, -12, -2, 1, -1, 1, trousers).box(-2, -12, -2, 1, -11, 1, shoes), parts[4], at);
		add(model, new Voxels(1f).box(-2, -12, -2, 1, -1, 1, trousers).box(-2, -12, -2, 1, -11, 1, shoes), parts[5], at);
	}

	private static ModelPart part(float x, float y) {
		ModelPart p = new ModelPart(List.of(), Map.of());
		p.setInitialPose(PartPose.offset(x, y, 0));
		p.resetPose();
		return p;
	}

	private static void add(Model model, Voxels voxels, ModelPart at, Matrix4f place) {
		Matrix4f m = new Matrix4f(place).scale(1, -1, -1).translate(at.x, at.y, at.z)
			.rotate(new Quaternionf().rotationZYX(at.zRot, at.yRot, at.xRot)).scale(1, -1, -1);
		model.part(voxels, Model.Anchor.ROOT).place(m);
	}
}
