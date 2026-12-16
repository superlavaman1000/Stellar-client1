package com.stellarclient.serverhud;

import com.stellarclient.gui.HudEditorScreen;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * Server HUD: the parts of the HUD that servers drive (sidebar scoreboard, boss bars, titles, the Tab list
 * and toasts), each one a module that reshapes Minecraft's own element.
 *
 * <p>The scoreboard and boss bar are HUD-editor elements ({@link VanillaHudElement}), listed with the other
 * HUD modules in {@code StellarHud.MODULES}. They are still drawn in Minecraft's own HUD layer (so they stay
 * under chat and screens as before), just moved and scaled; the HUD editor draws them itself while it is open.
 */
public final class ServerHud {
	public static final ScoreboardModule SCOREBOARD = new ScoreboardModule();
	public static final BossBarModule BOSS_BAR = new BossBarModule();
	public static final TitlesModule TITLES = new TitlesModule();
	public static final TabListModule TAB_LIST = new TabListModule();
	public static final ToastsModule TOASTS = new ToastsModule();

	private ServerHud() {
	}

	private static boolean editorOpen(Minecraft mc) {
		return mc.gui.screen() instanceof HudEditorScreen;
	}

	public static void register() {
		HudElementRegistry.replaceElement(VanillaHudElements.SCOREBOARD, vanilla -> (g, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (!SCOREBOARD.enabled || editorOpen(mc) || !SCOREBOARD.shouldRender(mc)) return;
			g.nextStratum();
			SCOREBOARD.draw(g, mc);
		});
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, vanilla -> (g, delta) -> {
			Minecraft mc = Minecraft.getInstance();
			if (!BOSS_BAR.enabled || editorOpen(mc)) return;
			// Untouched: let Minecraft (and any other mod) draw it as usual.
			if (BOSS_BAR.atVanillaPlace() && BOSS_BAR.scaleFactor() == 1f) {
				vanilla.extractRenderState(g, delta);
				return;
			}
			if (BOSS_BAR.shouldRender(mc)) BOSS_BAR.draw(g, mc);
		});
		HudElementRegistry.replaceElement(VanillaHudElements.TITLE_AND_SUBTITLE, vanilla -> (g, delta) -> {
			if (!TITLES.enabled) return;
			float s = TITLES.scaleFactor();
			if (s == 1f) {
				vanilla.extractRenderState(g, delta);
				return;
			}
			scaledAbout(g, g.guiWidth() / 2f, g.guiHeight() / 2f, s, () -> vanilla.extractRenderState(g, delta));
		});
		HudElementRegistry.replaceElement(VanillaHudElements.PLAYER_LIST, vanilla -> (g, delta) -> {
			float s = TAB_LIST.scaleFactor();
			if (s == 1f) {
				vanilla.extractRenderState(g, delta);
				return;
			}
			// Scaled from the top-left; the list lays itself out for width / s (PlayerTabOverlayMixin), so it stays centred.
			scaledAbout(g, 0, 0, s, () -> vanilla.extractRenderState(g, delta));
		});
	}

	/** Runs a draw scaled by s around the point (cx, cy). */
	private static void scaledAbout(GuiGraphicsExtractor g, float cx, float cy, float s, Runnable draw) {
		g.pose().pushMatrix();
		g.pose().translate(cx, cy);
		g.pose().scale(s, s);
		g.pose().translate(-cx, -cy);
		try {
			draw.run();
		} finally {
			g.pose().popMatrix();
		}
	}
}
