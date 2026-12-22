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
	/** Pieces down and across the cape, per Crowd level of detail. */
	private static final int[] ROWS_AT = {16, 8, 4}, COLS_AT = {5, 2, 1};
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
		return !state.isInvisible && state.showCape && state.skin.cape() != null;
	}

	/**
	 * Draws the cape on the body. {@code room} limits how far it may swing out (lower when wings sit on top
	 * of it, so the two don't cut through each other).
	 */
	public static void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, PlayerModel model,
		Identifier texture, boolean armor, float room) {
		int detail = Crowd.detail(state);
		final int rows = ROWS_AT[detail], cols = COLS_AT[detail];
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

		// The inside face's centre line and its outward normal, row by row.
		float[] cy = new float[rows + 1], cz = new float[rows + 1], cx = new float[rows + 1];
		float[] ny = new float[rows + 1], nz = new float[rows + 1];
		float y = 0, z = 0, x = 0;
		float segment = LENGTH / rows;
		for (int r = 0; r <= rows; r++) {
			float u = (float) r / rows;
			float follow = Mth.lerp(0.7F * u, top, lagged);
			float trail = (8.0F + 10.0F * move) * u * u;
			float wave = (2.5F + 7.5F * move + 4.0F * flying) * u * Mth.sin(phase - u * 5.2F);
			float angle = Mth.clamp(follow + trail + wave, -18.0F, room + Math.min(16.0F, room) * u) * Mth.DEG_TO_RAD;
			float s = Mth.sin(angle), c = Mth.cos(angle);
			cx[r] = x;
			cy[r] = y;
			cz[r] = z;
			ny[r] = -s;
			nz[r] = c;
			// sideways drift grows towards the bottom
			x += segment * Mth.sin(side * (0.4F + 0.9F * u) * Mth.DEG_TO_RAD);
			y += segment * c;
			z += segment * s;
		}

		// Grid points: [row][col] for the inside (0) and outside (1) faces.
		Vector3f[][][] p = new Vector3f[2][rows + 1][cols + 1];
		for (int r = 0; r <= rows; r++) {
			float u = (float) r / rows;
			for (int k = 0; k <= cols; k++) {
				float across = (float) k / cols * 2 - 1; // -1 .. 1
				float px = across * WIDTH / 2;
				float bulge = 0.55F * u * (1 - across * across);
				float ripple = (0.18F + 0.4F * move + 0.3F * flying) * u * Mth.sin(px * 0.55F + phase * 1.35F + u * 3.0F);
				float out = bulge + ripple;
				Vector3f in = new Vector3f(cx[r] + px, cy[r] + ny[r] * out, 2 + cz[r] + nz[r] * out);
				p[0][r][k] = in;
				p[1][r][k] = new Vector3f(in.x, in.y + ny[r] * THICK, in.z + nz[r] * THICK);
			}
		}

		collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(texture), (pose, buf) -> {
			Vector3f left = new Vector3f(-1, 0, 0), right = new Vector3f(1, 0, 0);
			for (int r = 0; r < rows; r++) {
				float v0 = 1 + LENGTH * r / rows, v1 = 1 + LENGTH * (r + 1) / rows;
				Vector3f out = new Vector3f(0, (ny[r] + ny[r + 1]) / 2, (nz[r] + nz[r + 1]) / 2);
				Vector3f in = new Vector3f(out).negate();
				for (int k = 0; k < cols; k++) {
					// outside face: the cape's art, (1, 1) to (11, 17); seen from behind, its left edge is at +x
					float uo0 = 1 + WIDTH * (cols - k) / cols, uo1 = 1 + WIDTH * (cols - k - 1) / cols;
					quad(buf, pose, p[1][r][k], p[1][r][k + 1], p[1][r + 1][k + 1], p[1][r + 1][k], uo0, uo1, v0, v1, out, light);
					// inside face: (12, 1) to (22, 17), mirrored
					float ui0 = 12 + WIDTH * k / cols, ui1 = 12 + WIDTH * (k + 1) / cols;
					quad(buf, pose, p[0][r][k], p[0][r][k + 1], p[0][r + 1][k + 1], p[0][r + 1][k], ui0, ui1, v0, v1, in, light);
				}
				// the two side edges
				quad(buf, pose, p[0][r][0], p[1][r][0], p[1][r + 1][0], p[0][r + 1][0], 11, 12, v0, v1, left, light);
				quad(buf, pose, p[0][r][cols], p[1][r][cols], p[1][r + 1][cols], p[0][r + 1][cols], 0, 1, v0, v1, right, light);
			}
			// bottom and top edges: along the cloth, down at the hem and up at the shoulders
			Vector3f down = new Vector3f(0, nz[rows], -ny[rows]), up = new Vector3f(0, -nz[0], ny[0]);
			for (int k = 0; k < cols; k++) {
				float ub0 = 11 + WIDTH * (cols - k) / cols, ub1 = 11 + WIDTH * (cols - k - 1) / cols;
				quad(buf, pose, p[0][rows][k], p[0][rows][k + 1], p[1][rows][k + 1], p[1][rows][k], ub0, ub1, 0, 1, down, light);
				float ut0 = 1 + WIDTH * (cols - k) / cols, ut1 = 1 + WIDTH * (cols - k - 1) / cols;
				quad(buf, pose, p[0][0][k], p[0][0][k + 1], p[1][0][k + 1], p[1][0][k], ut0, ut1, 0, 1, up, light);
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
	 * One quad (a, b, c, d go around it), with texture pixels {@code u0..u1 x v0..v1} along a-b and a-d. The
	 * corners are put in the order that faces {@code facing}, so the solid render type's culling keeps the
	 * side that should be seen.
	 */
	private static void quad(VertexConsumer buf, PoseStack.Pose pose, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
		float u0, float u1, float v0, float v1, Vector3f facing, int light) {
		Vector3f n = new Vector3f(c).sub(a).cross(new Vector3f(d).sub(b));
		if (n.lengthSquared() < 1e-8f) return;
		n.normalize();
		if (n.dot(facing) < 0) {
			n.negate();
			emit(buf, pose, a, u0, v0, n, light);
			emit(buf, pose, d, u0, v1, n, light);
			emit(buf, pose, c, u1, v1, n, light);
			emit(buf, pose, b, u1, v0, n, light);
		} else {
			emit(buf, pose, a, u0, v0, n, light);
			emit(buf, pose, b, u1, v0, n, light);
			emit(buf, pose, c, u1, v1, n, light);
			emit(buf, pose, d, u0, v1, n, light);
		}
	}

	private static void emit(VertexConsumer buf, PoseStack.Pose pose, Vector3f p, float u, float v, Vector3f n, int light) {
		buf.addVertex(pose, p.x, p.y, p.z).setColor(0xFFFFFFFF).setUv(u / TEX_W, v / TEX_H).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
			.setNormal(pose, n.x, n.y, n.z);
	}
}
