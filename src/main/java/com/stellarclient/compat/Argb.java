package com.stellarclient.compat;

// ARGB colour helpers that Minecraft only has from 1.21.11 on. build.gradle sends ARGB.multiplyAlpha here before that.
//? if =1.21.2 {
/*import net.minecraft.util.ARGB;

// ARGB helpers newer Minecraft has and 1.21.2 doesn't.
public final class Argb {
	private Argb() {
	}

	public static int multiplyAlpha(int argb, float alpha) {
		return ARGB.color(Math.round(ARGB.alpha(argb) * alpha), argb);
	}
}
*///?} else if <1.21.11 {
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
