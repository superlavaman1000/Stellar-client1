package com.stellarclient.mixin;

//? if >=1.21.11 || <=1.21.2 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
// SwingAnimation: 1.21.11 and newer (1.21.2 maps it to a stand-in).
//? if =1.21.2 || >=1.21.11
import net.minecraft.world.item.component.SwingAnimation;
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
//?} else {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	// Item View swing speed, for your own player on the client only (purely visual). 1.21.5: getCurrentSwingDuration.
	@ModifyReturnValue(method = "getCurrentSwingDuration", at = @At("RETURN"))
	private int stellar$swingSpeed(int duration) {
		if ((Object) this != Minecraft.getInstance().player) return duration;
		return Modules.ITEM_VIEW.swingDuration(duration);
	}
}
*///?}
