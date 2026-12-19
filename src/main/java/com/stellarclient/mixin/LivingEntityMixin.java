package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
//? if !=1.21.4 {
//? if >=1.21.2 && !=1.21.6
import net.minecraft.world.item.component.SwingAnimation;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	/** Item View swing speed, for your own player on the client only (purely visual). */
	//? if >=26.3 {
	@ModifyReturnValue(method = "getModifiedSwingDuration", at = @At("RETURN"))
	private int stellar$swingSpeed(int duration, SwingAnimation animation) {
	//?} else {
	/*@ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
	private int stellar$swingSpeed(int duration) {
	*///?}
		if ((Object) this != Minecraft.getInstance().player) return duration;
		return Modules.ITEM_VIEW.swingDuration(duration);
	}
}
