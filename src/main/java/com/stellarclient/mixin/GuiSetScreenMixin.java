package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.stellarclient.gui.title.MenuTransitions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/^*
 * Swaps Minecraft's title screen and Esc menu for Stellar's before they are ever shown, so there is no
 * one-frame flash of the vanilla screen. Covers both an explicit {@code new TitleScreen()} and
 * {@code setScreen(null)} outside a world (which vanilla turns into a title screen further down).
 ^/
//? if >=26.2
@Mixin(Gui.class)
//? else
//@Mixin(Minecraft.class)
public abstract class GuiSetScreenMixin {
//? if >=26.2 {
	@Shadow
	@Final
	private Minecraft minecraft;

//?} else {
/^	private Minecraft minecraft = (Minecraft) (Object) this;

^///?}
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
*///?} else {
import com.stellarclient.gui.title.MenuTransitions;
import net.minecraft.client.Minecraft;
//? if !=1.21.4 {
import net.minecraft.client.gui.Gui;
//?}
import net.minecraft.client.gui.screens.Screen;
//? if !=1.21.4 {
import org.spongepowered.asm.mixin.Final;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Swaps Minecraft's title screen and Esc menu for Stellar's before they are ever shown, so there is no
 * one-frame flash of the vanilla screen. Covers both an explicit {@code new TitleScreen()} and
 * {@code setScreen(null)} outside a world (which vanilla turns into a title screen further down).
 */
//? if <=1.21.2 {
/*// 1.21.2: the screen still belongs to Minecraft itself.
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
*///?} else {
// Before 26.2 setScreen is on Minecraft itself.
//? if >=26.2 {
@Mixin(Gui.class)
//?} else
/*@Mixin(Minecraft.class)*/
public abstract class GuiSetScreenMixin {
	//? if >=26.2 {
	@Shadow
	@Final
	private Minecraft minecraft;
	//?}

	// Minecraft.screen is public on 1.21.4 and 26.1.
	@Shadow
	//? if !=1.21.4 && !=26.1 {
	private Screen screen;
	//?} else {
	/*public Screen screen;
	*///?}

	@Shadow
	private boolean clientLevelTeardownInProgress;

	@ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
	private Screen stellar$replace(Screen next) {
		//? if >=26.2 {
		Screen replaced = MenuTransitions.replace(minecraft, next, clientLevelTeardownInProgress);
		//?} else
		/*Screen replaced = MenuTransitions.replace((Minecraft) (Object) this, next, clientLevelTeardownInProgress);*/
		MenuTransitions.onScreenChange(screen, replaced);
		return replaced;
	}
}
//?}
//?}
