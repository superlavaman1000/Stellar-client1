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
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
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

	@Shadow
	@Final
	private List<GuiMessage.Line> trimmedMessages;

	@Unique
	private static boolean stellar$adding;

	@Shadow
	protected abstract void refreshTrimmedMessages();

	//? if <=1.21.2 {
	/*@Shadow
	public abstract void addMessage(Component contents, MessageSignature signature, GuiMessageTag tag);
	*///?} else if >=26.1 {
	@Shadow
	protected abstract void addMessage(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag);
	//?} else {
	/*@Shadow
	public abstract void addMessage(Component contents, MessageSignature signature, GuiMessageTag tag);

	// Before 26.1 a message has no source: system messages carry the system tag (ChatComponent.addMessage(Component)).
	@Unique
	private static GuiMessageSource stellar$source(GuiMessageTag tag) {
		boolean system = tag != null && (tag.equals(GuiMessageTag.system()) || tag.equals(GuiMessageTag.systemSinglePlayer()));
		return system ? GuiMessageSource.SYSTEM_SERVER : GuiMessageSource.PLAYER;
	}

	@Unique
	private void addMessage(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag) {
		addMessage(contents, signature, tag);
	}
	*///?}

	/** Lets the chat tabs sit right above the lines on screen. */
	@Inject(method = {"refreshTrimmedMessages", "clearMessages"}, at = @At("TAIL"))
	private void stellar$lines(CallbackInfo ci) {
		com.stellarclient.chat.ChatTabs.lineCount = trimmedMessages.size();
	}

	//? if >=26.1 {
	@Inject(method = "addMessage", at = @At("TAIL"))
	private void stellar$count(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
	//?} else {
	/*@Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("TAIL"))
	private void stellar$count(Component contents, MessageSignature signature, GuiMessageTag tag, CallbackInfo ci) {
	*///?}
		com.stellarclient.chat.ChatTabs.lineCount = trimmedMessages.size();
	}

	/** Smooth chat: new messages slide in from below. */
	//? if =1.21.2 {
	/*@Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
	private void stellar$slide(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int ticks, int mouseX, int mouseY, boolean focused, CallbackInfo ci) {
	*///?}
	//? if <1.21.2 {
	/*@Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
	private void stellar$slide(net.minecraft.client.gui.GuiGraphics raw, int ticks, int mouseX, int mouseY, boolean focused, CallbackInfo ci) {
		net.minecraft.client.gui.GuiGraphicsExtractor graphics = net.minecraft.client.gui.GuiGraphicsExtractor.of(raw);
	*///?}
	//? if >1.21.2 <1.21.11 {
	/*@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIIZ)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V", ordinal = 0, shift = At.Shift.AFTER))
	private void stellar$slide(net.minecraft.client.gui.GuiGraphics graphics, int ticks, int mouseX, int mouseY, boolean focused, CallbackInfo ci) {
	*///?}
	//? if >=26.4 {
	/*@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
		at = @At(value = "INVOKE", target = "Lorg/joml/Matrix3x2fStack;pushMatrix()Lorg/joml/Matrix3x2fStack;", shift = At.Shift.AFTER))
	private void stellar$slide(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, int ticks,
		ChatComponent.DisplayMode mode, boolean changeCursor, CallbackInfo ci) {
	*///?}
	//? if >=1.21.11 <26.4 {
	@Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;IIILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V",
		at = @At(value = "INVOKE", target = "Lorg/joml/Matrix3x2fStack;pushMatrix()Lorg/joml/Matrix3x2fStack;", shift = At.Shift.AFTER))
	private void stellar$slide(net.minecraft.client.gui.GuiGraphicsExtractor graphics, net.minecraft.client.gui.Font font, int ticks, int mouseX, int mouseY,
		ChatComponent.DisplayMode mode, boolean changeCursor, CallbackInfo ci) {
	//?}
		float offset = StellarChat.slideOffset();
		if (offset > 0) graphics.pose().translate(0, offset * (float) net.minecraft.client.Minecraft.getInstance().options.chatScale().get().doubleValue());
	}

	/** Chat tabs: only messages of the open tab are laid out for display. */
	//? if <1.21.2 {
	/*@WrapWithCondition(method = "refreshTrimmedMessages", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/GuiMessage;)V"))
	private boolean stellar$tabFilter(ChatComponent chat, GuiMessage message) {
		return com.stellarclient.chat.ChatTabs.accepts(message);
	}
	*///?}

	//? if =1.21.2 {
	/*@WrapWithCondition(method = {"addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", "refreshTrimmedMessages"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/GuiMessage;)V"))
	private boolean stellar$tabShow(ChatComponent chat, GuiMessage message) {
	*///?} else if <1.21.2 {
	/*@WrapWithCondition(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/GuiMessage;)V"))
	private boolean stellar$tabShow(ChatComponent chat, GuiMessage message) {
	*///?} else if >=26.1 {
	@WrapOperation(method = "refreshTrimmedMessages", at = @At(value = "INVOKE", target = "Ljava/util/function/Predicate;test(Ljava/lang/Object;)Z"))
	private boolean stellar$tabFilter(java.util.function.Predicate<Object> filter, Object message, Operation<Boolean> original) {
		return original.call(filter, message) && com.stellarclient.chat.ChatTabs.accepts((GuiMessage) message);
	}

	@WrapWithCondition(method = "addMessage", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/multiplayer/chat/GuiMessage;)V"))
	private boolean stellar$tabShow(ChatComponent chat, GuiMessage message) {
	//?} else {
	/*// Before 26.1 refreshTrimmedMessages re-adds every message through addMessageToDisplayQueue, so one wrap covers both.
	@WrapWithCondition(method = {"addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", "refreshTrimmedMessages"},
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;addMessageToDisplayQueue(Lnet/minecraft/client/GuiMessage;)V"))
	private boolean stellar$tabShow(ChatComponent chat, GuiMessage message) {
	*///?}
		return com.stellarclient.chat.ChatTabs.accepts(message);
	}

	//? if =1.21.2 {
	/*@Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), cancellable = true)
	private void stellar$chat(Component contents, MessageSignature signature, GuiMessageTag tag, CallbackInfo ci) {
		GuiMessageSource source = GuiMessageSource.of(signature, tag);
	*///?} elif <1.21.2 {
	/*@Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$chat(Component contents, MessageSignature signature, GuiMessageTag tag, CallbackInfo ci) {
		GuiMessageSource source = GuiMessageSource.of(tag);
	*///?} else if >=26.1 {
	@Inject(method = "addMessage", at = @At("HEAD"), cancellable = true)
	private void stellar$chat(Component contents, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, CallbackInfo ci) {
	//?} else {
	/*@Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V", at = @At("HEAD"), cancellable = true)
	private void stellar$chat(Component contents, MessageSignature signature, GuiMessageTag tag, CallbackInfo ci) {
		GuiMessageSource source = stellar$source(tag);
	*///?}
		if (stellar$adding) return;
		if (StellarChat.hide(contents, source == GuiMessageSource.PLAYER)) {
			ci.cancel();
			return;
		}
		Component studio = com.stellarclient.studio.StudioCommands.decorate(contents);
		if (!Modules.CHAT.enabled) {
			if (studio == contents) return;
			stellar$adding = true;
			try {
				//? if <1.21.2 {
				/*addMessage(studio, signature, tag);
				*///?} else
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
		if (repeat == 1) StellarChat.lastMessageAt = System.currentTimeMillis();
		com.stellarclient.chat.ChatTabs.record(shown, com.stellarclient.chat.ChatTabs.classify(contents, source));
		if (repeat > 1 && !StellarChat.HISTORY.isEmpty()) StellarChat.HISTORY.removeFirst();
		StellarChat.remember(shown);
		stellar$adding = true;
		try {
			//? if <1.21.2 {
			/*addMessage(shown, signature, tag);
			*///?} else
			addMessage(shown, signature, source, tag);
		} finally {
			stellar$adding = false;
		}
		ci.cancel();
	}
}
