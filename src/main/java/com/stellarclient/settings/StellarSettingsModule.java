package com.stellarclient.settings;

import com.stellarclient.hud.StellarTheme;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Client-wide options: theme, menu effects. Always on. */
public class StellarSettingsModule extends Module {
	public final ModeSetting theme = add(new ModeSetting("theme", "Theme", "Nebula", StellarTheme.names()));
	public final BooleanSetting themeHud = add(new BooleanSetting("theme_hud", "Use theme colors on the HUD", true));
	public final BooleanSetting starfield = add(new BooleanSetting("starfield", "Starfield behind menus", true));
	public final BooleanSetting animations = add(new BooleanSetting("animations", "Menu animations", true));
	public final BooleanSetting uiSounds = add(new BooleanSetting("ui_sounds", "Stellar interface sounds", true));
	public final BooleanSetting clickEffects = add(new BooleanSetting("click_effects", "Click effects (sparks and rings)", true));
	public final BooleanSetting titleScreen = add(new BooleanSetting("title_screen", "Stellar title screen", true));

	public StellarSettingsModule() {
		super("stellar_settings", "Stellar Settings", "Theme and menu options for the whole client.", Category.SETTINGS, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public void tick(Minecraft mc) {
		Theme.apply(StellarTheme.byName(theme.get()));
	}

	@Override
	public int previewHeight() {
		return 30;
	}

	@Override
	public void drawPreview(GuiGraphicsExtractor g, Minecraft mc, int x, int y, int w, int h) {
		StellarTheme t = StellarTheme.byName(theme.get());
		Theme.apply(t); // so the preview updates the moment you click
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
