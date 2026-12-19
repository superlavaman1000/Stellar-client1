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
		if (level == null) return;
		// 3 is the death event: their pop count starts over for their next life.
		if (packet.getEventId() == 3) {
			Entity dead = packet.getEntity(level);
			if (dead != null) CombatTracker.onDeathOf(dead);
			return;
		}
		if (packet.getEventId() != TOTEM_EVENT) return;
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
		if (stellar$isTotem(packet.getSound())) CombatTracker.onTotemSound(packet.getX(), packet.getY(), packet.getZ());
	}

	/** Servers that fake totem pops send the sound themselves, tied to the entity. */
	@Inject(method = "handleSoundEntityEvent", at = @At("TAIL"))
	private void stellar$onEntitySound(net.minecraft.network.protocol.game.ClientboundSoundEntityPacket packet, CallbackInfo ci) {
		if (level == null || !stellar$isTotem(packet.getSound())) return;
		Entity entity = level.getEntity(packet.getId());
		if (entity != null) CombatTracker.onTotemSound(entity);
	}

	private static boolean stellar$isTotem(net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound) {
		return sound.value().location().equals(net.minecraft.sounds.SoundEvents.TOTEM_USE.location());
	}

	@Inject(method = "handleSetTime", at = @At("TAIL"))
	private void stellar$onTime(ClientboundSetTimePacket packet, CallbackInfo ci) {
		//? if <1.21.2 {
		/*TpsTracker.onTime(packet.getGameTime());
		*///?} else
		TpsTracker.onTime(packet.gameTime());
	}

	@Inject(method = "handleLogin", at = @At("HEAD"))
	private void stellar$onLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
		TpsTracker.reset();
	}

	/** A new server: forget the last one's fair-play codes, then read this one's MOTD for them. Client thread only. */
	@Inject(method = "handleLogin", at = @At("TAIL"))
	private void stellar$afterLogin(ClientboundLoginPacket packet, CallbackInfo ci) {
		com.stellarclient.data.ServerRules.resetServerSignals();
		var server = net.minecraft.client.Minecraft.getInstance().getCurrentServer();
		if (server != null) com.stellarclient.data.ServerRules.onServerText(server.motd);
	}

	/** The tab list header and footer can carry Xaero's fair-play codes. */
	@Inject(method = "handleTabListCustomisation", at = @At("TAIL"))
	private void stellar$onTabList(net.minecraft.network.protocol.game.ClientboundTabListPacket packet, CallbackInfo ci) {
		com.stellarclient.data.ServerRules.onServerText(packet.header());
		com.stellarclient.data.ServerRules.onServerText(packet.footer());
	}
}
