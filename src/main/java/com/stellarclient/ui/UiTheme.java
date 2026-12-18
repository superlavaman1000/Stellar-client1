package com.stellarclient.ui;

import com.stellarclient.hud.StellarTheme;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.settings.CustomizeModule;

/**
 * Applies the Customize page's look to the toolkit: the colour scheme (every grey in {@link Tokens}), the
 * accent, panel opacity, corner roundness and animation speed.
 *
 * <p>A colour scheme is two colours, a background and an ink (text) colour. Every neutral token is the default
 * scheme's value moved to the same place between the new background and ink ({@link #map}), so a scheme is
 * complete by construction and the default one, "Stellar Dark", reproduces the original values exactly.
 *
 * <p>{@link #use} runs every client tick and at the start of every toolkit screen's frame. Screens that have
 * not been checked on a light background ({@code UiScreen.themeAware()} false) and everything drawn outside a
 * screen (in-game toasts) get the dark scheme while a light one is selected, so text never lands dark on dark.
 */
public final class UiTheme {
	/** The colour schemes. All original to Stellar. */
	public enum Palette {
		STELLAR_DARK("Stellar Dark", 0xFF0E1114, 0xFFFFFFFF, false, 1f, 0f),
		MIDNIGHT("Midnight", 0xFF0A1128, 0xFFEEF3FF, false, 1f, 0.10f),
		GRAPHITE("Graphite", 0xFF1B1B1F, 0xFFFAFAFA, false, 1f, 0.05f),
		EMBER("Ember", 0xFF1C1210, 0xFFFFF1E4, false, 1f, 0.10f),
		FOREST("Forest", 0xFF0B1712, 0xFFEFFFF6, false, 1f, 0.10f),
		LIGHT("Light", 0xFFF3F4F7, 0xFF14171C, true, 1f, 0.55f),
		HIGH_CONTRAST("High Contrast", 0xFF000000, 0xFFFFFFFF, false, 0.62f, 0f);

		public final String label;
		/** Surface colour (cards and, with some transparency, panels). */
		public final int bg;
		/** Text colour. */
		public final int ink;
		public final boolean light;
		private final float gamma;
		private final float boost;

		Palette(String label, int bg, int ink, boolean light, float gamma, float boost) {
			this.label = label;
			this.bg = bg;
			this.ink = ink;
			this.light = light;
			this.gamma = gamma;
			this.boost = boost;
		}

		/** Where a grey sits between background (0) and ink (1), reshaped for this scheme's contrast. */
		float shape(float t) {
			if (gamma != 1f) t = (float) Math.pow(t, gamma);
			return t + boost * t * (1f - t);
		}

		public static String[] names() {
			Palette[] v = values();
			String[] n = new String[v.length];
			for (int i = 0; i < v.length; i++) n[i] = v[i].label;
			return n;
		}

		public static Palette byName(String name) {
			for (Palette p : values()) if (p.label.equals(name)) return p;
			return STELLAR_DARK;
		}
	}

	private static final int BG0 = 0xFF0E1114;
	private static final float LUM_BG0 = lum(BG0);

	private static Palette current = Palette.STELLAR_DARK;
	/** Animation speed multiplier, see {@link Tokens#speed()}. */
	static float speed = 1f;
	private static long applied = Long.MIN_VALUE;

	private UiTheme() {
	}

	/** The scheme in force right now (the dark one while a screen that isn't theme-aware draws). */
	public static Palette current() {
		return current;
	}

	/** The scheme the player picked. */
	public static Palette chosen() {
		return Palette.byName(Modules.CUSTOMIZE.scheme.get());
	}

	/**
	 * Brings the tokens up to date with the settings. {@code themeAware} is false for screens (and HUD
	 * overlays) that still assume a dark background: they get Stellar Dark instead of a light scheme.
	 */
	public static void use(boolean themeAware) {
		CustomizeModule c = Modules.CUSTOMIZE;
		accent(c);
		Palette p = chosen();
		if (p.light && !themeAware) p = Palette.STELLAR_DARK;
		int opacity = (int) Math.round(c.panelOpacity.get());
		int round = (int) Math.round(c.roundness.get());
		speed = (float) Math.max(0.1, c.animSpeed.get() / 100.0);
		long key = p.ordinal() | (long) opacity << 8 | (long) round << 20;
		if (key == applied) return;
		applied = key;
		apply(p, opacity, round / 100f);
	}

	/** The accent family: a custom pair of colours, or the selected Stellar theme's. */
	private static void accent(CustomizeModule c) {
		if (!c.customAccent.get()) {
			Theme.apply(StellarTheme.byName(Modules.SETTINGS.theme.get()));
			return;
		}
		int a = c.accent.get() | 0xFF000000;
		int b = c.accent2.get() | 0xFF000000;
		Theme.PRIMARY = a;
		Theme.SECONDARY = b;
		Theme.LAVENDER = Theme.mix(a, 0xFFFFFFFF, 0.32f);
		Theme.CYAN = b;
		Theme.PRIMARY_HOVER = Theme.mix(a, 0xFFFFFFFF, 0.15f);
	}

