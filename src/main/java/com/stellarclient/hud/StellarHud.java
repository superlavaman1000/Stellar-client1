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
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** Owns every HUD module and draws the enabled ones on top of the vanilla HUD. */
public final class StellarHud {
	public static final ClickCounter LEFT_CLICKS = new ClickCounter();
	public static final ClickCounter RIGHT_CLICKS = new ClickCounter();

	public static final List<HudModule> MODULES = buildModules();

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
		list.add(new com.stellarclient.map.MinimapModule());
		list.addAll(PvpModules.create());
		// Server HUD: Minecraft's scoreboard and boss bar, placed with the HUD editor (drawn in Minecraft's own layer).
		list.add(com.stellarclient.serverhud.ServerHud.SCOREBOARD);
		list.add(com.stellarclient.serverhud.ServerHud.BOSS_BAR);
		list.add(new com.stellarclient.pvp.JumpResetModule());
		return List.copyOf(list);
	}

	private StellarHud() {
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "hud"), StellarHud::render);
	}

	private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		Stats.frame();
		LEFT_CLICKS.update(mc.options.keyAttack);
		RIGHT_CLICKS.update(mc.options.keyUse);

		if (hidden || mc.player == null || mc.gui.hud.isHidden() || mc.getDebugOverlay().showDebugScreen()) {
			return;
		}
		// The HUD editor draws the modules itself, with previews and selection outlines.
		if (mc.gui.screen() instanceof HudEditorScreen) {
			return;
		}
		for (HudModule module : MODULES) {
			if (module.enabled) module.renderScreenOverlay(g, mc);
		}
		for (HudModule module : MODULES) {
			if (module instanceof com.stellarclient.serverhud.VanillaHudElement) continue; // drawn in Minecraft's layer (ServerHud)
			if (module.enabled && !com.stellarclient.module.Modules.FOCUS.hides(module) && module.shouldRender(mc)) {
				module.draw(g, mc);
			}
		}
	}
}
