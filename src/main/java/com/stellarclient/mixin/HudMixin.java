package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.stellarclient.module.Modules;
//? if !=1.21.4 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//? if >=1.21.2 && !=1.21.6
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
//?} else {
/*import java.util.function.Function;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
*///?}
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
//? if !=1.21.4 {
//? if <1.21.2 || =1.21.6 {
/*@Mixin(net.minecraft.client.gui.Gui.class)
*///?} else
@Mixin(Hud.class)
//?} else {
/*@Mixin(Gui.class)
*///?}
public abstract class HudMixin {
	//? if <1.21.2 {
	/*// Minecraft 1.21 has one Gui class with private render methods per layer: the 26.3 Fabric HUD element hooks
	// (compat.mc121.hud.HudElementRegistry) run around them here, and the same tweaks as below target 1.21's names.
	@org.spongepowered.asm.mixin.Shadow
	protected abstract void renderCrosshair(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d);

	@org.spongepowered.asm.mixin.Shadow
	protected abstract void renderEffects(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d);

	@org.spongepowered.asm.mixin.Shadow
	protected abstract void renderScoreboardSidebar(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d);

	@org.spongepowered.asm.mixin.Shadow
	protected abstract void renderTitle(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d);

	@org.spongepowered.asm.mixin.Shadow
	protected abstract void renderChat(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d);

	@org.spongepowered.asm.mixin.Shadow
	protected abstract void renderTabList(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d);

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void stellar$layerCrosshair(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (com.stellarclient.compat.mc121.hud.HudElementRegistry.layer(com.stellarclient.compat.mc121.hud.VanillaHudElements.CROSSHAIR, g, d, () -> renderCrosshair(g, d))) ci.cancel();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void stellar$layerEffects(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (com.stellarclient.compat.mc121.hud.HudElementRegistry.layer(com.stellarclient.compat.mc121.hud.VanillaHudElements.MOB_EFFECTS, g, d, () -> renderEffects(g, d))) ci.cancel();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void stellar$layerScoreboard(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (com.stellarclient.compat.mc121.hud.HudElementRegistry.layer(com.stellarclient.compat.mc121.hud.VanillaHudElements.SCOREBOARD, g, d, () -> renderScoreboardSidebar(g, d))) ci.cancel();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderTitle", at = @At("HEAD"), cancellable = true)
	private void stellar$layerTitle(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (com.stellarclient.compat.mc121.hud.HudElementRegistry.layer(com.stellarclient.compat.mc121.hud.VanillaHudElements.TITLE_AND_SUBTITLE, g, d, () -> renderTitle(g, d))) ci.cancel();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderChat", at = @At("HEAD"), cancellable = true)
	private void stellar$layerChat(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (com.stellarclient.compat.mc121.hud.HudElementRegistry.layer(com.stellarclient.compat.mc121.hud.VanillaHudElements.CHAT, g, d, () -> renderChat(g, d))) ci.cancel();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderTabList", at = @At("HEAD"), cancellable = true)
	private void stellar$layerTabList(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (com.stellarclient.compat.mc121.hud.HudElementRegistry.layer(com.stellarclient.compat.mc121.hud.VanillaHudElements.PLAYER_LIST, g, d, () -> renderTabList(g, d))) ci.cancel();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "render", at = @At("HEAD"))
	private void stellar$hudFirst(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (!net.minecraft.client.Minecraft.getInstance().options.hideGui) com.stellarclient.compat.mc121.hud.HudElementRegistry.first(g, d);
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "render", at = @At("TAIL"))
	private void stellar$hudLast(net.minecraft.client.gui.GuiGraphics g, net.minecraft.client.DeltaTracker d, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		if (!net.minecraft.client.Minecraft.getInstance().options.hideGui) com.stellarclient.compat.mc121.hud.HudElementRegistry.last(g, d);
	}

	@WrapWithCondition(method = "renderCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Gui;renderTextureOverlay(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/ResourceLocation;F)V"))
	private boolean stellar$pumpkin(net.minecraft.client.gui.Gui gui, net.minecraft.client.gui.GuiGraphics graphics, net.minecraft.resources.ResourceLocation texture, float alpha) {
		return !(Modules.OVERLAYS.enabled && Modules.OVERLAYS.hidePumpkin.get() && texture.getPath().contains("pumpkin"));
	}

	@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIII)V"))
	private boolean stellar$crosshairSprites(net.minecraft.client.gui.GuiGraphics graphics, net.minecraft.resources.ResourceLocation sprite, int x, int y, int w, int h) {
		if (sprite.getPath().contains("attack_indicator")) return !Modules.CROSSHAIR_INDICATORS.drawsCharge();
		return !Modules.CROSSHAIR_INDICATORS.hidesCrosshair(net.minecraft.client.Minecraft.getInstance());
	}

	@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V"))
	private boolean stellar$crosshairProgress(net.minecraft.client.gui.GuiGraphics graphics, net.minecraft.resources.ResourceLocation sprite, int sw, int sh, int tx, int ty, int x, int y, int w, int h) {
		return !Modules.CROSSHAIR_INDICATORS.drawsCharge();
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "renderFood", at = @At("TAIL"))
	private void stellar$hunger(net.minecraft.client.gui.GuiGraphics graphics, net.minecraft.world.entity.player.Player player, int yLineBase, int xRight,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		Modules.HUNGER_OVERLAY.draw(GuiGraphicsExtractor.of(graphics), player, yLineBase, xRight);
	}
	*///?}

