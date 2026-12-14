package com.stellarclient.mixin;

import com.stellarclient.inventory.InventoryTools;
import java.util.Optional;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Gives shulker boxes a picture of their contents in the tooltip. */
@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	@Inject(method = "getTooltipImage", at = @At("HEAD"), cancellable = true)
	private void stellar$shulkerPreview(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
		Optional<TooltipComponent> preview = InventoryTools.shulkerPreview((ItemStack) (Object) this);
		if (preview.isPresent()) cir.setReturnValue(preview);
	}
}
