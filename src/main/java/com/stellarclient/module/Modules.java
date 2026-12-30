package com.stellarclient.module;

import com.stellarclient.cosmetics.CosmeticsModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.focus.FocusModule;
import com.stellarclient.movement.ToggleKeyModule;
import com.stellarclient.streamer.StreamerModule;
import com.stellarclient.performance.BoostModule;
import com.stellarclient.pvp.CrosshairModule;
import com.stellarclient.settings.StellarSettingsModule;
import com.stellarclient.social.SocialModule;
import com.stellarclient.visual.FullbrightModule;
import com.stellarclient.visual.ItemViewModule;
import com.stellarclient.visual.OverlaysModule;
import com.stellarclient.visual.ZoomModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Every module in Stellar Client, in menu order. New feature modules get added here. */
public final class Modules {
	public static final StellarSettingsModule SETTINGS = new StellarSettingsModule();
	public static final com.stellarclient.settings.CustomizeModule CUSTOMIZE = new com.stellarclient.settings.CustomizeModule();
	public static final CrosshairModule CROSSHAIR = new CrosshairModule();
	public static final com.stellarclient.pvp.CrosshairIndicatorsModule CROSSHAIR_INDICATORS = new com.stellarclient.pvp.CrosshairIndicatorsModule();
	public static final com.stellarclient.pvp.BowChargeModule BOW_CHARGE = new com.stellarclient.pvp.BowChargeModule();
	public static final com.stellarclient.pvp.HitboxesModule HITBOXES = new com.stellarclient.pvp.HitboxesModule();
	public static final ZoomModule ZOOM = new ZoomModule();
	public static final com.stellarclient.visual.FreeLookModule FREELOOK = new com.stellarclient.visual.FreeLookModule();
	public static final com.stellarclient.visual.HungerOverlayModule HUNGER_OVERLAY = new com.stellarclient.visual.HungerOverlayModule();
	public static final com.stellarclient.pvp.NametagPopsModule NAMETAG_POPS = new com.stellarclient.pvp.NametagPopsModule();
	public static final com.stellarclient.tiers.TierTaggerModule TIER_TAGGER = new com.stellarclient.tiers.TierTaggerModule();
	public static final FullbrightModule FULLBRIGHT = new FullbrightModule();
	public static final com.stellarclient.visual.NoFogModule NO_FOG = new com.stellarclient.visual.NoFogModule();
	public static final com.stellarclient.visual.WorldLookModule WORLD_LOOK = new com.stellarclient.visual.WorldLookModule();
	public static final com.stellarclient.visual.LocatorHeadsModule LOCATOR_HEADS = new com.stellarclient.visual.LocatorHeadsModule();
	public static final com.stellarclient.visual.ClearWaterModule CLEAR_WATER = new com.stellarclient.visual.ClearWaterModule();
	public static final com.stellarclient.visual.ClearLavaModule CLEAR_LAVA = new com.stellarclient.visual.ClearLavaModule();
	public static final OverlaysModule OVERLAYS = new OverlaysModule();
	public static final ItemViewModule ITEM_VIEW = new ItemViewModule();
	public static final ToggleKeyModule TOGGLE_SPRINT = new ToggleKeyModule("toggle_sprint", "Toggle Sprint",
		"Tap sprint once to keep sprinting; tap again to stop.", o -> o.keySprint);
	public static final ToggleKeyModule TOGGLE_SNEAK = new ToggleKeyModule("toggle_sneak", "Toggle Sneak",
		"Tap sneak once to keep sneaking; tap again to stop.", o -> o.keyShift);

