package com.stellarclient.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import com.stellarclient.module.Modules;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Capes as cloth instead of one stiff board: the cape is a strip of rows hanging from the shoulders, each row
 * bending a little further than the one above. The top follows the player at once and the bottom lags behind
 * (it drags when you start running and swings out when you stop), ripples run down the cloth, faster when
 * you move, and the cloth bulges gently across its width.
 * <p>
 * Works on the body part's frame in skin pixels: y down, +z behind the player. The cape's inside face hangs
 * from the top of the back (0, 0, 2); the outside face is one pixel further out.
 */
public final class ClothCape {
	private static final int ROWS = 16, COLS = 5;
	/** Blocks (squared) beyond which the cloth is drawn with half, and then a quarter, of its rows: the bends are too small to see there. */
	private static final double HALF = 14 * 14, QUARTER = 32 * 32;
	private static final float WIDTH = 10, LENGTH = 16, THICK = 1;
	/** Pixel rectangles of a 64 x 32 cape texture. */
	private static final float TEX_W = 64, TEX_H = 32;

	/** Per player: the lagging angle of the lower cape, and when it was last updated. */
	private static final Map<Integer, float[]> LAG = new HashMap<>();

	private ClothCape() {
	}

	/** Whether the cloth cape draws this player's cape (so the vanilla one doesn't). */
	public static boolean handles(AvatarRenderState state) {
		if (state.id != PreviewAvatar.ID && (!Modules.COSMETICS.enabled || !Modules.COSMETICS.flowingCapes.get())) return false;
		//? if >=1.21.9
		return !state.isInvisible && state.showCape && state.skin.cape() != null;
		//? else
		//return !state.isInvisible && state.showCape && state.skin.capeTexture() != null;
	}

