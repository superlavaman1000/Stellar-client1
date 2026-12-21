package com.stellarclient.emotes;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticsLayer;
import com.stellarclient.cosmetics.voxel.Mesh;
import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.cosmetics.voxel.Voxels;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * What some emotes bring along besides the moving player: props (a sleigh, a present, a paddle) and light
 * (sparks, trails, an aura). Everything is worked out from the emote's time and its seed when it is drawn, so
 * nothing is left behind in the world and every player watching sees the same thing.
 *
 * <p>Positions are in skin pixels in the author frame (+x the player's left, +y up, +z forward). The ROOT frame
 * has its origin at the neck of a player standing still, with the feet at y = -24; it doesn't move with the
 * emote's pose. The other anchors are the posed body parts, with their joint as the origin: the arms hang down
 * from the shoulder, the hand is at {@link #RIGHT_HAND} / {@link #LEFT_HAND}.
 */
public final class EmoteExtras {
	/** The middle of the hand at the end of each arm (arm frame). */
	public static final Vector3f RIGHT_HAND = new Vector3f(-1, -10, 0), LEFT_HAND = new Vector3f(1, -10, 0);
	/** Where the ground is in the ROOT frame. */
	public static final float GROUND = -24;

	public enum Anchor {
		ROOT, BODY, HEAD, RIGHT_ARM, LEFT_ARM
	}

	/** Draws an emote's extras at time t (ticks since it began); w is how strongly the emote shows (0 to 1, fading in or out). */
	@FunctionalInterface
	public interface Extras {
		void draw(Canvas c, float t, float w, int seed);
	}

	/** A voxel prop, baked the first time it is drawn. */
	public static final class Prop {
		private final java.util.function.Supplier<Voxels> build;
		private Voxels voxels;
		private Mesh mesh;

		public Prop(java.util.function.Supplier<Voxels> build) {
			this.build = build;
		}

		Voxels voxels() {
			if (voxels == null) voxels = build.get();
			return voxels;
		}

		Mesh mesh() {
			if (mesh == null) mesh = voxels().bake();
			return mesh;
		}
	}

	/** Where extras are drawn: the world (and menu previews), or a picture. */
	public abstract static class Canvas {
		final Matrix4f[] anchors = new Matrix4f[Anchor.values().length];
		/** The emote's pose at this moment, steering included (see {@link Pose#MOTION}): what a ride on the ground turns and banks with. */
		public final float[] pose = new float[Pose.SIZE];
		private final Vector3f tmp = new Vector3f();

		Canvas() {
			for (int i = 0; i < anchors.length; i++) anchors[i] = new Matrix4f();
		}

		/** True while drawing a still picture (an icon): extras that only make sense moving can skip themselves. */
		public boolean still() {
			return false;
		}

		/** A point in an anchor's frame, in the ROOT frame. */
		public Vector3f at(Anchor a, float x, float y, float z) {
			return anchors[a.ordinal()].transformPosition(new Vector3f(x, y, z));
		}

		/** Draws a prop placed by m in an anchor's frame. */
		public void prop(Anchor a, Prop prop, Matrix4f m) {
			propRoot(prop, new Matrix4f(anchors[a.ordinal()]).mul(m));
		}

		abstract void propRoot(Prop prop, Matrix4f m);

		/**
		 * A small cube of light or matter: argb's alpha is its opacity; glowing bits are drawn at full brightness
		 * with a soft halo around them, the others are lit by the world.
		 */
		public void bit(Anchor a, float x, float y, float z, float size, int argb, boolean glow) {
			if (size <= 0.01f || (argb >>> 24) < 3) return;
			anchors[a.ordinal()].transformPosition(tmp.set(x, y, z));
			cube(tmp.x, tmp.y, tmp.z, size / 2, argb, glow);
			if (glow && size >= 0.6f) cube(tmp.x, tmp.y, tmp.z, size * 1.15f, ((argb >>> 24) / 4) << 24 | (argb & 0xFFFFFF), true);
		}

		/** The same in the ROOT frame. */
		public void bit(float x, float y, float z, float size, int argb, boolean glow) {
			bit(Anchor.ROOT, x, y, z, size, argb, glow);
		}

		/** A thin straight bar from one point to another (in the ROOT frame): strings, streaks, cracks. */
		public void line(Vector3f from, Vector3f to, float thick, int argb, boolean glow) {
			if ((argb >>> 24) < 3) return;
			bar(from, to, thick / 2, argb, glow);
		}

		abstract void cube(float x, float y, float z, float half, int argb, boolean glow);

		abstract void bar(Vector3f from, Vector3f to, float half, int argb, boolean glow);
	}

	private static final Map<Cosmetic, Extras> EXTRAS = new EnumMap<>(Cosmetic.class);

	private EmoteExtras() {
	}

	static void put(Cosmetic emote, Extras extras) {
		EXTRAS.put(emote, extras);
	}

	/** The emote's extras, or null if it has none. */
	public static Extras of(Cosmetic emote) {
		EmoteClips.of(emote); // makes sure the clips (which register the extras) are loaded
		return emote == null ? null : EXTRAS.get(emote);
	}

	// ------------------------------------------------------------------ anchors from posed parts

	/** The frame of a posed body part (pixels, author frame), as the ROOT frame sees it. */
	static Matrix4f frame(ModelPart part, Matrix4f out) {
		return out.identity().scale(1, -1, -1).translate(part.x, part.y, part.z)
			.rotate(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot)).scale(1, -1, -1);
	}

	static void anchors(Canvas c, ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm) {
		c.anchors[Anchor.ROOT.ordinal()].identity();
		frame(body, c.anchors[Anchor.BODY.ordinal()]);
		frame(head, c.anchors[Anchor.HEAD.ordinal()]);
		frame(rightArm, c.anchors[Anchor.RIGHT_ARM.ordinal()]);
		frame(leftArm, c.anchors[Anchor.LEFT_ARM.ordinal()]);
	}

	// ------------------------------------------------------------------ the world

	private static final class Quad {
		final float[] p = new float[12];
		float nx, ny, nz;
		int argb;
	}

	/** Draws into the world with the player model: collects everything, then submits it in one go. */
	static final class WorldCanvas extends Canvas {
		final List<Prop> props = new ArrayList<>();
		final List<Matrix4f> places = new ArrayList<>();
		final List<Quad> glow = new ArrayList<>(), plain = new ArrayList<>();
		private final Vector3f u = new Vector3f(), v = new Vector3f(), n = new Vector3f();

		void reset() {
			props.clear();
			places.clear();
			glow.clear();
			plain.clear();
		}

		@Override
		void propRoot(Prop prop, Matrix4f m) {
			props.add(prop);
			places.add(m);
		}

		@Override
		void cube(float x, float y, float z, float half, int argb, boolean glowing) {
			box(x, y, z, u.set(half, 0, 0), v.set(0, half, 0), n.set(0, 0, half), argb, glowing);
		}

		@Override
		void bar(Vector3f from, Vector3f to, float half, int argb, boolean glowing) {
			Vector3f d = new Vector3f(to).sub(from);
			float len = d.length();
			if (len < 1e-4f) return;
			d.div(len);
			Vector3f side = Math.abs(d.y) < 0.9f ? new Vector3f(0, 1, 0).cross(d).normalize() : new Vector3f(1, 0, 0).cross(d).normalize();
			Vector3f up = new Vector3f(d).cross(side).normalize();
			box((from.x + to.x) / 2, (from.y + to.y) / 2, (from.z + to.z) / 2, d.mul(len / 2), side.mul(half), up.mul(half), argb, glowing);
		}

		/** A box around a centre with three half-axes; faces wound so they face out. */
		private void box(float cx, float cy, float cz, Vector3f a, Vector3f b, Vector3f c, int argb, boolean glowing) {
			List<Quad> into = glowing ? glow : plain;
			Vector3f[] axes = {a, b, c};
			for (int i = 0; i < 3; i++) {
				Vector3f ax = axes[i], s = axes[(i + 1) % 3], t = axes[(i + 2) % 3];
				for (int sign = -1; sign <= 1; sign += 2) {
					Quad q = new Quad();
					float ox = cx + ax.x * sign, oy = cy + ax.y * sign, oz = cz + ax.z * sign;
					// s x t points along +ax, so for the -ax face the corners go the other way round.
					float[][] corners = sign > 0 ? new float[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}} : new float[][] {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
					for (int k = 0; k < 4; k++) {
						float cs = corners[k][0], ct = corners[k][1];
						q.p[k * 3] = ox + s.x * cs + t.x * ct;
						q.p[k * 3 + 1] = oy + s.y * cs + t.y * ct;
						q.p[k * 3 + 2] = oz + s.z * cs + t.z * ct;
					}
					float len = ax.length();
					q.nx = ax.x / len * sign;
					q.ny = ax.y / len * sign;
					q.nz = ax.z / len * sign;
					q.argb = argb;
					into.add(q);
				}
			}
		}

		void submit(PoseStack poseStack, SubmitNodeCollector collector, int light) {
			poseStack.pushPose();
			poseStack.scale(1 / 16f, -1 / 16f, -1 / 16f);
			for (int i = 0; i < props.size(); i++) {
				poseStack.pushPose();
				poseStack.mulPose(places.get(i));
				CosmeticsLayer.submitMesh(collector, poseStack, props.get(i).mesh(), light);
				poseStack.popPose();
			}
			if (!plain.isEmpty()) {
				List<Quad> quads = new ArrayList<>(plain);
				collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(CosmeticsLayer.WHITE), (pose, buf) -> emit(pose, buf, quads, light));
			}
			if (!glow.isEmpty()) {
				List<Quad> quads = new ArrayList<>(glow);
				collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(CosmeticsLayer.WHITE),
					(pose, buf) -> emit(pose, buf, quads, LightCoordsUtil.FULL_BRIGHT));
			}
			poseStack.popPose();
		}

		private static void emit(PoseStack.Pose pose, VertexConsumer buf, List<Quad> quads, int light) {
			for (Quad q : quads) {
				for (int k = 0; k < 4; k++) {
					buf.addVertex(pose, q.p[k * 3], q.p[k * 3 + 1], q.p[k * 3 + 2]).setColor(q.argb).setUv(0.5f, 0.5f)
						.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, q.nx, q.ny, q.nz);
				}
			}
		}
	}

	private static final WorldCanvas WORLD = new WorldCanvas();

	/**
	 * Draws the extras of the emote on a player model being drawn (after it has been posed), from the frame of
	 * the model (CosmeticsLayer: y down, in blocks, origin at the neck).
	 */
	static void submit(Extras extras, float t, float w, int seed, float[] pose, PoseStack poseStack, SubmitNodeCollector collector, int light,
		ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm) {
		WorldCanvas c = WORLD;
		c.reset();
		System.arraycopy(pose, 0, c.pose, 0, Pose.SIZE);
		anchors(c, head, body, rightArm, leftArm);
		extras.draw(c, t, w, seed);
		c.submit(poseStack, collector, light);
		c.reset();
	}

	// ------------------------------------------------------------------ pictures

	/** Draws into a voxel model, for the emote's picture: props as parts, light as little voxels. */
	static final class IconCanvas extends Canvas {
		final Model model;

		IconCanvas(Model model) {
			this.model = model;
		}

		@Override
		public boolean still() {
			return true;
		}

		@Override
		void propRoot(Prop prop, Matrix4f m) {
			model.part(prop.voxels(), Model.Anchor.ROOT).place(m);
		}

		@Override
		void cube(float x, float y, float z, float half, int argb, boolean glowing) {
			int a = argb >>> 24;
			if (a < 90) return; // faint haloes and wisps don't show in a picture
			// light flung far out (a wave across the ground, a shot on its way) would shrink the figure to a speck
			if (Math.abs(x) > 20 || Math.abs(z) > 20 || y > 26 || y < GROUND - 1) return;
			int color = glowing ? Voxels.glow(argb) : a >= 0xF0 ? 0xFF000000 | argb : Voxels.glass(argb, a);
			Voxels v = new Voxels(half * 2);
			v.set(0, 0, 0, color);
			model.part(v, Model.Anchor.ROOT).at(x - half, y - half, z - half);
		}

		@Override
		void bar(Vector3f from, Vector3f to, float half, int argb, boolean glowing) {
			float len = from.distance(to);
			int steps = Math.max(1, (int) (len / Math.max(0.5f, half * 2)));
			for (int i = 0; i <= steps; i++) {
				float f = i / (float) steps;
				cube(from.x + (to.x - from.x) * f, from.y + (to.y - from.y) * f, from.z + (to.z - from.z) * f, Math.max(half, 0.3f), argb, glowing);
			}
		}
	}

	/** Adds the extras at time t to an emote's picture, with the figure's posed parts as anchors. */
	static void icon(Extras extras, float t, int seed, float[] pose, Model model, ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm) {
		IconCanvas c = new IconCanvas(model);
		System.arraycopy(pose, 0, c.pose, 0, Pose.SIZE);
		anchors(c, head, body, rightArm, leftArm);
		extras.draw(c, t, 1, seed);
	}

	// ------------------------------------------------------------------ helpers for writing extras

	/**
	 * How many of n loose bits of light, smoke or sparkle to draw, following Minecraft's Particles setting: all
	 * of them, about half on Decreased, a few (or none) on Minimal. Props and the shapes of an effect don't use it.
	 */
	public static int fx(int n) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		net.minecraft.server.level.ParticleStatus s = mc == null || mc.options == null ? null : mc.options.particles().get();
		return s == net.minecraft.server.level.ParticleStatus.MINIMAL ? n / 8 : s == net.minecraft.server.level.ParticleStatus.DECREASED ? (n + 1) / 2 : n;
	}

	/** Stable pseudo-random number in [0, 1) for an index and a salt. */
	public static float rand(int i, int salt) {
		return Voxels.hash(i, salt, i * 31 + salt, 977);
	}

	/** Smoothstep of f clamped to 0..1. */
	public static float smooth(float f) {
		f = Math.max(0, Math.min(1, f));
		return f * f * (3 - 2 * f);
	}

	/** 0 before a, rising smoothly to 1 at b. */
	public static float ramp(float t, float a, float b) {
		return smooth((t - a) / (b - a));
	}

	/** Overshoots a little before settling at 1 (props popping into place); 0 at f = 0. */
	public static float pop(float f) {
		f = Math.max(0, Math.min(1, f));
		float u = f - 1;
		return 1 + u * u * (2.4f * u + 1.4f);
	}

	/** Colour with its alpha scaled by k (0 to 1). */
	public static int fade(int argb, float k) {
		int a = (int) ((argb >>> 24) * Math.max(0, Math.min(1, k)));
		return a << 24 | (argb & 0xFFFFFF);
	}

	/** Builds a prop. */
	public static Prop prop(Consumer<Voxels> build, float res) {
		return new Prop(() -> {
			Voxels v = new Voxels(res);
			build.accept(v);
			return v;
		});
	}
}