	public static final com.stellarclient.visual.CameraModule CAMERA = new com.stellarclient.visual.CameraModule();
	public static final com.stellarclient.movement.KeybindsModule KEYBINDS = new com.stellarclient.movement.KeybindsModule();
	public static final CosmeticsModule COSMETICS = new CosmeticsModule();
	public static final com.stellarclient.emotes.EmotesModule EMOTES = new com.stellarclient.emotes.EmotesModule();
	public static final com.stellarclient.badges.BadgesModule BADGES = new com.stellarclient.badges.BadgesModule();
	public static final SocialModule SOCIAL = new SocialModule();
	public static final BoostModule BOOST = new BoostModule();
	public static final StreamerModule STREAMER = new StreamerModule();
	public static final FocusModule FOCUS = new FocusModule();
	public static final com.stellarclient.performance.TweaksModule TWEAKS = new com.stellarclient.performance.TweaksModule();
	public static final com.stellarclient.performance.BackgroundFpsModule BACKGROUND_FPS = new com.stellarclient.performance.BackgroundFpsModule();
	/** Listed on 1.21.x only (26.1 and newer have borderless fullscreen built in). */
	public static final com.stellarclient.performance.BorderlessModule BORDERLESS = new com.stellarclient.performance.BorderlessModule();
	public static final com.stellarclient.chat.ChatModule CHAT = new com.stellarclient.chat.ChatModule();
	public static final com.stellarclient.chat.AutoTextModule AUTO_TEXT = new com.stellarclient.chat.AutoTextModule();
	public static final com.stellarclient.chat.AbilityKeysModule ABILITY_KEYS = new com.stellarclient.chat.AbilityKeysModule();
	public static final com.stellarclient.connection.AutoReconnectModule AUTO_RECONNECT = new com.stellarclient.connection.AutoReconnectModule();
	public static final com.stellarclient.connection.SmartDisconnectModule SMART_DISCONNECT = new com.stellarclient.connection.SmartDisconnectModule();
	public static final com.stellarclient.connection.ServerVersionModule SERVER_VERSION = new com.stellarclient.connection.ServerVersionModule();
	public static final com.stellarclient.pvp.PvpOptimizerModule PVP_OPTIMIZER = new com.stellarclient.pvp.PvpOptimizerModule();
	public static final com.stellarclient.pvp.ShieldColorsModule SHIELD_COLORS = new com.stellarclient.pvp.ShieldColorsModule();
	public static final com.stellarclient.pvp.ShieldFixesModule SHIELD_FIXES = new com.stellarclient.pvp.ShieldFixesModule();
	public static final com.stellarclient.pvp.LowerShieldModule LOWER_SHIELD = new com.stellarclient.pvp.LowerShieldModule();
	public static final com.stellarclient.pvp.PvpEngineModule PVP_ENGINE = new com.stellarclient.pvp.PvpEngineModule();
	public static final com.stellarclient.pvp.HitColorModule HIT_COLOR = new com.stellarclient.pvp.HitColorModule();
	public static final com.stellarclient.pvp.DamageIndicatorsModule DAMAGE_INDICATORS = new com.stellarclient.pvp.DamageIndicatorsModule();
	public static final com.stellarclient.pvp.HitEffectsModule HIT_EFFECTS = new com.stellarclient.pvp.HitEffectsModule();
	public static final com.stellarclient.pvp.PotionAlertsModule POTION_ALERTS = new com.stellarclient.pvp.PotionAlertsModule();
	public static final com.stellarclient.pvp.KillEffectsModule KILL_EFFECTS = new com.stellarclient.pvp.KillEffectsModule();
	public static final com.stellarclient.inventory.InventoryModule INVENTORY = new com.stellarclient.inventory.InventoryModule();
	public static final com.stellarclient.inventory.HotbarModule HOTBAR = new com.stellarclient.inventory.HotbarModule();
	public static final com.stellarclient.inventory.ScrollableTooltipsModule SCROLLABLE_TOOLTIPS = new com.stellarclient.inventory.ScrollableTooltipsModule();
	public static final com.stellarclient.inventory.InventoryStyleModule INVENTORY_STYLE = new com.stellarclient.inventory.InventoryStyleModule();
	public static final com.stellarclient.inventory.KitsModule KITS = new com.stellarclient.inventory.KitsModule();
	public static final com.stellarclient.practice.PracticeModule PRACTICE = new com.stellarclient.practice.PracticeModule();
	public static final com.stellarclient.studio.StudioModule STUDIO = new com.stellarclient.studio.StudioModule();
	public static final com.stellarclient.insights.InsightsModule INSIGHTS = new com.stellarclient.insights.InsightsModule();
	public static final com.stellarclient.sync.SyncModule SYNC = new com.stellarclient.sync.SyncModule();
	public static final com.stellarclient.workshop.WorkshopModule WORKSHOP = new com.stellarclient.workshop.WorkshopModule();
	public static final com.stellarclient.stats.StatisticsModule STATISTICS = new com.stellarclient.stats.StatisticsModule();
	public static final com.stellarclient.world.DeathWaypointsModule DEATH_WAYPOINTS = new com.stellarclient.world.DeathWaypointsModule();
	public static final com.stellarclient.waypoints.WaypointMarkersModule WAYPOINT_MARKERS = new com.stellarclient.waypoints.WaypointMarkersModule();
	public static final com.stellarclient.visual.ChunkBordersModule CHUNK_BORDERS = new com.stellarclient.visual.ChunkBordersModule();
	public static final com.stellarclient.visual.BlockOutlineModule BLOCK_OUTLINE = new com.stellarclient.visual.BlockOutlineModule();
	public static final com.stellarclient.visual.HurtCameraModule HURT_CAMERA = new com.stellarclient.visual.HurtCameraModule();
	public static final com.stellarclient.visual.TntTimerModule TNT_TIMER = new com.stellarclient.visual.TntTimerModule();

	public static final com.stellarclient.sound.SoundsModule SOUNDS = new com.stellarclient.sound.SoundsModule();
	public static final com.stellarclient.music.CustomMusicModule CUSTOM_MUSIC = new com.stellarclient.music.CustomMusicModule();
	public static final com.stellarclient.accessibility.VisualAudioModule VISUAL_AUDIO = new com.stellarclient.accessibility.VisualAudioModule();

