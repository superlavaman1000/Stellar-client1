package com.stellarclient.mixin;

// 1.21.6 to 1.21.8 keep their own copy of this mixin (the targets differ too much to share branches).
//? if =1.21.6 {
/*import com.stellarclient.inventory.ContainerWatermark;
import com.stellarclient.inventory.InventorySearch;
import com.stellarclient.inventory.InventoryTools;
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

/^* Inventory search (the box above containers, dimmed slots, Ctrl+F), drop protection and the Stellar mark below the panel. ^/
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
	protected int imageHeight;
	@Shadow
	@Final
	protected AbstractContainerMenu menu;
	@Shadow
	protected Slot hoveredSlot;

	private Screen stellar$self() {
		return (Screen) (Object) this;
	}

	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void stellar$dim(GuiGraphicsExtractor g, CallbackInfo ci) {
		if (stellar$self() instanceof CreativeModeInventoryScreen || !InventorySearch.filtering(stellar$self())) return;
		for (Slot slot : menu.slots) {
			if (slot.isActive() && !InventorySearch.matches(slot.getItem())) {
				g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xC0101018);
			}
		}
	}

	@Inject(method = "extractContents", at = @At("TAIL"))
	private void stellar$searchBox(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
		ContainerWatermark.render((AbstractContainerScreen<?>) (Object) this, g, leftPos, topPos, imageWidth, imageHeight);
		com.stellarclient.inventory.BrewingGuide.render((AbstractContainerScreen<?>) (Object) this, g, leftPos, topPos, imageHeight);
		if (stellar$self() instanceof CreativeModeInventoryScreen) return;
		InventorySearch.renderBox(stellar$self(), g, Minecraft.getInstance().font, leftPos, topPos, imageWidth);
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void stellar$searchKeys(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) { KeyEvent event = new KeyEvent(key, scancode, modifiers);
		if (stellar$self() instanceof CreativeModeInventoryScreen) return;
		if (InventorySearch.keyPressed(stellar$self(), event)) cir.setReturnValue(true);
	}

	@Inject(method = "removed", at = @At("HEAD"))
	private void stellar$searchClosed(CallbackInfo ci) {
		InventorySearch.closed(stellar$self());
	}

	/^* Drop protection also covers the drop key over a slot, the usual way gear gets thrown from a container. ^/
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	private void stellar$confirmSlotDrop(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) { KeyEvent event = new KeyEvent(key, scancode, modifiers);
		if (cir.isCancelled() || hoveredSlot == null || !hoveredSlot.hasItem()) return;
		if (!Minecraft.getInstance().options.keyDrop.matches(event.key(), event.scancode())) return;
		if (!InventoryTools.allowDrop(hoveredSlot.getItem())) cir.setReturnValue(true);
	}
}
*///?} else {
import com.stellarclient.inventory.ContainerWatermark;
import com.stellarclient.inventory.InventorySearch;
import com.stellarclient.inventory.InventoryTools;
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

