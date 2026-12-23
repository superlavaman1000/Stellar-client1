package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Hotbar's locked slots in the world: the drop and swap-hands keys do nothing while they would move a locked item.
 * A higher priority than the drop protection's mixin, so a locked slot is not first asked about with "press drop again".
 */
@Mixin(value = Minecraft.class, priority = 1100)
public abstract class LockedSlotKeysMixin {
	@Shadow
	public LocalPlayer player;

	//? if >=26.3 {
	@WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;dropItem(Lnet/minecraft/client/player/LocalPlayer;Z)V"))
	private void stellar$lockedDrop(net.minecraft.client.multiplayer.MultiPlayerGameMode gameMode, LocalPlayer dropper, boolean all, Operation<Void> original) {
		if (!Modules.HOTBAR.refusesDrop(dropper)) original.call(gameMode, dropper, all);
	}
	//?} else {
	/*@WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;drop(Z)Z"))
	private boolean stellar$lockedDrop(LocalPlayer dropper, boolean all, Operation<Boolean> original) {
		return !Modules.HOTBAR.refusesDrop(dropper) && original.call(dropper, all);
	}
	*///?}

	@WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
	private void stellar$lockedHandSwap(ClientPacketListener connection, Packet<?> packet, Operation<Void> original) {
		if (packet instanceof ServerboundPlayerActionPacket action && action.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND
			&& player != null && Modules.HOTBAR.refusesHandSwap(player)) return;
		original.call(connection, packet);
	}
}
