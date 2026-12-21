package com.stellarclient.settings;

import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudStyle;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.ActionSetting;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ColorSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.setting.Setting;
import com.stellarclient.setting.StringSetting;
import com.stellarclient.ui.UiTheme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Customize: how Stellar itself looks. Colour scheme and accent, menu size, opacity, blur and motion, the mod
 * menu's layout, one style for the whole HUD, the HUD editor's snapping, and what the title screen and pause
 * menu show. Always on; every option is an ordinary setting, so it is saved in the config and in profiles and
 * turns up in the menu search. The defaults are the look Stellar had before this page existed.
 */
public class CustomizeModule extends Module {
	public static final String THEME = "Theme";
	public static final String MENUS = "Menus";
	public static final String MOD_MENU = "Mod menu";
	public static final String HUD = "HUD style";
	public static final String EDITOR = "HUD editor";
	public static final String TITLE = "Title screen";
	public static final String PAUSE = "Pause menu";

	public static final String VIEW_GRID = "Grid", VIEW_LIST = "List";
	public static final String COMFORTABLE = "Comfortable", COMPACT = "Compact";
	public static final String SORT_DEFAULT = "Default", SORT_AZ = "A to Z", SORT_ENABLED = "Enabled first";
	public static final String OPEN_LAST = "Last used", OPEN_SAVED = "Last used, kept after restart", OPEN_ALL = "All mods";
	public static final String WIDTH_NORMAL = "Normal", WIDTH_WIDE = "Wide", WIDTH_FULL = "Full";
	public static final String BG_ROTATE = "Rotate", BG_PLAIN = "Plain", BG_CUSTOM = "Your picture";
	/** The default HUD border colour: left like this, it follows the accent theme (like element accents do). */
	public static final int HUD_BORDER_DEFAULT = 0xFFA78BFA;

	// ---------------------------------------------------------------- theme

	public final ModeSetting scheme = add(THEME, new ModeSetting("scheme", "Colour scheme", "Stellar Dark", UiTheme.Palette.names()),
		"The greys of every Stellar menu. Light applies to the mod menu and its pages; screens drawn over the game stay dark. Midnight Red (recommended), Arctic Blue, Phantom Purple, Emerald and Monochrome also set their own accent theme.");
	public final BooleanSetting customAccent = add(THEME, new BooleanSetting("custom_accent", "Custom accent colour", false),
		"Use your own two colours instead of an accent theme.");
	public final ColorSetting accent = add(THEME, new ColorSetting("accent", "Accent colour", 0xFF8B5CF6));
	public final ColorSetting accent2 = add(THEME, new ColorSetting("accent_secondary", "Second accent colour", 0xFF38BDF8),
		"Gradients and highlights.");
	public final NumberSetting roundness = add(THEME, new NumberSetting("roundness", "Corner roundness", 100, 0, 300, 25, "%"));

	// ---------------------------------------------------------------- menus

	public final ModeSetting uiScale = add(MENUS, new ModeSetting("ui_scale", "Stellar menu size", "Auto", "Auto", "1x", "2x", "3x", "4x", "5x", "6x"),
		"The size of Stellar's menus, apart from Minecraft's GUI Scale. Auto follows Minecraft. A size too big for the window is lowered.");
	public final NumberSetting panelOpacity = add(MENUS, new NumberSetting("panel_opacity", "Menu background opacity", 92, 30, 100, 2, "%"));
	public final NumberSetting worldDim = add(MENUS, new NumberSetting("world_dim", "Darken the game behind menus", 25, 0, 80, 5, "%"));
	public final NumberSetting blurStrength = add(MENUS, new NumberSetting("blur_strength", "Blur strength", 0, 0, 20, 1, "") {
		@Override
		public String format() {
			return get() < 0.5 ? "Auto" : super.format();
		}
	}, "How strongly the game is blurred behind menus. Auto uses Minecraft's Menu Background Blurriness.");
	public final NumberSetting animSpeed = add(MENUS, new NumberSetting("anim_speed", "Animation speed", 100, 25, 300, 25, "%"));

	// ---------------------------------------------------------------- mod menu

