package com.stellarclient.mixin;

import com.stellarclient.practice.DrillClicks;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every attack click the game takes (one startAttack per click, also clicks shorter than a frame) goes to the Aim
 * Trainer while it is running (practice.DrillClicks). Only reads; the attack itself is untouched.
 */
@Mixin(Minecraft.class)
public abstract class DrillAttackMixin {
	@Inject(method = "startAttack", at = @At("HEAD"), require = 0)
	private void stellar$drillClick(CallbackInfoReturnable<Boolean> cir) {
		DrillClicks.attack((Minecraft) (Object) this);
	}
}
