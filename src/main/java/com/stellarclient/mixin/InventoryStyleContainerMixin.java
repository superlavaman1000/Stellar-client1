package com.stellarclient.mixin;

import com.stellarclient.inventory.InventoryStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Inventory Style: label colours while the panel's contents draw, and its own hovered-slot highlight. */
@Mixin(AbstractContainerScreen.class)
public abstract class InventoryStyleContainerMixin {
	//? if <26.4 {
	@Shadow
	protected Slot hoveredSlot;
	//?}

	//? if <1.21.5 {
	/*// 1.21.4: the panel's contents are the slots and labels inside AbstractContainerScreen.render.
	@Inject(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderSlotHighlightBack(Lnet/minecraft/client/gui/GuiGraphics;)V"))
	private void stellar$styleBegin(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.beginContents((Screen) (Object) this);
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void stellar$styleEnd(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.endContents();
	}

	@Inject(method = "renderSlotHighlightBack", at = @At("HEAD"), cancellable = true)
	private void stellar$highlightBack(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!InventoryStyle.active()) return;
		ci.cancel();
		if (hoveredSlot != null && hoveredSlot.isHighlightable()) InventoryStyle.highlightBack(g, hoveredSlot);
	}

	@Inject(method = "renderSlotHighlightFront", at = @At("HEAD"), cancellable = true)
	private void stellar$highlightFront(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!InventoryStyle.active()) return;
		ci.cancel();
		if (hoveredSlot != null && hoveredSlot.isHighlightable()) InventoryStyle.highlightFront(g, hoveredSlot);
	}
	*///?} else {
	@Inject(method = "extractContents", at = @At("HEAD"))
	//? if >=26.4 {
	/*private void stellar$styleBegin(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$styleBegin(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.beginContents((Screen) (Object) this);
	}

	@Inject(method = "extractContents", at = @At("TAIL"))
	//? if >=26.4 {
	/*private void stellar$styleEnd(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$styleEnd(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		InventoryStyle.endContents();
	}

	//?}

	// 26.4 draws slots as widgets and has no highlight methods; its vanilla highlight stays.
	//? if <26.4 && >=1.21.5 {
	@Inject(method = "extractSlotHighlightBack", at = @At("HEAD"), cancellable = true)
	private void stellar$highlightBack(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!InventoryStyle.active()) return;
		ci.cancel();
		if (hoveredSlot != null && hoveredSlot.isHighlightable()) InventoryStyle.highlightBack(g, hoveredSlot);
	}

	@Inject(method = "extractSlotHighlightFront", at = @At("HEAD"), cancellable = true)
	private void stellar$highlightFront(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (!InventoryStyle.active()) return;
		ci.cancel();
		if (hoveredSlot != null && hoveredSlot.isHighlightable()) InventoryStyle.highlightFront(g, hoveredSlot);
	}
	//?}
}
