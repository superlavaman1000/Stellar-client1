package com.stellarclient.mixin;

// Not on 1.21 to 1.21.2 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >1.21.2 <1.21.9 && !=1.21.4 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.module.Modules;
import net.minecraft.client.model.ShieldModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.5 to 1.21.8: ShieldSpecialRenderer.render draws the handle and plate straight into the buffers.
@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldSpecialRendererMixin {
	@Shadow
	@Final
	private ShieldModel model;

	@Inject(method = "render(Lnet/minecraft/core/component/DataComponentMap;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IIZ)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$skin(DataComponentMap components, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay,
		boolean foil, CallbackInfo ci) {
		// Banner patterns drawn for this shield get its Shield Colors tint too (see ShieldPatternTintMixin).
		com.stellarclient.pvp.ShieldColorsModule.patternTint(Modules.SHIELD_COLORS.tint());
		if (com.stellarclient.cosmetics.shield.ShieldSkins.submit(model, components, poseStack, net.minecraft.client.renderer.SubmitNodeCollector.of(buffers),
			light, overlay, foil, 0)) {
			com.stellarclient.pvp.ShieldColorsModule.patternTint(-1);
			ci.cancel();
		}
	}

	@Inject(method = "render(Lnet/minecraft/core/component/DataComponentMap;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IIZ)V",
		at = @At("RETURN"))
	private void stellar$patternsDone(DataComponentMap components, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay,
		boolean foil, CallbackInfo ci) {
		com.stellarclient.pvp.ShieldColorsModule.patternTint(-1);
	}

	// Shield Colors on the plain shield (handle and plate; patterned plates are drawn by BannerRenderer).
	@WrapOperation(method = "render(Lnet/minecraft/core/component/DataComponentMap;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IIZ)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
	private void stellar$tint(ModelPart part, PoseStack poseStack, VertexConsumer consumer, int light, int overlay, Operation<Void> original) {
		int tint = Modules.SHIELD_COLORS.tint();
		if (tint == -1) original.call(part, poseStack, consumer, light, overlay);
		else part.render(poseStack, consumer, light, overlay, tint);
	}
}
*///?} else if >1.21.2 {
//? if !=1.21.4 {
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shield skins: draws the vanilla shield with the holder's Stellar skin on its face (see ShieldSkins).
 * Shield Colors: tints shields with their state (ready, raising, blocking, disabled), patterns included.
 */
@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldSpecialRendererMixin {
	@org.spongepowered.asm.mixin.Shadow
	@org.spongepowered.asm.mixin.Final
	private net.minecraft.client.model.object.equipment.ShieldModel model;

	//? if >=26.1 {
	@Inject(method = "submit(Lnet/minecraft/core/component/DataComponentMap;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$skin(net.minecraft.core.component.DataComponentMap components, com.mojang.blaze3d.vertex.PoseStack poseStack,
	//?} else {
	/*@Inject(method = "submit(Lnet/minecraft/core/component/DataComponentMap;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;IIZI)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$skin(net.minecraft.core.component.DataComponentMap components, net.minecraft.world.item.ItemDisplayContext context,
		com.mojang.blaze3d.vertex.PoseStack poseStack,
	*///?}
		net.minecraft.client.renderer.SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline, CallbackInfo ci) {
		// Banner patterns drawn for this shield get its Shield Colors tint too (see ShieldPatternTintMixin).
		com.stellarclient.pvp.ShieldColorsModule.patternTint(Modules.SHIELD_COLORS.tint());
		if (com.stellarclient.cosmetics.shield.ShieldSkins.submit(model, components, poseStack, collector, light, overlay, foil, outline)) {
			com.stellarclient.pvp.ShieldColorsModule.patternTint(-1);
			ci.cancel();
		}
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void stellar$patternsDone(CallbackInfo ci) {
		com.stellarclient.pvp.ShieldColorsModule.patternTint(-1);
	}

	// Plain and patterned shields.
	//? if >=26.1 {
	@ModifyArg(method = "submit", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;I)V"),
		//?} else
		/*target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"),*/
		index = 5)
	//?} else {
	/*// 1.21.11 submits the shield as model parts (the plate and handle; patterns go through BannerRenderer, untinted).
	@ModifyArg(method = "submit", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModelPart(Lnet/minecraft/client/model/geom/ModelPart;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ZZILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;I)V"),
		index = 8)
	*///?}
	private int stellar$tint(int color) {
		int tint = Modules.SHIELD_COLORS.tint();
		return tint == -1 ? color : tint;
	}

	// Enchanted shields without patterns.
	//? if >=26.1 {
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
		int tint = Modules.SHIELD_COLORS.tint();
		return tint == -1 ? color : tint;
	}
	//?}
}
//?}
//?}
