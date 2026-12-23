package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stellarclient.module.Modules;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import org.joml.Vector2ic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Scrollable Tooltips: a tooltip taller than the screen sits where it was scrolled to. */
//? if <1.21.2 {
/*@Mixin(net.minecraft.client.gui.GuiGraphics.class)
*///?} else
@Mixin(net.minecraft.client.gui.GuiGraphicsExtractor.class)
public abstract class TooltipPositionMixin {
	//? if >=26.1 {
	@WrapOperation(method = "tooltip", at = @At(value = "INVOKE",
	//?} elif >=1.21.9 {
	/*@WrapOperation(method = "renderTooltip(Lnet/minecraft/client/gui/Font;Ljava/util/List;IILnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;Lnet/minecraft/resources/Identifier;)V", at = @At(value = "INVOKE",
	*///?} else
	/*@WrapOperation(method = "renderTooltipInternal", at = @At(value = "INVOKE",*/
		target = "Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipPositioner;positionTooltip(IIIIII)Lorg/joml/Vector2ic;"))
	private Vector2ic stellar$placeTooltip(ClientTooltipPositioner positioner, int screenWidth, int screenHeight, int x, int y, int width, int height,
		Operation<Vector2ic> original) {
		Vector2ic vanilla = original.call(positioner, screenWidth, screenHeight, x, y, width, height);
		return Modules.SCROLLABLE_TOOLTIPS.enabled ? Modules.SCROLLABLE_TOOLTIPS.place(vanilla, screenHeight, width, height) : vanilla;
	}
}
