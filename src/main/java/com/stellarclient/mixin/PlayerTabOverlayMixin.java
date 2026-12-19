package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import com.stellarclient.serverhud.ServerHud;
import com.stellarclient.serverhud.TabListModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^*
 * Streamer Mode: replaces player names in the tab list. Stellar badges go in front of names, Tier Tagger tiers by them.
 * Server HUD > Tab List: ping in milliseconds, heads on or off, and the list's size.
 ^/
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component stellar$streamerNames(Component name, PlayerInfo info) {
		Component shown = Modules.STREAMER.rewrites() ? Modules.STREAMER.clean(name) : name;
		shown = Modules.TIER_TAGGER.decorateTab(shown, info.getProfile().id()); // after Streamer Mode: the tag never holds a name
		if (!Modules.BADGES.tab.get()) return shown;
		Component decorated = com.stellarclient.badges.Badges.decorate(shown, info.getProfile().id(), info.getProfile().name());
		// Servers with made-up tab entries: look for a Stellar player's name in the text instead.
		return decorated != shown ? decorated : com.stellarclient.badges.Badges.decorateByText(shown);
	}

	/^* The list is drawn scaled (ServerHud), so lay it out for the narrower or wider screen it gets. ^/
	//? if >=26.4 {
	/^@ModifyVariable(method = "extractContents", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	^///?}
	//? if =1.21.2
	/^@ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 0)^/
	//? if !=1.21.2 <26.4
	@ModifyVariable(method = "extractRenderState", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private int stellar$scaledWidth(int width) {
		float s = ServerHud.TAB_LIST.scaleFactor();
		return s == 1f ? width : Math.round(width / s);
	}

	/^* Heads show only on online-mode servers; Tab List can switch them off. ^/
	//? if >=26.4 {
	/^@ModifyExpressionValue(method = "extractContents", at = @At(value = "INVOKE",
	^///?}
	//? if =1.21.2 {
	/^// 1.21.2 shows heads on encrypted connections (and always in singleplayer, before this check).
	@ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isEncrypted()Z"))
	^///?}
	//? if !=1.21.2 <26.4
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE",
	//? if !=1.21.2
		target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;onlineMode()Z"))
	private boolean stellar$heads(boolean online) {
		return ServerHud.TAB_LIST.showHeads(online);
	}

	/^* Each column keeps 13 px for the ping bars and a gap; a number in ms needs a little more. ^/
	//? if >=26.4 {
	/^@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 13))
	^///?}
	//? if =1.21.2
	/^@ModifyConstant(method = "render", constant = @Constant(intValue = 13))^/
	//? if !=1.21.2 <26.4
	@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = 13))
	private int stellar$pingColumn(int bars) {
		return ServerHud.TAB_LIST.numbers() ? Math.max(bars, ServerHud.TAB_LIST.pingColumn(Minecraft.getInstance())) : bars;
	}

	//? if =1.21.2
	/^@Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)^/
	//? if !=1.21.2
	@Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
	private void stellar$numericPing(GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
		if (!ServerHud.TAB_LIST.numbers()) return;
		Minecraft mc = Minecraft.getInstance();
		int latency = info.getLatency();
		String text = TabListModule.pingText(latency);
		g.text(mc.font, text, x + width - 1 - mc.font.width(text), y, TabListModule.pingColor(latency), true);
		ci.cancel();
	}
}
*///?} else {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import com.stellarclient.serverhud.ServerHud;
import com.stellarclient.serverhud.TabListModule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Streamer Mode: replaces player names in the tab list. Stellar badges go in front of names, Tier Tagger tiers by them.
 * Server HUD > Tab List: ping in milliseconds, heads on or off, and the list's size.
 */
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component stellar$streamerNames(Component name, PlayerInfo info) {
		Component shown = Modules.STREAMER.rewrites() ? Modules.STREAMER.clean(name) : name;
		shown = Modules.TIER_TAGGER.decorateTab(shown, info.getProfile().id()); // after Streamer Mode: the tag never holds a name
		if (!Modules.BADGES.tab.get()) return shown;
		Component decorated = com.stellarclient.badges.Badges.decorate(shown, info.getProfile().id(), info.getProfile().name());
		// Servers with made-up tab entries: look for a Stellar player's name in the text instead.
		return decorated != shown ? decorated : com.stellarclient.badges.Badges.decorateByText(shown);
	}

	/** The list is drawn scaled (ServerHud), so lay it out for the narrower or wider screen it gets. */
	//? if !=1.21.4 {
	//? if >=26.4 {
	/*@ModifyVariable(method = "extractContents", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	*///?} elif <=1.21.2 {
	/*@ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	*///?} else
	@ModifyVariable(method = "extractRenderState", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	//?} else {
	/*@ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	*///?}
	private int stellar$scaledWidth(int width) {
		float s = ServerHud.TAB_LIST.scaleFactor();
		return s == 1f ? width : Math.round(width / s);
	}

	/** Heads show only on online-mode servers; Tab List can switch them off. */
	//? if !=1.21.4 {
	//? if >=26.4 {
	/*@ModifyExpressionValue(method = "extractContents", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;onlineMode()Z"))
	*///?} else if >=26.2 {
	@ModifyExpressionValue(method = "extractRenderState", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;onlineMode()Z"))
	//?} else if >=1.21.4 {
	/*// Before 26.2 the test was isLocalServer() || connection.isEncrypted(): both pass through here.
	@ModifyExpressionValue(method = "extractRenderState", at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;isLocalServer()Z"),
		@At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isEncrypted()Z")})
	*///?} else {
	/*// 1.21.2 shows heads on encrypted connections (and always in singleplayer, before this check).
	@ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/Connection;isEncrypted()Z"))
	*///?}
	//?} else {
	/*@ModifyVariable(method = "render", at = @At("STORE"), ordinal = 0)
	*///?}
	private boolean stellar$heads(boolean online) {
		return ServerHud.TAB_LIST.showHeads(online);
	}

	/** Each column keeps 13 px for the ping bars and a gap; a number in ms needs a little more. */
	//? if !=1.21.4 {
	//? if >=26.4 {
	/*@ModifyConstant(method = "extractContents", constant = @Constant(intValue = 13))
	*///?} elif <=1.21.2 {
	/*@ModifyConstant(method = "render", constant = @Constant(intValue = 13))
	*///?} else
	@ModifyConstant(method = "extractRenderState", constant = @Constant(intValue = 13))
	//?} else {
	/*@ModifyConstant(method = "render", constant = @Constant(intValue = 13))
	*///?}
	private int stellar$pingColumn(int bars) {
		return ServerHud.TAB_LIST.numbers() ? Math.max(bars, ServerHud.TAB_LIST.pingColumn(Minecraft.getInstance())) : bars;
	}

	//? if <1.21.2 {
	/*@Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)
	private void stellar$numericPing(net.minecraft.client.gui.GuiGraphics raw, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
	*///?} else {
	//? if !=1.21.4 {
	//? if =1.21.2
	/*@Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)*/
	//? if !=1.21.2
	@Inject(method = "extractPingIcon", at = @At("HEAD"), cancellable = true)
	//?} else {
	/*@Inject(method = "renderPingIcon", at = @At("HEAD"), cancellable = true)
	*///?}
	private void stellar$numericPing(GuiGraphicsExtractor g, int width, int x, int y, PlayerInfo info, CallbackInfo ci) {
	//?}
		if (!ServerHud.TAB_LIST.numbers()) return;
		Minecraft mc = Minecraft.getInstance();
		int latency = info.getLatency();
		String text = TabListModule.pingText(latency);
		g.text(mc.font, text, x + width - 1 - mc.font.width(text), y, TabListModule.pingColor(latency), true);
		ci.cancel();
	}
}
//?}
