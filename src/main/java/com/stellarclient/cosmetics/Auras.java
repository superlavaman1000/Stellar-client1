package com.stellarclient.cosmetics;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.StellarClient;
import com.stellarclient.module.Modules;
import java.util.ArrayList;
import java.util.List;
//? if <1.21.9 || >=1.21.11
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

/**
 * Auras in the world: each wearer's {@link AuraPattern} drawn as glowing sprites from the Stellar aura sheet
 * ({@link AuraSprites}), always facing the camera. Worked out fresh every frame from the time, so the aura
 * stays with its wearer and nothing is left behind. Thins out with lots of wearers around, with the
 * Aura amount setting and with Minecraft's particle setting.
 */
public final class Auras {
	public static final Identifier ATLAS = Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "cosmetics/aura_sprites");
	private static boolean uploaded;

	private Auras() {
	}

	public static void register() {
		//? if <1.21.9 || >=1.21.11 {
		LevelRenderEvents.COLLECT_SUBMITS.register(context -> submit(context.poseStack(), context.submitNodeCollector()));
		//?} else
		/*com.stellarclient.compat.levelhooks.LevelHooks.onSubmit(Auras::submit);*/
	}

	/** Nothing to do per tick: auras are worked out when drawn. */
	public static void tick(Minecraft mc) {
	}

	/** The sprite sheet's texture, uploaded the first time it's needed (render thread). */
	public static Identifier atlas() {
		if (!uploaded) {
			uploaded = true;
			int[] px = AuraSprites.atlas();
			NativeImage image = new NativeImage(AuraSprites.WIDTH, AuraSprites.HEIGHT, true);
			for (int y = 0; y < AuraSprites.HEIGHT; y++)
				for (int x = 0; x < AuraSprites.WIDTH; x++) image.setPixel(x, y, px[y * AuraSprites.WIDTH + x]);
			Minecraft.getInstance().getTextureManager().register(ATLAS, new DynamicTexture(() -> "stellar aura sprites", image));
		}
		return ATLAS;
	}

	/** One sprite ready to draw: centre relative to the camera, corners' directions, sheet cell, colour. */
	private record Quad(float x, float y, float z, float half, float rot, int sprite, int argb) {
	}

	private static void submit(PoseStack poseStack, SubmitNodeCollector collector) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || !Modules.COSMETICS.enabled || !Modules.COSMETICS.auras.get()) return;
		ParticleStatus particles = mc.options.particles().get();
		double setting = particles == ParticleStatus.MINIMAL ? 0.35 : particles == ParticleStatus.DECREASED ? 0.7 : 1;
		double amount = Modules.COSMETICS.auraAmount.get().doubleValue() / 100.0 * setting;
		int nearby = 0;
		for (Player p : mc.level.players()) if (p.distanceToSqr(mc.player) <= 40 * 40) nearby++;
		double density = amount * (nearby > 8 ? 8.0 / nearby : 1);

		Camera camera = mc.gameRenderer.mainCamera();
		Vec3 cam = camera.position();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		List<Quad> quads = new ArrayList<>();
		for (Player p : mc.level.players()) {
			if (p.isInvisible() || p.isSpectator() || p.distanceToSqr(mc.player) > 40 * 40) continue;
			boolean self = p == mc.player;
			if (!self && (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics())) continue;
			if (self && camera.entity() == p && !camera.isDetached() && !Modules.COSMETICS.firstPersonAuras.get()) continue;
			Cosmetic aura = RemoteCosmetics.equipped(p, Cosmetic.Slot.AURA);
			if (aura == null) continue;
			Vec3 pos = p.getPosition(partial);
			Vec3 v = p.getDeltaMovement();
			double move = Math.min(1, Math.hypot(v.x, v.z) / 0.25);
			double t = p.tickCount + partial;
			float ox = (float) (pos.x - cam.x), oy = (float) (pos.y - cam.y), oz = (float) (pos.z - cam.z);
			AuraPattern.emit(aura, t, move, v.x, v.z, density, (x, y, z, sprite, tint, size, alpha, rot) -> {
				if (alpha <= 0.01f || size <= 0.005) return;
				int a = Math.min(255, (int) (alpha * ((tint >>> 24) & 255)));
				quads.add(new Quad(ox + (float) x, oy + (float) y, oz + (float) z, (float) size / 2, rot, sprite, a << 24 | (tint & 0xFFFFFF)));
			});
		}
		if (quads.isEmpty()) return;

		Vector3fc left = camera.leftVector(), up = camera.upVector();
		float rx = -left.x(), ry = -left.y(), rz = -left.z();
		float ux = up.x(), uy = up.y(), uz = up.z();
		collector.submitCustomGeometry(poseStack, RenderTypes.eyes(atlas()), (pose, buf) -> {
			for (Quad q : quads) {
				float c = (float) Math.cos(q.rot) * q.half, s = (float) Math.sin(q.rot) * q.half;
				// the sprite's right and up directions, turned by its rotation
				float ax = rx * c + ux * s, ay = ry * c + uy * s, az = rz * c + uz * s;
				float bx = ux * c - rx * s, by = uy * c - ry * s, bz = uz * c - rz * s;
				int col = q.sprite % AuraSprites.COLS, row = q.sprite / AuraSprites.COLS;
				float u0 = col / (float) AuraSprites.COLS, u1 = (col + 1) / (float) AuraSprites.COLS;
				float v0 = row / (float) AuraSprites.ROWS, v1 = (row + 1) / (float) AuraSprites.ROWS;
				vertex(buf, pose, q.x - ax - bx, q.y - ay - by, q.z - az - bz, u0, v1, q.argb);
				vertex(buf, pose, q.x + ax - bx, q.y + ay - by, q.z + az - bz, u1, v1, q.argb);
				vertex(buf, pose, q.x + ax + bx, q.y + ay + by, q.z + az + bz, u1, v0, q.argb);
				vertex(buf, pose, q.x - ax + bx, q.y - ay + by, q.z - az + bz, u0, v0, q.argb);
			}
		});
	}

	private static void vertex(VertexConsumer buf, PoseStack.Pose pose, float x, float y, float z, float u, float v, int argb) {
		buf.addVertex(pose, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
			.setNormal(pose, 0, 1, 0);
	}
}
