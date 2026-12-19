package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.gui.loading.StellarLoading;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The window title starts with "Stellar Client <version>", followed by Minecraft's own title. */
@Mixin(Minecraft.class)
public abstract class MinecraftTitleMixin {
	@ModifyReturnValue(method = "createTitle", at = @At("RETURN"))
	private String stellar$title(String vanilla) {
		return StellarLoading.title(vanilla);
	}

	//? if <26.3 {
	/*// Not about the title: 26.2 has no MultiPlayerGameMode.dropItem, so the drop check (MultiPlayerGameModeMixin on 26.3)
	// wraps the drop key here instead.
	@com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/player/LocalPlayer;drop(Z)Z"))
	private boolean stellar$confirmDrop(net.minecraft.client.player.LocalPlayer player, boolean all,
		com.llamalad7.mixinextras.injector.wrapoperation.Operation<Boolean> original) {
		if (!com.stellarclient.inventory.InventoryTools.allowDrop(player.getInventory().getSelectedItem())) return false;
		return original.call(player, all);
	}
	*///?}
}
