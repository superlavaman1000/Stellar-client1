package com.stellarclient.mixin;

//? if >=1.21.9 {
import com.stellarclient.badges.Badges;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticTextures;
import com.stellarclient.cosmetics.RemoteCosmetics;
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

/** Swaps in the Stellar cape a player is wearing (you, or another Stellar player). */
@Mixin(AvatarRenderer.class)
public class AvatarRendererMixin {
	/** Badges: your own nametag in third person, so you can see your badge (vanilla never shows it). */
	@com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("RETURN"))
	private boolean stellar$ownName(boolean shown, Avatar entity, double distanceSq) {
		if (shown) return true;
		Minecraft mc = Minecraft.getInstance();
		return entity == mc.player && Modules.BADGES.enabled && Modules.BADGES.ownNametag.get()
			&& !mc.options.getCameraType().isFirstPerson() && !mc.gui.hud.isHidden() && !entity.isInvisible() && !entity.isVehicle();
	}

	/** Emotes: an emoting player's cape swings clear of the pose (after the id is set, so it runs at the tail too). */
	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void stellar$emote(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		com.stellarclient.emotes.Emotes.extract(state);
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V", at = @At("TAIL"))
	private void stellar$cape(Avatar entity, AvatarRenderState state, float partialTicks, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		// Practice: the sparring bot's health on its name tag.
		state.nameTag = com.stellarclient.practice.BotLook.health(entity, state.nameTag);
		state.nameTag = Modules.NAMETAG_POPS.decorate(entity, state.nameTag);
		// Tier Tagger: after Streamer Mode has cleaned the name; the tag is only the tier, never a name.
		if (entity instanceof net.minecraft.world.entity.player.Player) state.nameTag = Modules.TIER_TAGGER.decorateNametag(state.nameTag, entity.getUUID());
		if (Modules.BADGES.nametags.get()) state.nameTag = Badges.decorate(state.nameTag, entity.getUUID(), entity.getName().getString());
		if (!Modules.COSMETICS.enabled) return;
		if (entity != mc.player && (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics())) return;
		Cosmetic cape = RemoteCosmetics.equipped(entity, Cosmetic.Slot.CAPE);
		if (cape == null) return;
		// an animated cape moves on the wings too while they are worn
		Identifier id = CosmeticTextures.cape(cape, state.chestEquipment.is(net.minecraft.world.item.Items.ELYTRA));
		if (id == null) return;
		PlayerSkin skin = state.skin;
		state.skin = new PlayerSkin(skin.body(), new ClientAsset.ResourceTexture(id, id), new ClientAsset.ResourceTexture(id, id), skin.model(), skin.secure());
		state.showCape = true;
	}
}
//?} else {
/*import com.stellarclient.badges.Badges;
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.CosmeticTextures;
import com.stellarclient.cosmetics.RemoteCosmetics;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Before 1.21.9: PlayerRenderer with AbstractClientPlayer. Whether a name tag shows is decided in LivingEntityRenderer
// (PlayerRenderer has no shouldShowName of its own), so your own name tag is added here when vanilla left it out.
@Mixin(PlayerRenderer.class)
public class AvatarRendererMixin {
	@Inject(method = "extractRenderState(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;F)V", at = @At("TAIL"))
	private void stellar$emote(AbstractClientPlayer entity, PlayerRenderState state, float partialTicks, CallbackInfo ci) {
		com.stellarclient.emotes.Emotes.extract(state);
	}

	@Inject(method = "extractRenderState(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;F)V", at = @At("TAIL"))
	private void stellar$cape(AbstractClientPlayer entity, PlayerRenderState state, float partialTicks, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		// Badges: your own nametag in third person, so you can see your badge (vanilla never shows it).
		if (state.nameTag == null && entity == mc.player && Modules.BADGES.enabled && Modules.BADGES.ownNametag.get()
			&& !mc.options.getCameraType().isFirstPerson() && !mc.options.hideGui && !entity.isInvisible() && !entity.isVehicle()) {
			state.nameTag = entity.getDisplayName();
		}
		// Practice: the sparring bot's health on its name tag.
		state.nameTag = com.stellarclient.practice.BotLook.health(entity, state.nameTag);
		state.nameTag = Modules.NAMETAG_POPS.decorate(entity, state.nameTag);
		// Tier Tagger: after Streamer Mode has cleaned the name; the tag is only the tier, never a name.
		state.nameTag = Modules.TIER_TAGGER.decorateNametag(state.nameTag, entity.getUUID());
		if (Modules.BADGES.nametags.get()) state.nameTag = Badges.decorate(state.nameTag, entity.getUUID(), entity.getName().getString());
		if (!Modules.COSMETICS.enabled) return;
		if (entity != mc.player && (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics())) return;
		Cosmetic cape = RemoteCosmetics.equipped(entity, Cosmetic.Slot.CAPE);
		if (cape == null) return;
		// an animated cape moves on the wings too while they are worn
		ResourceLocation id = CosmeticTextures.cape(cape, state.chestEquipment.is(net.minecraft.world.item.Items.ELYTRA));
		if (id == null) return;
		PlayerSkin skin = state.skin;
		state.skin = new PlayerSkin(skin.texture(), skin.textureUrl(), id, id, skin.model(), skin.secure());
		state.showCape = true;
	}
}
*///?}
