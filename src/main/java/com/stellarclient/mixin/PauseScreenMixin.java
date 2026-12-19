package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Smart Disconnect on Minecraft's own Esc menu (when the Stellar pause menu is off): Disconnect asks first.
 * Targets the Disconnect button's press handler; if a future version renames it, the menu simply doesn't ask.
 */
@Mixin(PauseScreen.class)
public abstract class PauseScreenMixin {
	//? if =1.21.4 {
	/*@org.spongepowered.asm.mixin.Shadow
	private void onDisconnect() {
	}
	*///?}
	//? if <1.21.2 {
	/*// 1.21: after the disconnect button's draft-report check, so the confirm only has to leave the world.
	@Inject(method = "onDisconnect", at = @At("HEAD"), cancellable = true)
	private void stellar$askFirst(CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (!Modules.SMART_DISCONNECT.shouldAsk(mc)) return;
		ci.cancel();
		PauseScreen self = (PauseScreen) (Object) this;
		Modules.SMART_DISCONNECT.confirmVanilla(mc, self, () -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE));
	}
	*///?}

	// Before 26.1 (1.21.11, 1.21.2) lambdas keep their intermediary names: method_19836 is the Disconnect button.
	//? if >=26.4 {
	/*@Inject(method = "lambda$createPauseMenu$9", at = @At("HEAD"), cancellable = true, require = 0)
	*///?} else if >=26.3 {
	@Inject(method = "lambda$createPauseMenu$10", at = @At("HEAD"), cancellable = true, require = 0)
	//?} else if >=26.2 {
	/*@Inject(method = "lambda$createPauseMenu$11", at = @At("HEAD"), cancellable = true, require = 0)
	*///?} else if =26.1 {
	/*// 26.1 is unobfuscated: the Disconnect lambda keeps its compiled name.
	@Inject(method = "lambda$createPauseMenu$6", at = @At("HEAD"), cancellable = true, require = 0)
	*///?} else if >=1.21.2 {
	/*@Inject(method = "method_19836", at = @At("HEAD"), cancellable = true, require = 0)
	*///?}
	private void stellar$askFirst(Button button, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (!Modules.SMART_DISCONNECT.shouldAsk(mc)) return;
		ci.cancel();
		PauseScreen self = (PauseScreen) (Object) this;
		//? if !=1.21.4 {
		Modules.SMART_DISCONNECT.confirmVanilla(mc, self, () -> mc.getReportingContext().draftReportHandled(mc, self,
			() -> mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE), true));
		//?} else {
		/*Modules.SMART_DISCONNECT.confirmVanilla(mc, self, () -> mc.getReportingContext().draftReportHandled(mc, self, this::onDisconnect, true));
		*///?}
	}
}
