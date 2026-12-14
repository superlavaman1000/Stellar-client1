package com.stellarclient;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.hud.StellarHud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class StellarClient implements ClientModInitializer {
	public static final String MOD_ID = "stellar";
	public static final Logger LOGGER = LoggerFactory.getLogger("Stellar Client");
	public static final String VERSION = FabricLoader.getInstance()
		.getModContainer(MOD_ID)
		.map(c -> c.getMetadata().getVersion().getFriendlyString())
		.orElse("dev");

	public static KeyMapping OPEN_MENU;

	@Override
	public void onInitializeClient() {
		StellarConfig.load();
		StellarHud.register();

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		OPEN_MENU = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.stellar.menu", InputConstants.KEY_RSHIFT, category));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (OPEN_MENU.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new StellarMenuScreen(null));
			}
		});

		LOGGER.info("Stellar Client {} loaded. Light Years Ahead.", VERSION);
	}
}
