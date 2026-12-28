package com.stellarclient.mixin;

//? if =1.21.6 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 1.21.6 to 1.21.8: an instance renderer drawing straight into a MultiBufferSource.
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	// Moves the first-person fire overlay down so it covers less of the screen.
	@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"))
	private void stellar$lowFire(PoseStack poseStack, MultiBufferSource buffers, Operation<Void> original) {
		float offset = Modules.PVP_OPTIMIZER.fireOffset();
		if (offset <= 0) {
			original.call(poseStack, buffers);
			return;
		}
		poseStack.pushPose();
		poseStack.translate(0, -offset, 0);
		original.call(poseStack, buffers);
		poseStack.popPose();
	}

	// Clear Water: no blue underwater tint over the screen.
	@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderWater(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"))
	private void stellar$clearWater(Minecraft minecraft, PoseStack poseStack, MultiBufferSource buffers, Operation<Void> original) {
		if (!Modules.CLEAR_WATER.hidesTint()) original.call(minecraft, poseStack, buffers);
	}

	// Shrinks or hides the totem pop animation.
	@WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderStatic(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;IILcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;I)V"))
	private void stellar$totemSize(ItemRenderer items, ItemStack stack, ItemDisplayContext context, int light, int overlay, PoseStack poseStack,
		MultiBufferSource buffers, Level level, int seed, Operation<Void> original) {
		float s = Modules.PVP_OPTIMIZER.totemScale();
		if (s <= 0) return;
		if (s < 0.999f) poseStack.scale(s, s, s);
		original.call(items, stack, context, light, overlay, poseStack, buffers, level, seed);
	}
}
*///?} else if >1.21.2 <1.21.9 && !=1.21.4 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 1.21.5: ScreenEffectRenderer draws straight away (renderFire / renderWater); the totem size is in GameRendererMixin.
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	// Moves the first-person fire overlay down so it covers less of the screen.
	@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"))
	private static void stellar$lowFire(PoseStack poseStack, MultiBufferSource buffers, Operation<Void> original) {
		float offset = Modules.PVP_OPTIMIZER.fireOffset();
		if (offset <= 0) {
			original.call(poseStack, buffers);
			return;
		}
		poseStack.pushPose();
		poseStack.translate(0, -offset, 0);
		original.call(poseStack, buffers);
		poseStack.popPose();
	}

	// Clear Water: no blue underwater tint over the screen.
	@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderWater(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"))
	private static void stellar$clearWater(Minecraft minecraft, PoseStack poseStack, MultiBufferSource buffers, Operation<Void> original) {
		if (!Modules.CLEAR_WATER.hidesTint()) original.call(minecraft, poseStack, buffers);
	}
}
*///?} else if >=1.21.2 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.module.Modules;
//? if =1.21.4 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
*///?}
import net.minecraft.client.renderer.ScreenEffectRenderer;
//? if !=1.21.4 {
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if =1.21.2 {
/*@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderFire(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private static void stellar$lowFire(net.minecraft.client.Minecraft mc, PoseStack poseStack, Operation<Void> original) {
		float offset = Modules.PVP_OPTIMIZER.fireOffset();
		if (offset <= 0) {
			original.call(mc, poseStack);
			return;
		}
		poseStack.pushPose();
		poseStack.translate(0, -offset, 0);
		original.call(mc, poseStack);
		poseStack.popPose();
	}

	@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderWater(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
	private static void stellar$clearWater(net.minecraft.client.Minecraft mc, PoseStack poseStack, Operation<Void> original) {
		if (!Modules.CLEAR_WATER.hidesTint()) original.call(mc, poseStack);
	}
	// The totem pop animation is in GameRenderer on 1.21.2 (GameRendererMixin).
}
*///?} else {
@Mixin(ScreenEffectRenderer.class)
public abstract class ScreenEffectRendererMixin {
	/** Moves the first-person fire overlay down so it covers less of the screen. */
	// 26.1 and 1.21.5 to 1.21.11: renderScreenEffect draws it with renderFire(PoseStack, MultiBufferSource, sprite).
	//? if !=1.21.4 {
	//? if >=26.2 {
	@WrapOperation(method = "submit", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submitFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V"))
	private void stellar$lowFire(PoseStack poseStack, SubmitNodeCollector collector, TextureAtlasSprite sprite, Operation<Void> original) {
	//?} else {
	/*@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/client/renderer/texture/TextureAtlasSprite;)V"))
	private void stellar$lowFire(PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource collector, TextureAtlasSprite sprite, Operation<Void> original) {
	*///?}
	//?} else {
	/*@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderFire(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"))
	private static void stellar$lowFire(PoseStack poseStack, MultiBufferSource buffers, Operation<Void> original) {
	*///?}
		float offset = Modules.PVP_OPTIMIZER.fireOffset();
		if (offset <= 0) {
			//? if !=1.21.4 {
			original.call(poseStack, collector, sprite);
			//?} else {
			/*original.call(poseStack, buffers);
			*///?}
			return;
		}
		poseStack.pushPose();
		poseStack.translate(0, -offset, 0);
		//? if !=1.21.4 {
		original.call(poseStack, collector, sprite);
		//?} else {
		/*original.call(poseStack, buffers);
		*///?}
		poseStack.popPose();
	}

	/** Clear Water: no blue underwater tint over the screen. 26.1 and older: renderScreenEffect draws it with renderWater. */
	//? if !=1.21.4 {
	//? if >=26.2 {
	@WrapOperation(method = "submit", at = @At(value = "INVOKE",
		//? if >=26.3 {
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submitWater(Lnet/minecraft/client/renderer/state/level/PlayerRenderState$WaterOverlay;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
	private void stellar$clearWater(net.minecraft.client.renderer.state.level.PlayerRenderState.WaterOverlay overlay, PoseStack poseStack,
	//?} else {
		/*target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;submitWater(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;)V"))
	private void stellar$clearWater(net.minecraft.client.Minecraft overlay, PoseStack poseStack,
	*///?}
		SubmitNodeCollector collector, Operation<Void> original) {
		if (!Modules.CLEAR_WATER.hidesTint()) original.call(overlay, poseStack, collector);
	}
	//?} else {
	/*@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderWater(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"))
	private void stellar$clearWater(net.minecraft.client.Minecraft minecraft, PoseStack poseStack,
		net.minecraft.client.renderer.MultiBufferSource buffers, Operation<Void> original) {
		if (!Modules.CLEAR_WATER.hidesTint()) original.call(minecraft, poseStack, buffers);
	}
	*///?}

	/** Shrinks or hides the totem pop animation. */
	@WrapOperation(method = "renderItemActivationAnimation", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
	private void stellar$totemSize(net.minecraft.client.renderer.item.ItemStackRenderState item, PoseStack poseStack, SubmitNodeCollector collector,
		int light, int overlay, int outline, Operation<Void> original) {
		float s = Modules.PVP_OPTIMIZER.totemScale();
		if (s <= 0) return;
		if (s < 0.999f) poseStack.scale(s, s, s);
		original.call(item, poseStack, collector, light, overlay, outline);
	//?} else {
	/*@WrapOperation(method = "renderScreenEffect", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/renderer/ScreenEffectRenderer;renderWater(Lnet/minecraft/client/Minecraft;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"))
	private static void stellar$clearWater(Minecraft mc, PoseStack poseStack, MultiBufferSource buffers, Operation<Void> original) {
		if (!Modules.CLEAR_WATER.hidesTint()) original.call(mc, poseStack, buffers);
	*///?}
	}
}
//?}
//?}
