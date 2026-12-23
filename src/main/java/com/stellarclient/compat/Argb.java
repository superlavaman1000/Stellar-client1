package com.stellarclient.compat;

// ARGB colour helpers that Minecraft only has from 1.21.11 on (build.gradle sends the calls here on the families below that need it).
//? if =1.21.5 {
/*import net.minecraft.util.ARGB;

// ARGB helpers 26.3 has and 1.21.5's ARGB doesn't (the build points ARGB.multiplyAlpha/white/black calls here).
public final class Argb {
	private Argb() {
	}

	public static int multiplyAlpha(int color, float alphaMultiplier) {
		if (color == 0 || alphaMultiplier <= 0f) return 0;
		if (alphaMultiplier >= 1f) return color;
		return ARGB.color(Math.round(ARGB.alpha(color) * alphaMultiplier), color);
	}

	public static int white(float alpha) {
		return ARGB.as8BitChannel(alpha) << 24 | 0xFFFFFF;
	}

	public static int white(int alpha) {
		return alpha << 24 | 0xFFFFFF;
	}

	public static int black(float alpha) {
		return ARGB.as8BitChannel(alpha) << 24;
	}

	public static int black(int alpha) {
		return alpha << 24;
	}
}
*///?} else if =1.21.2 {
/*import net.minecraft.util.ARGB;

// ARGB helpers newer Minecraft has and 1.21.2 doesn't.
public final class Argb {
	private Argb() {
	}

	public static int multiplyAlpha(int argb, float alpha) {
		return ARGB.color(Math.round(ARGB.alpha(argb) * alpha), argb);
	}
}
*///?} else if =1.21.6 {
/*public final class Argb {
	private Argb() {
	}

	public static int multiplyAlpha(int color, float alphaMultiplier) {
		if (alphaMultiplier <= 0f) return color & 0xFFFFFF;
		if (alphaMultiplier >= 1f) return color;
		int a = Math.round((color >>> 24) * alphaMultiplier);
		return a << 24 | color & 0xFFFFFF;
	}
}
*///?}
