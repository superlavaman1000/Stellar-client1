package com.stellarclient;

import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.StellarConfig;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.hud.Stats;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.input.Keybinds;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.pvp.CombatTracker;
import com.stellarclient.social.Notifications;
import com.stellarclient.social.SocialClient;
import com.stellarclient.social.SocialCommands;
import com.stellarclient.social.SocialScreen;
import net.minecraft.client.Minecraft;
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
	public static KeyMapping OPEN_SOCIAL;
	public static KeyMapping OPEN_ORBIT;
	public static KeyMapping OPEN_MAP;
	private static boolean started;

	/** Server (or singleplayer) we were on last tick, to notice joins for Stellar Profiles. */
	private static String lastServer;

	@Override
	public void onInitializeClient() {
		StellarConfig.load();
		StellarHud.register();
		com.stellarclient.serverhud.ServerHud.register();
		// Stellar PvP resource pack (low fire, ring hotbar attack indicator); off until picked in Resource Packs
		// The older Fabric API call on 1.21, 1.21.2, 1.21.9 and 1.21.10.
		//? if <=1.21.2 || >1.21.4 <1.21.11 {
		/*FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent(mod -> net.fabricmc.fabric.api.resource.ResourceManagerHelper.registerBuiltinResourcePack(
			net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "stellar_pvp"), mod,
			net.minecraft.network.chat.Component.literal("Stellar PvP"),
			net.fabricmc.fabric.api.resource.ResourcePackActivationType.NORMAL));
		*///?} else if >=1.21.6 && <1.21.9 {
		/*FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent(mod -> net.fabricmc.fabric.api.resource.ResourceManagerHelper.registerBuiltinResourcePack(
			net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "stellar_pvp"), mod,
			net.minecraft.network.chat.Component.literal("Stellar PvP"),
			net.fabricmc.fabric.api.resource.ResourcePackActivationType.NORMAL));
		*///?} else {
		FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent(mod -> net.fabricmc.fabric.api.resource.v1.ResourceLoader.registerBuiltinPack(
			net.minecraft.resources.Identifier.fromNamespaceAndPath(MOD_ID, "stellar_pvp"), mod,
			net.minecraft.network.chat.Component.literal("Stellar PvP"),
			net.fabricmc.fabric.api.resource.v1.pack.PackActivationType.NORMAL));
		//?}
		Modules.CROSSHAIR.register();
		Modules.CROSSHAIR_INDICATORS.register();
		Modules.VISUAL_AUDIO.register();
		Modules.BOW_CHARGE.register();
		com.stellarclient.cosmetics.Auras.register();
		CombatTracker.register();
		Wardrobe.load();
		com.stellarclient.cosmetics.CosmeticModels.prepare();
		com.stellarclient.emotes.EmoteStage.prepare();
		//? if <1.21.2 {
		/*net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer player) {
				helper.register(new com.stellarclient.cosmetics.CosmeticsLayer(player));
			}
		});
		*///?} else {
		//? if =1.21.2 {
		/*net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer avatar) {
		*///?} else if >=1.21.6 && <1.21.9 {
		/*net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer avatar) {
		*///?} else {
		net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			if (renderer instanceof net.minecraft.client.renderer.entity.player.AvatarRenderer<?> avatar) {
		//?}
				@SuppressWarnings("unchecked")
				net.minecraft.client.renderer.entity.RenderLayerParent<net.minecraft.client.renderer.entity.state.AvatarRenderState, net.minecraft.client.model.player.PlayerModel> parent =
					(net.minecraft.client.renderer.entity.RenderLayerParent<net.minecraft.client.renderer.entity.state.AvatarRenderState, net.minecraft.client.model.player.PlayerModel>) (Object) avatar;
				helper.register(new com.stellarclient.cosmetics.CosmeticsLayer(parent));
			}
		});
		//?}
		com.stellarclient.badges.Badges.load();
		com.stellarclient.data.ServerRules.load();
		com.stellarclient.data.ServerRules.register();
		com.stellarclient.data.Links.load();
		SocialClient.loadAddress();
		Notifications.register();
		com.stellarclient.performance.StellarBoost.register();
		com.stellarclient.gui.title.MenuTransitions.register();
		com.stellarclient.configs.ConfigsEntry.register();
		com.stellarclient.connection.ServerVersionButtons.register();
		com.stellarclient.focus.FocusModule.register();
		com.stellarclient.streamer.StreamerChat.register();
		com.stellarclient.chat.StellarChat.register();
		com.stellarclient.chat.ChatFilter.register();
		com.stellarclient.pvp.DamageIndicatorsModule.register();
		com.stellarclient.waypoints.WaypointMarkersModule.register();
		com.stellarclient.visual.BlockOutlineModule.register();
		com.stellarclient.visual.TntTimerModule.register();
		com.stellarclient.qol.LightOverlayModule.register();
		com.stellarclient.pvp.JumpResetModule.register();
		com.stellarclient.waypoints.TrapAreas.register();
		com.stellarclient.performance.TweaksModule.register();
		com.stellarclient.social.RecentPlayers.register();
		com.stellarclient.hud.HudLayouts.register();
		com.stellarclient.inventory.InventoryTools.register();
		com.stellarclient.stats.StellarStats.register();
		com.stellarclient.studio.StudioCommands.register();
		com.stellarclient.ui.StellarUi.init();
		com.stellarclient.practice.PracticeCommands.register();
		SocialCommands.register();
		com.stellarclient.waypoints.WaypointCommands.register();

		OPEN_MENU = KeyMappingHelper.registerKeyMapping(Keybinds.MENU);
		KeyMappingHelper.registerKeyMapping(Modules.ZOOM.key);
		OPEN_SOCIAL = KeyMappingHelper.registerKeyMapping(Keybinds.SOCIAL);
		OPEN_ORBIT = KeyMappingHelper.registerKeyMapping(Keybinds.ORBIT);
		OPEN_MAP = KeyMappingHelper.registerKeyMapping(Keybinds.MAP);
		KeyMappingHelper.registerKeyMapping(Keybinds.MINIMAP_ZOOM_IN);
		KeyMappingHelper.registerKeyMapping(Keybinds.MINIMAP_ZOOM_OUT);
		KeyMappingHelper.registerKeyMapping(Modules.FREELOOK.key);
		KeyMappingHelper.registerKeyMapping(Modules.EMOTES.key);
		KeyMappingHelper.registerKeyMapping(Modules.AUTO_WALK.key);
		KeyMappingHelper.registerKeyMapping(Modules.COPY_COORDINATES.key);
		KeyMappingHelper.registerKeyMapping(com.stellarclient.pvp.NametagPopsModule.RESET);
		KeyMappingHelper.registerKeyMapping(com.stellarclient.music.CustomMusicModule.SKIP);
		com.stellarclient.map.MapScanner.register();
		com.stellarclient.cosmetics.sky.SkyRender.register();

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (OPEN_MENU.consumeClick()) {
				// Feather-style: Right Shift opens the HUD editor; its STELLAR SETTINGS button opens the mod menu.
				if (mc.gui.screen() == null) mc.gui.setScreen(new com.stellarclient.gui.HudEditorScreen(null, null));
			}
			while (OPEN_ORBIT.consumeClick()) {
				if (mc.gui.screen() == null && mc.player != null) mc.gui.setScreen(new com.stellarclient.orbit.OrbitScreen());
			}
			while (OPEN_MAP.consumeClick()) {
				if (mc.gui.screen() != null || mc.player == null) continue;
				// a server that forbids minimaps means this one too
				if (com.stellarclient.data.ServerRules.allows("minimap")) mc.gui.setScreen(new com.stellarclient.map.WorldMapScreen());
				else com.stellarclient.social.Notifications.toast("World Map", "Off on " + com.stellarclient.data.ServerRules.currentName() + ": its rules don't allow maps.", 0xFFFACC15);
			}
			while (OPEN_SOCIAL.consumeClick()) {
				if (mc.gui.screen() == null) mc.gui.setScreen(new SocialScreen(null));
			}
			if (!started) {
				started = true;
				SocialClient.start();
			}
			Stats.tick(mc);
			com.stellarclient.data.ServerRules.tick(mc);
			for (Module module : Modules.all()) module.tick(mc);
			Keybinds.tick(mc);
			String server = com.stellarclient.config.Profiles.currentKey(mc);
			if (server != null && !server.equals(lastServer)) com.stellarclient.config.Profiles.onJoin(mc);
			if (!java.util.Objects.equals(server, lastServer)) SocialClient.updatePresence(server);
			lastServer = server;
		});

		LOGGER.info("Stellar Client {} loaded. Light Years Ahead.", VERSION);
	}
}
