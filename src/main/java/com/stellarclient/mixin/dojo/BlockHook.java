package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(LevelChunk.class)
abstract class BlockHook {
 @Inject(method="setBlockState",at=@At("HEAD"),cancellable=true)
 //? if !=1.21.4 {
 //? if <1.21.2 {
 /*private void dojo$protectTerrain(BlockPos pos,BlockState next,boolean moved,CallbackInfoReturnable<BlockState> ci){
 *///?} else
 private void dojo$protectTerrain(BlockPos pos,BlockState next,int flags,CallbackInfoReturnable<BlockState> ci){
 //?} else {
 /*private void dojo$protectTerrain(BlockPos pos,BlockState next,boolean moved,CallbackInfoReturnable<BlockState> ci){
 *///?}
  if(pos.getZ()<512||pos.getZ()>1023)return;
  LevelChunk chunk=(LevelChunk)(Object)this;
  if(!(chunk.getLevel() instanceof ServerLevel w))return;
  if(Arena.permanent(w,pos,chunk.getBlockState(pos),next)){ci.setReturnValue(null);return;}
  Arena.capture(w,pos,next);
 }
 @Inject(method="setBlockState",at=@At("RETURN"))
 //? if !=1.21.4 {
 //? if <1.21.2 {
 /*private void dojo$record(BlockPos p,BlockState state,boolean moved,CallbackInfoReturnable<BlockState> cir){
 *///?} else
 private void dojo$record(BlockPos p,BlockState state,int flags,CallbackInfoReturnable<BlockState> cir){
 //?} else {
 /*private void dojo$record(BlockPos p,BlockState state,boolean moved,CallbackInfoReturnable<BlockState> cir){
 *///?}
  if(p.getZ()<512||p.getZ()>1023||cir.getReturnValue()==null)return;
  if(((LevelChunk)(Object)this).getLevel() instanceof ServerLevel w)Arena.record(w,p,cir.getReturnValue());
 }
}
