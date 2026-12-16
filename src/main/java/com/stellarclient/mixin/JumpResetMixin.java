package com.stellarclient.mixin;

import com.stellarclient.pvp.JumpResetModule;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tells the Jump Reset indicator when your own player jumps. Only watches; changes nothing. */
@Mixin(LivingEntity.class)
public abstract class JumpResetMixin {
	@Inject(method = "jumpFromGround", at = @At("HEAD"))
	private void stellar$jumped(CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer player) JumpResetModule.onJump(player);
	}
}
