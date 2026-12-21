package com.stellarclient.emotes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticsLayer;
import com.stellarclient.cosmetics.PreviewAvatar;
import com.stellarclient.cosmetics.voxel.Mesh;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import com.stellarclient.cosmetics.voxel.Voxels;
import org.joml.Vector3f;

/**
 * The props and effects some emotes bring with them (a phone, a ride, a beast rising behind you, sparks and
 * smoke), drawn with the player from the same moment of the emote as the pose, so they keep in step on your
 * player, on other Stellar players and in the menu previews. Everything is worked out fresh each frame from
 * the emote's time: nothing is left behind and nothing extra is sent.
 *
 * <p>Props are placed in the voxel cosmetics' author frame (skin pixels, +x the player's left, +y up, +z
 * forward) from one of a few anchors: the neck where the player stands ({@link #ground}), the neck carried
 * along by the emote's whole-body move and turn ({@link #body}, for rides), the head, or a hand.
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public final class EmoteStage {
	private static final float RAD = (float) (Math.PI / 180.0);
	/** Lit by the world like the player. */
	static final int LIT = 0;
	/** Lit at full brightness (glowing, still solid-looking). */
	static final int GLOW = 1;
	/** Light: glowing and see-through, never darkened by the world (fire, sparks, rings of light). */
	static final int ADD = 2;

	private static final float[] POSE = new float[Pose.SIZE], TIME = new float[1], WEIGHT = new float[1];

	final PoseStack ps;
	final SubmitNodeCollector collector;
	final int light;
	final AvatarRenderState state;
	final PlayerModel model;
	private final ModelPart headPart, bodyPart, rightArm, leftArm;
	/** Set when building the emote's picture instead of drawing it (see {@link #icon}). */
	private final IconSink icon;
	final Cosmetic emote;
	/** Ticks since the emote began (the menu preview's replays start again from 0). */
	final float t;
	/** How strongly the emote applies, 0 to 1: it fades in, out at its end and when it's stopped. */
	final float w;
	final float[] pose;
	final Clip clip;
	/** Drawn in a menu (wardrobe, store), where there's no ground to hide things under. */
	final boolean preview;

	/** In a menu's small preview window (not a picture): big props shrink so you stay in view. */
	boolean menu() {
		return preview && icon == null;
	}

	/** Building the emote's still picture: moving light (batches, see-through copies) doesn't show in it. */
	boolean picture() {
		return icon != null;
	}

	private final Matrix4f m4 = new Matrix4f();
	private final Vector3f v = new Vector3f();

	private EmoteStage(PoseStack ps, SubmitNodeCollector collector, int light, AvatarRenderState state, PlayerModel model, Cosmetic emote, float t,
		float w, float[] pose) {
		this.ps = ps;
		this.collector = collector;
		this.light = light;
		this.state = state;
		this.model = model;
		this.headPart = model.head;
		this.bodyPart = model.body;
		this.rightArm = model.rightArm;
		this.leftArm = model.leftArm;
		this.icon = null;
		this.emote = emote;
		this.t = t;
		this.w = w;
		this.pose = pose;
		this.clip = EmoteClips.of(emote);
		this.preview = state.id == PreviewAvatar.ID;
	}

	/** Where an emote's picture collects its props (EmoteIcons): voxels placed in the figure's frame, and copies of the figure. */
	interface IconSink {
		void part(Voxels voxels, Matrix4f at);

		/** Another figure in the same pose (white: the figure itself glows white). */
		void figure(Matrix4f at, boolean white);
	}

	private EmoteStage(Cosmetic emote, float t, float[] pose, ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm, IconSink icon) {
		this.ps = new PoseStack();
		this.collector = null;
		this.light = LightCoordsUtil.FULL_BRIGHT;
		this.state = null;
		this.model = null;
		this.headPart = head;
		this.bodyPart = body;
		this.rightArm = rightArm;
		this.leftArm = leftArm;
		this.icon = icon;
		this.emote = emote;
		this.t = t;
		this.w = 1;
		this.pose = pose;
		this.clip = EmoteClips.of(emote);
		this.preview = true;
	}

	/**
	 * Builds an emote's props for its picture: the props at time t, around a figure in pose whose parts are
	 * given (posed by EmoteRig), sent to sink in the figure's frame. Nothing happens for emotes without props.
	 */
	static void icon(Cosmetic emote, float t, float[] pose, ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm, IconSink sink) {
		ShowProps.Prop prop = ShowProps.of(emote, true);
		if (prop == null) return;
		prop.draw(new EmoteStage(emote, t, pose, head, body, rightArm, leftArm, sink));
	}

	/** The current pose in the picture's frame (author pixels at the neck). */
	private Matrix4f iconFrame() {
		return new Matrix4f().scale(16, -16, -16).mul(ps.last().pose());
	}

	/** Starts building the props in the background (at startup), so the first emote that needs them has them. */
	public static void prepare() {
		ShowModels.prepare();
	}

	/** Called for every player model drawn (CosmeticsLayer), in model space: draws its emote's props, if it has any. */
	public static void submit(PoseStack ps, SubmitNodeCollector collector, int light, AvatarRenderState state, PlayerModel model) {
		if (state.isInvisible) return;
		Cosmetic emote = Emotes.frame(state, POSE, TIME, WEIGHT);
		if (emote == null) return;
		ShowProps.Prop prop = ShowProps.of(emote);
		if (prop == null) return;
		EmoteStage s = new EmoteStage(ps, collector, light, state, model, emote, TIME[0], WEIGHT[0], POSE.clone());
		ps.pushPose();
		try {
			prop.draw(s);
		} finally {
			ps.popPose();
		}
	}

	/** The time within the clip (a looping clip's repeats map back onto its loop). */
	float clipTime() {
		return clip.wrap(t);
	}

	// ------------------------------------------------------------------ anchors (each pushes; pop() when done)

	/** The neck where the player stands, unmoved by the emote. */
	EmoteStage ground() {
		ps.pushPose();
		ps.scale(1 / 16f, -1 / 16f, -1 / 16f);
		return this;
	}

	/** The neck carried along by the emote's whole-body move, turn and lean (what a ride is drawn from). */
	EmoteStage body() {
		ps.pushPose();
		ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
		ps.mulPose(root(pose, new Matrix4f()));
		ps.scale(1, -1, -1);
		return this;
	}

	/** The head, as hats are drawn: the neck is the origin and the face is at z = 4. */
	EmoteStage head() {
		return part(headPart, 0, 0, 0);
	}

	/** The body, as back items are drawn: the neck is the origin, the back at z = -2. */
	EmoteStage torso() {
		return part(bodyPart, 0, 0, 0);
	}

	/** The end of a hand (the arm's own frame: down the arm is -y, the front of the arm +z). */
	EmoteStage hand(boolean right) {
		return part(right ? rightArm : leftArm, right ? -1 : 1, -10, 0);
	}

	private EmoteStage part(ModelPart part, float x, float y, float z) {
		ps.pushPose();
		part.translateAndRotate(ps);
		ps.scale(1 / 16f, -1 / 16f, -1 / 16f);
		ps.translate(x, y, z);
		return this;
	}

	void pop() {
		ps.popPose();
	}

	EmoteStage at(float x, float y, float z) {
		ps.translate(x, y, z);
		return this;
	}

	/** Turns about y, then x, then z (degrees). */
	EmoteStage turn(float yaw, float pitch, float roll) {
		ps.mulPose(m4.rotationYXZ(yaw * RAD, pitch * RAD, roll * RAD));
		return this;
	}

	EmoteStage scale(float k) {
		ps.scale(k, k, k);
		return this;
	}

	EmoteStage scale(float x, float y, float z) {
		ps.scale(x, y, z);
		return this;
	}

	/**
	 * The whole-body move and turn of a pose, in model space (pixels, y down): what EmoteRig does to every part,
	 * so a prop drawn from it stays with the body.
	 */
	static Matrix4f root(float[] p, Matrix4f out) {
		return out.translation(-p[Pose.MOVE_RIGHT], 24 - p[Pose.MOVE_UP], -p[Pose.MOVE_FORWARD])
			.rotate(new Quaternionf().rotationZYX(p[Pose.ROOT_ROLL] * RAD, p[Pose.ROOT_YAW] * RAD, p[Pose.ROOT_PITCH] * RAD))
			.translate(0, -24, 0);
	}

	// ------------------------------------------------------------------ drawing

	/** A voxel model, solid, lit like the player (glowing voxels at full brightness). */
	void mesh(Mesh m) {
		if (icon != null) {
			Voxels voxels = ShowModels.voxelsOf(m);
			if (voxels != null) icon.part(voxels, iconFrame());
			return;
		}
		CosmeticsLayer.submitMesh(collector, ps, m, light);
	}

	/** A voxel model, see-through by alpha (0 to 1): for things fading in and out. */
	void mesh(Mesh m, float alpha) {
		if (alpha >= 0.995f || icon != null) {
			mesh(m);
			return;
		}
		int a = Math.round(Math.max(0, Math.min(1, alpha)) * 255);
		if (a < 4) return;
		RenderType type = RenderTypes.entityTranslucent(CosmeticsLayer.WHITE);
		for (int g = 0; g < 3; g++) {
			if (m.faces(g) == 0) continue;
			int group = g, l = g == Mesh.GLOW ? LightCoordsUtil.FULL_BRIGHT : light;
			collector.submitCustomGeometry(ps, type, (pose, buf) -> emitMesh(pose, buf, m, group, l, a));
		}
	}

	private static void emitMesh(PoseStack.Pose pose, VertexConsumer buf, Mesh mesh, int group, int light, int alpha) {
		float[] pos = mesh.pos[group];
		int[] col = mesh.color[group];
		byte[] dir = mesh.dir[group];
		for (int f = 0; f < dir.length; f++) {
			int[] n = Mesh.DIRS[dir[f]];
			for (int k = 0; k < 4; k++) {
				int i = (f * 4 + k) * 3;
				int c = col[f * 4 + k];
				int a = ((c >>> 24) == 0xFF || (c >>> 24) == 0xFE ? 255 : c >>> 24) * alpha / 255;
				buf.addVertex(pose, pos[i], pos[i + 1], pos[i + 2]).setColor(a << 24 | (c & 0xFFFFFF)).setUv(0.5f, 0.5f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n[0], n[1], n[2]);
			}
		}
	}

	/** Cubes and squares to draw in the current frame, in one material. */
	Batch batch(int material) {
		return new Batch(material);
	}

	/** Draws what was put in a batch, in the frame that is current now. */
	void draw(Batch b) {
		if (b.quads == 0 || icon != null) return;
		RenderType type = b.material == ADD ? RenderTypes.entityTranslucentEmissive(CosmeticsLayer.WHITE) : RenderTypes.entityTranslucent(CosmeticsLayer.WHITE);
		int l = b.material == LIT ? light : LightCoordsUtil.FULL_BRIGHT;
		float[] pos = b.pos, nrm = b.nrm;
		int[] col = b.col;
		int quads = b.quads;
		collector.submitCustomGeometry(ps, type, (pose, buf) -> {
			for (int f = 0; f < quads; f++) {
				for (int k = 0; k < 4; k++) {
					int i = (f * 4 + k) * 3;
					buf.addVertex(pose, pos[i], pos[i + 1], pos[i + 2]).setColor(col[f]).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY)
						.setLight(l).setNormal(pose, nrm[f * 3], nrm[f * 3 + 1], nrm[f * 3 + 2]);
				}
			}
		});
	}

	/**
	 * The player again, drawn somewhere else in the same pose: offset (pixels, author frame, from the feet),
	 * turned (degrees about y), scaled about the waist, tinted (ARGB; the alpha fades it). white draws it
	 * plain white instead of in the player's skin, at full brightness: a glowing shell.
	 */
	void figure(float x, float y, float z, float yaw, float scale, int tint, boolean white) {
		if ((tint >>> 24) < 4) return;
		ps.pushPose();
		ps.translate(x / 16f, -y / 16f, -z / 16f);
		ps.mulPose(m4.rotationY(-yaw * RAD));
		ps.translate(0, 0.75f, 0);
		ps.scale(scale, scale, scale);
		ps.translate(0, -0.75f, 0);
		if (icon != null) {
			icon.figure(new Matrix4f().scale(1, -1, -1).mul(new Matrix4f().scale(16).mul(ps.last().pose()).scale(1f / 16)).scale(1, -1, -1), white);
			ps.popPose();
			return;
		}
		RenderType type = RenderTypes.entityTranslucent(white ? CosmeticsLayer.WHITE : state.skin.body().texturePath());
		int l = white ? LightCoordsUtil.FULL_BRIGHT : light;
		//? if >=26.3 || <1.21.4 {
		collector.submitModel(model, state, ps, type, l, OverlayTexture.NO_OVERLAY, tint, null, 0);
		//?} else
		/*collector.submitModel(model, state, ps, type, l, OverlayTexture.NO_OVERLAY, tint, null, 0, null);*/
		ps.popPose();
	}

	// ------------------------------------------------------------------ helpers for timing

	/** 0 before a, 1 after b, smooth in between. */
	static float ramp(float t, float a, float b) {
		float f = Math.max(0, Math.min(1, (t - a) / (b - a)));
		return f * f * (3 - 2 * f);
	}

	/** 0 outside a..d, 1 between b and c, smooth in between: something that comes and goes. */
	static float window(float t, float a, float b, float c, float d) {
		return Math.min(ramp(t, a, b), 1 - ramp(t, c, d));
	}

	/** A stable pseudo-random number 0..1 for i and a salt. */
	static float rand(int i, int salt) {
		long h = i * 0x9E3779B97F4A7C15L + salt * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 29;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 32;
		return (h & 0xFFFFFF) / (float) 0x1000000;
	}

	static float frac(float v) {
		return v - (float) Math.floor(v);
	}

	static int alpha(int argb, float a) {
		int k = Math.round(((argb >>> 24) & 255) * Math.max(0, Math.min(1, a)));
		return k << 24 | (argb & 0xFFFFFF);
	}

	/**
	 * Small cubes and flat squares, collected in one frame and drawn together: sparks, smoke, coins, popcorn.
	 * Positions are in pixels in the frame current when the batch is drawn.
	 */
	final class Batch {
		final int material;
		float[] pos = new float[48 * 12];
		float[] nrm = new float[48 * 3];
		int[] col = new int[48];
		int quads;
		private final Matrix4f m = new Matrix4f();

		private Batch(int material) {
			this.material = material;
		}

		private void grow() {
			if (quads < col.length) return;
			pos = java.util.Arrays.copyOf(pos, pos.length * 2);
			nrm = java.util.Arrays.copyOf(nrm, nrm.length * 2);
			col = java.util.Arrays.copyOf(col, col.length * 2);
		}

		private int colour(int argb) {
			return argb;
		}

		/** A cube of half-size h at x, y, z, square to the frame. */
		Batch cube(float x, float y, float z, float h, int argb) {
			return box(x - h, y - h, z - h, x + h, y + h, z + h, argb);
		}

		/** A cube of half-size h, turned about x then y (radians). */
		Batch cube(float x, float y, float z, float h, float rx, float ry, int argb) {
			m.translation(x, y, z).rotateY(ry).rotateX(rx);
			return shape(m, -h, -h, -h, h, h, h, argb);
		}

		/** A box from corner to corner, square to the frame. */
		Batch box(float x0, float y0, float z0, float x1, float y1, float z1, int argb) {
			return shape(m.identity(), x0, y0, z0, x1, y1, z1, argb);
		}

		/** A box from corner to corner placed by a matrix. */
		Batch shape(Matrix4f at, float x0, float y0, float z0, float x1, float y1, float z1, int argb) {
			if ((argb >>> 24) < 3) return this;
			int c = colour(argb);
			for (int d = 0; d < 6; d++) {
				grow();
				int[][] cs = CORNERS[d];
				for (int k = 0; k < 4; k++) {
					v.set(cs[k][0] == 0 ? x0 : x1, cs[k][1] == 0 ? y0 : y1, cs[k][2] == 0 ? z0 : z1);
					at.transformPosition(v);
					int i = (quads * 4 + k) * 3;
					pos[i] = v.x;
					pos[i + 1] = v.y;
					pos[i + 2] = v.z;
				}
				int[] n = Mesh.DIRS[d];
				at.transformDirection(v.set(n[0], n[1], n[2])).normalize();
				nrm[quads * 3] = v.x;
				nrm[quads * 3 + 1] = v.y;
				nrm[quads * 3 + 2] = v.z;
				col[quads] = c;
				quads++;
			}
			return this;
		}

		/** A flat square facing +z (and -z), from x0, y0 to x1, y1 at depth z. */
		Batch square(float x0, float y0, float x1, float y1, float z, int argb) {
			if ((argb >>> 24) < 3) return this;
			int c = colour(argb);
			for (int side = 0; side < 2; side++) {
				grow();
				float[][] cs = side == 0 ? new float[][] {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}} : new float[][] {{x0, y0}, {x0, y1}, {x1, y1}, {x1, y0}};
				for (int k = 0; k < 4; k++) {
					int i = (quads * 4 + k) * 3;
					pos[i] = cs[k][0];
					pos[i + 1] = cs[k][1];
					pos[i + 2] = z;
				}
				nrm[quads * 3] = 0;
				nrm[quads * 3 + 1] = 0;
				nrm[quads * 3 + 2] = side == 0 ? 1 : -1;
				col[quads] = c;
				quads++;
			}
			return this;
		}
	}

	/** The corners of each face (+x, -x, +y, -y, +z, -z), counter-clockwise seen from outside, as in Mesh. */
	private static final int[][][] CORNERS = {
		{{1, 0, 0}, {1, 1, 0}, {1, 1, 1}, {1, 0, 1}},
		{{0, 0, 0}, {0, 0, 1}, {0, 1, 1}, {0, 1, 0}},
		{{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}},
		{{0, 0, 0}, {1, 0, 0}, {1, 0, 1}, {0, 0, 1}},
		{{0, 0, 1}, {1, 0, 1}, {1, 1, 1}, {0, 1, 1}},
		{{0, 0, 0}, {0, 1, 0}, {1, 1, 0}, {1, 0, 0}},
	};
}
