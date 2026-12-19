package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.HudEditorScreen;
import com.stellarclient.gui.ProfilesScreen;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.gui.StellarPauseScreen;
import com.stellarclient.gui.StellarTitleScreen;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.HudStyle;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.settings.CustomizeModule;
import com.stellarclient.ui.UiScale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.gui.screens.Screen;

/**
 * STELLAR_GAMETEST_ONLY=customize: the Customize page. Screenshots (customize-*.png) of the main screens under
 * several colour schemes and both densities, the HUD presets in a world, the Stellar menu size with a real
 * click through the scaled mouse, and the title and pause options; plus checks that the defaults are the old
 * look, that a config from before the HUD style keeps an element's own look, and that settings survive a
 * save. STELLAR_QA=a,b picks sections: themes, hud, scale, layout, title.
 */
final class QaCustomizeTests {
	private QaCustomizeTests() {
	}

	private static boolean wants(String part) {
		String only = System.getenv("STELLAR_QA");
		return only == null || only.isBlank() || java.util.Arrays.asList(only.split(",")).contains(part);
	}

	static void run(ClientGameTestContext ctx) {
		boolean resize = !"vulkan".equals(System.getProperty("stellar.graphicsBackend"));
		if (resize) ctx.getInput().resizeWindow(1280, 720);
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			guiScale(ctx, 2);
			ctx.waitTicks(40);
			defaults(ctx);
			if (wants("themes")) themes(ctx);
			if (wants("layout")) layout(ctx);
			if (wants("hud")) hud(ctx, world);
			if (wants("scale")) scale(ctx);
			if (wants("title")) pause(ctx);
			reset(ctx);
		}
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof com.stellarclient.stats.SessionSummaryScreen s) s.onClose();
		});
		if (wants("title")) title(ctx);
		reset(ctx);
		guiScale(ctx, 0);
	}

	private static CustomizeModule c() {
		return Modules.CUSTOMIZE;
	}

	private static void reset(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			Modules.CUSTOMIZE.resetToDefaults();
			Modules.SETTINGS.resetToDefaults();
		});
	}

	private static void set(ClientGameTestContext ctx, Consumer<CustomizeModule> change) {
		ctx.runOnClient(mc -> change.accept(c()));
	}

	private static void guiScale(ClientGameTestContext ctx, int scale) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
	}

	private static void shot(ClientGameTestContext ctx, String name, Supplier<Screen> open, Consumer<Screen> setup) {
		ctx.setScreen(open);
		if (setup != null) ctx.runOnClient(mc -> setup.accept(mc.gui.screen()));
		ctx.getInput().setCursorPos(1, 1);
		animate(ctx, 700);
		ctx.takeScreenshot("customize-" + name);
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	private static void animate(ClientGameTestContext ctx, long ms) {
		for (long t = 0; t < ms; t += 50) {
			ctx.runOnClient(mc -> {
				try {
					Thread.sleep(50);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
			});
			ctx.waitTicks(1);
		}
	}

	/** Nothing customized: the tokens are the original values and the HUD style is the old per-element look. */
	private static void defaults(ClientGameTestContext ctx) {
		String wrong = ctx.computeOnClient(mc -> {
			StringBuilder sb = new StringBuilder();
			com.stellarclient.ui.UiTheme.use(true);
			if (com.stellarclient.ui.Tokens.PANEL != 0xEB0E1114) sb.append(" PANEL");
			if (com.stellarclient.ui.Tokens.SURFACE != 0xFF0E1114) sb.append(" SURFACE");
			if (com.stellarclient.ui.Tokens.TEXT_LABEL != 0xFF7A7A7A) sb.append(" TEXT_LABEL");
			if (com.stellarclient.ui.Tokens.GLASS_TINT != 0xB30B0E12) sb.append(" GLASS_TINT");
			if (com.stellarclient.ui.Tokens.R_PANEL != 3f || com.stellarclient.ui.Tokens.R_CONTROL != 2f) sb.append(" radius");
			if (com.stellarclient.ui.Tokens.accent() != 0xFF8B5CF6) sb.append(" accent");
			if (com.stellarclient.ui.Tokens.speed() != 1f) sb.append(" speed");
			HudModule fps = (HudModule) Modules.byId("fps");
			if (fps.panelColor() != 0x9909090F) sb.append(" hud panel ").append(Integer.toHexString(fps.panelColor()));
			if (fps.text() != 0xFFFFFFFF) sb.append(" hud text");
			if (fps.look().shaped() || !fps.look().shadow() || !fps.look().strip()) sb.append(" hud look");
			if (fps.scaleFactor() != 1f) sb.append(" hud scale");
			if (!c().hudPreset.is("Stellar")) sb.append(" preset ").append(c().hudPreset.get());
			if (UiScale.factor() != 1f) sb.append(" ui scale");
			// A config from before the HUD style: values that differ from the defaults keep the element's own look.
			com.google.gson.JsonObject modules = new com.google.gson.JsonObject();
			com.google.gson.JsonObject m = new com.google.gson.JsonObject();
			com.google.gson.JsonObject st = new com.google.gson.JsonObject();
			st.addProperty("background", false);
			st.addProperty("text_color", "#FFFF5555");
			m.add("settings", st);
			modules.add("fps", m);
			com.stellarclient.config.StellarConfig.applyModules(modules);
			if (!fps.ownStyle.get() || fps.panelColor() != 0 || fps.text() != 0xFFFF5555) sb.append(" old-config migration");
			fps.resetToDefaults();
			fps.setEnabledQuietly(true);
			if (fps.ownStyle.get()) sb.append(" own style after reset");
			// A config with nothing unusual stays on the global style, and the choice round-trips.
			com.stellarclient.config.StellarConfig.applyModules(com.stellarclient.config.StellarConfig.modulesToJson());
			if (fps.ownStyle.get()) sb.append(" own style after round trip");
			c().scheme.set("Midnight");
			c().hudPreset.set("Glass");
			com.google.gson.JsonObject saved = com.stellarclient.config.StellarConfig.modulesToJson();
			c().resetToDefaults();
			if (!c().hudBackground.get() || c().hudBorder.get()) sb.append(" reset left the Glass preset");
			com.stellarclient.config.StellarConfig.applyModules(saved);
			if (!c().scheme.is("Midnight") || !c().hudPreset.is("Glass") || !c().hudBorder.get() || c().hudRadius.get() != 4) sb.append(" save/load");
			c().hudOpacity.set(40.0);
			c().tick(mc);
			if (!c().hudPreset.is(HudStyle.CUSTOM)) sb.append(" preset should read Custom");
			c().resetToDefaults();
			return sb.toString();
		});
		if (!wrong.isEmpty()) throw new AssertionError("Customize defaults:" + wrong);
		// The search finds the page by an option's name.
		ctx.setScreen(() -> new StellarMenuScreen(null));
		ctx.runOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).search("corner round"));
		animate(ctx, 500);
		boolean found = ctx.computeOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).grid().itemFor(Modules.CUSTOMIZE) != null);
		if (!found) throw new AssertionError("Search for \"corner round\" does not find Customize");
		ctx.takeScreenshot("customize-search");
		ctx.runOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).search(""));
		ctx.setScreen(() -> null);
	}

	private static void themes(ClientGameTestContext ctx) {
		String[] schemes = {"Stellar Dark", "Midnight", "Light", "High Contrast", "Ember", "Graphite", "Forest"};
		for (String scheme : schemes) {
			String tag = scheme.toLowerCase(java.util.Locale.ROOT).replace(' ', '-');
			boolean main = !scheme.equals("Graphite") && !scheme.equals("Forest");
			for (String density : new String[] {CustomizeModule.COMFORTABLE, CustomizeModule.COMPACT}) {
				if (!main && density.equals(CustomizeModule.COMPACT)) continue;
				String d = density.equals(CustomizeModule.COMPACT) ? "compact" : "comfy";
				set(ctx, c -> {
					c.scheme.set(scheme);
					c.menuDensity.set(density);
					c.menuView.set(CustomizeModule.VIEW_GRID);
				});
				shot(ctx, tag + "-" + d + "-menu", () -> new StellarMenuScreen(null), s -> ((StellarMenuScreen) s).grid().filter("all"));
				if (!main) continue;
				set(ctx, c -> c.menuView.set(CustomizeModule.VIEW_LIST));
				shot(ctx, tag + "-" + d + "-list", () -> new StellarMenuScreen(null), s -> ((StellarMenuScreen) s).grid().filter("all"));
				set(ctx, c -> c.menuView.set(CustomizeModule.VIEW_GRID));
			}
			set(ctx, c -> c.menuDensity.set(CustomizeModule.COMFORTABLE));
			shot(ctx, tag + "-page", () -> new StellarMenuScreen(Modules.CUSTOMIZE), null);
			if (!main) continue;
			shot(ctx, tag + "-fps", () -> new StellarMenuScreen(Modules.byId("fps")), null);
			shot(ctx, tag + "-pause", StellarPauseScreen::new, null);
			shot(ctx, tag + "-editor", () -> new HudEditorScreen(null, null), null);
			shot(ctx, tag + "-profiles", () -> new ProfilesScreen(null), null);
			shot(ctx, tag + "-keybinds", () -> new com.stellarclient.movement.KeybindsScreen(null), null);
		}
		// Dropdown and colour picker open on the Light scheme, and a dialog.
		set(ctx, c -> c.scheme.set("Light"));
		ctx.setScreen(() -> new StellarMenuScreen(Modules.CUSTOMIZE));
		animate(ctx, 500);
		ctx.runOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).settingsPage().askReset());
		animate(ctx, 500);
		ctx.takeScreenshot("customize-light-dialog");
		ctx.setScreen(() -> null);
		// A custom accent (and a chroma one), corners square and very round, a see-through panel.
		set(ctx, c -> {
			c.scheme.set("Stellar Dark");
			c.customAccent.set(true);
			c.accent.set(0xFFFF7A1A);
			c.accent2.set(0xFFFFD21A);
			c.roundness.set(0.0);
			c.panelOpacity.set(60.0);
		});
		shot(ctx, "accent-orange-square-menu", () -> new StellarMenuScreen(null), null);
		shot(ctx, "accent-orange-square-page", () -> new StellarMenuScreen(Modules.CUSTOMIZE), null);
		set(ctx, c -> {
			c.accent.set(0xFFE8F7FF);
			c.roundness.set(300.0);
			c.panelOpacity.set(100.0);
			c.worldDim.set(60.0);
			c.blurStrength.set(14.0);
		});
		shot(ctx, "accent-pale-round-menu", () -> new StellarMenuScreen(null), null);
		shot(ctx, "accent-pale-round-fps", () -> new StellarMenuScreen(Modules.byId("fps")), null);
		reset(ctx);
	}

	private static void layout(ClientGameTestContext ctx) {
		set(ctx, c -> {
			c.menuSort.set(CustomizeModule.SORT_AZ);
			c.favoritesFirst.set(true);
			c.menuWidth.set(CustomizeModule.WIDTH_FULL);
			c.menuHeader.set(false);
			c.menuDensity.set(CustomizeModule.COMPACT);
			Modules.CROSSHAIR.favorite = true;
			Modules.ZOOM.favorite = true;
		});
		shot(ctx, "layout-az-favs-full-compact", () -> new StellarMenuScreen(null), s -> ((StellarMenuScreen) s).grid().filter("pvp"));
		String first = ctx.computeOnClient(mc -> {
			StellarMenuScreen s = new StellarMenuScreen(null);
			mc.gui.setScreen(s);
			s.grid().filter("pvp");
			return "";
		});
		animate(ctx, 300);
		first = ctx.computeOnClient(mc -> {
			var item = ((StellarMenuScreen) mc.gui.screen()).grid().firstItem();
			return item instanceof com.stellarclient.gui.menu.MenuCard card && card.module() != null ? card.module().id() : String.valueOf(item);
		});
		if (!first.equals("crosshair")) throw new AssertionError("Favourites first: the PvP section starts with " + first);
		ctx.setScreen(() -> null);
		set(ctx, c -> {
			c.menuSort.set(CustomizeModule.SORT_ENABLED);
			c.favoritesFirst.set(false);
			c.menuWidth.set(CustomizeModule.WIDTH_WIDE);
			c.menuView.set(CustomizeModule.VIEW_LIST);
		});
		shot(ctx, "layout-enabled-first-wide-compact-list", () -> new StellarMenuScreen(null), s -> ((StellarMenuScreen) s).grid().filter("all"));
		// "Last used, kept after restart": a new menu opens on the saved category; "All mods" always on All.
		set(ctx, c -> {
			c.menuOpenOn.set(CustomizeModule.OPEN_SAVED);
			c.menuLast.set("visuals");
			c.menuView.set(CustomizeModule.VIEW_GRID);
			c.menuDensity.set(CustomizeModule.COMFORTABLE);
			c.menuHeader.set(true);
			c.menuWidth.set(CustomizeModule.WIDTH_NORMAL);
		});
		shot(ctx, "layout-opens-on-visuals", () -> new StellarMenuScreen(null), null);
		Modules.CROSSHAIR.favorite = false;
		Modules.ZOOM.favorite = false;
		reset(ctx);
		// The small window at both densities, list and grid.
		ctx.getInput().resizeWindow(854, 480);
		guiScale(ctx, 0);
		set(ctx, c -> c.menuDensity.set(CustomizeModule.COMPACT));
		shot(ctx, "small-compact-menu", () -> new StellarMenuScreen(null), s -> ((StellarMenuScreen) s).grid().filter("all"));
		shot(ctx, "small-page", () -> new StellarMenuScreen(Modules.CUSTOMIZE), null);
		guiScale(ctx, 1);
		shot(ctx, "small-scale1-page", () -> new StellarMenuScreen(Modules.CUSTOMIZE), null);
		ctx.getInput().resizeWindow(1280, 720);
		guiScale(ctx, 2);
		reset(ctx);
	}

	private static void hud(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(mc -> {
			for (String id : new String[] {"ping", "clock", "speed", "totem_counter", "armor_status", "potion_effects", "direction"}) {
				Module m = Modules.byId(id);
				if (m != null) m.setEnabledQuietly(true);
			}
		});
		world.getServer().runCommand("give @a totem_of_undying 2");
		world.getServer().runCommand("effect give @a minecraft:speed 600 1");
		world.getServer().runCommand("item replace entity @a armor.head with diamond_helmet");
		ctx.waitTicks(20);
		for (String preset : HudStyle.PRESETS) {
			if (preset.equals(HudStyle.CUSTOM)) continue;
			set(ctx, c -> c.hudPreset.set(preset));
			ctx.waitTicks(4);
			ctx.takeScreenshot("customize-hud-" + preset.toLowerCase(java.util.Locale.ROOT));
		}
		// One element keeps its own look while the rest follow the preset; then a bigger, roomier HUD.
		set(ctx, c -> {
			c.hudPreset.set("Rounded");
			HudModule fps = (HudModule) Modules.byId("fps");
			fps.textColor.set(0xFFFFE066);
			fps.border.set(true);
			fps.cornerRadius.set(0.0);
		});
		ctx.waitTicks(4);
		boolean own = ctx.computeOnClient(mc -> ((HudModule) Modules.byId("fps")).ownStyle.get());
		if (!own) throw new AssertionError("Changing an element's text colour should switch its Own style on");
		ctx.takeScreenshot("customize-hud-rounded-fps-own");
		shot(ctx, "hud-own-style-page", () -> new StellarMenuScreen(Modules.byId("fps")), null);
		set(ctx, c -> {
			c.hudScale.set(140.0);
			c.hudPadding.set(4.0);
			c.hudShadow.set(false);
		});
		ctx.waitTicks(4);
		ctx.takeScreenshot("customize-hud-big-padded");
		shot(ctx, "hud-big-editor", () -> new HudEditorScreen(null, null), null);
		ctx.runOnClient(mc -> ((HudModule) Modules.byId("fps")).resetToDefaults());
		reset(ctx);
	}

	private static void scale(ClientGameTestContext ctx) {
		for (String size : new String[] {"1x", "3x", "4x"}) {
			set(ctx, c -> c.uiScale.set(size));
			shot(ctx, "scale-" + size + "-menu", () -> new StellarMenuScreen(null), null);
			shot(ctx, "scale-" + size + "-page", () -> new StellarMenuScreen(Modules.CUSTOMIZE), null);
			shot(ctx, "scale-" + size + "-pause", StellarPauseScreen::new, null);
			shot(ctx, "scale-" + size + "-profiles", () -> new ProfilesScreen(null), null);
			shot(ctx, "scale-" + size + "-editor", () -> new HudEditorScreen(null, null), null);
		}
		// A real click at 3x (Minecraft's scale is 2): the mouse has to land where the scaled menu draws.
		set(ctx, c -> c.uiScale.set("3x"));
		ctx.setScreen(() -> new StellarMenuScreen(null));
		animate(ctx, 500);
		float[] at = ctx.computeOnClient(mc -> {
			StellarMenuScreen s = (StellarMenuScreen) mc.gui.screen();
			var card = s.grid().itemFor(Modules.byId("fps"));
			float f = UiScale.factor();
			float[] centre = s.centreOf(card);
			// The card's settings gear sits bottom-left; the card body opens the settings too. Window pixels:
			return new float[] {centre[0] * f * UiScale.real(), (centre[1] - 8) * f * UiScale.real(), f, s.width, mc.getWindow().getGuiScaledWidth()};
		});
		if (Math.abs(at[2] - 1.5f) > 0.001f) throw new AssertionError("3x over GUI scale 2 should be a factor of 1.5, was " + at[2]);
		if (Math.abs(at[3] * 1.5f - at[4]) > 2) throw new AssertionError("Virtual width " + at[3] + " for a " + at[4] + " px screen");
		ctx.getInput().setCursorPos(at[0], at[1]);
		animate(ctx, 150);
		ctx.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		animate(ctx, 500);
		String opened = ctx.computeOnClient(mc -> {
			var page = ((StellarMenuScreen) mc.gui.screen()).settingsPage();
			return page == null ? "nothing" : page.module.id();
		});
		if (!opened.equals("fps")) throw new AssertionError("Clicking the FPS card at 3x opened " + opened);
		ctx.takeScreenshot("customize-scale-3x-clicked-fps");
		ctx.setScreen(() -> null);
		reset(ctx);
	}

	private static void pause(ClientGameTestContext ctx) {
		set(ctx, c -> {
			c.pauseDim.set(40.0);
			c.pauseMark.set(false);
			c.pauseEditHud.set(false);
			c.pauseQuick.set(false);
			c.pauseLinks.set(false);
		});
		shot(ctx, "pause-minimal", StellarPauseScreen::new, null);
		reset(ctx);
	}

	private static void title(ClientGameTestContext ctx) {
		ctx.setScreen(StellarTitleScreen::new);
		animate(ctx, 2500);
		ctx.takeScreenshot("customize-title-default");
		set(ctx, c -> {
			c.titleBackground.set(CustomizeModule.BG_PLAIN);
			c.titlePractice.set(false);
			c.titleStore.set(false);
			c.titleQuick.set(false);
			c.titleNews.set(false);
			c.titleServer.set(false);
		});
		animate(ctx, 800);
		ctx.takeScreenshot("customize-title-plain-minimal");
		ctx.setScreen(() -> new StellarMenuScreen(Modules.CUSTOMIZE));
		animate(ctx, 700);
		ctx.takeScreenshot("customize-title-plain-page");
		set(ctx, c -> {
			c.titleBackground.set("Storm");
			c.titlePlayer.set(false);
			c.scheme.set("Light");
			c.uiScale.set("3x");
		});
		animate(ctx, 2500);
		ctx.takeScreenshot("customize-title-storm-light-3x-page");
		ctx.setScreen(StellarTitleScreen::new);
		animate(ctx, 1200);
		ctx.takeScreenshot("customize-title-storm-3x");
		reset(ctx);
		animate(ctx, 300);
	}
}
//?}
