package com.stellarclient.performance;

import com.mojang.blaze3d.systems.RenderSystem;
import java.lang.management.ManagementFactory;
import java.util.Locale;

/** What Stellar Boost knows about this computer, and the preset it suggests. */
public record Hardware(String gpu, String gpuVendor, int cores, long systemRamMb, long heapMaxMb, GpuClass gpuClass) {
	public enum GpuClass { SOFTWARE, INTEGRATED, DEDICATED, HIGH_END }

	public static Hardware detect() {
		String gpu = "Unknown GPU";
		String vendor = "";
		try {
			//? if !=1.21.4 {
			//? if >=26.2 || <=1.21.2 {
			var info = RenderSystem.getDevice().getDeviceInfo();
			gpu = info.name();
			//?} else
			/*gpu = RenderSystem.getDevice().getRenderer();*/
			//?} else {
			/*gpu = com.mojang.blaze3d.platform.GlUtil.getRenderer();
			*///?}
			int slash = gpu.indexOf("/");
			if (slash > 0) gpu = gpu.substring(0, slash); // "RTX 3080 Ti/PCIe/SSE2" -> "RTX 3080 Ti"
			//? if !=1.21.4 {
			//? if >=26.2 || <=1.21.2 {
			vendor = info.vendorName();
			//?} else
			/*vendor = RenderSystem.getDevice().getVendor();*/
			//?} else {
			/*vendor = com.mojang.blaze3d.platform.GlUtil.getVendor();
			*///?}
		} catch (Exception ignored) {
			// no device yet
		}
		long ram = 0;
		if (ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os) {
			ram = os.getTotalMemorySize() / (1024 * 1024);
		}
		return new Hardware(gpu, vendor, Runtime.getRuntime().availableProcessors(), ram,
			Runtime.getRuntime().maxMemory() / (1024 * 1024), classify(gpu));
	}

	static GpuClass classify(String gpu) {
		// "Intel(R) Arc(TM) A770" -> "intel arc a770"
		String g = gpu.toLowerCase(Locale.ROOT).replaceAll("\\((r|tm)\\)", " ").replaceAll("\\s+", " ").trim();
		if (g.contains("llvmpipe") || g.contains("softpipe") || g.contains("basic render") || g.contains("swiftshader")) return GpuClass.SOFTWARE;
		if (g.matches(".*(rtx\\s*(30[7-9]0|40[6-9]0|50[6-9]0)|rx\\s*(6[7-9]|7[7-9]|90)\\d\\d|arc\\s*b5).*")) return GpuClass.HIGH_END;
		// Graphics built into AMD processors: "Radeon 780M Graphics", "Radeon RX Vega 11 Graphics". Cards for
		// laptops have four digits ("Radeon RX 7600M").
		if (g.matches(".*radeon (\\d{3}m\\b|(rx )?vega \\d+ graphics).*")) return GpuClass.INTEGRATED;
		if (g.contains("geforce") || g.contains("rtx") || g.contains("gtx") || g.matches(".*radeon\\s*(rx|pro).*") || g.matches(".*arc (pro )?(a\\d|b[5-7]\\d).*")) return GpuClass.DEDICATED;
		if (g.contains("intel") || g.contains("radeon graphics") || g.contains("vega") || g.contains("apple")) {
			return GpuClass.INTEGRATED;
		}
		return GpuClass.DEDICATED;
	}

	/** A starting preset from the hardware alone; the benchmark refines it. */
	public PerformancePreset recommend() {
		if (gpuClass == GpuClass.SOFTWARE) return PerformancePreset.POTATO;
		int score = switch (gpuClass) {
			case INTEGRATED -> 1;
			case DEDICATED -> 2;
			case HIGH_END -> 3;
			default -> 0;
		};
		if (cores <= 4) score--;
		if (heapMaxMb < 2048) score--;
		if (score <= 0) return PerformancePreset.POTATO;
		if (score == 1) return PerformancePreset.PERFORMANCE;
		// PvP players want steady frames over looks, so decent machines start at Competitive.
		return score == 2 ? PerformancePreset.COMPETITIVE : PerformancePreset.BALANCED;
	}

	public String summary() {
		return cores + " threads · " + (systemRamMb > 0 ? Math.round(systemRamMb / 1024.0) + " GB RAM · " : "")
			+ String.format(java.util.Locale.ROOT, "%.1f GB heap", heapMaxMb / 1024.0);
	}
}
