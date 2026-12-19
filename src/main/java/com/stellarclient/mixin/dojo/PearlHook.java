package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.dojo.OrbitHub;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EnderpearlItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Stellar Orbit: throwing a pearl in an arena reloads your selected kit on the next tick. */
@Mixin(EnderpearlItem.class)
abstract class PearlHook {
 @Inject(method="use",at=@At("RETURN"))
 //? if <1.21.2 {
 /*private void dojo$pearl(Level level,Player user,InteractionHand hand,CallbackInfoReturnable<net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack>> r){
  if(user instanceof ServerPlayer p&&r.getReturnValue().getResult().consumesAction())OrbitHub.pearl(p);
 *///?} else {
 private void dojo$pearl(Level level,Player user,InteractionHand hand,CallbackInfoReturnable<InteractionResult> r){
  if(user instanceof ServerPlayer p&&r.getReturnValue() instanceof InteractionResult.Success)OrbitHub.pearl(p);
 //?}
 }
}
