package com.stellarclient.practice;

import com.stellarclient.mixin.ConnectionChannelAccessor;
import com.stellarclient.practice.dojo.OrbitPrefs;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;

/**
 * Stellar Orbit's ping practice: everything your game sends to the practice world arrives the chosen time late
 * (OrbitPrefs, 0 to 300 ms), so hits land, blocks go down and the bot sees you move as they would on a server
 * with that ping. Your own movement on screen stays smooth, as it does on a real connection; the latency shows
 * where it matters: in hit registration, knockback trades and the ping in the tab list.
 *
 * Only ever on the in-memory connection to the singleplayer world's own built-in server, and only while that
 * world runs Stellar Orbit privately (not opened to LAN): the delay is a handler on that local channel, which a
 * server connection never has, and it passes everything straight through when the setting is off.
 */
public final class PingPractice {
	private static final String HANDLER = "stellar_ping_practice";
	/** The delay to add now, in nanoseconds (0: none). Read on the connection's own thread. */
	private static volatile long delay;

	private PingPractice() {
	}

	/** Every client tick (PracticeModule): the delay for this tick, and the handler on the local connection. */
	public static void tick(Minecraft mc) {
		long ms = 0;
		var server = mc.getSingleplayerServer();
		var listener = mc.getConnection();
		if (server != null && listener != null && mc.player != null) {
			Connection connection = listener.getConnection();
			if (connection.isMemoryConnection()) {
				ms = OrbitPrefs.pingMs(server);
				if (ms > 0) install(((ConnectionChannelAccessor) connection).stellar$channel());
			}
		}
		delay = ms * 1_000_000L;
	}

	/** The practice ping in effect, in ms (for tests and the screen). */
	public static int ms() {
		return (int) (delay / 1_000_000L);
	}

	private static void install(Channel channel) {
		if (channel == null || !channel.isOpen() || !(channel instanceof io.netty.channel.local.LocalChannel)) return;
		if (channel.pipeline().get(HANDLER) != null) return;
		try {
			channel.pipeline().addFirst(HANDLER, new Delay());
		} catch (IllegalArgumentException alreadyThere) {
			// Another tick put it there first.
		}
	}

	/**
	 * Holds each outgoing message for the delay, then sends it. Messages keep their order: each goes no earlier
	 * than the one before it, also while the delay changes. Runs on the channel's own event loop only.
	 */
	private static final class Delay extends ChannelOutboundHandlerAdapter {
		private long lastDue;
		private int pending;

		@Override
		public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) {
			long d = delay;
			if (d <= 0 && pending == 0) {
				ctx.write(msg, promise);
				return;
			}
			long now = System.nanoTime();
			long due = Math.max(now + Math.max(0, d), lastDue);
			lastDue = due;
			pending++;
			ctx.executor().schedule(() -> {
				pending--;
				ctx.writeAndFlush(msg, promise);
			}, due - now, TimeUnit.NANOSECONDS);
		}

		@Override
		public void flush(ChannelHandlerContext ctx) {
			// Held messages flush themselves when they go; a flush now would only push the ones not held.
			if (pending == 0) ctx.flush();
		}
	}
}
