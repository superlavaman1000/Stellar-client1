package com.stellarclient.mixin;

import com.stellarclient.hud.HudStyle;
//? if !=1.21.4 {
import net.minecraft.client.gui.GuiGraphicsExtractor;
//?} else {
/*import net.minecraft.client.gui.GuiGraphics;
*///?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The HUD style's "Text shadow" option: while a Stellar HUD element draws with a look that has no text
 * shadow, text asked to be drawn with one is drawn without. Nothing else is touched.
 */
//? if <1.21.2 {
/*@Mixin(net.minecraft.client.gui.GuiGraphics.class)
public abstract class GuiGraphicsExtractorMixin {
	@ModifyVariable(method = {"drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",
		"drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"}, at = @At("HEAD"), argsOnly = true)
	private boolean stellar$hudTextShadow(boolean dropShadow) {
		return HudStyle.shadow(dropShadow);
	}
}
*///?} else {
//? if !=1.21.4 {
@Mixin(GuiGraphicsExtractor.class)
//?} else {
/*@Mixin(GuiGraphics.class)
*///?}
public abstract class GuiGraphicsExtractorMixin {
	//? if !=1.21.4 {
	//? if >=26.1 {
	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
	//?} else if =1.21.5 {
	/*@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V", // build.gradle: both drawString forms
	*///?} else if >=1.21.4 {
	/*@ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
	*///?} else
	/*@ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",*/
		at = @At("HEAD"), argsOnly = true)
	//?} else {
	/*@ModifyVariable(method = {"drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I",
		"drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I"}, at = @At("HEAD"), argsOnly = true)
	*///?}
	private boolean stellar$hudTextShadow(boolean dropShadow) {
		return HudStyle.shadow(dropShadow);
	}
}
//?}
