package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Streamer Mode: replaces player names in the tab list. */
@Mixin(PlayerTabOverlay.class)
public class PlayerTabOverlayMixin {
	@ModifyReturnValue(method = "getNameForDisplay", at = @At("RETURN"))
	private Component stellar$streamerNames(Component name) {
		return Modules.STREAMER.rewrites() ? Modules.STREAMER.clean(name) : name;
	}
}
