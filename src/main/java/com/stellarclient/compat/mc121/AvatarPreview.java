package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.stellarclient.compat.mc121.state.AvatarRenderState;
import com.stellarclient.cosmetics.ClothCape;
import com.stellarclient.cosmetics.CosmeticsLayer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3f;

// 26.3 draws a player from a render state alone (GuiGraphicsExtractor.entity); 1.21 needs a real entity. The
// menu previews (wardrobe, store, title screen) have no world, so on 1.21 the player model is posed from the
// state and drawn here directly, then the cloth cape and the 3D cosmetics on it, like the in-game layers.
public final class AvatarPreview {
	private static PlayerModel<AbstractClientPlayer> wide, slim;
	private static CosmeticsLayer wideLayer, slimLayer;

	private AvatarPreview() {
	}

	private static PlayerModel<AbstractClientPlayer> model(boolean slimArms) {
		Minecraft mc = Minecraft.getInstance();
		if (slimArms) {
			if (slim == null) slim = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER_SLIM), true);
			return slim;
		}
		if (wide == null) wide = new PlayerModel<>(mc.getEntityModels().bakeLayer(ModelLayers.PLAYER), false);
		return wide;
	}

	private static CosmeticsLayer layer(boolean slimArms) {
		PlayerModel<AbstractClientPlayer> m = model(slimArms);
		RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent = new RenderLayerParent<>() {
			@Override
			public PlayerModel<AbstractClientPlayer> getModel() {
				return m;
			}

			@Override
			public ResourceLocation getTextureLocation(AbstractClientPlayer entity) {
				return entity.getSkin().texture();
			}
		};
		if (slimArms) return slimLayer == null ? slimLayer = new CosmeticsLayer(parent) : slimLayer;
		return wideLayer == null ? wideLayer = new CosmeticsLayer(parent) : wideLayer;
	}

	private static void pose(PlayerModel<AbstractClientPlayer> m, AvatarRenderState s) {
		for (ModelPart p : new ModelPart[] {m.head, m.hat, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.leftSleeve, m.rightSleeve,
			m.leftPants, m.rightPants, m.jacket}) {
			p.resetPose();
		}
		m.young = false;
		m.riding = false;
		m.crouching = s.isCrouching;
		m.attackTime = 0;
		m.swimAmount = 0;
		m.head.yRot = s.yRot * Mth.DEG_TO_RAD;
		m.head.xRot = s.xRot * Mth.DEG_TO_RAD;
		if (s.leftArmPose == net.minecraft.client.model.HumanoidModel.ArmPose.ITEM) m.leftArm.xRot = -(float) Math.PI / 10F;
		// the idle breathing sway of the arms (vanilla's AnimationUtils.bobArms)
		float t = s.ageInTicks;
		m.rightArm.zRot += Mth.cos(t * 0.09F) * 0.05F + 0.05F;
		m.leftArm.zRot -= Mth.cos(t * 0.09F) * 0.05F + 0.05F;
		m.rightArm.xRot += Mth.sin(t * 0.067F) * 0.05F;
		m.leftArm.xRot -= Mth.sin(t * 0.067F) * 0.05F;
		m.hat.copyFrom(m.head);
		m.leftPants.copyFrom(m.leftLeg);
		m.rightPants.copyFrom(m.rightLeg);
		m.leftSleeve.copyFrom(m.leftArm);
		m.rightSleeve.copyFrom(m.rightArm);
		m.jacket.copyFrom(m.body);
		com.stellarclient.emotes.Emotes.pose(m, s);
	}

	// Draws the player of {@code s} like InventoryScreen.renderEntityInInventory, clipped to the box.
	public static void draw(GuiGraphics g, AvatarRenderState s, float size, Vector3f translation, Quaternionf rotation, Quaternionf tilt,
		int x0, int y0, int x1, int y1) {
		PlayerSkin skin = s.skin;
		if (skin == null) return;
		boolean slimArms = skin.model() == PlayerSkin.Model.SLIM;
		PlayerModel<AbstractClientPlayer> m = model(slimArms);
		pose(m, s);
		g.flush();
		g.enableScissor(x0, y0, x1, y1);
		PoseStack ps = g.pose();
		ps.pushPose();
		ps.translate((x0 + x1) / 2.0F, (y0 + y1) / 2.0F, 50.0F);
		ps.scale(size, size, -size);
		ps.translate(translation.x, translation.y, translation.z);
		ps.mulPose(rotation);
		Lighting.setupForEntityInInventory();
		// LivingEntityRenderer.render: turned to the body's heading, flipped into model space, player scale
		ps.mulPose(Axis.YP.rotationDegrees(180.0F - s.bodyRot));
		ps.scale(-1.0F, -1.0F, 1.0F);
		ps.scale(0.9375F, 0.9375F, 0.9375F);
		ps.translate(0.0F, -1.501F, 0.0F);
		MultiBufferSource.BufferSource buffers = g.bufferSource();
		int light = 0xF000F0;
		m.renderToBuffer(ps, buffers.getBuffer(RenderType.entityTranslucent(skin.texture())), light, OverlayTexture.NO_OVERLAY, -1);
		if (s.showCape && skin.capeTexture() != null && !ClothCape.handles(s)) {
			ps.pushPose();
			ps.translate(0.0F, 0.0F, 0.125F);
			ps.mulPose(Axis.XP.rotationDegrees(6.0F + s.capeLean / 2.0F + s.capeFlap));
			ps.mulPose(Axis.ZP.rotationDegrees(s.capeLean2 / 2.0F));
			ps.mulPose(Axis.YP.rotationDegrees(180.0F - s.capeLean2 / 2.0F));
			m.renderCloak(ps, buffers.getBuffer(RenderType.entitySolid(skin.capeTexture())), light, OverlayTexture.NO_OVERLAY);
			ps.popPose();
		}
		layer(slimArms).submit(ps, SubmitNodeCollector.of(buffers), light, s, s.yRot, s.xRot);
		g.flush();
		ps.popPose();
		Lighting.setupFor3DItems();
		g.disableScissor();
	}
}
*///?}
