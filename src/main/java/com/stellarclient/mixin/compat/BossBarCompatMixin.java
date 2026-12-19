package com.stellarclient.mixin.compat;

import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
//? if =1.21.2 {
/*import com.stellarclient.compat.*; // (a wildcard: the 26.4 build texts turn the single import back into Fabric's)
import com.stellarclient.compat.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

/** Empty on every family but 1.21.2: the boss bar part of HudCompatMixin (Gui draws it through this class). */
@Mixin(BossHealthOverlay.class)
public abstract class BossBarCompatMixin {
	//? if =1.21.2 {
	/*@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void stellar$bossBar(GuiGraphicsExtractor g, CallbackInfo ci) {
		BossHealthOverlay self = (BossHealthOverlay) (Object) this;
		if (!HudElementRegistry.vanillaCall && HudElementRegistry.element(VanillaHudElements.BOSS_BAR, g,
			Minecraft.getInstance().getDeltaTracker(), (gg, dd) -> self.render(gg))) ci.cancel();
	}
	*///?}
}
