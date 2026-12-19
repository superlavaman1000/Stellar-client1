package com.stellarclient.compat;

//? if >=26.4 {
/*/^*
 * Small stand-ins for Minecraft helpers a newer version dropped. The build swaps calls to them in (see the
 * replacements in build.gradle); on 26.3 and older this file compiles to nothing.
 ^/
public final class Compat {
	private Compat() {
	}

	// Mth.clamp, gone in 26.4. Same results as before, also when min > max (Math.clamp would throw).
	public static int clamp(int value, int min, int max) {
		return Math.min(Math.max(value, min), max);
	}

	public static long clamp(long value, long min, long max) {
		return Math.min(Math.max(value, min), max);
	}

	public static float clamp(float value, float min, float max) {
		return value < min ? min : Math.min(value, max);
	}

	public static double clamp(double value, double min, double max) {
		return value < min ? min : Math.min(value, max);
	}
}
*///?}
