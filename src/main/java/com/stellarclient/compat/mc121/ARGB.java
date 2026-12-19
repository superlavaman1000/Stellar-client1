package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// 26.3's ARGB colour helpers (1.21 has FastColor.ARGB32 with fewer of them).
public final class ARGB {
	private ARGB() {
	}

	public static int alpha(int color) {
		return color >>> 24;
	}

	public static int red(int color) {
		return (color >> 16) & 255;
	}

	public static int green(int color) {
		return (color >> 8) & 255;
	}

	public static int blue(int color) {
		return color & 255;
	}

	public static int color(int alpha, int red, int green, int blue) {
		return (alpha & 255) << 24 | (red & 255) << 16 | (green & 255) << 8 | (blue & 255);
	}

	public static int color(int red, int green, int blue) {
		return color(255, red, green, blue);
	}

	public static int color(int alpha, int rgb) {
		return (alpha & 255) << 24 | (rgb & 0xFFFFFF);
	}

	public static int color(float alpha, int rgb) {
		return color(as8BitChannel(alpha), rgb);
	}

	public static int multiply(int lhs, int rhs) {
		return color(alpha(lhs) * alpha(rhs) / 255, red(lhs) * red(rhs) / 255, green(lhs) * green(rhs) / 255, blue(lhs) * blue(rhs) / 255);
	}

	public static int multiplyAlpha(int color, float alphaMultiplier) {
		if (color == 0 || alphaMultiplier <= 0f) return 0;
		if (alphaMultiplier >= 1f) return color;
		return color(Math.round(alpha(color) * alphaMultiplier), color);
	}

	public static int scaleRGB(int color, float scale) {
		return scaleRGB(color, scale, scale, scale);
	}

	public static int scaleRGB(int color, float r, float g, float b) {
		return color(alpha(color), clamp((int) (red(color) * r)), clamp((int) (green(color) * g)), clamp((int) (blue(color) * b)));
	}

	public static int greyscale(int color) {
		int c = (int) (red(color) * 0.3f + green(color) * 0.59f + blue(color) * 0.11f);
		return color(alpha(color), c, c, c);
	}

	public static int lerp(float t, int p0, int p1) {
		return color(lerpInt(t, alpha(p0), alpha(p1)), lerpInt(t, red(p0), red(p1)), lerpInt(t, green(p0), green(p1)), lerpInt(t, blue(p0), blue(p1)));
	}

	public static int srgbLerp(float t, int p0, int p1) {
		return lerp(t, p0, p1);
	}

	public static int linearLerp(float t, int p0, int p1) {
		return lerp(t, p0, p1);
	}

	public static int opaque(int color) {
		return color | 0xFF000000;
	}

	public static int transparent(int color) {
		return color & 0xFFFFFF;
	}

	public static int white(float alpha) {
		return color(as8BitChannel(alpha), 255, 255, 255);
	}

	public static int white(int alpha) {
		return color(alpha, 255, 255, 255);
	}

	public static int black(float alpha) {
		return color(as8BitChannel(alpha), 0, 0, 0);
	}

	public static int black(int alpha) {
		return color(alpha, 0, 0, 0);
	}

	public static int gray(float brightness) {
		int c = as8BitChannel(brightness);
		return color(255, c, c, c);
	}

	public static int colorFromFloat(float alpha, float red, float green, float blue) {
		return color(as8BitChannel(alpha), as8BitChannel(red), as8BitChannel(green), as8BitChannel(blue));
	}

	public static float alphaFloat(int color) {
		return alpha(color) / 255f;
	}

	public static float redFloat(int color) {
		return red(color) / 255f;
	}

	public static float greenFloat(int color) {
		return green(color) / 255f;
	}

	public static float blueFloat(int color) {
		return blue(color) / 255f;
	}

	public static int as8BitChannel(float value) {
		return (int) Math.floor(Math.max(0f, Math.min(1f, value)) * 255f);
	}

	private static int lerpInt(float t, int a, int b) {
		return a + (int) Math.floor(t * (b - a));
	}

	private static int clamp(int v) {
		return Math.max(0, Math.min(255, v));
	}
}
*///?}
