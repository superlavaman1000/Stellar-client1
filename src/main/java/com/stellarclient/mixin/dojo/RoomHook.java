package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.Arena;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(ServerPlayerGameMode.class)
abstract class RoomHook {
 @Shadow protected ServerLevel level;
 @Shadow @Final protected ServerPlayer player;
 @Inject(method="destroyBlock",at=@At("HEAD"),cancellable=true)
 private void dojo$preventMining(net.minecraft.core.BlockPos pos,CallbackInfoReturnable<Boolean> ci){
  if(Arena.protectedBlock(level,pos)){
   player.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(level,pos));
   ci.setReturnValue(false);
  }
 }
 @Inject(method="handleBlockBreakAction",at=@At("HEAD"),cancellable=true)
 private void dojo$denyDig(net.minecraft.core.BlockPos pos,net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action action,
     net.minecraft.core.Direction direction,int height,int sequence,org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci){
  if(Arena.protectedBlock(level,pos)){
   if(level.isLoaded(pos))player.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(level,pos));
   ci.cancel();
  }
 }
 @Inject(method="useItem",at=@At("HEAD"),cancellable=true)
 private void dojo$safe(ServerPlayer p,Level w,ItemStack item,InteractionHand hand,CallbackInfoReturnable<InteractionResult> ci){
  if(Arena.inHub(p))ci.setReturnValue(InteractionResult.FAIL);
 }
 @Inject(method="useItemOn",at=@At("HEAD"),cancellable=true)
 private void dojo$interact(ServerPlayer p,Level w,ItemStack item,InteractionHand hand,BlockHitResult hit,CallbackInfoReturnable<InteractionResult> ci){
  // Stellar Orbit's restocking supply chests open as copies, wherever they are.
  if(w.getBlockState(hit.getBlockPos()).is(Blocks.CHEST)&&com.stellarclient.practice.dojo.OrbitHub.take(p,hit.getBlockPos())){ci.setReturnValue(InteractionResult.SUCCESS_SERVER);return;}
  if(!Arena.inHub(p))return;
  if(Arena.openChest(p,hit.getBlockPos())){ci.setReturnValue(InteractionResult.SUCCESS_SERVER);return;}
  if(com.stellarclient.practice.dojo.OrbitMaps.click(p,hit.getBlockPos())){ci.setReturnValue(InteractionResult.SUCCESS_SERVER);return;}
  if(com.stellarclient.practice.dojo.OrbitConcourse.click(p,hit.getBlockPos())||com.stellarclient.practice.dojo.OrbitConcourse.hallClick(p,hit.getBlockPos())){ci.setReturnValue(InteractionResult.SUCCESS_SERVER);return;}
  var b=w.getBlockState(hit.getBlockPos()).getBlock();
  if(!(b instanceof ButtonBlock||b instanceof ChestBlock||b instanceof EnderChestBlock||b instanceof BedBlock
      ||b instanceof AnvilBlock||b==Blocks.SMITHING_TABLE||b==Blocks.CRAFTING_TABLE))ci.setReturnValue(InteractionResult.FAIL);
 }
}
