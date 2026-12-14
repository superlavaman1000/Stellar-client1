package com.stellarclient;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.hud.StellarHud;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class StellarClient implements ClientModInitializer {
	public static final String MOD_ID = "stellar";
	public static final Logger LOGGER = LoggerFactory.getLogger("Stellar Client");

	@Override
	public void onInitializeClient() {
		StellarConfig.load();
		StellarHud.register();
		LOGGER.info("Stellar Client loaded. Light Years Ahead.");
	}
}
