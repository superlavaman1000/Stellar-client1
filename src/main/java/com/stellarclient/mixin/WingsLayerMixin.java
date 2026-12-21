package com.stellarclient.mixin;

// 1.21.9 and newer (the layer submits its models there); older families leave the glow out: see stellar.mixins.exclude.
//? if >=1.21.9 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.cosmetics.items.ElytraSkins;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Elytra skins that glow: after the wings are drawn, their glowing parts are drawn over them again at full
 * brightness, with the same model in the same pose (see ElytraSkins).
 */
@Mixin(WingsLayer.class)
public abstract class WingsLayerMixin {
	@Unique
	private Model<?> stellar$model;

	@ModifyArg(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/layers/EquipmentLayerRenderer;renderLayers"), index = 2)
	private Model<?> stellar$keepModel(Model<?> model) {
		stellar$model = model;
		return model;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	@Inject(method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
		at = @At("RETURN"))
	private void stellar$glow(PoseStack poseStack, SubmitNodeCollector collector, int light, HumanoidRenderState state, float yRot, float xRot, CallbackInfo ci) {
		Model model = stellar$model;
		stellar$model = null;
		if (model == null || !(state instanceof AvatarRenderState avatar) || avatar.skin.elytra() == null) return;
		Identifier glow = ElytraSkins.glow(avatar.skin.elytra().texturePath());
		if (glow == null) return;
		poseStack.pushPose();
		poseStack.translate(0.0F, 0.0F, 0.125F); // where vanilla draws the wings
		//? if >=26.3 {
		collector.order(1).submitModel(model, state, poseStack, RenderTypes.entityTranslucentEmissive(glow), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0);
		//?} else
		/*collector.order(1).submitModel(model, state, poseStack, RenderTypes.entityTranslucentEmissive(glow), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, -1, null, 0, null);*/
		poseStack.popPose();
	}
}
//?}
