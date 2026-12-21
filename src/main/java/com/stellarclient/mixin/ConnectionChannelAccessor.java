package com.stellarclient.mixin;

import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The connection's netty channel, for Stellar Orbit's ping practice (practice.PingPractice). */
@Mixin(Connection.class)
public interface ConnectionChannelAccessor {
	@Accessor("channel")
	Channel stellar$channel();
}
