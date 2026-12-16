package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Auto Reconnect: puts the Reconnect row (and its countdown) above the disconnected screen's Back button. */
@Mixin(DisconnectedScreen.class)
public abstract class DisconnectedScreenMixin {
	@Shadow
	@Final
	private Screen parent;

	@Shadow
	@Final
	private LinearLayout layout;

	// The third addChild in init() is the Back to server list / title button (after the title and the reason).
	@Inject(method = "init", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/layouts/LinearLayout;addChild(Lnet/minecraft/client/gui/layouts/LayoutElement;)Lnet/minecraft/client/gui/layouts/LayoutElement;",
		ordinal = 2))
	private void stellar$reconnect(CallbackInfo ci) {
		LayoutElement row = Modules.AUTO_RECONNECT.buttons((DisconnectedScreen) (Object) this, parent);
		if (row != null) layout.addChild(row);
	}
}
