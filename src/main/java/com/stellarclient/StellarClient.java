package com.stellarclient;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.cosmetics.CosmeticsLayer;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.CombatTracker;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import com.stellarclient.social.SocialCommands;
import com.stellarclient.social.SocialScreen;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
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
	public static KeyMapping OPEN_SOCIAL;
	public static KeyMapping OPEN_ORBIT;
	public static KeyMapping OPEN_MAP;
	private static boolean started;

	/** Server (or singleplayer) we were on last tick, to notice joins for Stellar Profiles. */
	private static String lastServer;

	/** Module keybinds currently held, so a held key toggles once. */
	private static final Set<Module> HELD = new HashSet<>();

	@Override
	public void onInitializeClient() {
		StellarConfig.load();
		StellarHud.register();
		Modules.CROSSHAIR.register();
		CombatTracker.register();
		Wardrobe.load();
		Notifications.register();
		com.stellarclient.performance.StellarBoost.register();
		com.stellarclient.focus.FocusModule.register();
		com.stellarclient.streamer.StreamerChat.register();
		com.stellarclient.chat.StellarChat.register();
		com.stellarclient.chat.ChatFilter.register();
		com.stellarclient.pvp.DamageIndicatorsModule.register();
		com.stellarclient.performance.TweaksModule.register();
		com.stellarclient.social.RecentPlayers.register();
		com.stellarclient.hud.HudLayouts.register();
		com.stellarclient.inventory.InventoryTools.register();
		com.stellarclient.stats.StellarStats.register();
		com.stellarclient.studio.StudioCommands.register();
		com.stellarclient.practice.PracticeCommands.register();
		SocialCommands.register();
		com.stellarclient.waypoints.WaypointCommands.register();
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof AvatarRenderer<?> avatar) {
				@SuppressWarnings("unchecked")
				RenderLayerParent<AvatarRenderState, PlayerModel> parent = (RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) avatar;
				helper.register(new CosmeticsLayer(parent));
			}
		});

		KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
		OPEN_MENU = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.stellar.menu", InputConstants.KEY_RSHIFT, category));
		Modules.ZOOM.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.stellar.zoom", InputConstants.KEY_C, category));
		OPEN_SOCIAL = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.stellar.social", InputConstants.KEY_O, category));
		OPEN_ORBIT = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.stellar.orbit", InputConstants.KEY_Z, category));
		OPEN_MAP = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.stellar.world_map", InputConstants.KEY_M, category));
		Modules.FREELOOK.key = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.stellar.freelook", InputConstants.KEY_LALT, category));
		com.stellarclient.map.MapScanner.register();

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (OPEN_MENU.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new StellarMenuScreen(null));
			}
			while (OPEN_ORBIT.consumeClick()) {
				if (mc.gui.screen() == null && mc.player != null) mc.gui.setScreen(new com.stellarclient.orbit.OrbitScreen());
			}
			while (OPEN_MAP.consumeClick()) {
				if (mc.gui.screen() == null && mc.player != null) mc.gui.setScreen(new com.stellarclient.map.WorldMapScreen());
			}
			while (OPEN_SOCIAL.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new SocialScreen(null));
			}
			if (!started) {
				started = true;
				SocialClient.start();
			}
			Stats.tick(mc);
			for (Module module : Modules.all()) module.tick(mc);
			pollModuleKeybinds(mc);
			String server = com.stellarclient.config.Profiles.currentKey(mc);
			if (server != null && !server.equals(lastServer)) com.stellarclient.config.Profiles.onJoin(mc);
			if (!java.util.Objects.equals(server, lastServer)) SocialClient.updatePresence(server);
			lastServer = server;
		});

		LOGGER.info("Stellar Client {} loaded. Light Years Ahead.", VERSION);
	}

	private static void pollModuleKeybinds(Minecraft mc) {
		boolean changed = false;
		for (Module module : Modules.all()) {
			if (module.keybind == Module.NO_KEY) continue;
			boolean down = InputConstants.isKeyDown(module.keybind);
			if (down && HELD.add(module) && mc.gui.screen() == null) {
				module.toggle();
				changed = true;
			} else if (!down) {
				HELD.remove(module);
			}
		}
		if (changed) StellarConfig.save();
	}
}
