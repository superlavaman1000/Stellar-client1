package com.stellarclient.mixin;

// Not on 1.21 to 1.21.2 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >1.21.2 {
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shield skins: draws the vanilla shield with the holder's Stellar skin on its face (see ShieldSkins).
 * PvP Optimizer: tints shields green when ready and red while disabled: yours, and other players' in third person.
 */
@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldSpecialRendererMixin {
	@org.spongepowered.asm.mixin.Shadow
	@org.spongepowered.asm.mixin.Final
	private net.minecraft.client.model.object.equipment.ShieldModel model;

	@Inject(method = "submit(Lnet/minecraft/core/component/DataComponentMap;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$skin(net.minecraft.core.component.DataComponentMap components, com.mojang.blaze3d.vertex.PoseStack poseStack,
		net.minecraft.client.renderer.SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline, CallbackInfo ci) {
		if (com.stellarclient.cosmetics.shield.ShieldSkins.submit(model, components, poseStack, collector, light, overlay, foil, outline)) ci.cancel();
	}

	// Plain and patterned shields.
	@ModifyArg(method = "submit", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;I)V"),
		//?} else
		/*target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),*/
		index = 5)
	private int stellar$tint(int color) {
		int tint = Modules.PVP_OPTIMIZER.shieldTint();
		return tint == -1 ? color : tint;
	}

	// Enchanted shields without patterns.
	@ModifyArg(method = "submit", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V",
		//?} elif >=26.2 {
		/*target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
		*///?} else
		/*target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",*/
		ordinal = 0),
		index = 6)
	private int stellar$tintGlint(int color) {
		int tint = Modules.PVP_OPTIMIZER.shieldTint();
		return tint == -1 ? color : tint;
	}
}
//?}
