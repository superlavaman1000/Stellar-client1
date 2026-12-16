package com.stellarclient.hud;

import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;

/**
 * Measures your connection the way vanilla's F3 network chart does: a ping request every second, timed until
 * the server answers. From those samples come ping and jitter (how much ping swings between samples), and from
 * the gaps between incoming packets come lag spikes (the server going quiet for over a second).
 */
public final class ConnectionMonitor {
	private static final int SAMPLES = 20;
	/** A gap this long with no packets at all counts as a lag spike. */
	private static final long SPIKE_MS = 1000;

	private static final long[] rtt = new long[SAMPLES];
	private static int count;
	private static int next;
	/** When any packet last arrived, written on the network thread. */
	private static volatile long lastPacketNanos = System.nanoTime();
	private static final ArrayDeque<Long> spikes = new ArrayDeque<>();
	private static boolean inSpike;
	private static int ticks;

	private ConnectionMonitor() {
	}

	/** Any packet arrived (network thread). */
	public static void onPacket() {
		lastPacketNanos = System.nanoTime();
	}

	/** The server answered a ping request sent at sentMillis (network thread). */
	public static synchronized void onPong(long sentMillis) {
		long r = Util.getMillis() - sentMillis;
		if (r < 0 || r > 30_000) return;
		rtt[next] = r;
		next = (next + 1) % SAMPLES;
		count = Math.min(count + 1, SAMPLES);
	}

	/** Sends a ping request once a second and watches for silence. Call each tick while something shows the results. */
	public static void tick(Minecraft mc) {
		if (mc.getConnection() == null || mc.level == null) {
			reset();
			return;
		}
		if (mc.isPaused()) {
			// A paused singleplayer server sends nothing: that silence isn't lag.
			onPacket();
			inSpike = false;
			return;
		}
		if (++ticks % 20 == 0) mc.getConnection().send(new ServerboundPingRequestPacket(Util.getMillis()));
		long silence = silenceMs();
		if (silence > SPIKE_MS && !inSpike) {
			inSpike = true;
			spikes.addLast(System.currentTimeMillis());
		} else if (silence < 200) {
			inSpike = false;
		}
		long minuteAgo = System.currentTimeMillis() - 60_000;
		while (!spikes.isEmpty() && spikes.peekFirst() < minuteAgo) spikes.removeFirst();
	}

	public static synchronized void reset() {
		count = 0;
		next = 0;
		ticks = 0;
		inSpike = false;
		spikes.clear();
		lastPacketNanos = System.nanoTime();
	}

	/** Measured round-trip time in ms (average of the last 3 answers), or -1 before any answer. */
	public static synchronized int ping() {
		if (count == 0) return -1;
		int n = Math.min(3, count);
		long sum = 0;
		for (int i = 1; i <= n; i++) sum += rtt[Math.floorMod(next - i, SAMPLES)];
		return (int) Math.round(sum / (double) n);
	}

	/** Average change in ping between one answer and the next, in ms, or -1 with too few answers. */
	public static synchronized int jitter() {
		if (count < 3) return -1;
		long sum = 0;
		for (int i = 1; i < count; i++) {
			sum += Math.abs(rtt[Math.floorMod(next - i, SAMPLES)] - rtt[Math.floorMod(next - i - 1, SAMPLES)]);
		}
		return (int) Math.round(sum / (double) (count - 1));
	}

	/** How long since any packet arrived, in ms. */
	public static long silenceMs() {
		return (System.nanoTime() - lastPacketNanos) / 1_000_000;
	}

	/** True while the server has been silent for over a second. */
	public static boolean lagging() {
		return inSpike;
	}

	/** Lag spikes in the last minute. */
	public static int spikesLastMinute() {
		return spikes.size();
	}
}
