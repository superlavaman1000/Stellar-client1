package dev.stellarclient.ui;

/** Stellar colour tokens as ARGB. Mirrors shared/design-tokens.json. */
public final class Theme {
	public static final int INK = 0xFF090C14;
	public static final int NAV = 0xFF101522;
	public static final int PANEL = 0xFF161D2D;
	public static final int RAISED = 0xFF202A40;
	public static final int DIVIDER = 0xFF2B354B;
	public static final int TEXT = 0xFFF4F7FF;
	public static final int TEXT_2 = 0xFFACB8D1;
	public static final int LAVENDER = 0xFFB6A4FF;
	public static final int CYAN = 0xFF6BE4F5;
	public static final int SUCCESS = 0xFF66E1AC;
	public static final int WARNING = 0xFFFFD081;
	public static final int ERROR = 0xFFFF8495;
	public static final int ON_LAVENDER = 0xFF0B0D18;

	/** 45% black world dim behind the overlay. */
	public static final int WORLD_DIM = 0x73000000;
	/** Default widget background: ink at ~55%. */
	public static final int HUD_BG = 0x8C090C14;

	private Theme() {
	}

	public static int alpha(int argb, int alpha) {
		return (alpha & 0xFF) << 24 | (argb & 0x00FFFFFF);
	}

	/** Brightens a colour toward white by {@code amount} 0..1 (hover). */
	public static int brighten(int argb, float amount) {
		int a = argb >>> 24;
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		r += (int) ((255 - r) * amount);
		g += (int) ((255 - g) * amount);
		b += (int) ((255 - b) * amount);
		return a << 24 | r << 16 | g << 8 | b;
	}
}
