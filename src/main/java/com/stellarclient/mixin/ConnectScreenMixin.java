package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.TransferState;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Auto Reconnect: remembers the server every connection goes to. Server Version: hands the default version to
 * ViaFabricPlus first, which then switches to the server's own choice (if it has one) while joining.
 */
@Mixin(ConnectScreen.class)
public abstract class ConnectScreenMixin {
	@Inject(method = "startConnecting", at = @At("HEAD"))
	private static void stellar$remember(Screen parent, Minecraft mc, ServerAddress address, ServerData data, boolean quickPlay,
		TransferState transfer, CallbackInfo ci) {
		Modules.AUTO_RECONNECT.remember(address, data);
		com.stellarclient.connection.ServerVersions.applyDefault();
	}
}
