package com.stellarclient.mixin;

import com.stellarclient.pvp.CombatTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import com.stellarclient.hud.TpsTracker;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {
	/** Entity event 35: a totem of undying was used. */
	private static final byte TOTEM_EVENT = 35;

	@Shadow
	private ClientLevel level;

	// TAIL only runs on the client thread: on the network thread the method hands off and returns early.
	@Inject(method = "handleEntityEvent", at = @At("TAIL"))
	private void stellar$onEntityEvent(ClientboundEntityEventPacket packet, CallbackInfo ci) {
		if (packet.getEventId() != TOTEM_EVENT || level == null) return;
		Entity entity = packet.getEntity(level);
		if (entity != null) CombatTracker.onTotemPop(entity);
	}

	/** Answers to Stellar's (and F3's) ping requests: the Connection HUD's ping and jitter. Runs on the network thread. */
	@Inject(method = "handlePongResponse", at = @At("HEAD"))
	private void stellar$onPong(net.minecraft.network.protocol.ping.ClientboundPongResponsePacket packet, CallbackInfo ci) {
		com.stellarclient.hud.ConnectionMonitor.onPong(packet.time());
	}

	/** Sounds from the server: an axe disabling someone else's shield (PvP Optimizer colours it red). */
	@Inject(method = "handleSoundEvent", at = @At("TAIL"))
	private void stellar$onSound(net.minecraft.network.protocol.game.ClientboundSoundPacket packet, CallbackInfo ci) {
		com.stellarclient.pvp.PvpOptimizerModule.onSound(packet.getX(), packet.getY(), packet.getZ(), packet.getSound());
	}

	@Inject(method = "handleSetTime", at = @At("TAIL"))
	private void stellar$onTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
		TpsTracker.onTime(packet.gameTime());
	}

	@Inject(method = "handleLogin", at = @At("HEAD"))
	private void stellar$onLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
		TpsTracker.reset();
	}
}
