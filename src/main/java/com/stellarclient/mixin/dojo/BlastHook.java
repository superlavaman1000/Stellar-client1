package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.Arena;
//? if >=1.21.2
import net.minecraft.world.level.ServerExplosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if <1.21.2 {
/*@Mixin(net.minecraft.world.level.Explosion.class)
abstract class BlastHook {
 @org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final private net.minecraft.world.level.Level level;
 // Filter before vanilla destroys the blocks and creates drops. Leave entity damage and velocity alone.
 @Inject(method="finalizeExplosion",at=@At("HEAD"))
 private void dojo$protectMap(boolean particles,CallbackInfo ci){
  if(level instanceof net.minecraft.server.level.ServerLevel w&&Arena.protectedLevel(w))((net.minecraft.world.level.Explosion)(Object)this).getToBlow().removeIf(pos->Arena.protectedBlock(w,pos));
 }
}
*///?} else {
@Mixin(ServerExplosion.class)
abstract class BlastHook {
 // Filter before vanilla creates drops. Leave entity damage and velocity alone.
 @Inject(method="interactWithBlocks",at=@At("HEAD"))
 private void dojo$protectMap(java.util.List<net.minecraft.core.BlockPos> blocks,CallbackInfo ci){
  var w=((ServerExplosion)(Object)this).level();
  if(Arena.protectedLevel(w))blocks.removeIf(pos->Arena.protectedBlock(w,pos));
 }
}
//?}
