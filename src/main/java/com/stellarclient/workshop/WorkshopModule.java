package com.stellarclient.workshop;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import net.minecraft.client.gui.screens.Screen;

/** Stellar Workshop: share and install HUD layouts, crosshairs, themes and configs. */
public class WorkshopModule extends Module {
	public WorkshopModule() {
		super("workshop", "Stellar Workshop", "Browse, install and share HUD layouts, crosshairs, themes and whole configs.", Category.PROFILES, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new WorkshopScreen(parent);
	}
}
