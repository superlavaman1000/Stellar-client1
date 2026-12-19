package com.stellarclient.ui;

import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;

/**
 * Design tokens for every Stellar screen: colours, radii, spacing, sizes and motion timings.
 * Components read these instead of hard-coding numbers, so the look can be tuned in one place.
 *
 * <p>Units are GUI pixels (the space {@code Screen.width/height} are in). The values are Feather v2's
 * 1920x1080 measurements halved, i.e. they match Feather at GUI scale 2 on a 1080p window.
 * The accent follows the selected Stellar theme ({@link Theme#PRIMARY}, default purple #8B5CF6).
 *
 * <p>The colours and the two corner radii are not constants: {@link UiTheme} rewrites them when the player
 * picks another colour scheme, panel opacity or corner roundness on the Customize page. The values written
 * here are the default "Stellar Dark" look. Read them when you draw, never copy one into a static field.
 */
public final class Tokens {
	private Tokens() {
	}

	// ---------------------------------------------------------------- colours (ARGB)

	/** Theme accent (default purple). Active tabs, primary buttons, slider knobs, focus rings. */
	public static int accent() {
		return Theme.PRIMARY;
	}

	public static int accentHover() {
		return Theme.mix(Theme.PRIMARY, 0xFFFFFFFF, 0.14f);
	}

	public static int accentPressed() {
		return Theme.mix(Theme.PRIMARY, 0xFF000000, 0.22f);
	}

	/** Secondary theme colour (default blue #38BDF8): gradients and highlights. */
	public static int accent2() {
		return Theme.SECONDARY;
	}

	/** A dark fill tinted with the accent (close button, selected rows). */
	public static int accentDim() {
		return Theme.mix(SURFACE, Theme.PRIMARY, 0.18f);
	}

	/** Text and icons drawn on an accent fill: white, or near-black when the accent is very light. */
	public static int onAccent() {
		return UiTheme.onColor(Theme.PRIMARY);
	}

	/** An accent bright (or, on a light scheme, dark) enough to read as text on a panel. */
	public static int accentText() {
		return UiTheme.readable(accentHover());
	}

	/**
	 * A neutral grey (or a white overlay such as {@code 0x14FFFFFF}) that was picked for the default dark
	 * scheme, moved to the same place between the current scheme's background and text colours. On the
	 * default scheme it is returned unchanged.
	 */
	public static int g(int argb) {
		return UiTheme.map(argb);
	}

	/** Main panel behind a page, about 92% opaque so the blur shows through a little. */
	public static int PANEL = 0xEB0E1114;
	/** The same colour fully opaque (cards sitting on a panel). */
	public static int SURFACE = 0xFF0E1114;
	/** Raised control: pills, search fields, gear and heart buttons, value chips. */
	public static int RAISED = 0xFF191C1F;
	/** Raised control when hovered. */
	public static int RAISED_HOVER = 0xFF22262A;
	/** Header chips (date, profile). */
	public static int CHIP = 0xFF111418;
	/** Card fill when hovered, and its outline. */
	public static int CARD_HOVER = 0xFF272D35;
	public static int CARD_OUTLINE = 0xFF161A1E;
	public static int CARD_OUTLINE_HOVER = 0xFF2E353F;
	/** Outline around a settings section box. */
	public static int SECTION_OUTLINE = 0xFF1A1E22;
	/** 1 px white line at about 8%: separators and glass rims. */
	public static int HAIRLINE = 0x14FFFFFF;
	/** Dark tint drawn over the blurred background inside glass panels. */
	public static int GLASS_TINT = 0xB30B0E12;
	/** Popovers, dropdown lists and dialogs: a touch lighter than a panel and nearly opaque. */
	public static int POPOVER = 0xFA14171B;
	public static int DIALOG = 0xFA111418;

	/** Headings and active text. */
	public static int TEXT = 0xFFFFFFFF;
	/** Body text. */
	public static int TEXT_BODY = 0xFFE6E8EB;
	/** Labels next to controls, descriptions. */
	public static int TEXT_LABEL = 0xFF7A7A7A;
	/** Placeholders and inactive pill text. */
	public static int TEXT_MUTED = 0xFF8A8C8E;
	/** Disabled text and the version line. */
	public static int TEXT_FAINT = 0xFF5A5C5E;

	/** Mod state bar: Enabled / Disabled. */
	public static int ENABLED_FILL = 0xFF19451B;
	public static int ENABLED_TEXT = UiTheme.ENABLED_TEXT_DARK;
	public static int DISABLED_FILL = 0xFF24272B;
	public static int DISABLED_TEXT = 0xFF7A7A7A;

