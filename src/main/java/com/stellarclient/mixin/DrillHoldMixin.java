package com.stellarclient.mixin;

import com.stellarclient.practice.DrillHoldClient;
import com.stellarclient.practice.dojo.OrbitDrills;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Stellar Orbit's drills (practice.dojo.OrbitDrills):
 *  - While a drill holds you in the air, your own player skips its movement step: no gravity, no walking, no
 *    knockback drift, so the server never sees you move and nothing rubber-bands (practice.DrillHoldClient).
 *  - No fall damage on the drill range (Clutch excepted, where a hard landing is the miss).
 * Nothing changes anywhere else: both only act for you, in the practice world, while a drill runs.
 */
@Mixin(LivingEntity.class)
public abstract class DrillHoldMixin {
	@Inject(method = "travel", at = @At("HEAD"), cancellable = true)
	private void stellar$hold(Vec3 input, CallbackInfo ci) {
		if ((Object) this instanceof LocalPlayer player && DrillHoldClient.holds(player)) {
			player.setDeltaMovement(Vec3.ZERO);
			ci.cancel();
		}
	}

	@Inject(method = "causeFallDamage", at = @At("HEAD"), cancellable = true)
	private void stellar$noFall(CallbackInfoReturnable<Boolean> cir) {
		if (OrbitDrills.noFall((LivingEntity) (Object) this)) cir.setReturnValue(false);
	}
}
