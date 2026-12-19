package com.stellarclient.compat;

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
*///?}
