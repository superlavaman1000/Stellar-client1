package com.stellarclient.mixin.dojo;
import com.stellarclient.practice.BotLook;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** The practice bot wears your skin (BotLook). */
@Mixin(PlayerInfo.class)
abstract class BotSkinHook {
 @Inject(method="getSkin",at=@At("HEAD"),cancellable=true)
 private void dojo$mirror(CallbackInfoReturnable<PlayerSkin> result){
  var skin=BotLook.skin((PlayerInfo)(Object)this);
  if(skin!=null)result.setReturnValue(skin);
 }
}
