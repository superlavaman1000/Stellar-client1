package com.stellarclient.mixin;

import com.stellarclient.inventory.InventorySearch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Inventory search: the box above containers, dimmed slots, and Ctrl+F. */
@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin {
	@Shadow
	protected int leftPos;
	@Shadow
	protected int topPos;
	@Shadow
	@Final
	protected int imageWidth;
	@Shadow
	@Final
	protected AbstractContainerMenu menu;

	private Screen stellar$self() {
		return (Screen) (Object) this;
	}

	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void stellar$dim(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
		if (stellar$self() instanceof CreativeModeInventoryScreen || !InventorySearch.filtering(stellar$self())) return;
		for (Slot slot : menu.slots) {
			if (slot.isActive() && !InventorySearch.matches(slot.getItem())) {
				g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xC0101018);
			}
		}
	}

	@Inject(method = "extractContents", at = @At("TAIL"))
	private void stellar$searchBox(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		if (stellar$self() instanceof CreativeModeInventoryScreen) return;
		InventorySearch.renderBox(stellar$self(), g, Minecraft.getInstance().font, leftPos, topPos, imageWidth);
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void stellar$searchKeys(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
		if (stellar$self() instanceof CreativeModeInventoryScreen) return;
		if (InventorySearch.keyPressed(stellar$self(), event)) cir.setReturnValue(true);
	}
}