	//? if >=1.21.2 {
	//? if !=1.21.4 {
	/** Skips the carved-pumpkin blur when Clear Overlays asks for it. */
	//? if >=26.2 {
	@WrapWithCondition(method = "extractCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Hud;extractTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V"))
	private boolean stellar$pumpkin(Hud hud, GuiGraphicsExtractor graphics, Identifier texture, float alpha) {
	//?} else if =26.1 {
	/*@WrapWithCondition(method = "extractCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Gui;extractTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V"))
	private boolean stellar$pumpkin(net.minecraft.client.gui.Gui hud, GuiGraphicsExtractor graphics, Identifier texture, float alpha) {
	*///?} else {
	/*@WrapWithCondition(method = "renderCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Gui;renderTextureOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/resources/Identifier;F)V"))
	private boolean stellar$pumpkin(net.minecraft.client.gui.Gui hud, GuiGraphicsExtractor graphics, Identifier texture, float alpha) {
	*///?}
	//?} else {
	/*@WrapWithCondition(method = "renderCameraOverlays", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/Gui;renderTextureOverlay(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/resources/ResourceLocation;F)V"))
	private boolean stellar$pumpkin(Gui gui, GuiGraphics graphics, ResourceLocation texture, float alpha) {
	*///?}
		return !(Modules.OVERLAYS.enabled && Modules.OVERLAYS.hidePumpkin.get() && texture.getPath().contains("pumpkin"));
	}

	/** Crosshair Indicators: no vanilla crosshair while it's a square, no vanilla attack indicator while Stellar draws it. */
	//? if !=1.21.4 {
	//? if >=26.1 {
	@WrapWithCondition(method = "extractCrosshair", at = @At(value = "INVOKE",
	//?} else
	/*@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",*/
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
	private boolean stellar$crosshairSprites(GuiGraphicsExtractor graphics, com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h) {
	//?} else {
	/*@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIII)V"))
	private boolean stellar$crosshairSprites(GuiGraphics graphics, Function<ResourceLocation, RenderType> type, ResourceLocation sprite, int x, int y, int w, int h) {
	*///?}
		if (sprite.getPath().contains("attack_indicator")) return !Modules.CROSSHAIR_INDICATORS.drawsCharge();
		return !Modules.CROSSHAIR_INDICATORS.hidesCrosshair(net.minecraft.client.Minecraft.getInstance());
	}

	//? if !=1.21.4 {
	//? if >=26.1 {
	@WrapWithCondition(method = "extractCrosshair", at = @At(value = "INVOKE",
	//?} else
	/*@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",*/
		target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIIIIII)V"))
	private boolean stellar$crosshairProgress(GuiGraphicsExtractor graphics, com.mojang.renderpearl.api.pipeline.RenderPipeline pipeline, Identifier sprite, int sw, int sh, int tx, int ty, int x, int y, int w, int h) {
	//?} else {
	/*@WrapWithCondition(method = "renderCrosshair", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;blitSprite(Ljava/util/function/Function;Lnet/minecraft/resources/ResourceLocation;IIIIIIII)V"))
	private boolean stellar$crosshairProgress(GuiGraphics graphics, Function<ResourceLocation, RenderType> type, ResourceLocation sprite, int sw, int sh, int tx, int ty, int x, int y, int w, int h) {
	*///?}
		return !Modules.CROSSHAIR_INDICATORS.drawsCharge();
	}

	/** Saturation and held-food preview over the hunger bar. */
	//? if !=1.21.4 {
	//? if >=26.1 {
	@org.spongepowered.asm.mixin.injection.Inject(method = "extractFood", at = @At("TAIL"))
	//?} else
	/*@org.spongepowered.asm.mixin.injection.Inject(method = "renderFood", at = @At("TAIL"))*/
	private void stellar$hunger(GuiGraphicsExtractor graphics, net.minecraft.world.entity.player.Player player, int yLineBase, int xRight,
	//?} else {
	/*@org.spongepowered.asm.mixin.injection.Inject(method = "renderFood", at = @At("TAIL"))
	private void stellar$hunger(GuiGraphics graphics, net.minecraft.world.entity.player.Player player, int yLineBase, int xRight,
	*///?}
		org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		Modules.HUNGER_OVERLAY.draw(graphics, player, yLineBase, xRight);
	}
	//?}
}
//?}
