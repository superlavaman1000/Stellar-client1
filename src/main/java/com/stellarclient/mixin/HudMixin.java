package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.stellarclient.module.Modules;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Hud.class)
public abstract class HudMixin {
	/** Skips the carved-pumpkin blur when Clear Overlays asks for it. */
	@WrapWithCondition(method = "extractCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Hud;extractTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V"))
	private boolean stellar$pumpkin(Hud hud, GuiGraphicsExtractor graphics, Identifier texture, float alpha) {
		return !(Modules.OVERLAYS.enabled && Modules.OVERLAYS.hidePumpkin.get() && texture.getPath().contains("pumpkin"));
	}

	/** Saturation and held-food preview over the hunger bar. */
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractFood", at = @At("TAIL"))
	private void stellar$hunger(GuiGraphicsExtractor graphics, net.minecraft.world.entity.player.Player player, int yLineBase, int xRight,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		Modules.HUNGER_OVERLAY.draw(graphics, player, yLineBase, xRight);
	}
}
