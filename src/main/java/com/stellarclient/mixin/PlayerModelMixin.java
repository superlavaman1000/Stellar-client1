package com.stellarclient.mixin;

import com.stellarclient.emotes.Emotes;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Emotes: after Minecraft has posed a player model, an emoting player's pose is blended over it. Armour is
 * drawn with player models too, so it gets the same pose; held items and capes are placed from the posed parts.
 */
@Mixin(PlayerModel.class)
public class PlayerModelMixin {
	@Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;)V", at = @At("TAIL"))
	private void stellar$emote(AvatarRenderState state, CallbackInfo ci) {
		Emotes.pose((PlayerModel) (Object) this, state);
	}
}
