package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.stellarclient.inventory.InventorySearch;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/^* Typed characters go to the inventory search while it's open. ^/
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
	private void stellar$inventorySearch(long handle, int codepoint, int modifiers, CallbackInfo ci) { CharacterEvent event = new CharacterEvent(codepoint, modifiers);
		Screen screen = Minecraft.getInstance().gui.screen();
		if (screen instanceof AbstractContainerScreen<?> && !(screen instanceof CreativeModeInventoryScreen)
			&& InventorySearch.charTyped(screen, event)) {
			ci.cancel();
		}
	}
}
*///?} else {
import com.stellarclient.inventory.InventorySearch;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Typed characters go to the inventory search while it's open. */
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	@Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
	//? if !=1.21.4 {
	//? if >1.21.2 <1.21.9 {
	/*private void stellar$inventorySearch(long handle, int codepoint, int modifiers, CallbackInfo ci) {
		CharacterEvent event = new CharacterEvent(codepoint);
	*///?} elif <1.21.2 {
	/*private void stellar$inventorySearch(long handle, int codepoint, int modifiers, CallbackInfo ci) {
		CharacterEvent event = new CharacterEvent(codepoint);
	*///?} else
	private void stellar$inventorySearch(long handle, CharacterEvent event, CallbackInfo ci) {
	//?} else {
	/*private void stellar$inventorySearch(long handle, int codepoint, int modifiers, CallbackInfo ci) {
		CharacterEvent event = new CharacterEvent(codepoint, modifiers);
	*///?}
		Screen screen = Minecraft.getInstance().gui.screen();
		if (screen instanceof AbstractContainerScreen<?> && !(screen instanceof CreativeModeInventoryScreen)
			&& InventorySearch.charTyped(screen, event)) {
			ci.cancel();
		}
	}
}
//?}
