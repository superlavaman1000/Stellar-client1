package com.stellarclient.performance;

import java.util.Arrays;
import net.minecraft.client.Minecraft;

/** Measures frame times for a few seconds while slowly turning the camera, then reports FPS stats. */
public final class Benchmark {
	public record Result(String label, double avgFps, double lowFps, double avgFrameMs, double consistency, long ramUsedMb, long ramMaxMb,
		int renderDistance, long at) {
	}

	private static final int MAX_FRAMES = 20_000;
	private static final float[] FRAMES = new float[MAX_FRAMES];
	private static int count;
	private static long startNs;
	private static long lastNs;
	private static long durationNs;
	private static boolean running;
	private static boolean rotate;
	private static float startYaw;
	private static long peakRam;
	private static Runnable onDone;
	private static String label;
	private static Result last;

	private Benchmark() {
	}

	public static boolean running() {
		return running;
	}

	/** 0..1 progress of the current run. */
	public static float progress() {
		return running ? Math.min(1, (System.nanoTime() - startNs) / (float) durationNs) : 0;
	}

	public static String label() {
		return label;
	}

	public static Result last() {
		return last;
	}

	public static void start(Minecraft mc, String name, int seconds, boolean turnCamera, Runnable whenDone) {
		count = 0;
		label = name;
		durationNs = seconds * 1_000_000_000L;
		startNs = System.nanoTime();
		lastNs = 0;
		rotate = turnCamera && mc.player != null;
		startYaw = mc.player != null ? mc.player.getYRot() : 0;
		peakRam = 0;
		onDone = whenDone;
		running = true;
	}

	public static void cancel(Minecraft mc) {
		if (!running) return;
		running = false;
		if (rotate && mc.player != null) mc.player.setYRot(startYaw);
	}

	/** Called every rendered frame. */
	public static void onFrame() {
		if (!running) return;
		long now = System.nanoTime();
		if (lastNs != 0 && count < MAX_FRAMES) FRAMES[count++] = (now - lastNs) / 1_000_000f;
		lastNs = now;
		Minecraft mc = Minecraft.getInstance();
		if (rotate && mc.player != null) {
			// One full turn over the run, so every direction gets drawn.
			float turned = (now - startNs) / (float) durationNs * 360f;
			mc.player.setYRot(startYaw + turned);
			mc.player.setYHeadRot(startYaw + turned);
		}
		long used = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
		peakRam = Math.max(peakRam, used);
		if (now - startNs >= durationNs) finish(mc);
	}

	private static void finish(Minecraft mc) {
		running = false;
		if (rotate && mc.player != null) mc.player.setYRot(startYaw);
		last = compute(label, Arrays.copyOf(FRAMES, count), peakRam, mc.options.renderDistance().get());
		//? if >=26.2
		GraphicsApi.record(mc, last);
		Runnable done = onDone;
		onDone = null;
		if (done != null) done.run();
	}

	static Result compute(String label, float[] frames, long peakRamBytes, int renderDistance) {
		long max = Runtime.getRuntime().maxMemory() / (1024 * 1024);
		if (frames.length == 0) return new Result(label, 0, 0, 0, 0, peakRamBytes / (1024 * 1024), max, renderDistance, System.currentTimeMillis());
		double total = 0;
		for (float f : frames) total += f;
		double avgMs = total / frames.length;
		float[] sorted = frames.clone();
		Arrays.sort(sorted);
		// 1% low: the average FPS of the slowest 1% of frames.
		int worst = Math.max(1, sorted.length / 100);
		double worstTotal = 0;
		for (int i = sorted.length - worst; i < sorted.length; i++) worstTotal += sorted[i];
		double lowFps = 1000.0 / (worstTotal / worst);
		// Consistency: share of frames within 1.5x the median frame time.
		float median = sorted[sorted.length / 2];
		int steady = 0;
		for (float f : frames) if (f <= median * 1.5f) steady++;
		return new Result(label, 1000.0 / avgMs, lowFps, avgMs, steady * 100.0 / frames.length, peakRamBytes / (1024 * 1024), max,
			renderDistance, System.currentTimeMillis());
	}
}