	public final ModeSetting menuView = add(MOD_MENU, new ModeSetting("menu_view", "Layout", VIEW_GRID, VIEW_GRID, VIEW_LIST));
	public final ModeSetting menuDensity = add(MOD_MENU, new ModeSetting("menu_density", "Density", COMFORTABLE, COMFORTABLE, COMPACT),
		"Compact fits more mods on screen with smaller cards and rows.");
	public final ModeSetting menuSort = add(MOD_MENU, new ModeSetting("menu_sort", "Sort mods", SORT_DEFAULT, SORT_DEFAULT, SORT_AZ, SORT_ENABLED));
	public final BooleanSetting favoritesFirst = add(MOD_MENU, new BooleanSetting("favorites_first", "Favourites first", false),
		"Your favourite mods lead each section.");
	public final ModeSetting menuOpenOn = add(MOD_MENU, new ModeSetting("menu_open_on", "Open the menu on", OPEN_LAST, OPEN_LAST, OPEN_SAVED, OPEN_ALL),
		"Which category the mod menu shows when it opens.");
	public final ModeSetting menuWidth = add(MOD_MENU, new ModeSetting("menu_width", "Menu width", WIDTH_NORMAL, WIDTH_NORMAL, WIDTH_WIDE, WIDTH_FULL));
	public final BooleanSetting menuHeader = add(MOD_MENU, new BooleanSetting("menu_header", "Stellar header above the menu", true));
	/** The category the menu was last on; kept for "Last used, kept after restart". Not shown on the page. */
	public final ModeSetting menuLast = new ModeSetting("menu_last", "Last category", "all", "all", "new", "hud", "pvp", "visuals",
		"performance", "utility", "more");

	// ---------------------------------------------------------------- HUD style

	private boolean syncingPreset;
	/** The scheme seen last tick: picking a four-colour scheme also picks its accent theme. */
	private String lastScheme;
	public final ModeSetting hudPreset = add(HUD, new ModeSetting("hud_preset", "Preset", "Stellar", HudStyle.PRESETS) {
		@Override
		public void set(String value) {
			super.set(value);
			if (!syncingPreset) HudStyle.applyPreset(get());
		}
	}, "A ready-made look for every HUD element. Changing an option below makes it Custom.");
	public final BooleanSetting hudBackground = add(HUD, new BooleanSetting("hud_background", "Background", true));
	public final ColorSetting hudColor = add(HUD, new ColorSetting("hud_color", "Background colour", Theme.BACKGROUND));
	public final NumberSetting hudOpacity = add(HUD, new NumberSetting("hud_opacity", "Background opacity", 60, 0, 100, 5, "%"));
	public final BooleanSetting hudBorder = add(HUD, new BooleanSetting("hud_border", "Border", false));
	public final ColorSetting hudBorderColor = add(HUD, new ColorSetting("hud_border_color", "Border colour", HUD_BORDER_DEFAULT));
	public final NumberSetting hudBorderWidth = add(HUD, new NumberSetting("hud_border_width", "Border width", 1, 1, 3, 1, "px"));
	public final BooleanSetting hudStrip = add(HUD, new BooleanSetting("hud_strip", "Accent strip on the left", true));
	public final NumberSetting hudRadius = add(HUD, new NumberSetting("hud_radius", "Corner roundness", 1, 0, 8, 1, "px"));
	public final ColorSetting hudText = add(HUD, new ColorSetting("hud_text", "Text colour", Theme.TEXT));
	public final BooleanSetting hudShadow = add(HUD, new BooleanSetting("hud_shadow", "Text shadow", true));
	public final NumberSetting hudScale = add(HUD, new NumberSetting("hud_scale", "Text and element size", 100, 50, 200, 5, "%"),
		"Scales every HUD element, on top of each element's own scale.");
	public final NumberSetting hudPadding = add(HUD, new NumberSetting("hud_padding", "Padding", 0, -2, 6, 1, "px"),
		"Extra room around the text of text elements (FPS, ping, counters...).");

	// ---------------------------------------------------------------- HUD editor

	public final BooleanSetting editorSnap = add(EDITOR, new BooleanSetting("editor_snap", "Snap to edges and elements", true),
		"While you drag, elements catch on the screen edges, the centre and each other. Shift or Alt still places freely.");
	public final NumberSetting editorReach = add(EDITOR, new NumberSetting("editor_reach", "Snap distance", 6, 2, 16, 1, "px"));
	public final BooleanSetting editorGuides = add(EDITOR, new BooleanSetting("editor_guides", "Alignment guides", true));
	public final NumberSetting editorGrid = add(EDITOR, new NumberSetting("editor_grid", "Grid size", 4, 2, 32, 2, "px"),
		"The grid elements snap to while the grid is on.");
	public final NumberSetting editorNudge = add(EDITOR, new NumberSetting("editor_nudge", "Arrow key step", 1, 1, 10, 1, "px"),
		"How far the arrow keys move the selection. Shift moves five times as far.");
	public final BooleanSetting editorTags = add(EDITOR, new BooleanSetting("editor_tags", "Element name tags", true));

