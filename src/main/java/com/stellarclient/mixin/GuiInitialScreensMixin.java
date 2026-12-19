//? if >=1.21.5 || =1.21.2 {
package com.stellarclient.mixin;

import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Starting the game always lands on the Stellar title screen: Minecraft's first-run accessibility screen is
 * skipped (its options stay under Options > Accessibility, and Ctrl+B still toggles the narrator). Ban notices
 * and forced name changes still show, since those matter.
 */
//? if =1.21.2
/*@Mixin(net.minecraft.client.Minecraft.class)*/
//? if !=1.21.2
@Mixin(Gui.class)
public abstract class GuiInitialScreensMixin {
	@Redirect(method = "addInitialScreens", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;onboardAccessibility:Z"))
	private boolean stellar$skipOnboarding(Options options) {
		return false;
	}
}
//?} else {
/*package com.stellarclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// 1.21.4: Minecraft.addInitialScreens (on Gui in 26.x). Skips the first-run accessibility screen.
@Mixin(Minecraft.class)
public abstract class GuiInitialScreensMixin {
	@Redirect(method = "addInitialScreens", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;onboardAccessibility:Z"))
	private boolean stellar$skipOnboarding(Options options) {
		return false;
	}
}
*///?}
