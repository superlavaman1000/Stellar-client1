package com.stellarclient.mixin;

import com.stellarclient.hud.ConnectionMonitor;
import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Connection HUD: notes when each packet arrives, so a server that goes quiet shows up as a lag spike. */
@Mixin(Connection.class)
public abstract class ConnectionMixin {
	@Inject(method = "channelRead0(Lio/netty/channel/ChannelHandlerContext;Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
	private void stellar$onPacket(ChannelHandlerContext ctx, Packet<?> packet, CallbackInfo ci) {
		if (((Connection) (Object) this).getReceiving() == net.minecraft.network.protocol.PacketFlow.CLIENTBOUND) ConnectionMonitor.onPacket();
	}
}
