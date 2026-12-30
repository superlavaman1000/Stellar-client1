package com.stellarclient.hud;

import com.stellarclient.StellarClient;
import com.stellarclient.gui.HudEditorScreen;
import com.stellarclient.hud.modules.ArmorStatusModule;
import com.stellarclient.hud.modules.CoordinatesModule;
import com.stellarclient.hud.modules.CpsModule;
import com.stellarclient.hud.modules.FpsModule;
import com.stellarclient.hud.modules.KeystrokesModule;
import com.stellarclient.hud.modules.PotionEffectsModule;
import java.util.ArrayList;
import java.util.List;
import com.stellarclient.hud.modules.CompassModule;
import com.stellarclient.hud.modules.FrameGraphModule;
import com.stellarclient.hud.modules.InfoModules;
import com.stellarclient.hud.modules.PvpModules;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Owns every HUD module and draws the enabled ones on top of the vanilla HUD. */
public final class StellarHud {
	public static final ClickCounter LEFT_CLICKS = new ClickCounter();
	public static final ClickCounter RIGHT_CLICKS = new ClickCounter();

	public static final List<HudModule> MODULES = buildModules();

	/** Counts frames, for work that is done once per frame and shared. */
	private static int frames;

	/** The number of the frame being drawn. */
	public static int frameNumber() {
		return frames;
	}

	/** Hidden from Stellar Orbit's "Toggle HUD"; not saved. */
	public static boolean hidden;

	private static List<HudModule> buildModules() {
		List<HudModule> list = new ArrayList<>(List.of(
			new FpsModule(),
			new CpsModule(),
			new CoordinatesModule(),
			new KeystrokesModule(),
			new PotionEffectsModule(),
			new ArmorStatusModule(),
			new CompassModule(),
			new FrameGraphModule(),
			new com.stellarclient.waypoints.WaypointsModule()
		));
		list.addAll(InfoModules.create());
		list.add(new com.stellarclient.hud.modules.InventoryHudModule());
		list.add(new com.stellarclient.hud.modules.MouseMovementModule());
		list.add(new com.stellarclient.hud.modules.StopwatchModule());
		list.add(new com.stellarclient.hud.modules.CustomTextModule());
		list.add(new com.stellarclient.map.MinimapModule());
		list.addAll(PvpModules.create());
		// Server HUD: Minecraft's scoreboard and boss bar, placed with the HUD editor (drawn in Minecraft's own layer).
		list.add(com.stellarclient.serverhud.ServerHud.SCOREBOARD);
		list.add(com.stellarclient.serverhud.ServerHud.BOSS_BAR);
		list.add(new com.stellarclient.pvp.JumpResetModule());
		list.add(new com.stellarclient.qol.LookAtModule());
		list.add(new com.stellarclient.qol.ItemPickupsModule());
		list.add(new com.stellarclient.qol.DeathTimerModule());
		list.add(new com.stellarclient.qol.InventoryFullModule());
		list.add(new com.stellarclient.qol.ServerLagModule());
		list.add(new com.stellarclient.qol.AirTimerModule());
		list.add(new com.stellarclient.qol.SkyClockModule());
		return List.copyOf(list);
	}

	private StellarHud() {
	}

	public static void register() {
		// Before chat, not last: "last" runs with the subtitles at the very end of the frame, over toasts and the
		// tab list, so the minimap covered advancement toasts. Here chat, the tab list and toasts stay on top.
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "hud"), StellarHud::render);
		// Vanilla's effect icons (top right) step aside while Potion Effects shows the same effects with timers.
		HudElementRegistry.replaceElement(VanillaHudElements.MOB_EFFECTS, vanilla -> (g, delta) -> {
			// With F3 open the Stellar HUD steps aside, so vanilla's icons come back.
			if (!potionEffects().hidesVanillaIcons() || Minecraft.getInstance().debugEntries.isOverlayVisible()) vanilla.extractRenderState(g, delta);
		});
	}

	private static PotionEffectsModule potionEffects() {
		for (HudModule m : MODULES) if (m instanceof PotionEffectsModule p) return p;
		throw new IllegalStateException("no Potion Effects module");
	}

	/**
	 * Samples frame times and clicks. Called at the start of every frame, also while the HUD is hidden (F1) or F3 is
	 * open, so clicks made then still count for CPS and fight stats.
	 */
	public static void frame() {
		Minecraft mc = Minecraft.getInstance();
		frames++;
		HudText.frame(mc);
		Stats.frame();
		LEFT_CLICKS.update(mc.options.keyAttack);
		RIGHT_CLICKS.update(mc.options.keyUse);
		com.stellarclient.practice.DrillClicks.frame(mc);
	}

	private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		// Only the open F3 screen hides the HUD. showDebugScreen() is also true while any debug entry is set to
		// "always on" (hitboxes, chunk borders...), which would hide the whole HUD for good.
		if (hidden || mc.player == null || mc.gui.hud.isHidden() || mc.debugEntries.isOverlayVisible()) {
			return;
		}
		// The HUD editor draws the modules itself, with previews and selection outlines.
		if (mc.gui.screen() instanceof HudEditorScreen) {
			return;
		}
		HudStyle.startHud();
		try {
			renderElements(g, mc);
		} finally {
			HudStyle.endHud();
		}
	}

	private static void renderElements(GuiGraphicsExtractor g, Minecraft mc) {
		for (HudModule module : MODULES) {
			if (module.enabled) module.renderScreenOverlay(g, mc);
		}
		// Stellar Orbit's practice text as a side panel, when that is its Info text setting.
		com.stellarclient.practice.OrbitPanel.render(g, mc);
		for (HudModule module : MODULES) {
			if (module instanceof com.stellarclient.serverhud.VanillaHudElement) continue; // drawn in Minecraft's layer (ServerHud)
			if (module.enabled && !com.stellarclient.module.Modules.FOCUS.hides(module)) {
				module.drawIfShown(g, mc);
			}
		}
	}
}
