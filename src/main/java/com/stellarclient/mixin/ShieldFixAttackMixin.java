package com.stellarclient.mixin;

import com.stellarclient.pvp.ShieldFixesModule;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Shield Fixes: hitting a raised shield plays its block sound right away. */
@Mixin(MultiPlayerGameMode.class)
public abstract class ShieldFixAttackMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void stellar$shieldSound(Player player, Entity entity, CallbackInfo ci) {
		ShieldFixesModule.onAttack(player, entity);
		com.stellarclient.pvp.ShieldColorsModule.onAttack(player, entity);
	}
}
