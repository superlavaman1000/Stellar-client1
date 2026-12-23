package com.stellarclient.hud;

import java.lang.management.ManagementFactory;
import net.minecraft.client.Minecraft;

/** Numbers sampled once per tick or frame and shared by the info modules. */
public final class Stats {
	public static final long SESSION_START = System.currentTimeMillis();
	/** Frame-to-frame times in milliseconds, newest at FRAME_HEAD - 1. */
	public static final float[] FRAMES = new float[160];
	public static int frameHead;

	private static double speed;
	private static double cpu = -1;
	private static long cpuSampleNs, cpuTimeNs;
	private static long lastFrameNs;

	private Stats() {
	}

	public static void tick(Minecraft mc) {
		if (mc.player != null) {
			double dx = mc.player.getX() - mc.player.xo;
			double dz = mc.player.getZ() - mc.player.zo;
			speed = Math.sqrt(dx * dx + dz * dz) * 20;
		}
	}

	/** Called once per rendered frame. */
	public static void frame() {
		long now = System.nanoTime();
		if (lastFrameNs != 0) {
			FRAMES[frameHead] = (now - lastFrameNs) / 1_000_000f;
			frameHead = (frameHead + 1) % FRAMES.length;
		}
		lastFrameNs = now;
	}

	/** Horizontal speed in blocks per second. */
	public static double speed() {
		return speed;
	}

	/**
	 * This process's share of the whole CPU over the last second, 0..1, or -1 when it isn't known (yet).
	 * Worked out from the CPU time used, and only while something shows it. Don't use getProcessCpuLoad() here:
	 * on Windows it can take over half a second per call, which froze the game once a second.
	 */
	public static double cpu() {
		long now = System.nanoTime();
		if (cpuSampleNs != 0 && now - cpuSampleNs < 1_000_000_000L) return cpu;
		long used = ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os
			? os.getProcessCpuTime() : -1;
		if (used < 0) cpu = -1;
		else if (cpuSampleNs != 0) {
			double share = (double) (used - cpuTimeNs) / (now - cpuSampleNs) / Runtime.getRuntime().availableProcessors();
			cpu = Math.max(0, Math.min(1, share));
		}
		cpuSampleNs = now;
		cpuTimeNs = used;
		return cpu;
	}

	public static String duration(long ms) {
		long s = ms / 1000;
		long h = s / 3600;
		long m = (s / 60) % 60;
		s %= 60;
		return h > 0 ? h + ":" + two(m) + ":" + two(s) : m + ":" + two(s);
	}

	private static String two(long n) {
		return n < 10 ? "0" + n : Long.toString(n);
	}
}
