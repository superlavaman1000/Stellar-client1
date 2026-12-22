package com.stellarclient.hud;

import com.stellarclient.module.Modules;
import com.stellarclient.settings.CustomizeModule;
import com.stellarclient.ui.render.Paint;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * The look HUD elements share: background (on/off, colour, opacity), border, corner roundness, the accent
 * strip, text colour and shadow, padding and size. One global style lives on the Customize page; an element
 * with "Own style" on uses its own Appearance settings instead ({@link HudModule#look()}).
 *
 * <p>While an element draws, its look is {@link #active()}: {@link Theme#panel} rounds and outlines the panels
 * with it, and text drawn with a shadow loses the shadow when the look says so (see
 * {@code GuiGraphicsExtractorMixin}), so the modules themselves need no changes. The default global style is
 * exactly the look elements had before there was one.
 */
public final class HudStyle {
	/**
	 * @param background  draw the panel behind the element
	 * @param fill        panel colour with its opacity as alpha (ARGB)
	 * @param border      outline the panel
	 * @param borderColor ARGB
	 * @param strip       the thin accent strip on the left edge of single panels
	 * @param radius      corner radius in GUI px (1 = the original one-pixel cut corner)
	 * @param shadow      text drop shadow
	 * @param text        main text colour (ARGB)
	 * @param padding     extra pixels of padding around text elements (can be negative)
	 */
	public record Look(boolean background, int fill, boolean border, int borderColor, float borderWidth, boolean strip,
		float radius, boolean shadow, int text, int padding) {
		/** True when panels need more than the original plain fill. */
		public boolean shaped() {
			return border || radius != 1f;
		}
	}

	/** Names of the global presets, "Custom" first (shown once a preset's values have been changed). */
	public static final String CUSTOM = "Custom";
	public static final String[] PRESETS = {CUSTOM, "Stellar", "Minimal", "Glass", "Solid", "Outline", "Rounded", "Neon"};

	private static Look active;
	/** The Customize preview draws elements with the global style even when they have their own. */
	public static boolean forceGlobal;

	private HudStyle() {
	}

	/** The look of the element being drawn right now, or null outside HUD drawing. */
	public static Look active() {
		return active;
	}

	static Look begin(Look look) {
		Look before = active;
		active = look;
		return before;
	}

	static void end(Look before) {
		active = before;
	}

	/** Whether text asked to have a shadow keeps it. */
	public static boolean shadow(boolean wanted) {
		return wanted && (active == null || active.shadow);
	}

	/** The global style while the HUD draws, worked out once: every element asks for it several times. */
	private static Look global;

	/** The global style from the Customize page. */
	public static Look global() {
		// Inside a frame's HUD drawing nothing changes the settings; anywhere else (menus, tests) it is always fresh.
		if (!drawing) return workOut();
		if (global == null) global = workOut();
		return global;
	}

	private static boolean drawing;

	/** Between begin and end of the HUD's drawing {@link #global} may be reused. */
	static void drawing(boolean value) {
		drawing = value;
		global = null;
	}

	private static Look workOut() {
		CustomizeModule c = Modules.CUSTOMIZE;
		int alpha = (int) Math.round(c.hudOpacity.get() * 2.55);
		int accent = c.hudBorderColor.get();
		if (accent == CustomizeModule.HUD_BORDER_DEFAULT && !c.hudBorderColor.chroma() && Modules.SETTINGS.themeHud.get()) accent = Theme.LAVENDER;
		return new Look(c.hudBackground.get(), (alpha << 24) | (c.hudColor.get() & 0xFFFFFF), c.hudBorder.get(), accent,
			c.hudBorderWidth.get().floatValue(), c.hudStrip.get(), c.hudRadius.get().floatValue(), c.hudShadow.get(),
			c.hudText.get(), (int) Math.round(c.hudPadding.get()));
	}

	/** Global size multiplier for every HUD element. */
	public static float scale() {
		return (float) (Modules.CUSTOMIZE.hudScale.get() / 100.0);
	}

	/** A panel in the active look: rounded fill plus the border. */
	static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h, int color, Look l) {
		float r = Math.min(l.radius, Math.min(w, h) / 2f);
		if ((color >>> 24) > 0) Paint.rect(g, x, y, w, h, r, color);
		if (l.border && w > 4 && h > 4) Paint.outline(g, x, y, w, h, r, l.borderWidth, l.borderColor);
	}

	/** Sets the global style to a named preset (unknown names and "Custom" change nothing). */
	public static void applyPreset(String name) {
		CustomizeModule c = Modules.CUSTOMIZE;
		Object[] v = values(name);
		if (v == null) return;
		c.hudBackground.set((Boolean) v[0]);
		c.hudColor.set((Integer) v[1]);
		c.hudColor.setChroma(false);
		c.hudOpacity.set(((Integer) v[2]).doubleValue());
		c.hudBorder.set((Boolean) v[3]);
		c.hudBorderColor.set((Integer) v[4]);
		c.hudBorderColor.setChroma((Boolean) v[5]);
		c.hudBorderWidth.set(1.0);
		c.hudStrip.set((Boolean) v[6]);
		c.hudRadius.set(((Integer) v[7]).doubleValue());
		c.hudShadow.set((Boolean) v[8]);
		c.hudText.set((Integer) v[9]);
		c.hudText.setChroma((Boolean) v[10]);
		c.hudPadding.set(((Integer) v[11]).doubleValue());
	}

	/** True when the global style still equals the named preset. */
	public static boolean matches(String name) {
		CustomizeModule c = Modules.CUSTOMIZE;
		Object[] v = values(name);
		if (v == null) return false;
		return c.hudBackground.get() == (Boolean) v[0] && c.hudColor.raw() == (Integer) v[1] && !c.hudColor.chroma()
			&& Math.round(c.hudOpacity.get()) == (Integer) v[2] && c.hudBorder.get() == (Boolean) v[3]
			&& c.hudBorderColor.raw() == (Integer) v[4] && c.hudBorderColor.chroma() == (Boolean) v[5]
			&& Math.round(c.hudBorderWidth.get()) == 1 && c.hudStrip.get() == (Boolean) v[6]
			&& Math.round(c.hudRadius.get()) == (Integer) v[7] && c.hudShadow.get() == (Boolean) v[8]
			&& c.hudText.raw() == (Integer) v[9] && c.hudText.chroma() == (Boolean) v[10]
			&& Math.round(c.hudPadding.get()) == (Integer) v[11];
	}

	/**
	 * background, colour, opacity %, border, border colour, border chroma, accent strip, radius, text shadow,
	 * text colour, text chroma, extra padding.
	 */
	private static Object[] values(String name) {
		int bg = Theme.BACKGROUND;
		int accent = CustomizeModule.HUD_BORDER_DEFAULT;
		return switch (name) {
			case "Stellar" -> new Object[] {true, bg, 60, false, accent, false, true, 1, true, 0xFFFFFFFF, false, 0};
			case "Minimal" -> new Object[] {false, bg, 60, false, accent, false, false, 1, true, 0xFFFFFFFF, false, 0};
			case "Glass" -> new Object[] {true, 0xFFFFFFFF, 15, true, 0x55FFFFFF, false, false, 4, true, 0xFFFFFFFF, false, 1};
			case "Solid" -> new Object[] {true, 0xFF101216, 100, false, accent, false, true, 2, false, 0xFFFFFFFF, false, 1};
			case "Outline" -> new Object[] {true, bg, 15, true, accent, false, false, 3, true, 0xFFFFFFFF, false, 1};
			case "Rounded" -> new Object[] {true, bg, 70, false, accent, false, false, 6, true, 0xFFFFFFFF, false, 2};
			case "Neon" -> new Object[] {true, 0xFF000000, 55, true, 0xFFFF4FD8, true, false, 3, true, 0xFFFFFFFF, true, 1};
			default -> null;
		};
	}
}
