package com.stellarclient.mixin;

import com.stellarclient.module.Modules;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hotbar's locked slots: every click, number key, drop key and off-hand key on a slot goes through slotClicked, so a
 * refused one stops here, before anything is sent. The creative screen has a slotClicked of its own.
 */
@Mixin({AbstractContainerScreen.class, CreativeModeInventoryScreen.class})
public abstract class LockedSlotsMixin {
	//? if >=26.4 {
	/*@Inject(method = "slotClicked(Lnet/minecraft/client/gui/components/inventory/SlotWidget;IILnet/minecraft/world/inventory/ContainerInput;)V",
		at = @At("HEAD"), cancellable = true)
	private void stellar$lockedSlot(net.minecraft.client.gui.components.inventory.SlotWidget widget, int slotId, int button, ContainerInput input, CallbackInfo ci) {
		Slot slot = widget == null ? null : widget.slot();
	*///?} else {
	@Inject(method = "slotClicked(Lnet/minecraft/world/inventory/Slot;IILnet/minecraft/world/inventory/ContainerInput;)V", at = @At("HEAD"), cancellable = true)
	private void stellar$lockedSlot(Slot slot, int slotId, int button, ContainerInput input, CallbackInfo ci) {
	//?}
		if (Modules.HOTBAR.refuses((Screen) (Object) this, ((AbstractContainerScreen<?>) (Object) this).getMenu(), slot, button, input)) ci.cancel();
	}
}
