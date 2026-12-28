package com.stellarclient.mixin;

//? if >=1.21.9 {
import com.stellarclient.pvp.ShieldColorsModule;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Shield Colors on shields with a banner: each pattern layer drawn for a shield is multiplied by the shield's
 * colour, so the whole shield shows its state and not only the wood around the banner. Banners themselves are
 * untouched: the colour is only set while the shield renderer is drawing.
 */
@Mixin(BannerRenderer.class)
public abstract class ShieldPatternTintMixin {
	@ModifyArg(method = "submitPatternLayer", at = @At(value = "INVOKE",
		// The full signature, not just the name: on obfuscated versions (1.21.x) the build only translates a call
		// target that has one, and an untranslated target crashes the game while it loads.
		//? if >=26.2 {
		target = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel"),
		//?} elif >=1.21.11 {
		/*target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),
		*///?} else
		/*target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),*/
		index = 6)
	private static int stellar$shieldColor(int color) {
		return ShieldColorsModule.patternColor(color);
	}

	//? if <26.1 {
	/*// The wood under the patterns (the whole back of the shield, which is what you see in first person).
	// From 26.1 on the shield renderer draws it itself.
	@ModifyArg(method = "submitPatterns", at = @At(value = "INVOKE",
		//? if >=1.21.11 {
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",
		//?} else
		/^target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V",^/
		ordinal = 0), index = 6)
	private static int stellar$shieldWood(int color) {
		return ShieldColorsModule.patternColor(color);
	}
	*///?}
}
//?} else {
/*import com.stellarclient.pvp.ShieldColorsModule;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// 1.21.8 and older draw each pattern layer straight into the buffers, in the layer's colour.
@Mixin(BannerRenderer.class)
public abstract class ShieldPatternTintMixin {
	@ModifyArg(method = "renderPatternLayer", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"),
		index = 4)
	private static int stellar$shieldColor(int color) {
		return ShieldColorsModule.patternColor(color);
	}

	// The wood under the patterns (the whole back of the shield, which is what you see in first person).
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(
		//? if <1.21.2 {
		/^method = "renderPatterns(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/resources/model/Material;ZLnet/minecraft/world/item/DyeColor;Lnet/minecraft/world/level/block/entity/BannerPatternLayers;Z)V",
		^///?} else
		method = "renderPatterns(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/client/resources/model/Material;ZLnet/minecraft/world/item/DyeColor;Lnet/minecraft/world/level/block/entity/BannerPatternLayers;ZZ)V",
		at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
	private static void stellar$shieldWood(net.minecraft.client.model.geom.ModelPart part, com.mojang.blaze3d.vertex.PoseStack poseStack,
		com.mojang.blaze3d.vertex.VertexConsumer consumer, int light, int overlay,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Void> original) {
		int tint = ShieldColorsModule.patternColor(-1);
		if (tint == -1) original.call(part, poseStack, consumer, light, overlay);
		else part.render(poseStack, consumer, light, overlay, tint);
	}
}
*///?}
