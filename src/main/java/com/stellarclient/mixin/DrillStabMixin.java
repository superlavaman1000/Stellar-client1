package com.stellarclient.mixin;

// Spears (and their jab) are 1.21.11+: below that this mixin is left out of stellar.mixins.json
// (versions/<family>/gradle.properties, stellar.mixins.exclude).
//? if >=1.21.11 {
import com.stellarclient.practice.dojo.OrbitDrills;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.component.PiercingWeapon;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A spear jab on the server (hit or miss), before its Lunge dash: the Orbit drills see it as it happens
 * (practice.dojo.OrbitDrills.stab). Only reads; the jab itself is untouched.
 */
@Mixin(PiercingWeapon.class)
public abstract class DrillStabMixin {
	@Inject(method = "attack", at = @At("HEAD"))
	private void stellar$stab(LivingEntity attacker, EquipmentSlot hand, CallbackInfo ci) {
		OrbitDrills.stab(attacker);
	}
}
//?}
