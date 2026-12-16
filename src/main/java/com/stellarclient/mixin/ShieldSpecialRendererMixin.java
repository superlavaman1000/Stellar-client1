package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.special.ShieldSpecialRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** PvP Optimizer: tints shields green when ready and red while disabled: yours, and other players' in third person. */
@Mixin(ShieldSpecialRenderer.class)
public abstract class ShieldSpecialRendererMixin {
	// Plain and patterned shields.
	@ModifyArg(method = "submit", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;IIILnet/minecraft/client/resources/model/sprite/SpriteId;Lnet/minecraft/client/resources/model/sprite/SpriteGetter;I)V"),
		index = 5)
	private int stellar$tint(int color) {
		int tint = Modules.PVP_OPTIMIZER.shieldTint();
		return tint == -1 ? color : tint;
	}

	// Enchanted shields without patterns.
	@ModifyArg(method = "submit", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/UvMapping;I)V",
		ordinal = 0),
		index = 6)
	private int stellar$tintGlint(int color) {
		int tint = Modules.PVP_OPTIMIZER.shieldTint();
		return tint == -1 ? color : tint;
	}
}
