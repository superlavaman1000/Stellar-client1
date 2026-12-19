package com.stellarclient.sound;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.gui.screens.Screen;

/**
 * The one place for every Stellar sound. It owns the settings no other module had (the Stellar master volume,
 * the interface sound pack, and an on/off switch and volume per kind of sound); everything else on the Sounds
 * page is the other modules' own settings, shown again, so both places always agree.
 */
public class SoundsModule extends Module {
	public static final String[] PACKS = {"Stellar", "Soft", "Clicky", "Retro"};

	/** Multiplies every sound Stellar plays (Minecraft's own volume sliders still apply on top). */
	public final NumberSetting master = add(new NumberSetting("master", "Stellar volume", 100, 0, 100, 5, "%"));
	public final ModeSetting uiPack = add(new ModeSetting("ui_pack", "Interface sound pack", "Stellar", PACKS));
	public final BooleanSetting combat = add(new BooleanSetting("combat", "Combat sounds", true));
	public final NumberSetting combatVolume = add(new NumberSetting("combat_volume", "Combat volume", 100, 0, 100, 5, "%"));
	public final BooleanSetting alerts = add(new BooleanSetting("alerts", "Alert sounds", true));
	public final NumberSetting alertsVolume = add(new NumberSetting("alerts_volume", "Alert volume", 100, 0, 100, 5, "%"));
	public final BooleanSetting notifications = add(new BooleanSetting("notifications", "Chat and notification sounds", true));
	public final NumberSetting notificationsVolume = add(new NumberSetting("notifications_volume", "Chat and notification volume", 100, 0, 100, 5, "%"));

	public SoundsModule() {
		super("sounds", "Sounds", "Every Stellar sound in one place: volumes, on/off per kind, previews and interface sound packs.",
			Category.SETTINGS, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new SoundsScreen(parent);
	}
}
