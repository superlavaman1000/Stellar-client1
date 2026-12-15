package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.Rival;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LivingEntity.class)
abstract class TotemHook {
 @Inject(method="checkTotemDeathProtection",at=@At("HEAD"))
 private void dojo$save(CallbackInfoReturnable<Boolean> ci){
  if((Object)this instanceof Rival r)r.prepareTotem();
 }
 @Inject(method="checkTotemDeathProtection",at=@At("RETURN"))
 private void dojo$restore(CallbackInfoReturnable<Boolean> ci){
  if((Object)this instanceof Rival r)r.restoreOffhand();
 }
}
