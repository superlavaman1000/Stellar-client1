package com.stellarclient.cosmetics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.cosmetics.voxel.Mesh;
import com.stellarclient.cosmetics.voxel.Model;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

/**
 * Draws the 3D cosmetics (hats, back items, pets) on players: each voxel model part is fixed to the head,
 * the body or the whole model, lit by the world like the player (glowing parts at full brightness).
 * Model space: y points down and the back is +z, so parts are turned from the author frame (y up, +z
 * forward) with a half-turn about x, and scaled from skin pixels to blocks.
 */
public class CosmeticsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	public static final Identifier WHITE = Identifier.fromNamespaceAndPath("stellar", "textures/cosmetics/white.png");
	private static final Cosmetic.Slot[] MODEL_SLOTS = {Cosmetic.Slot.HAT, Cosmetic.Slot.BACK, Cosmetic.Slot.PET};
	private final Matrix4f scratch = new Matrix4f();

	public CosmeticsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, AvatarRenderState state, float yRot, float xRot) {
		boolean preview = state.id == PreviewAvatar.ID;
		// Menu previews show what's being tried on even while cosmetics are hidden (wearing() handles that).
		if (state.isInvisible || !preview && !Modules.COSMETICS.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		Cosmetic[] worn = new Cosmetic[MODEL_SLOTS.length];
		boolean any = false;
		if (preview) {
			for (int i = 0; i < MODEL_SLOTS.length; i++) worn[i] = PreviewAvatar.wearing(MODEL_SLOTS[i]);
		} else {
			if (mc.level == null) return;
			Entity entity = mc.level.getEntity(state.id);
			if (entity == null) return;
			if (entity != mc.player && (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics())) return;
			for (int i = 0; i < MODEL_SLOTS.length; i++) worn[i] = RemoteCosmetics.equipped(entity, MODEL_SLOTS[i]);
		}
		for (Cosmetic c : worn) any |= c != null;
		if (!any) return;
		float t = state.ageInTicks;
		float move = Math.min(1, state.walkAnimationSpeed);
		boolean helmet = !state.headEquipment.isEmpty();
		boolean elytra = state.chestEquipment.is(Items.ELYTRA) || state.isFallFlying;
		boolean chestplate = !state.chestEquipment.isEmpty() && !elytra;

		for (int i = 0; i < worn.length; i++) {
			Cosmetic c = worn[i];
			if (c == null) continue;
			if (c.slot == Cosmetic.Slot.HAT && helmet && Modules.COSMETICS.hideHatsUnderHelmets.get()) continue;
			if (c.slot == Cosmetic.Slot.BACK && elytra) continue;
			if (c.slot == Cosmetic.Slot.PET && state.id != PreviewAvatar.ID && !Modules.COSMETICS.pets.get()) continue;
			Model model = CosmeticModels.get(c);
			if (model == null) continue;
			for (Model.Part part : model.parts) {
				poseStack.pushPose();
				switch (part.anchor) {
					case HEAD -> getParentModel().head.translateAndRotate(poseStack);
					case BODY -> getParentModel().body.translateAndRotate(poseStack);
					case ROOT -> {
					}
				}
				poseStack.scale(1 / 16f, -1 / 16f, -1 / 16f);
				if (part.anchor == Model.Anchor.BODY && chestplate) poseStack.translate(0, 0, -0.9f);
				if (part.anchor == Model.Anchor.HEAD && helmet) poseStack.scale(1.12f, 1.12f, 1.12f);
				poseStack.mulPose(part.transform(t, move, scratch));
				submit(collector, poseStack, part.mesh, lightCoords);
				poseStack.popPose();
			}
		}
	}

	private static void submit(SubmitNodeCollector collector, PoseStack poseStack, Mesh mesh, int light) {
		if (mesh.faces(Mesh.SOLID) > 0) {
			collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(WHITE), (pose, buf) -> emit(pose, buf, mesh, Mesh.SOLID, light));
		}
		if (mesh.faces(Mesh.GLOW) > 0) {
			collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(WHITE),
				(pose, buf) -> emit(pose, buf, mesh, Mesh.GLOW, LightCoordsUtil.FULL_BRIGHT));
		}
		if (mesh.faces(Mesh.GLASS) > 0) {
			RenderType glass = RenderTypes.entityTranslucent(WHITE);
			collector.submitCustomGeometry(poseStack, glass, (pose, buf) -> emit(pose, buf, mesh, Mesh.GLASS, light));
		}
	}

	private static void emit(PoseStack.Pose pose, VertexConsumer buf, Mesh mesh, int group, int light) {
		float[] pos = mesh.pos[group];
		int[] col = mesh.color[group];
		byte[] dir = mesh.dir[group];
		for (int f = 0; f < dir.length; f++) {
			int[] n = Mesh.DIRS[dir[f]];
			for (int k = 0; k < 4; k++) {
				int i = (f * 4 + k) * 3;
				buf.addVertex(pose, pos[i], pos[i + 1], pos[i + 2]).setColor(col[f * 4 + k]).setUv(0.5f, 0.5f)
					.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, n[0], n[1], n[2]);
			}
		}
	}
}
