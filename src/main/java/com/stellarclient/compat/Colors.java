package com.stellarclient.compat;

//? if <1.21.11 {
/*import net.minecraft.util.ARGB;

/^* ARGB.multiplyAlpha, which 1.21.11 added (build.gradle points ARGB.multiplyAlpha calls here before 1.21.11). ^/
public final class Colors {
	private Colors() {
	}

	public static int multiplyAlpha(int color, float alphaMultiplier) {
		if (alphaMultiplier <= 0f) return color & 0xFFFFFF;
		if (alphaMultiplier >= 1f) return color;
		return ARGB.color(Math.round(ARGB.alpha(color) * alphaMultiplier), color);
	}
}
*///?}
