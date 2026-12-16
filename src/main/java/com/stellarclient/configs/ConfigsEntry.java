package com.stellarclient.configs;

import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

/** Puts a "Stellar Configs" button on Minecraft's own Options screen, top left. */
public final class ConfigsEntry {
	private ConfigsEntry() {
	}

	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			if (!(screen instanceof OptionsScreen)) return;
			Button b = Button.builder(Component.literal("Stellar Configs"), btn -> Minecraft.getInstance().gui.setScreen(new ConfigsScreen(screen)))
				.bounds(6, 6, 96, 20)
				.tooltip(Tooltip.create(Component.literal("Save and load your keybinds, resource packs, Stellar mods and game settings, or download a public config")))
				.build();
			Screens.getWidgets(screen).add(b);
		});
	}
}
