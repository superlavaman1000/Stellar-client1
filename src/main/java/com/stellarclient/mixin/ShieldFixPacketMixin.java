package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.stellarclient.pvp.ShieldFixesModule;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Shield Fixes: the server's shield sounds. One we already played is not played again (the rest of the packet
 * still runs, so PvP Optimizer still hears it), and explosions and older servers' shield events play theirs.
 * These run on the client thread only: on the network thread the handlers hand off and return before them.
 */
@Mixin(ClientPacketListener.class)
public abstract class ShieldFixPacketMixin {
	@Shadow
	private ClientLevel level;

	//? if !=1.21.4 {
	//? if <=1.21.2 {
	/*@WrapWithCondition(method = "handleSoundEvent", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientLevel;playSeededSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V"))
	private boolean stellar$dedupeShieldSound(ClientLevel level, net.minecraft.world.entity.player.Player except,
	*///?} else {
	@WrapWithCondition(method = "handleSoundEvent", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientLevel;playSeededSound(Lnet/minecraft/world/entity/Entity;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V"))
	private boolean stellar$dedupeShieldSound(ClientLevel level, Entity except,
	//?}
	 double x, double y, double z, Holder<SoundEvent> sound,
	//?} else {
	/*@WrapWithCondition(method = "handleSoundEvent", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientLevel;playSeededSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/core/Holder;Lnet/minecraft/sounds/SoundSource;FFJ)V"))
	private boolean stellar$dedupeShieldSound(ClientLevel level, net.minecraft.world.entity.player.Player except, double x,
		double y, double z, Holder<SoundEvent> sound,
	*///?}
		SoundSource source, float volume, float pitch, long seed) {
		return ShieldFixesModule.shouldPlayServerSound(x, y, z, sound);
	}

	@Inject(method = "handleExplosion", at = @At("TAIL"))
	private void stellar$explosionShields(ClientboundExplodePacket packet, CallbackInfo ci) {
		//? if !=1.21.4 {
		//? if =1.21.2 || =1.21.6 {
		/*ShieldFixesModule.onExplosion(packet.center(), 4.0f); // 1.21.2's packet has no radius: TNT's
		*///?} elif <1.21.2 {
		/*ShieldFixesModule.onExplosion(new net.minecraft.world.phys.Vec3(packet.getX(), packet.getY(), packet.getZ()), packet.getPower());
		*///?} else
		ShieldFixesModule.onExplosion(packet.center(), packet.radius());
		//?} else {
		/*ShieldFixesModule.onExplosion(packet.center(), 6f); // 1.21.4: the packet has no radius; 6 covers TNT and end crystals
		*///?}
	}

	@Inject(method = "handleEntityEvent", at = @At("TAIL"))
	private void stellar$shieldEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		if (level == null) return;
		Entity entity = packet.getEntity(level);
		if (entity == null) return;
		ShieldFixesModule.onEntityEvent(entity, packet.getEventId());
		com.stellarclient.pvp.ShieldColorsModule.onEntityEvent(entity, packet.getEventId());
	}
}