/** Inventory search (the box above containers, dimmed slots, Ctrl+F), drop protection and the Stellar mark below the panel. */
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
	protected int imageHeight;
	@Shadow
	@Final
	protected AbstractContainerMenu menu;
	//? if >=26.4 {
	/*@Shadow
	protected abstract net.minecraft.client.gui.components.inventory.SlotWidget getHoveredSlot();
	*///?} else {
	@Shadow
	protected Slot hoveredSlot;
	//?}

	private Screen stellar$self() {
		return (Screen) (Object) this;
	}

	//? if <1.21.2 {
	/*@Inject(method = "render", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;renderLabels(Lnet/minecraft/client/gui/GuiGraphics;II)V"))
	private void stellar$dim(net.minecraft.client.gui.GuiGraphics raw, int mouseX, int mouseY, float a, CallbackInfo ci) {
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
	*///?} elif =1.21.2 {
	/*@Inject(method = "renderSlots", at = @At("TAIL"))
	private void stellar$dim(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} elif =1.21.4 {
	/*@Inject(method = "renderSlots", at = @At("TAIL"))
	private void stellar$dim(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} elif >=26.4 || <1.21.11 {
	/*// 26.4, 1.21.9, 1.21.10 and 1.21.5: extractSlots has no mouse position.
	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void stellar$dim(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else {
	@Inject(method = "extractSlots", at = @At("TAIL"))
	private void stellar$dim(GuiGraphicsExtractor g, int mouseX, int mouseY, CallbackInfo ci) {
	//?}
		if (stellar$self() instanceof CreativeModeInventoryScreen || !InventorySearch.filtering(stellar$self())) return;
		for (Slot slot : menu.slots) {
			if (slot.isActive() && !InventorySearch.matches(slot.getItem())) {
				g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xC0101018);
			}
		}
	}

	//? if <1.21.2 {
	/*@Inject(method = "render", at = @At("TAIL"))
	private void stellar$searchBox(net.minecraft.client.gui.GuiGraphics raw, int mouseX, int mouseY, float a, CallbackInfo ci) {
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
	*///?} else {
	//? if !=1.21.4 {
	//? if =1.21.2
	/*@Inject(method = "render", at = @At("TAIL"))*/
	//? if >=1.21.6 {
	@Inject(method = "extractContents", at = @At("TAIL"))
	//?} else if =1.21.5 {
	/*@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("TAIL"))
	*///?}
	//?} else {
	/*@Inject(method = "render", at = @At("TAIL"))
	*///?}
	//? if >=26.4 {
	/*private void stellar$searchBox(GuiGraphicsExtractor g, CallbackInfo ci) {
	*///?} else
	private void stellar$searchBox(GuiGraphicsExtractor g, int mouseX, int mouseY, float a, CallbackInfo ci) {
	//?}
		ContainerWatermark.render((AbstractContainerScreen<?>) (Object) this, g, leftPos, topPos, imageWidth, imageHeight);
		com.stellarclient.inventory.BrewingGuide.render((AbstractContainerScreen<?>) (Object) this, g, leftPos, topPos, imageHeight);
		if (stellar$self() instanceof CreativeModeInventoryScreen) return;
		InventorySearch.renderBox(stellar$self(), g, Minecraft.getInstance().font, leftPos, topPos, imageWidth);
	}

	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	//? if !=1.21.4 {
	//? if >=1.21.9 || =1.21.2 {
	private void stellar$searchKeys(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
	//?} else {
	/*private void stellar$searchKeys(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
		KeyEvent event = new KeyEvent(key, scancode, modifiers);
	*///?}
	//?} else {
	/*private void stellar$searchKeys(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
		KeyEvent event = new KeyEvent(key, scancode, modifiers);
	*///?}
		if (stellar$self() instanceof CreativeModeInventoryScreen) return;
		if (InventorySearch.keyPressed(stellar$self(), event)) cir.setReturnValue(true);
	}

	@Inject(method = "removed", at = @At("HEAD"))
	private void stellar$searchClosed(CallbackInfo ci) {
		InventorySearch.closed(stellar$self());
	}

	/** Drop protection also covers the drop key over a slot, the usual way gear gets thrown from a container. */
	@Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
	//? if !=1.21.4 {
	//? if >=1.21.9 || =1.21.2 {
	private void stellar$confirmSlotDrop(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
	//?} else {
	/*private void stellar$confirmSlotDrop(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
		KeyEvent event = new KeyEvent(key, scancode, modifiers);
	*///?}
	//?} else {
	/*private void stellar$confirmSlotDrop(int key, int scancode, int modifiers, CallbackInfoReturnable<Boolean> cir) {
		KeyEvent event = new KeyEvent(key, scancode, modifiers);
	*///?}
		//? if >=26.4 {
		/*Slot hoveredSlot = getHoveredSlot() == null ? null : getHoveredSlot().slot();
		*///?}
		if (cir.isCancelled() || hoveredSlot == null || !hoveredSlot.hasItem()) return;
		if (!Minecraft.getInstance().options.keyDrop.matches(event)) return;
		if (!InventoryTools.allowDrop(hoveredSlot.getItem())) cir.setReturnValue(true);
	}
}
//?}