	/** Toggle switch colours (Feather v2 uses green for "on"). */
	public static int TOGGLE_ON_TRACK = 0xFF143A19;
	public static int TOGGLE_ON_KNOB = 0xFF2E9E2C;
	public static int TOGGLE_OFF_TRACK = 0xFF303234;
	public static int TOGGLE_OFF_KNOB = 0xFF7A7A7A;

	public static int NEW_BADGE = 0xFF299127;
	public static int SCROLLBAR = 0xFF2E3132;
	public static int SCROLLBAR_HOVER = 0xFF4A4E52;
	public static int SLIDER_TRACK = 0xFF2A2D31;
	public static int KEYBIND_OUTLINE = 0xFF3A3D40;

	public static int DANGER = 0xFFE5484D;
	public static int SUCCESS = 0xFF2E9E2C;
	public static int WARNING = 0xFFF5A524;

	/** Full-screen dim behind modals. */
	public static final int SCRIM = 0x99000000;
	public static int TOOLTIP = 0xF20B0D10;
	public static final int SHADOW = 0x66000000;

	// ---------------------------------------------------------------- shape

	/** Corner radius of panels, cards and popovers (3 by default; follows "Corner roundness"). */
	public static float R_PANEL = 3f;
	/** Corner radius of buttons, fields, chips and segmented buttons (2 by default). */
	public static float R_CONTROL = 2f;

	// ---------------------------------------------------------------- spacing

	public static final float S_XS = 2, S_SM = 4, S_MD = 6, S_LG = 8, S_XL = 12, S_XXL = 16;
	/** Inner padding of panels and cards. */
	public static final float PAD_PANEL = 12;
	public static final float PAD_CARD = 10;

	// ---------------------------------------------------------------- sizes

	/** Standard control height: buttons, search, dropdown, filter pills, icon buttons. */
	public static final float H_CONTROL = 18;
	/** Small control height: segmented buttons, setting-row buttons. */
	public static final float H_SMALL = 14;
	/** Large button height (title-screen column). */
	public static final float H_LARGE = 23;
	/** Pitch between setting rows. */
	public static final float ROW = 16;

	public static final float TOGGLE_W = 22, TOGGLE_H = 12, TOGGLE_KNOB = 8;
	public static final float SLIDER_TRACK_W = 90, SLIDER_KNOB = 6, SLIDER_CHIP_W = 20, SLIDER_CHIP_H = 10;
	public static final float SWATCH_W = 22, SWATCH_H = 11;
	public static final float KEYBIND_W = 66, KEYBIND_H = 11;
	public static final float SCROLLBAR_W = 3;

	/** Icon sizes in GUI px. */
	public static final float ICON_SM = 8, ICON_MD = 10, ICON_LG = 16, ICON_CARD = 30;

	// ---------------------------------------------------------------- motion (ms)

	public static final float HOVER_MS = 120;
	public static final float PRESS_MS = 80;
	public static final float TOGGLE_MS = 150;
	public static final float OPEN_MS = 200;
	public static final float PAGE_MS = 180;
	/** Delay between items of a staggered entrance; the whole entrance stays under 250 ms. */
	public static final float STAGGER_MS = 25;
	public static final float STAGGER_MAX_MS = 250;
	public static final float TOOLTIP_DELAY_MS = 350;
	public static final float TOAST_MS = 3500;
	/** Pixels things rise while they fade in on open. */
	public static final float RISE = 8;

	// ---------------------------------------------------------------- user settings

	/** False when "Reduce motion" is on or "Menu animations" is off: everything snaps. */
	public static boolean motion() {
		return Modules.SETTINGS.animations.get() && !Modules.SETTINGS.reduceMotion.get();
	}

	/**
	 * How fast menu animations play: 1 is normal, 2 is twice as fast ("Animation speed" on the Customize
	 * page). Springs and tweens multiply their frame time by it.
	 */
	public static float speed() {
		return UiTheme.speed;
	}

	/** "Menu blur" setting. */
	public static boolean menuBlur() {
		return Modules.SETTINGS.menuBlur.get();
	}

	/** Interface sound volume 0..1 (0 when Stellar interface sounds are off), Stellar volume included. */
	public static float uiVolume() {
		return com.stellarclient.sound.StellarAudio.gain(com.stellarclient.sound.StellarAudio.Kind.INTERFACE);
	}

	/** "Smooth shapes" setting (the SDF shader). */
	public static boolean smoothShapes() {
		return Modules.SETTINGS.smoothShapes.get();
	}
}
