//? if >=1.21.5 || =1.21.2 {
package com.stellarclient.mixin;

import com.stellarclient.hud.HudStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The HUD style's "Text shadow" option: while a Stellar HUD element draws with a look that has no text
 * shadow, text asked to be drawn with one is drawn without. Nothing else is touched.
 */
@Mixin(GuiGraphicsExtractor.class)
public abstract class GuiGraphicsExtractorMixin {
	//? if =1.21.2
	/*@ModifyVariable(method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",*/
	//? if !=1.21.2
	@ModifyVariable(method = "text(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V",
		at = @At("HEAD"), argsOnly = true)
	private boolean stellar$hudTextShadow(boolean dropShadow) {
		return HudStyle.shadow(dropShadow);
	}
}
//?} else {
/*package com.stellarclient.mixin;

import com.stellarclient.hud.HudStyle;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

// 1.21.4: the HUD style's text shadow option on GuiGraphics.drawString (String and FormattedCharSequence both draw directly).
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsExtractorMixin {
	@ModifyVariable(method = {"drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I",
		"drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I"}, at = @At("HEAD"), argsOnly = true)
	private boolean stellar$hudTextShadow(boolean dropShadow) {
		return HudStyle.shadow(dropShadow);
	}
}
*///?}