	public static final com.stellarclient.qol.LightOverlayModule LIGHT_OVERLAY = new com.stellarclient.qol.LightOverlayModule();
	public static final com.stellarclient.qol.AutoWalkModule AUTO_WALK = new com.stellarclient.qol.AutoWalkModule();
	public static final com.stellarclient.qol.CopyCoordinatesModule COPY_COORDINATES = new com.stellarclient.qol.CopyCoordinatesModule();
	public static final com.stellarclient.qol.BreakReminderModule BREAK_REMINDER = new com.stellarclient.qol.BreakReminderModule();
	public static final com.stellarclient.qol.BackgroundVolumeModule BACKGROUND_VOLUME = new com.stellarclient.qol.BackgroundVolumeModule();

	private static final List<Module> ALL = new ArrayList<>();

	static {
		ALL.add(BOOST);
		ALL.add(BACKGROUND_FPS);
		//? if <26.1
		/*ALL.add(BORDERLESS);*/
		ALL.add(TWEAKS);
		ALL.add(FOCUS);
		ALL.add(CROSSHAIR);
		ALL.add(CROSSHAIR_INDICATORS);
		ALL.add(BOW_CHARGE);
		ALL.add(HITBOXES);
		ALL.add(PVP_ENGINE);
		ALL.add(PVP_OPTIMIZER);
		ALL.add(SHIELD_COLORS);
		ALL.add(SHIELD_FIXES);
		ALL.add(LOWER_SHIELD);
		ALL.add(HIT_COLOR);
		ALL.add(HIT_EFFECTS);
		ALL.add(DAMAGE_INDICATORS);
		ALL.add(KILL_EFFECTS);
		ALL.add(POTION_ALERTS);
		ALL.add(PRACTICE);
		ALL.add(ZOOM);
		ALL.add(FREELOOK);
		ALL.add(HUNGER_OVERLAY);
		ALL.add(NAMETAG_POPS);
		ALL.add(TIER_TAGGER);
		ALL.add(CAMERA);
		ALL.add(HURT_CAMERA);
		ALL.add(BLOCK_OUTLINE);
		ALL.add(TNT_TIMER);
		ALL.add(FULLBRIGHT);
		ALL.add(NO_FOG);
		ALL.add(WORLD_LOOK);
		ALL.add(LOCATOR_HEADS);
		ALL.add(CLEAR_WATER);
		ALL.add(CLEAR_LAVA);
		ALL.add(OVERLAYS);
		ALL.add(ITEM_VIEW);
		ALL.addAll(StellarHud.MODULES);
		ALL.add(com.stellarclient.serverhud.ServerHud.TITLES);
		ALL.add(com.stellarclient.serverhud.ServerHud.TAB_LIST);
		ALL.add(com.stellarclient.serverhud.ServerHud.TOASTS);
		ALL.add(TOGGLE_SPRINT);
		ALL.add(TOGGLE_SNEAK);
		ALL.add(AUTO_WALK);
		ALL.add(KEYBINDS);
		ALL.add(INVENTORY);
		ALL.add(HOTBAR);
		ALL.add(SCROLLABLE_TOOLTIPS);
		ALL.add(INVENTORY_STYLE);
		ALL.add(KITS);
		ALL.add(DEATH_WAYPOINTS);
		ALL.add(WAYPOINT_MARKERS);
		ALL.add(CHUNK_BORDERS);
		ALL.add(LIGHT_OVERLAY);
		ALL.add(COPY_COORDINATES);
		ALL.add(COSMETICS);
		ALL.add(EMOTES);
		ALL.add(BADGES);
		ALL.add(CHAT);
		ALL.add(AUTO_TEXT);
		ALL.add(ABILITY_KEYS);
		ALL.add(AUTO_RECONNECT);
		ALL.add(SMART_DISCONNECT);
		ALL.add(SERVER_VERSION);
		ALL.add(SOCIAL);
		ALL.add(STREAMER);
		ALL.add(STUDIO);
		ALL.add(STATISTICS);
		ALL.add(INSIGHTS);
		ALL.add(WORKSHOP);
		ALL.add(SYNC);
		ALL.add(VISUAL_AUDIO);
		ALL.add(BACKGROUND_VOLUME);
		ALL.add(BREAK_REMINDER);
		ALL.add(SOUNDS);
		ALL.add(CUSTOM_MUSIC);
		ALL.add(SETTINGS);
		ALL.add(CUSTOMIZE);
	}

	private Modules() {
	}

	public static List<Module> all() {
		return Collections.unmodifiableList(ALL);
	}

	public static Module byId(String id) {
		for (Module m : ALL) {
			if (m.id().equals(id)) return m;
		}
		return null;
	}
}
