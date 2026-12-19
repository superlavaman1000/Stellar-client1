package com.stellarclient.mixin;

// Not on 1.21 to 1.21.2 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >1.21.2 <1.21.9 && !=1.21.4 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.cosmetics.shield.ShieldSkins;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Before 1.21.9 the item state draws straight into the buffers (render instead of submit).
@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin {
	@Shadow
	ItemDisplayContext displayContext;

	@Unique
	private ItemDisplayContext stellar$before;

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$beginItem(PoseStack poseStack, MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
		stellar$before = ShieldSkins.display(displayContext);
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void stellar$endItem(PoseStack poseStack, MultiBufferSource buffers, int light, int overlay, CallbackInfo ci) {
		ShieldSkins.display(stellar$before == null ? ItemDisplayContext.NONE : stellar$before);
	}
}
*///?} else if >1.21.2 {
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.cosmetics.shield.ShieldSkins;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shield skins: tells the shield renderer where the item it is drawing is shown (an item slot, a hand, the ground). */
@Mixin(ItemStackRenderState.class)
public abstract class ItemStackRenderStateMixin {
	@Shadow
	ItemDisplayContext displayContext;
	@Unique
	private ItemDisplayContext stellar$before;

	@Inject(method = "submit", at = @At("HEAD"))
	private void stellar$beginItem(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, int outline, CallbackInfo ci) {
		stellar$before = ShieldSkins.display(displayContext);
	}

	@Inject(method = "submit", at = @At("RETURN"))
	private void stellar$endItem(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, int outline, CallbackInfo ci) {
		ShieldSkins.display(stellar$before == null ? ItemDisplayContext.NONE : stellar$before);
	}
}
//?}
