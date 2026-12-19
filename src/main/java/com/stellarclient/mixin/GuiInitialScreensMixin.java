package com.stellarclient.mixin;
//? if =1.21.4 {
/*import net.minecraft.client.Minecraft;
*///?}

//? if !=1.21.5 {
import net.minecraft.client.Options;
//? if !=1.21.4 {
import net.minecraft.client.gui.Gui;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Starting the game always lands on the Stellar title screen: Minecraft's first-run accessibility screen is
 * skipped (its options stay under Options > Accessibility, and Ctrl+B still toggles the narrator). Ban notices
 * and forced name changes still show, since those matter.
 */
// The screens moved from Minecraft to Gui in 26.2.
//? if !=1.21.4 {
//? if >=26.2 {
@Mixin(Gui.class)
//?} else
/*@Mixin(net.minecraft.client.Minecraft.class)*/
//?} else {
/*@Mixin(Minecraft.class)
*///?}
public abstract class GuiInitialScreensMixin {
	@Redirect(method = "addInitialScreens", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;onboardAccessibility:Z"))
	private boolean stellar$skipOnboarding(Options options) {
		return false;
	}
}
//?} else {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

// Before 26.x the first screens are added by Minecraft itself.
@Mixin(Minecraft.class)
public abstract class GuiInitialScreensMixin {
	@Redirect(method = "addInitialScreens", at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;onboardAccessibility:Z"))
	private boolean stellar$skipOnboarding(Options options) {
		return false;
	}
}
*///?}
