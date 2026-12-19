package com.stellarclient.mixin.compat;

import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
//? if =1.21.2 {
/*import com.stellarclient.compat.*; // (a wildcard: the 26.4 build texts turn the single import back into Fabric's)
import com.stellarclient.compat.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/**
 * Empty on every family but 1.21.2: there Fabric has no HudElementRegistry, so Gui's own render methods run
 * Stellar's stand-in (com.stellarclient.compat.HudElementRegistry) for the vanilla HUD elements Stellar hooks.
 */
@Mixin(Gui.class)
public abstract class HudCompatMixin {
	//? if =1.21.2 {
	/*@Shadow
	private void renderCrosshair(GuiGraphicsExtractor g, DeltaTracker d) {
		throw new AssertionError();
	}

	@Shadow
	protected void renderEffects(GuiGraphicsExtractor g, DeltaTracker d) {
		throw new AssertionError();
	}

	@Shadow
	private void renderScoreboardSidebar(GuiGraphicsExtractor g, DeltaTracker d) {
		throw new AssertionError();
	}

	@Shadow
	private void renderTitle(GuiGraphicsExtractor g, DeltaTracker d) {
		throw new AssertionError();
	}

	@Shadow
	private void renderChat(GuiGraphicsExtractor g, DeltaTracker d) {
		throw new AssertionError();
	}

	@Shadow
	private void renderTabList(GuiGraphicsExtractor g, DeltaTracker d) {
		throw new AssertionError();
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void stellar$first(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
		HudElementRegistry.first(g, d);
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void stellar$last(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
		HudElementRegistry.last(g, d);
	}

	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void stellar$crosshair(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
		if (!HudElementRegistry.vanillaCall && HudElementRegistry.element(VanillaHudElements.CROSSHAIR, g, d, this::renderCrosshair)) ci.cancel();
	}

	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void stellar$effects(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
		if (!HudElementRegistry.vanillaCall && HudElementRegistry.element(VanillaHudElements.MOB_EFFECTS, g, d, this::renderEffects)) ci.cancel();
	}

	@Inject(method = "renderScoreboardSidebar", at = @At("HEAD"), cancellable = true)
	private void stellar$scoreboard(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
		if (!HudElementRegistry.vanillaCall && HudElementRegistry.element(VanillaHudElements.SCOREBOARD, g, d, this::renderScoreboardSidebar)) ci.cancel();
	}

	@Inject(method = "renderTitle", at = @At("HEAD"), cancellable = true)
	private void stellar$title(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
		if (!HudElementRegistry.vanillaCall && HudElementRegistry.element(VanillaHudElements.TITLE_AND_SUBTITLE, g, d, this::renderTitle)) ci.cancel();
	}

	@Inject(method = "renderChat", at = @At("HEAD"), cancellable = true)
	private void stellar$chat(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
		if (!HudElementRegistry.vanillaCall && HudElementRegistry.element(VanillaHudElements.CHAT, g, d, this::renderChat)) ci.cancel();
	}

	@Inject(method = "renderTabList", at = @At("HEAD"), cancellable = true)
	private void stellar$tabList(GuiGraphicsExtractor g, DeltaTracker d, CallbackInfo ci) {
		if (!HudElementRegistry.vanillaCall && HudElementRegistry.element(VanillaHudElements.PLAYER_LIST, g, d, this::renderTabList)) ci.cancel();
	}
	*///?}
}
