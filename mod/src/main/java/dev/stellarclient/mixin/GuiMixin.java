package dev.stellarclient.mixin;

import dev.stellarclient.StellarClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hides vanilla's top-right effect icons while the Stellar effects widget is shown, so they don't stack. */
@Mixin(Gui.class)
public class GuiMixin {
	@Inject(method = "renderEffects", at = @At("HEAD"), cancellable = true)
	private void stellar$replaceEffects(GuiGraphics g, DeltaTracker delta, CallbackInfo ci) {
		if (StellarClient.replacesVanillaEffects()) {
			ci.cancel();
		}
	}
}
