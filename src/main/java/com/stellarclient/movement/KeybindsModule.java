package com.stellarclient.movement;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import net.minecraft.client.gui.screens.Screen;

/** Opens the keybind search: every key in one list, conflicts marked in red. */
public class KeybindsModule extends Module {
	public KeybindsModule() {
		super("keybinds", "Keybinds", "Search every keybind, spot keys bound twice and rebind them in one place.", Category.MOVEMENT, true);
	}

	@Override
	public boolean hasToggle() {
		return false;
	}

	@Override
	public Screen screen(Screen parent) {
		return new KeybindsScreen(parent);
	}
}
