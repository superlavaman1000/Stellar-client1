package com.stellarclient.mixin;

// 1.21 to 1.21.3 draw every shield here; newer versions have ShieldSpecialRenderer (see ShieldSpecialRendererMixin).
//? if <=1.21.2 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.stellarclient.cosmetics.shield.ShieldSkins;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.ShieldColorsModule;
import net.minecraft.client.model.ShieldModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Shield Colors and shield skins: tints the handle, plate and banner patterns, or draws the skinned shield instead.
@Mixin(BlockEntityWithoutLevelRenderer.class)
public abstract class LegacyShieldMixin {
	@Shadow
	private ShieldModel shieldModel;

	@Unique
	private ItemDisplayContext stellar$before;

	@Inject(method = "renderByItem", at = @At("HEAD"), cancellable = true)
	private void stellar$shield(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay,
		CallbackInfo ci) {
		if (!stack.is(Items.SHIELD)) return;
		stellar$before = ShieldSkins.display(context);
		ShieldColorsModule.patternTint(Modules.SHIELD_COLORS.tint());
		if (ShieldSkins.submit(shieldModel, stack.getComponents(), poseStack, SubmitNodeCollector.of(buffers), light, overlay, stack.hasFoil(), 0)) {
			stellar$done();
			ci.cancel();
		}
	}

	@Inject(method = "renderByItem", at = @At("RETURN"))
	private void stellar$shieldDone(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay,
		CallbackInfo ci) {
		if (stack.is(Items.SHIELD)) stellar$done();
	}

	@Unique
	private void stellar$done() {
		ShieldSkins.display(stellar$before == null ? ItemDisplayContext.NONE : stellar$before);
		ShieldColorsModule.patternTint(-1);
	}

	// The shield is the only thing drawn here part by part.
	@WrapOperation(method = "renderByItem", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/model/geom/ModelPart;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;II)V"))
	private void stellar$tint(ModelPart part, PoseStack poseStack, VertexConsumer consumer, int light, int overlay, Operation<Void> original) {
		int tint = Modules.SHIELD_COLORS.tint();
		if (tint == -1) original.call(part, poseStack, consumer, light, overlay);
		else part.render(poseStack, consumer, light, overlay, tint);
	}
}
*///?}
