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
	private static int cpuTimer;
	private static long lastFrameNs;

	private Stats() {
	}

	public static void tick(Minecraft mc) {
		if (mc.player != null) {
			double dx = mc.player.getX() - mc.player.xo;
			double dz = mc.player.getZ() - mc.player.zo;
			speed = Math.sqrt(dx * dx + dz * dz) * 20;
		}
		if (--cpuTimer <= 0) {
			cpuTimer = 20;
			if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
				cpu = os.getProcessCpuLoad();
			}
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

	/** This process's CPU use, 0..1, or -1 when the platform doesn't report it. */
	public static double cpu() {
		return cpu;
	}

	public static String duration(long ms) {
		long s = ms / 1000;
		long h = s / 3600;
		long m = (s / 60) % 60;
		s %= 60;
		return h > 0 ? String.format("%d:%02d:%02d", h, m, s) : String.format("%d:%02d", m, s);
	}
}
