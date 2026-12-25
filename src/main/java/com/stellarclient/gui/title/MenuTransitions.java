package com.stellarclient.gui.title;

import com.stellarclient.gui.StellarPauseScreen;
import com.stellarclient.gui.StellarTitleScreen;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.Backdrop;
import com.stellarclient.ui.Tokens;
import com.stellarclient.ui.anim.Clock;
import com.stellarclient.ui.anim.Ease;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.render.Paint;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

/**
 * The glue between Stellar's menus and Minecraft's:
 * <ul>
 * <li>which screen to show instead of vanilla's title screen and Esc menu (called from {@code GuiSetScreenMixin}),</li>
 * <li>the End backdrop behind vanilla menus outside a world ({@code ScreenBackdropMixin}),</li>
 * <li>a short fade when going from a Stellar menu to a vanilla one (Options, Singleplayer, ...), matching the
 * fade Stellar screens use when they open,</li>
 * </ul>
 */
public final class MenuTransitions {
	/**
	 * Players get the Stellar title screen: no setting, profile or config turns it off. They can still visit
	 * Minecraft's own one with the swap icon (see {@link #openVanillaTitle}). The game tests switch to it for
	 * good, because Fabric's test harness has to finish on it.
	 */
	public static boolean vanillaForTests;
	/**
	 * The player chose Minecraft's own title screen (the swap icon top right): it stays until they press
	 * "Stellar Menu" on it or restart the game.
	 */
	private static boolean vanillaChosen;

	private static final Clock CLOCK = new Clock();
	private static Screen veilScreen;
	private static long veilStart;
	private static boolean veilInWorld;

	private MenuTransitions() {
	}

	/** Registers the screen hooks. Called once from the client entrypoint. */
	public static void register() {
		ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
			// Minecraft's title screen, picked from Stellar's: a button back to Stellar's, top left.
			if (vanillaChosen && !vanillaForTests && screen.getClass() == TitleScreen.class) {
				Screens.getWidgets(screen).add(Button.builder(Component.literal("Stellar Menu"), b -> openStellarTitle(mc))
					.bounds(6, 6, 90, 20)
					.tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.literal("Back to the Stellar title screen")))
					.build());
			}
			//? if >=26.4 {
			/*if (screen == veilScreen) ScreenEvents.afterExtract(screen).register((s, g) -> drawVeil(s, g));
			*///?} elif <1.21.2 {
			/*if (screen == veilScreen) ScreenEvents.afterRender(screen).register((s, g, mx, my, pt) -> drawVeil(s, GuiGraphicsExtractor.of(g)));
			*///?} else
			if (screen == veilScreen) ScreenEvents.afterExtract(screen).register((s, g, mx, my, pt) -> drawVeil(s, g));
		});
	}

	/** The screen to show instead of {@code next}: Stellar's title screen and Esc menu replace vanilla's. */
	public static Screen replace(Minecraft mc, Screen next, boolean teardown) {
		if (!vanillaForTests && !vanillaChosen) {
			// setScreen(null) outside a world becomes a new TitleScreen inside Gui.setScreen; make it ours here.
			if (next == null && mc.level == null && !teardown) return new StellarTitleScreen();
			// Exact class only: subclasses and other mods' title screens are left alone.
			if (next != null && next.getClass() == TitleScreen.class) return new StellarTitleScreen();
		}
		if (Modules.SETTINGS.pauseScreen.get() && next != null && next.getClass() == PauseScreen.class
			&& ((PauseScreen) next).showsPauseMenu() && mc.level != null && !ModButtons.inReplay()) {
			return new StellarPauseScreen();
		}
		return next;
	}

	/** Shows Minecraft's own title screen, and keeps it (back from Options, leaving a world) until switched back. */
	public static void openVanillaTitle(Minecraft mc) {
		vanillaChosen = true;
		mc.gui.setScreen(new TitleScreen());
	}

	/** Back to Stellar's title screen from Minecraft's. */
	public static void openStellarTitle(Minecraft mc) {
		vanillaChosen = false;
		mc.gui.setScreen(new StellarTitleScreen());
	}

	/** Starts the fade-in when a Stellar menu hands over to a vanilla one. */
	public static void onScreenChange(Screen previous, Screen next) {
		boolean fromStellar = previous instanceof StellarTitleScreen || previous instanceof StellarPauseScreen;
		if (fromStellar && next != null && !(next instanceof UiScreen) && Tokens.motion()) {
			veilScreen = next;
			veilStart = System.nanoTime();
			veilInWorld = Minecraft.getInstance().level != null;
		} else if (next != veilScreen) {
			veilScreen = null;
		}
	}

	/**
	 * Draws the End backdrop in place of the panorama on vanilla menus outside a world. Returns false to let
	 * vanilla draw its own (game tests on Minecraft's own title screen, inside a world).
	 */
	public static boolean drawVanillaBackdrop(Screen screen, GuiGraphicsExtractor g) {
		Minecraft mc = Minecraft.getInstance();
		if (vanillaForTests || mc.level != null || screen instanceof TitleScreen) return false;
		CLOCK.tick();
		var window = mc.getWindow();
		//? if <1.21.2 {
		/*float mx = (float) (mc.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth());
		float my = (float) (mc.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight());
		*///?} else {
		//? if !=1.21.4 {
		float mx = (float) mc.mouseHandler.getScaledXPos(window);
		float my = (float) mc.mouseHandler.getScaledYPos(window);
		//?} else {
		/*float mx = (float) (mc.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth());
		float my = (float) (mc.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight());
		*///?}
		//?}
		Backdrop.shared().draw(g, mx, my, screen.width, screen.height, CLOCK.dt);
		return true;
	}

	/** The fade: a copy of what was behind the Stellar menu, fading out over the vanilla screen's first frames. */
	private static void drawVeil(Screen screen, GuiGraphicsExtractor g) {
		if (screen != veilScreen) return;
		float t = (System.nanoTime() - veilStart) / 1e6f / Tokens.OPEN_MS;
		if (t >= 1f || !Tokens.motion()) {
			veilScreen = null;
			return;
		}
		float a = 1f - Ease.OUT_CUBIC.apply(Math.max(0f, t));
		Paint.resetAlpha();
		Paint.pushAlpha(a);
		if (veilInWorld) {
			Paint.rect(g, 0, 0, screen.width, screen.height, StellarPauseScreen.DIM);
		} else {
			Backdrop.shared().glass(g, -1, -1, screen.width + 2, screen.height + 2, 0, 0x59000000);
		}
		Paint.popAlpha();
	}
}
