package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Streamer Mode: replaces player names in the tab list. Stellar badges go in front of names. */
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component stellar$streamerNames(Component name, PlayerInfo info) {
		Component shown = Modules.STREAMER.rewrites() ? Modules.STREAMER.clean(name) : name;
		if (!Modules.BADGES.tab.get()) return shown;
		Component decorated = com.stellarclient.badges.Badges.decorate(shown, info.getProfile().id(), info.getProfile().name());
		// Servers with made-up tab entries: look for a Stellar player's name in the text instead.
		return decorated != shown ? decorated : com.stellarclient.badges.Badges.decorateByText(shown);
	}
}
