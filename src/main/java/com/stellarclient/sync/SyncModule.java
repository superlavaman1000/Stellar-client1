package com.stellarclient.sync;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Stellar Sync: your settings, profiles, waypoints, wardrobe and statistics backed up to your account. */
public class SyncModule extends Module {
	public final BooleanSetting auto = add(new BooleanSetting("auto", "Back up automatically", false));

	public SyncModule() {
		super("sync", "Stellar Sync", "Back up your settings, HUD, profiles, waypoints, wardrobe and statistics, and restore them anywhere.",
			Category.SETTINGS, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new SyncScreen(parent);
	}

	@Override
	public void tick(Minecraft mc) {
		StellarSync.tick(mc);
	}
}
