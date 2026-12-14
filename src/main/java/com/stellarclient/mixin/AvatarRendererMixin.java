package com.stellarclient.mixin;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticTextures;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Swaps in the Stellar cape you're wearing, on your own player. */
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void stellar$cape(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || entity.getId() != mc.player.getId() || !Modules.COSMETICS.enabled) return;
		Cosmetic cape = Wardrobe.equipped(Cosmetic.Slot.CAPE);
		if (cape == null) return;
		Identifier id = CosmeticTextures.cape(cape);
		if (id == null) return;
		PlayerSkin skin = state.skin;
		state.skin = new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(id, id), skin.elytra(), skin.model(), skin.secure());
		state.showCape = true;
	}
}