	/**
	 * Draws the cape on the body. {@code room} limits how far it may swing out (lower when wings sit on top
	 * of it, so the two don't cut through each other).
	 */
	public static void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, PlayerModel model,
		Identifier texture, boolean armor, float room) {
		poseStack.pushPose();
		model.body.translateAndRotate(poseStack);
		if (armor) poseStack.translate(0.0F, -0.053125F, 0.06875F);
		poseStack.scale(1 / 16f, 1 / 16f, 1 / 16f);

		float age = state.ageInTicks;
		float move = Mth.clamp(state.walkAnimationSpeed, 0, 1);
		float flying = state.fallFlyingScale();
		// Vanilla's swing: lean from moving forward, flap from moving up and down and from walking.
		float top = 6.0F + state.capeLean / 2.0F + state.capeFlap * 0.55F;
		top = Math.min(top, room);
		float side = state.capeLean2 / 2.0F;
		float speed = 0.16F + 0.34F * move + 0.3F * flying;
		float[] cloth = step(state.id, top, speed, age);
		float lagged = cloth[0];
		// The ripples' phase moves on by speed x time: never age x speed, which jumps (and the hem thrashes)
		// whenever the speed changes on a player who has been around a while.
		float phase = cloth[3];

		double distanceSq = state.id == PreviewAvatar.ID ? 0 : CosmeticsLayer.seenDistanceSq(state.distanceToCameraSq);
		int rows = distanceSq > QUARTER ? ROWS / 4 : distanceSq > HALF ? ROWS / 2 : ROWS;
		int cols = distanceSq > QUARTER ? 1 : distanceSq > HALF ? 3 : COLS;

		// Each row's outward normal (y, z), and the grid points: the inside face, then the outside face.
		float[] ny = new float[rows + 1], nz = new float[rows + 1];
		int stride = (cols + 1) * 3, face = (rows + 1) * stride;
		float[] p = new float[face * 2];
		float y = 0, z = 0, x = 0;
		float segment = LENGTH / rows;
		for (int r = 0; r <= rows; r++) {
			float u = (float) r / rows;
			float follow = Mth.lerp(0.7F * u, top, lagged);
			float trail = (8.0F + 10.0F * move) * u * u;
			float wave = (2.5F + 7.5F * move + 4.0F * flying) * u * Mth.sin(phase - u * 5.2F);
			float angle = Mth.clamp(follow + trail + wave, -18.0F, room + Math.min(16.0F, room) * u) * Mth.DEG_TO_RAD;
			float s = Mth.sin(angle), c = Mth.cos(angle);
			ny[r] = -s;
			nz[r] = c;
			for (int k = 0; k <= cols; k++) {
				float across = (float) k / cols * 2 - 1; // -1 .. 1
				float px = across * WIDTH / 2;
				float bulge = 0.55F * u * (1 - across * across);
				float ripple = (0.18F + 0.4F * move + 0.3F * flying) * u * Mth.sin(px * 0.55F + phase * 1.35F + u * 3.0F);
				float out = bulge + ripple;
				int in = r * stride + k * 3, outside = face + in;
				p[in] = p[outside] = x + px;
				p[in + 1] = y - s * out;
				p[in + 2] = 2 + z + c * out;
				p[outside + 1] = p[in + 1] - s * THICK;
				p[outside + 2] = p[in + 2] + c * THICK;
			}
			// sideways drift grows towards the bottom
			x += segment * Mth.sin(side * (0.4F + 0.9F * u) * Mth.DEG_TO_RAD);
			y += segment * c;
			z += segment * s;
		}

		collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(texture), (pose, buf) -> {
			Vector3f n = new Vector3f();
			for (int r = 0; r < rows; r++) {
				float v0 = 1 + LENGTH * r / rows, v1 = 1 + LENGTH * (r + 1) / rows;
				float oy = (ny[r] + ny[r + 1]) / 2, oz = (nz[r] + nz[r + 1]) / 2;
				int row = r * stride, last = row + cols * 3;
				for (int k = 0; k < cols; k++) {
					int in = row + k * 3, out = face + in;
					// outside face: the cape's art, (1, 1) to (11, 17); seen from behind, its left edge is at +x
					float uo0 = 1 + WIDTH * (cols - k) / cols, uo1 = 1 + WIDTH * (cols - k - 1) / cols;
					quad(buf, pose, p, out, out + 3, out + stride + 3, out + stride, uo0, uo1, v0, v1, 0, oy, oz, light, n);
					// inside face: (12, 1) to (22, 17), mirrored
					float ui0 = 12 + WIDTH * k / cols, ui1 = 12 + WIDTH * (k + 1) / cols;
					quad(buf, pose, p, in, in + 3, in + stride + 3, in + stride, ui0, ui1, v0, v1, 0, -oy, -oz, light, n);
				}
				// the two side edges
				quad(buf, pose, p, row, face + row, face + row + stride, row + stride, 11, 12, v0, v1, -1, 0, 0, light, n);
				quad(buf, pose, p, last, face + last, face + last + stride, last + stride, 0, 1, v0, v1, 1, 0, 0, light, n);
			}
			// bottom and top edges: along the cloth, down at the hem and up at the shoulders
			for (int k = 0; k < cols; k++) {
				int hem = rows * stride + k * 3, collar = k * 3;
				float ub0 = 11 + WIDTH * (cols - k) / cols, ub1 = 11 + WIDTH * (cols - k - 1) / cols;
				quad(buf, pose, p, hem, hem + 3, face + hem + 3, face + hem, ub0, ub1, 0, 1, 0, nz[rows], -ny[rows], light, n);
				float ut0 = 1 + WIDTH * (cols - k) / cols, ut1 = 1 + WIDTH * (cols - k - 1) / cols;
				quad(buf, pose, p, collar, collar + 3, face + collar + 3, face + collar, ut0, ut1, 0, 1, 0, -nz[0], ny[0], light, n);
			}
		});
		poseStack.popPose();
	}

	/** The ripples' phase wraps at a whole number of turns for both ripples (x 1 and x 1.35), so wrapping never shows. */
	private static final float PHASE_WRAP = 40 * Mth.PI;

	/**
	 * Moves one player's cloth on to {@code age}: {lower cape angle, age, its speed, ripple phase}. The lower
	 * cape eases towards {@code target}, trailing the top by a moment (that's what makes the cloth drag and
	 * swing), and the ripples move on at {@code speed} per tick.
	 */
	private static float[] step(int id, float target, float speed, float age) {
		if (LAG.size() > 256) LAG.clear();
		float[] s = LAG.get(id);
		if (s == null) {
			s = new float[] {target, age, 0, 0};
			LAG.put(id, s);
			return s;
		}
		float dt = Mth.clamp(age - s[1], 0, 3);
		s[1] = age;
		s[3] = (s[3] + speed * dt) % PHASE_WRAP;
		// a damped spring, so the bottom overshoots a little and settles; in steps of at most half a tick so
		// a slow frame can't make it shake
		for (float left = dt; left > 0; left -= 0.5F) {
			float h = Math.min(0.5F, left);
			float accel = (target - s[0]) * 0.09F - s[2] * 0.32F;
			s[2] += accel * h;
			s[0] += s[2] * h;
		}
		if (Float.isNaN(s[0]) || Math.abs(s[0] - target) > 120) {
			s[0] = target;
			s[2] = 0;
		}
		return s;
	}

	/**
	 * One quad (a, b, c, d go around it: where each corner starts in {@code p}), with texture pixels
	 * {@code u0..u1 x v0..v1} along a-b and a-d. The corners are put in the order that faces (fx, fy, fz), so the
	 * solid render type's culling keeps the side that should be seen. {@code n} is scratch space.
	 */
	private static void quad(VertexConsumer buf, PoseStack.Pose pose, float[] p, int a, int b, int c, int d,
		float u0, float u1, float v0, float v1, float fx, float fy, float fz, int light, Vector3f n) {
		float ex = p[c] - p[a], ey = p[c + 1] - p[a + 1], ez = p[c + 2] - p[a + 2];
		float gx = p[d] - p[b], gy = p[d + 1] - p[b + 1], gz = p[d + 2] - p[b + 2];
		float nx = ey * gz - ez * gy, ny = ez * gx - ex * gz, nz = ex * gy - ey * gx;
		float length = nx * nx + ny * ny + nz * nz;
		if (length < 1e-8f) return;
		boolean flip = nx * fx + ny * fy + nz * fz < 0;
		float k = (flip ? -1 : 1) / (float) Math.sqrt(length);
		pose.transformNormal(nx * k, ny * k, nz * k, n);
		emit(buf, pose, p, a, u0, v0, n, light);
		if (flip) {
			emit(buf, pose, p, d, u0, v1, n, light);
			emit(buf, pose, p, c, u1, v1, n, light);
			emit(buf, pose, p, b, u1, v0, n, light);
		} else {
			emit(buf, pose, p, b, u1, v0, n, light);
			emit(buf, pose, p, c, u1, v1, n, light);
			emit(buf, pose, p, d, u0, v1, n, light);
		}
	}

	private static void emit(VertexConsumer buf, PoseStack.Pose pose, float[] p, int i, float u, float v, Vector3f n, int light) {
		Matrix4f m = pose.pose();
		float x = p[i], y = p[i + 1], z = p[i + 2];
		buf.addVertex(m.m00() * x + m.m10() * y + m.m20() * z + m.m30(), m.m01() * x + m.m11() * y + m.m21() * z + m.m31(),
			m.m02() * x + m.m12() * y + m.m22() * z + m.m32(), 0xFFFFFFFF, u / TEX_W, v / TEX_H, OverlayTexture.NO_OVERLAY, light, n.x, n.y, n.z);
	}
}
