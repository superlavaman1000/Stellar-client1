package com.stellarclient.mixin;

import com.stellarclient.inventory.InventoryTools;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Drop protection: valuable items need a second press of the drop key. */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
	/** PvP Engine's Crystal Optimizer: a crystal you hit disappears on your screen right away. */
	@Inject(method = "attack", at = @At("TAIL"))
	private void stellar$crystalOptimizer(net.minecraft.world.entity.player.Player player, net.minecraft.world.entity.Entity entity, CallbackInfo ci) {
		com.stellarclient.module.Modules.PVP_ENGINE.afterAttack(player, entity);
	}

	//? if >=26.3 {
	@Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
	private void stellar$confirmDrop(LocalPlayer player, boolean all, CallbackInfo ci) {
		if (!InventoryTools.allowDrop(player.getInventory().getSelectedItem())) ci.cancel();
	}
	//?}
	// Before 26.3 there is no dropItem here: MinecraftTitleMixin wraps LocalPlayer.drop in handleKeybinds instead.
}
