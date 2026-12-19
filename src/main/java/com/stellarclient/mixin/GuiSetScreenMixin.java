//? if >=1.21.5 {
package com.stellarclient.mixin;

import com.stellarclient.gui.title.MenuTransitions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Swaps Minecraft's title screen and Esc menu for Stellar's before they are ever shown, so there is no
 * one-frame flash of the vanilla screen. Covers both an explicit {@code new TitleScreen()} and
 * {@code setScreen(null)} outside a world (which vanilla turns into a title screen further down).
 */
@Mixin(Gui.class)
public abstract class GuiSetScreenMixin {
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	private Screen screen;

	@Shadow
	private boolean clientLevelTeardownInProgress;

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen stellar$replace(Screen next) {
		Screen replaced = MenuTransitions.replace(minecraft, next, clientLevelTeardownInProgress);
		MenuTransitions.onScreenChange(screen, replaced);
		return replaced;
	}
}
//?} else {
/*package com.stellarclient.mixin;

import com.stellarclient.gui.title.MenuTransitions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// 1.21.4: Minecraft.setScreen (Gui.setScreen on 26.x). Swaps the title screen and Esc menu for Stellar's.
@Mixin(Minecraft.class)
public abstract class GuiSetScreenMixin {
	@Shadow
	public Screen screen;

	@Shadow
	private boolean clientLevelTeardownInProgress;

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen stellar$replace(Screen next) {
		Screen replaced = MenuTransitions.replace((Minecraft) (Object) this, next, clientLevelTeardownInProgress);
		MenuTransitions.onScreenChange(screen, replaced);
		return replaced;
	}
}
*///?}