	private static void apply(Palette p, int opacity, float round) {
		current = p;
		boolean stock = p == Palette.STELLAR_DARK;
		Tokens.PANEL = alpha(map(0xFF0E1114), Math.round(opacity * 2.55f));
		Tokens.SURFACE = map(0xFF0E1114);
		Tokens.RAISED = map(0xFF191C1F);
		Tokens.RAISED_HOVER = map(0xFF22262A);
		Tokens.CHIP = map(0xFF111418);
		Tokens.CARD_HOVER = map(0xFF272D35);
		Tokens.CARD_OUTLINE = map(0xFF161A1E);
		Tokens.CARD_OUTLINE_HOVER = map(0xFF2E353F);
		Tokens.SECTION_OUTLINE = map(0xFF1A1E22);
		// A high-contrast or light scheme needs separators you can actually see.
		Tokens.HAIRLINE = p == Palette.HIGH_CONTRAST ? 0x66FFFFFF : p.light ? alpha(p.ink, 0x26) : map(0x14FFFFFF);
		Tokens.GLASS_TINT = alpha(map(0xFF0B0E12), Math.min(255, Math.round(0xB3 * opacity / 92f)));
		Tokens.POPOVER = map(0xFA14171B);
		Tokens.DIALOG = map(0xFA111418);
		Tokens.TEXT = map(0xFFFFFFFF);
		Tokens.TEXT_BODY = map(0xFFE6E8EB);
		Tokens.TEXT_LABEL = map(0xFF7A7A7A);
		Tokens.TEXT_MUTED = map(0xFF8A8C8E);
		Tokens.TEXT_FAINT = map(0xFF5A5C5E);
		Tokens.SUCCESS = p.light ? 0xFF1F8A1D : 0xFF2E9E2C;
		Tokens.WARNING = p.light ? 0xFFB56A00 : 0xFFF5A524;
		Tokens.DANGER = p.light ? 0xFFCF3035 : 0xFFE5484D;
		Tokens.ENABLED_FILL = stock ? 0xFF19451B : Theme.mix(p.bg, 0xFF2E9E2C, p.light ? 0.22f : 0.36f);
		Tokens.ENABLED_TEXT = p.light ? 0xFF14690F : ENABLED_TEXT_DARK;
		Tokens.DISABLED_FILL = map(0xFF24272B);
		Tokens.DISABLED_TEXT = map(0xFF7A7A7A);
		Tokens.TOGGLE_ON_TRACK = stock ? 0xFF143A19 : Theme.mix(p.bg, 0xFF2E9E2C, p.light ? 0.30f : 0.28f);
		Tokens.TOGGLE_ON_KNOB = p.light ? 0xFF1F8A1D : 0xFF2E9E2C;
		Tokens.TOGGLE_OFF_TRACK = map(0xFF303234);
		Tokens.TOGGLE_OFF_KNOB = map(0xFF7A7A7A);
		Tokens.SCROLLBAR = map(0xFF2E3132);
		Tokens.SCROLLBAR_HOVER = map(0xFF4A4E52);
		Tokens.SLIDER_TRACK = map(0xFF2A2D31);
		Tokens.KEYBIND_OUTLINE = map(0xFF3A3D40);
		Tokens.TOOLTIP = map(0xF20B0D10);
		Tokens.R_PANEL = 3f * round;
		Tokens.R_CONTROL = 2f * round;
	}

	/** "Enabled" on its dark green bar: brightened from the original #2E9A2E, which was under 3:1 on that fill. */
	public static final int ENABLED_TEXT_DARK = 0xFF46B846;

	/** See {@link Tokens#g(int)}. */
	public static int map(int argb) {
		Palette p = current;
		if (p == Palette.STELLAR_DARK) return argb;
		float l = lum(argb);
		int rgb;
		if (l >= LUM_BG0) {
			float t = p.shape((l - LUM_BG0) / (255f - LUM_BG0));
			rgb = Theme.mix(p.bg, p.ink, Math.min(1f, t));
		} else {
			// Darker than the default surface (tooltips, the glass tint): step away from the ink instead.
			rgb = Theme.mix(p.bg, p.light ? 0xFFFFFFFF : 0xFF000000, (LUM_BG0 - l) / LUM_BG0);
		}
		return (argb & 0xFF000000) | (rgb & 0xFFFFFF);
	}

	/** White, or near-black when {@code fill} is too light for white text. */
	public static int onColor(int fill) {
		return relLum(fill) > 0.55f ? 0xFF101216 : 0xFFFFFFFF;
	}

	/** A colour for text on a panel: darkened on a light scheme so it still reads. */
	public static int readable(int argb) {
		if (!current.light) return argb;
		return (argb & 0xFF000000) | (Theme.mix(argb, 0xFF000000, 0.38f) & 0xFFFFFF);
	}

	/** How much to scale a screen's own darkening of the game behind it (1 = as designed). */
	public static float dimScale() {
		return (float) (Modules.CUSTOMIZE.worldDim.get() / 25.0);
	}

	/** The menu blur radius to use, given Minecraft's own: the player's, or at least a light blur. */
	public static int blurRadius(int vanilla) {
		int own = (int) Math.round(Modules.CUSTOMIZE.blurStrength.get());
		if (own > 0) return own;
		return vanilla < 1 ? 5 : vanilla;
	}

	private static int alpha(int argb, int a) {
		return (Math.max(0, Math.min(255, a)) << 24) | (argb & 0xFFFFFF);
	}

	private static float lum(int c) {
		return (((c >> 16) & 0xFF) + ((c >> 8) & 0xFF) + (c & 0xFF)) / 3f;
	}

	/** Relative luminance 0..1 (sRGB). */
	public static float relLum(int c) {
		return 0.2126f * lin((c >> 16) & 0xFF) + 0.7152f * lin((c >> 8) & 0xFF) + 0.0722f * lin(c & 0xFF);
	}

	private static float lin(int v) {
		float s = v / 255f;
		return s <= 0.04045f ? s / 12.92f : (float) Math.pow((s + 0.055f) / 1.055f, 2.4);
	}
}
