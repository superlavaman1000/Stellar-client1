package com.stellarclient.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;

/**
 * Draws the 3D cosmetics on your player: halos, crowns, wings, the Event Horizon and Orbit.
 * Shapes are built from glowing quads. Model space: y points down, the back of the player is +z.
 */
public class CosmeticsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private static final int LIGHT = LightCoordsUtil.FULL_BRIGHT;

	public CosmeticsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
		Minecraft mc = Minecraft.getInstance();
		if (state.isInvisible || !Modules.COSMETICS.enabled) return;
		Cosmetic head, back, around;
		if (state.id == PreviewAvatar.ID) {
			// The wardrobe / title screen preview: no world needed.
			head = Wardrobe.equipped(Cosmetic.Slot.HEAD);
			back = Wardrobe.equipped(Cosmetic.Slot.BACK);
			around = Wardrobe.equipped(Cosmetic.Slot.AROUND);
		} else {
			if (mc.level == null) return;
			Entity entity = mc.level.getEntity(state.id);
			if (entity == null) return;
			if (entity != mc.player && (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics())) return;
			head = RemoteCosmetics.equipped(entity, Cosmetic.Slot.HEAD);
			back = RemoteCosmetics.equipped(entity, Cosmetic.Slot.BACK);
			around = RemoteCosmetics.equipped(entity, Cosmetic.Slot.AROUND);
		}
		float t = state.ageInTicks;

		if (head == null && back == null && around == null) return;
		CosmeticTextures.ensure();

		if (head != null) {
			poseStack.pushPose();
			getParentModel().head.translateAndRotate(poseStack);
			draw(collector, poseStack, (pose, buf) -> {
				switch (head) {
					case ECLIPSE_HALO -> halo(pose, buf, t);
					case SOLAR_CROWN -> crown(pose, buf, t, false);
					case FOUNDERS_CROWN -> crown(pose, buf, t, true);
					case LUNAR_ECLIPSE -> crescent(pose, buf, t);
					default -> {
					}
				}
			});
			poseStack.popPose();
		}
		if (back != null) {
			poseStack.pushPose();
			getParentModel().body.translateAndRotate(poseStack);
			if (back == Cosmetic.NEBULA_WINGS) {
				for (int side = -1; side <= 1; side += 2) {
					poseStack.pushPose();
					float flap = (float) Math.sin(t * 0.18) * 12 + (state.walkAnimationSpeed > 0.2f ? 8 : 0);
					poseStack.translate(side * 0.06f, 0.18f, 0.16f);
					poseStack.rotateDegrees(Axis.YP, side * (28 + flap));
					int s = side;
					draw(collector, poseStack, (pose, buf) -> wing(pose, buf, s));
					poseStack.popPose();
				}
			} else if (back == Cosmetic.EVENT_HORIZON) {
				poseStack.translate(0, 0.32f, 0.5f);
				poseStack.rotateDegrees(Axis.ZP, t * 3);
				draw(collector, poseStack, (pose, buf) -> blackHole(pose, buf, t));
			}
			poseStack.popPose();
		}
		if (around == Cosmetic.ORBIT) {
			draw(collector, poseStack, (pose, buf) -> orbit(pose, buf, t));
		}
	}

	private interface Shape {
		void draw(PoseStack.Pose pose, VertexConsumer buf);
	}

	private static void draw(SubmitNodeCollector collector, PoseStack poseStack, Shape shape) {
		collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(CosmeticTextures.WHITE), shape::draw);
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer buf, float x, float y, float z, int color) {
		buf.addVertex(pose, x, y, z).setColor(color).setUv(0.5f, 0.5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LIGHT).setNormal(pose, 0, -1, 0);
	}

	/** A quad visible from both sides. */
	private static void quad(PoseStack.Pose pose, VertexConsumer buf, float[] a, float[] b, float[] c, float[] d, int ca, int cb, int cc, int cd) {
		vertex(pose, buf, a[0], a[1], a[2], ca);
		vertex(pose, buf, b[0], b[1], b[2], cb);
		vertex(pose, buf, c[0], c[1], c[2], cc);
		vertex(pose, buf, d[0], d[1], d[2], cd);
		vertex(pose, buf, d[0], d[1], d[2], cd);
		vertex(pose, buf, c[0], c[1], c[2], cc);
		vertex(pose, buf, b[0], b[1], b[2], cb);
		vertex(pose, buf, a[0], a[1], a[2], ca);
	}

	private static void quad(PoseStack.Pose pose, VertexConsumer buf, float[] a, float[] b, float[] c, float[] d, int color) {
		quad(pose, buf, a, b, c, d, color, color, color, color);
	}

	private static float[] p(float x, float y, float z) {
		return new float[] {x, y, z};
	}

	/** A flat ring in the horizontal plane at height y. */
	private static void ring(PoseStack.Pose pose, VertexConsumer buf, float y, float inner, float outer, int colorIn, int colorOut) {
		int n = 28;
		float tilt = 0.35f; // the back of the ring sits lower, like a tilted halo
		for (int i = 0; i < n; i++) {
			double a0 = i * Math.PI * 2 / n;
			double a1 = (i + 1) * Math.PI * 2 / n;
			float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
			quad(pose, buf, p(c0 * outer, y + s0 * outer * tilt, s0 * outer), p(c1 * outer, y + s1 * outer * tilt, s1 * outer),
				p(c1 * inner, y + s1 * inner * tilt, s1 * inner), p(c0 * inner, y + s0 * inner * tilt, s0 * inner),
				colorOut, colorOut, colorIn, colorIn);
		}
	}

	private static void halo(PoseStack.Pose pose, VertexConsumer buf, float t) {
		float y = -0.7f + (float) Math.sin(t * 0.08) * 0.02f;
		int glow = Theme.withAlpha(Theme.CYAN, 0xD0);
		ring(pose, buf, y - 0.001f, 0.33f, 0.37f, glow, Theme.withAlpha(Theme.CYAN, 0x00));
		ring(pose, buf, y, 0.25f, 0.33f, 0xF0050508, 0xF0050508);
		ring(pose, buf, y + 0.001f, 0.21f, 0.25f, Theme.withAlpha(Theme.CYAN, 0x00), glow);
	}

	private static void crown(PoseStack.Pose pose, VertexConsumer buf, float t, boolean founders) {
		float r = 0.27f;
		float base = -0.5f;
		float top = -0.6f;
		int c1 = founders ? Rarity.EXCLUSIVE.color() : Theme.mix(0xFFF59E0B, 0xFFFDE68A, (float) (0.5 + 0.5 * Math.sin(t * 0.2)));
		int c2 = founders ? 0xFFFFFFFF : 0xFFB45309;
		float[][] corners = {p(-r, 0, -r), p(r, 0, -r), p(r, 0, r), p(-r, 0, r)};
		for (int i = 0; i < 4; i++) {
			float[] a = corners[i];
			float[] b = corners[(i + 1) % 4];
			quad(pose, buf, p(a[0], base, a[2]), p(b[0], base, b[2]), p(b[0], top, b[2]), p(a[0], top, a[2]), c2, c2, c1, c1);
			// Three spikes per side.
			for (int k = 0; k < 3; k++) {
				float f0 = k / 3f, f1 = (k + 1) / 3f, fm = (k + 0.5f) / 3f;
				float[] s0 = p(a[0] + (b[0] - a[0]) * f0, top, a[2] + (b[2] - a[2]) * f0);
				float[] s1 = p(a[0] + (b[0] - a[0]) * f1, top, a[2] + (b[2] - a[2]) * f1);
				float[] tip = p(a[0] + (b[0] - a[0]) * fm, top - 0.12f, a[2] + (b[2] - a[2]) * fm);
				quad(pose, buf, s0, s1, tip, tip, c1);
			}
			// A gem in the middle of each side.
			float[] mid = p((a[0] + b[0]) / 2, (base + top) / 2, (a[2] + b[2]) / 2);
			float nx = mid[0] == 0 ? 0 : Math.signum(mid[0]) * 0.002f;
			float nz = mid[2] == 0 ? 0 : Math.signum(mid[2]) * 0.002f;
			float gx = mid[2] == 0 ? 0 : 0.035f;
			float gz = mid[0] == 0 ? 0 : 0.035f;
			int gem = founders ? 0xFF22D3EE : 0xFFEF4444;
			quad(pose, buf, p(mid[0] - gx + nx, mid[1] - 0.03f, mid[2] - gz + nz), p(mid[0] + gx + nx, mid[1] - 0.03f, mid[2] + gz + nz),
				p(mid[0] + gx + nx, mid[1] + 0.03f, mid[2] + gz + nz), p(mid[0] - gx + nx, mid[1] + 0.03f, mid[2] - gz + nz), gem);
		}
	}

	private static void crescent(PoseStack.Pose pose, VertexConsumer buf, float t) {
		float cy = -0.82f + (float) Math.sin(t * 0.07) * 0.03f;
		int n = 20;
		int moon = 0xF0CBD5E1;
		for (int i = 0; i < n; i++) {
			double a0 = Math.PI / 2 + i * Math.PI / n;
			double a1 = Math.PI / 2 + (i + 1) * Math.PI / n;
			float w0 = (float) Math.sin((a0 - Math.PI / 2)) * 0.09f;
			float w1 = (float) Math.sin((a1 - Math.PI / 2)) * 0.09f;
			float ro = 0.2f;
			quad(pose, buf,
				p((float) Math.cos(a0) * ro, cy + (float) Math.sin(a0) * ro, 0), p((float) Math.cos(a1) * ro, cy + (float) Math.sin(a1) * ro, 0),
				p((float) Math.cos(a1) * (ro - w1), cy + (float) Math.sin(a1) * (ro - w1), 0), p((float) Math.cos(a0) * (ro - w0), cy + (float) Math.sin(a0) * (ro - w0), 0),
				moon);
		}
	}

	private static void wing(PoseStack.Pose pose, VertexConsumer buf, int side) {
		int root = 0xE04C1D95;
		int mid = 0xD08B5CF6;
		int tip = 0xB022D3EE;
		float[] o = p(0, 0, 0);
		// A fan of feathers spreading up and out.
		float[][] edge = {
			p(side * 0.35f, -0.35f, 0.02f), p(side * 0.75f, -0.5f, 0.05f), p(side * 0.95f, -0.25f, 0.06f),
			p(side * 0.9f, 0.1f, 0.06f), p(side * 0.65f, 0.4f, 0.05f), p(side * 0.3f, 0.5f, 0.03f),
		};
		for (int i = 0; i < edge.length - 1; i++) {
			float[] a = edge[i];
			float[] b = edge[i + 1];
			float[] m = p((a[0] + b[0]) / 2 * 1.08f, (a[1] + b[1]) / 2 * 1.08f, (a[2] + b[2]) / 2);
			quad(pose, buf, o, a, m, b, root, mid, tip, mid);
		}
	}

	private static void blackHole(PoseStack.Pose pose, VertexConsumer buf, float t) {
		int n = 32;
		for (int i = 0; i < n; i++) {
			double a0 = i * Math.PI * 2 / n;
			double a1 = (i + 1) * Math.PI * 2 / n;
			float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
			// Accretion disk: bands of color that swirl as the disk rotates.
			int band = Theme.mix(0xFFFB923C, 0xFF8B5CF6, (float) (0.5 + 0.5 * Math.sin(i * 0.8)));
			quad(pose, buf, p(c0 * 0.55f, s0 * 0.55f, 0), p(c1 * 0.55f, s1 * 0.55f, 0), p(c1 * 0.24f, s1 * 0.24f, 0), p(c0 * 0.24f, s0 * 0.24f, 0),
				Theme.withAlpha(band, 0x00), Theme.withAlpha(band, 0x00), Theme.withAlpha(band, 0xF0), Theme.withAlpha(band, 0xF0));
			// The event horizon itself, slightly in front.
			quad(pose, buf, p(c0 * 0.24f, s0 * 0.24f, -0.002f), p(c1 * 0.24f, s1 * 0.24f, -0.002f), p(0, 0, -0.002f), p(0, 0, -0.002f), 0xFF000000);
		}
	}

	private static void orbit(PoseStack.Pose pose, VertexConsumer buf, float t) {
		int[] colors = {0xFF22D3EE, 0xFFA78BFA, 0xFFFACC15};
		float[] sizes = {0.07f, 0.055f, 0.045f};
		for (int i = 0; i < 3; i++) {
			double a = t * (0.06 + i * 0.015) + i * Math.PI * 2 / 3;
			float r = 0.8f + i * 0.12f;
			float x = (float) Math.cos(a) * r;
			float z = (float) Math.sin(a) * r;
			float y = 0.35f + (float) Math.sin(t * 0.05 + i) * 0.15f;
			cube(pose, buf, x, y, z, sizes[i], colors[i]);
		}
	}

	private static void cube(PoseStack.Pose pose, VertexConsumer buf, float x, float y, float z, float s, int color) {
		int dark = Theme.mix(color, 0xFF000000, 0.35f);
		float x0 = x - s, x1 = x + s, y0 = y - s, y1 = y + s, z0 = z - s, z1 = z + s;
		quad(pose, buf, p(x0, y0, z0), p(x1, y0, z0), p(x1, y0, z1), p(x0, y0, z1), color); // top (y down)
		quad(pose, buf, p(x0, y1, z0), p(x1, y1, z0), p(x1, y1, z1), p(x0, y1, z1), dark);
		quad(pose, buf, p(x0, y0, z0), p(x1, y0, z0), p(x1, y1, z0), p(x0, y1, z0), color);
		quad(pose, buf, p(x0, y0, z1), p(x1, y0, z1), p(x1, y1, z1), p(x0, y1, z1), dark);
		quad(pose, buf, p(x0, y0, z0), p(x0, y0, z1), p(x0, y1, z1), p(x0, y1, z0), color);
		quad(pose, buf, p(x1, y0, z0), p(x1, y0, z1), p(x1, y1, z1), p(x1, y1, z0), dark);
	}
}
