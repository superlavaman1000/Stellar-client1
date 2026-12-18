package com.stellarclient.settings;

import com.stellarclient.hud.StellarTheme;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Client-wide options: theme, menu effects. Always on. */
public class StellarSettingsModule extends Module {
	public final ModeSetting theme = add(new ModeSetting("theme", "Accent theme", "Nebula", StellarTheme.names()));
	public final BooleanSetting themeHud = add(new BooleanSetting("theme_hud", "Use theme colors on the HUD", true));
	public final BooleanSetting animations = add(new BooleanSetting("animations", "Menu animations", true));
	public final BooleanSetting uiSounds = add(new BooleanSetting("ui_sounds", "Stellar interface sounds", true));
	public final BooleanSetting clickEffects = add(new BooleanSetting("click_effects", "Click effects (sparks and rings)", true));
	public final BooleanSetting titleScreen = add(new BooleanSetting("title_screen", "Stellar title screen", true));
	/** Stellar's own Esc menu instead of Minecraft's (off = the vanilla pause screen). */
	public final BooleanSetting pauseScreen = add(new BooleanSetting("pause_screen", "Stellar pause menu", true));
	/** Blurs the world (or title background) behind Stellar menus. */
	public final BooleanSetting menuBlur = add(new BooleanSetting("menu_blur", "Menu blur", true));
	/** Everything appears instantly: no slides, fades, springs or parallax. */
	public final BooleanSetting reduceMotion = add(new BooleanSetting("reduce_motion", "Reduce motion", false));
	/** Loudness of Stellar's interface sounds (they also follow Minecraft's own "Interface" volume slider). */
	public final NumberSetting uiVolume = add(new NumberSetting("ui_volume", "Interface sound volume", 100, 0, 100, 5, "%"));
	public final BooleanSetting hoverSounds = add(new BooleanSetting("hover_sounds", "Hover and typing sounds", false));
	/** Anti-aliased rounded shapes drawn by a shader; off falls back to simple blocky corners. */
	public final BooleanSetting smoothShapes = add(new BooleanSetting("smooth_shapes", "Smooth shapes (switch off if menus look broken)", true));

	public StellarSettingsModule() {
		super("stellar_settings", "Stellar Settings", "Theme and menu options for the whole client.", Category.SETTINGS, true);
	}

	{
		theme.setSection("Theme");
		themeHud.setSection("Theme");
		for (com.stellarclient.setting.Setting<?> s : java.util.List.of(animations, reduceMotion, menuBlur, smoothShapes)) s.setSection("Menus");
		for (com.stellarclient.setting.Setting<?> s : java.util.List.of(uiSounds, uiVolume, hoverSounds, clickEffects)) s.setSection("Sounds and effects");
		titleScreen.setSection("Screens");
		pauseScreen.setSection("Screens");
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public void tick(Minecraft mc) {
		com.stellarclient.ui.UiTheme.use(false); // the accent (this theme, or a custom one) and the colour scheme
	}

	@Override
	public int previewHeight() {
		return 30;
	}

	@Override
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
		StellarTheme t = StellarTheme.byName(theme.get());
		com.stellarclient.ui.UiTheme.use(false); // so the preview updates the moment you click
		int sw = (w - 8) / StellarTheme.values().length;
		for (int i = 0; i < StellarTheme.values().length; i++) {
			StellarTheme each = StellarTheme.values()[i];
			int sx = x + 4 + i * sw;
			g.fillGradient(sx + 1, y + 4, sx + sw - 1, y + h - 12, each.primary, each.secondary);
			if (each == t) g.outline(sx, y + 3, sw, h - 14, Theme.TEXT);
			g.centeredText(mc.font, each.displayName.substring(0, Math.min(4, each.displayName.length())), sx + sw / 2, y + h - 10,
				each == t ? Theme.TEXT : Theme.TEXT_FAINT);
		}
	}
}
