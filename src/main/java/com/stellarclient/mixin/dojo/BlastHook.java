package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.Arena;
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ServerExplosion.class)
abstract class BlastHook {
 // Filter before vanilla creates drops. Leave entity damage and velocity alone.
 @Inject(method="interactWithBlocks",at=@At("HEAD"))
 private void dojo$protectMap(java.util.List<net.minecraft.core.BlockPos> blocks,CallbackInfo ci){
  var w=((ServerExplosion)(Object)this).level();
  if(Arena.protectedLevel(w))blocks.removeIf(pos->Arena.protectedBlock(w,pos));
 }
}
