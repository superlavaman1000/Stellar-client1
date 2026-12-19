package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.stellarclient.module.Modules;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if =1.21.2 {
/*@Mixin(net.minecraft.client.gui.Gui.class)
public abstract class HudMixin {
	@WrapWithCondition(method = "renderCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Gui;renderTextureOverlay(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/ResourceLocation;F)V"))
	private boolean stellar$pumpkin(net.minecraft.client.gui.Gui hud, GuiGraphicsExtractor graphics, Identifier texture, float alpha) {
		return !(Modules.OVERLAYS.enabled && Modules.OVERLAYS.hidePumpkin.get() && texture.getPath().contains("pumpkin"));
	}

	@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIII)V"))
	private boolean stellar$crosshairSprites(GuiGraphicsExtractor graphics, java.util.function.Function<Identifier, net.minecraft.client.renderer.rendertype.RenderType> pipeline, Identifier sprite, int x, int y, int w, int h) {
		if (sprite.getPath().contains("attack_indicator")) return !Modules.CROSSHAIR_INDICATORS.drawsCharge();
		return !Modules.CROSSHAIR_INDICATORS.hidesCrosshair(net.minecraft.client.Minecraft.getInstance());
	}

	@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V"))
	private boolean stellar$crosshairProgress(GuiGraphicsExtractor graphics, java.util.function.Function<Identifier, net.minecraft.client.renderer.rendertype.RenderType> pipeline, Identifier sprite, int sw, int sh, int tx, int ty, int x, int y, int w, int h) {
		return !Modules.CROSSHAIR_INDICATORS.drawsCharge();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderFood", at = @At("TAIL"))
	private void stellar$hunger(GuiGraphicsExtractor graphics, net.minecraft.world.entity.player.Player player, int yLineBase, int xRight,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		Modules.HUNGER_OVERLAY.draw(graphics, player, yLineBase, xRight);
	}
}
*///?} else {
@Mixin(Hud.class)
public abstract class HudMixin {
	/** Skips the carved-pumpkin blur when Clear Overlays asks for it. */
	//? if >=26.2 {
	@WrapWithCondition(method = "extractCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Hud;extractTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V"))
	private boolean stellar$pumpkin(Hud hud, GuiGraphicsExtractor graphics, Identifier texture, float alpha) {
	//?} else {
	/*@WrapWithCondition(method = "renderCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Gui;renderTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V"))
	private boolean stellar$pumpkin(net.minecraft.client.gui.Gui hud, GuiGraphicsExtractor graphics, Identifier texture, float alpha) {
	*///?}
		return !(Modules.OVERLAYS.enabled && Modules.OVERLAYS.hidePumpkin.get() && texture.getPath().contains("pumpkin"));
	}

	/** Crosshair Indicators: no vanilla crosshair while it's a square, no vanilla attack indicator while Stellar draws it. */
	//? if >=26.1 {
	@WrapWithCondition(method = "extractCrosshair", at = @At(value = "INVOKE",
	//?} else
	/*@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",*/
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private boolean stellar$crosshairSprites(GuiGraphicsExtractor graphics, com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
		if (sprite.getPath().contains("attack_indicator")) return !Modules.CROSSHAIR_INDICATORS.drawsCharge();
		return !Modules.CROSSHAIR_INDICATORS.hidesCrosshair(net.minecraft.client.Minecraft.getInstance());
	}

	//? if >=26.1 {
	@WrapWithCondition(method = "extractCrosshair", at = @At(value = "INVOKE",
	//?} else
	/*@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",*/
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIII)V"))
	private boolean stellar$crosshairProgress(GuiGraphicsExtractor graphics, com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline, Identifier sprite, int sw, int sh, int tx, int ty, int x, int y, int w, int h) {
		return !Modules.CROSSHAIR_INDICATORS.drawsCharge();
	}

	/** Saturation and held-food preview over the hunger bar. */
	//? if >=26.1 {
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractFood", at = @At("TAIL"))
	//?} else
	/*@org.spongepowered.asm.mixin.injection.Inject(method = "renderFood", at = @At("TAIL"))*/
	private void stellar$hunger(GuiGraphicsExtractor graphics, net.minecraft.world.entity.player.Player player, int yLineBase, int xRight,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		Modules.HUNGER_OVERLAY.draw(graphics, player, yLineBase, xRight);
	}
}
//?}
