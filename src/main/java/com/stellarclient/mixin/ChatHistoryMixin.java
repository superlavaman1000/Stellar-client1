package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.stellarclient.chat.StellarChat;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Stellar Chat's "Chat history length": how many messages and lines chat keeps (Minecraft: 100 of each). */
@Mixin(ChatComponent.class)
public abstract class ChatHistoryMixin {
	@ModifyExpressionValue(method = {"addMessageToQueue", "addMessageToDisplayQueue"}, at = @At(value = "CONSTANT", args = "intValue=100"))
	private int stellar$historyLength(int vanilla) {
		return Math.max(vanilla, StellarChat.historyLength());
	}
}
