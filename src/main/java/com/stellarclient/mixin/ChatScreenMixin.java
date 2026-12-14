package com.stellarclient.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.chat.ChatSearchScreen;
import com.stellarclient.gui.Ui;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Ctrl+F in chat opens Stellar's chat search. */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void stellar$search(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (Modules.CHAT.enabled && event.key() == InputConstants.KEY_F && Ui.ctrl(event)) {
			Minecraft.getInstance().gui.setScreen(new ChatSearchScreen(null));
			cir.setReturnValue(true);
		}
	}
}