	// ---------------------------------------------------------------- title screen

	public final ModeSetting titleBackground = add(TITLE, new ModeSetting("title_background", "Background", BG_ROTATE, BG_ROTATE, "Forest", "Pillars", "Storm", BG_PLAIN, BG_CUSTOM),
		"Rotate fades between the three scenes. Plain is a quiet gradient in your colour scheme. Your picture shows a PNG or JPG from your backgrounds folder (the default scenes show if it is missing).");
	/** The picked file in config/stellar/backgrounds (set by the picker; no row of its own). */
	public final StringSetting titleCustomImage = add(TITLE, new StringSetting("title_custom_image", "Your picture", ""));
	public final ActionSetting titleCustomPick = action("title_custom_pick", "Your picture",
		() -> titleCustomImage.get().isEmpty() ? "Choose..." : shortName(titleCustomImage.get()),
		() -> {
			Minecraft mc = Minecraft.getInstance();
			mc.gui.setScreen(new com.stellarclient.gui.title.BackgroundPickerScreen(mc.gui.screen()));
		}, "Pick one of the pictures in your backgrounds folder.");
	public final ActionSetting titleCustomFolder = action("title_custom_folder", "Backgrounds folder", () -> "Open folder",
		com.stellarclient.gui.title.CustomBackgrounds::openFolder, "Put PNG or JPG pictures here (config/stellar/backgrounds).");
	public final BooleanSetting titleCustomSlideshow = add(TITLE, new BooleanSetting("title_custom_slideshow", "Slideshow of the whole folder", false),
		"Fades from one of your pictures to the next.");
	public final NumberSetting titleCustomSeconds = add(TITLE, new NumberSetting("title_custom_seconds", "Each picture stays", 20, 5, 120, 5, " s"));
	public final NumberSetting titleCustomBlur = add(TITLE, new NumberSetting("title_custom_blur", "Picture blur", 0, 0, 100, 5, "%"));
	public final NumberSetting titleCustomDim = add(TITLE, new NumberSetting("title_custom_dim", "Darken the picture", 15, 0, 80, 5, "%"),
		"Makes the menu easier to read over a bright picture.");
	public final BooleanSetting titleParallax = add(TITLE, new BooleanSetting("title_parallax", "Background follows the mouse", true));
	public final BooleanSetting titlePlayer = add(TITLE, new BooleanSetting("title_player", "Your player", true));
	public final BooleanSetting titlePractice = add(TITLE, new BooleanSetting("title_practice", "Practice Hub button", true));
	public final BooleanSetting titleStore = add(TITLE, new BooleanSetting("title_store", "Stellar Store button", true));
	public final BooleanSetting titleQuick = add(TITLE, new BooleanSetting("title_quick", "Quick icons (top right)", true));
	public final BooleanSetting titleServer = add(TITLE, new BooleanSetting("title_server", "Last server card", true));
	public final BooleanSetting titleNews = add(TITLE, new BooleanSetting("title_news", "What's new card", true));

	// ---------------------------------------------------------------- pause menu

	public final NumberSetting pauseDim = add(PAUSE, new NumberSetting("pause_dim", "Darkness", 72, 20, 90, 2, "%"));
	public final BooleanSetting pauseMark = add(PAUSE, new BooleanSetting("pause_mark", "Large Stellar mark", true));
	public final BooleanSetting pauseEditHud = add(PAUSE, new BooleanSetting("pause_edit_hud", "Edit HUD button", true));
	public final BooleanSetting pauseQuick = add(PAUSE, new BooleanSetting("pause_quick", "Quick icons (top right)", true));
	public final BooleanSetting pauseLinks = add(PAUSE, new BooleanSetting("pause_links", "Minecraft links row", true),
		"Advancements, Statistics, World Options, Friends, Player Reporting and feedback.");

