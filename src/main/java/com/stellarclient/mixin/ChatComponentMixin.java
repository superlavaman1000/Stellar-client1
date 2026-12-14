package com.stellarclient.mixin;

import com.stellarclient.chat.StellarChat;
import com.stellarclient.module.Modules;
import java.util.List;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Stellar Chat: every message passes through here to get timestamps, stacking and the rest. */
@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@Shadow
	@Final
	private List<GuiMessage> allMessages;

	@Unique
	private static boolean stellar$adding;

	@Shadow
	protected abstract void refreshTrimmedMessages();

	@Shadow
	protected abstract void addMessage(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag);

	@Inject(method = "addMessage", at = @At("HEAD"), cancellable = true)
	private void stellar$chat(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
		if (stellar$adding) return;
		if (StellarChat.hide(contents)) {
			ci.cancel();
			return;
		}
		Component studio = com.stellarclient.studio.StudioCommands.decorate(contents);
		if (!Modules.CHAT.enabled) {
			if (studio == contents) return;
			stellar$adding = true;
			try {
				addMessage(studio, signature, source, tag);
			} finally {
				stellar$adding = false;
			}
			ci.cancel();
			return;
		}
		contents = studio;
		int repeat = StellarChat.repeatCount(contents);
		if (repeat > 1 && !allMessages.isEmpty()) {
			// Replace the previous copy with one that counts the repeats.
			allMessages.removeFirst();
			refreshTrimmedMessages();
		}
		Component shown = StellarChat.decorate(contents, repeat);
		if (repeat > 1 && !StellarChat.HISTORY.isEmpty()) StellarChat.HISTORY.removeFirst();
		StellarChat.remember(shown);
		stellar$adding = true;
		try {
			addMessage(shown, signature, source, tag);
		} finally {
			stellar$adding = false;
		}
		ci.cancel();
	}
}
