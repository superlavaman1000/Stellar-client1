package com.stellarclient.mixin;

import com.stellarclient.serverhud.ServerHud;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Server HUD > Toasts: drops the advancement, recipe and tutorial pop-ups the player turned off. In the practice
 * world advancement and recipe pop-ups never show: every kit you equip would unlock a pile of them.
 */
@Mixin(ToastManager.class)
public class ToastManagerMixin {
	@Inject(method = "addToast", at = @At("HEAD"), cancellable = true)
	private void stellar$hideToast(Toast toast, CallbackInfo ci) {
		if (ServerHud.TOASTS.hides(toast) || com.stellarclient.practice.PracticeWorld.hidesToast(toast)) ci.cancel();
	}
}