	public CustomizeModule() {
		super("customize", "Customize", "Themes, menu size and layout, one style for the whole HUD, and what the title and pause menus show.",
			Category.SETTINGS, true);
		add(menuLast);
		accent.setUsable(customAccent::get);
		accent2.setUsable(customAccent::get);
		hudColor.setUsable(hudBackground::get);
		hudOpacity.setUsable(hudBackground::get);
		hudBorderColor.setUsable(hudBorder::get);
		hudBorderWidth.setUsable(hudBorder::get);
		hudStrip.setUsable(hudBackground::get);
		editorReach.setUsable(editorSnap::get);
		titleParallax.setUsable(() -> !titleBackground.is(BG_PLAIN));
		for (Setting<?> s : new Setting<?>[] {titleCustomPick, titleCustomSlideshow, titleCustomBlur, titleCustomDim}) s.setUsable(() -> titleBackground.is(BG_CUSTOM));
		titleCustomSeconds.setUsable(() -> titleBackground.is(BG_CUSTOM) && titleCustomSlideshow.get());
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	/** The page lists the options that already lived in Stellar Settings beside the new ones they belong with. */
	@Override
	public List<Setting<?>> pageSettings() {
		StellarSettingsModule s = Modules.SETTINGS;
		List<Setting<?>> out = new ArrayList<>();
		for (Setting<?> each : settings()) {
			if (each == menuLast) continue;
			out.add(each);
			if (each == scheme) out.add(s.theme);
			if (each == roundness) out.add(s.smoothShapes);
			if (each == blurStrength) out.add(s.menuBlur);
			if (each == animSpeed) {
				out.add(s.animations);
				out.add(s.reduceMotion);
			}
			if (each == hudPadding) out.add(s.themeHud);
			if (each == titleBackground) {
				out.add(titleCustomPick);
				out.add(titleCustomFolder);
			}
		}
		return out;
	}

	@Override
	public void tick(Minecraft mc) {
		// The preset name follows the values: "Custom" once they differ, the preset's name when they match one again.
		String preset = hudPreset.get();
		if (!HudStyle.matches(preset)) {
			String now = HudStyle.CUSTOM;
			for (String p : HudStyle.PRESETS) if (HudStyle.matches(p)) now = p;
			if (!now.equals(preset)) {
				syncingPreset = true;
				hudPreset.set(now);
				syncingPreset = false;
			}
		}
		String nowScheme = scheme.get();
		if (lastScheme != null && !lastScheme.equals(nowScheme)) {
			UiTheme.Palette p = UiTheme.Palette.byName(nowScheme);
			if (p.accentTheme != null && !customAccent.get()) Modules.SETTINGS.theme.set(p.accentTheme);
		}
		lastScheme = nowScheme;
		UiTheme.use(false);
	}

	private static ActionSetting action(String id, String name, java.util.function.Supplier<String> label, Runnable run, String hint) {
		ActionSetting a = new ActionSetting(id, name, label, run);
		a.setSection(TITLE);
		a.setHint(hint);
		return a;
	}

	/** A file name short enough for a button. */
	private static String shortName(String file) {
		int dot = file.lastIndexOf('.');
		String base = dot > 0 ? file.substring(0, dot) : file;
		return base.length() > 18 ? base.substring(0, 17) + "..." : base;
	}

	/** The Stellar menu size the player picked: 0 for Auto, else 1 to 6. */
	public int chosenScale() {
		String v = uiScale.get();
		return v.equals("Auto") ? 0 : v.charAt(0) - '0';
	}

	@Override
	public int previewHeight() {
		return 80;
	}

	/** A few HUD elements in the global style, so the HUD options show as they change. */
	@Override
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
		HudStyle.forceGlobal = true;
		try {
			int cy = y + 6;
			float s = Math.max(0.5f, Math.min(1.5f, HudStyle.scale()));
			for (String id : new String[] {"fps", "cps", "ping", "clock", "keystrokes"}) {
				if (!(Modules.byId(id) instanceof HudModule m) || !StellarHud.MODULES.contains(m)) continue;
				int mw = Math.round(m.unscaledWidth(mc) * s);
				int mh = Math.round(m.unscaledHeight(mc) * s);
				if (cy + mh > y + h - 2 || mw > w - 8) continue;
				m.drawAt(g, mc, x + (w - mw) / 2, cy, s);
				cy += mh + 4;
			}
		} finally {
			HudStyle.forceGlobal = false;
		}
	}
}
