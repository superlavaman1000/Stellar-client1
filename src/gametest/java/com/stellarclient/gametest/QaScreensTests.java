package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.config.Profiles;
import com.stellarclient.gui.HudEditorScreen;
import com.stellarclient.gui.ProfilesScreen;
import com.stellarclient.gui.ShopScreen;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.gui.StellarPauseScreen;
import com.stellarclient.gui.StellarTitleScreen;
import com.stellarclient.gui.WardrobeScreen;
import com.stellarclient.gui.menu.ModGridPage;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.Overlay;
import com.stellarclient.ui.core.ScrollPanel;
import com.stellarclient.ui.core.UiRoot;
import com.stellarclient.ui.core.UiScreen;
import com.stellarclient.ui.text.Text;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.screens.Screen;

/**
 * QA sweep for STELLAR_GAMETEST_ONLY=qa: opens every Stellar screen (and its main states) at several window
 * sizes and GUI scales, and checks each frame for layout problems: text off the screen or cut sideways by a
 * clip, text over text, text spilling out of a control, controls off the screen or on top of each other.
 * Then Tab through each screen (focus must stay on screen) and Esc out of it. Everything found goes to
 * build/run/clientGameTest/qa-report.txt and screenshots qa-*.png. STELLAR_QA=a,b picks cases by name prefix.
 */
final class QaScreensTests {
	private QaScreensTests() {
	}

	private record Drawn(String text, float x0, float y0, float x1, float y1, ScreenRectangle clip, int argb) {
	}

	private record Case(String name, Supplier<Screen> open, Consumer<Screen> setup) {
		Case(String name, Supplier<Screen> open) {
			this(name, open, s -> { });
		}
	}

	private static final List<Drawn> FRAME = new ArrayList<>();
	/** Issue text -> the configs it showed in. */
	private static final Map<String, Set<String>> ISSUES = new LinkedHashMap<>();
	private static final List<String> LOG = new ArrayList<>();
	private static final String LONG = "Wwwwwwwwww Mmmmmmmmmm Very Long Name For Testing 1234567890";

	static void run(ClientGameTestContext ctx) {
		String only = System.getenv("STELLAR_QA");
		boolean resize = !"vulkan".equals(System.getProperty("stellar.graphicsBackend"));
		int[][] configs = resize
			? new int[][] {{854, 480, 1}, {854, 480, 0}, {1920, 1080, 1}, {1920, 1080, 2}, {1920, 1080, 3}, {1920, 1080, 0}}
			: new int[][] {{854, 480, 0}};
		ctx.runOnClient(mc -> {
			System.setProperty("stellar.social.url", "ws://127.0.0.1:1");
			com.stellarclient.social.SocialClient.stop();
			com.stellarclient.social.SocialClient.start();
		});
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.runOnClient(StellarClientGameTest::resetAll);
			ctx.waitTicks(40);
			longNames(ctx, true);
			profileReplace(ctx);
			boolean typingOnly = "typing".equals(only);
			window(ctx, new int[] {854, 480, 0}, resize);
			for (Case k : filter(worldCases(), typingOnly ? null : only)) typing(ctx, k);
			report(ctx);
			if (typingOnly) only = "none";
			List<Case> cases = filter(worldCases(), only);
			for (int[] c : configs) {
				window(ctx, c, resize);
				for (Case k : cases) audit(ctx, k, cfg(c), true);
				report(ctx); // so far, in case the run stops early
			}
			// Every module's settings page at the tightest sizes.
			if (only == null || only.isBlank() || only.contains("modules")) {
				for (int[] c : new int[][] {{854, 480, 0}, {1920, 1080, 0}}) {
					if (!resize && c[0] != 854) continue;
					window(ctx, c, resize);
					List<Module> mods = ctx.computeOnClient(mc -> new ArrayList<>(Modules.all()));
					for (Module m : mods) audit(ctx, new Case("module-" + m.id(), () -> new StellarMenuScreen(m)), cfg(c), false);
				}
			}
			window(ctx, new int[] {854, 480, 0}, resize);
			report(ctx);
			for (Case k : cases) keyboard(ctx, k);
			report(ctx);
			longNames(ctx, false);
		}
		ctx.waitTicks(10);
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof com.stellarclient.stats.SessionSummaryScreen s) s.onClose();
		});
		List<Case> title = filter(titleCases(), only);
		for (int[] c : configs) {
			window(ctx, c, resize);
			for (Case k : title) audit(ctx, k, cfg(c), true);
		}
		window(ctx, new int[] {854, 480, 0}, resize);
		for (Case k : title) keyboard(ctx, k);
		ctx.runOnClient(mc -> {
			com.stellarclient.social.SocialClient.stop();
			System.clearProperty("stellar.social.url");
		});
		report(ctx);
	}

	/**
	 * Real typing into every text box on a screen. On 26.x the window only sends characters while its text input
	 * is on (TestInput.typeChars skips that), so each box is clicked with the mouse, then text input must be on
	 * before typing. Screens that take typing anywhere (Keybinds, Search chat) must have it on with nothing focused.
	 */
	private static void typing(ClientGameTestContext ctx, Case k) {
		try {
			ctx.setScreen(k.open);
			ctx.runOnClient(mc -> k.setup.accept(mc.gui.screen()));
			ctx.getInput().setCursorPos(1, 1);
			animate(ctx, 500);
			if (k.name.equals("keybinds") || k.name.equals("chatsearch")) {
				ctx.runOnClient(mc -> root(mc).focus(null));
				ctx.waitTicks(2);
				if (!textInputOn(ctx)) {
					issue(k.name + ": text input is off with nothing focused, so typing anywhere does nothing", "typing");
				} else {
					ctx.getInput().typeChars("zo");
					ctx.waitTicks(2);
					String got = ctx.computeOnClient(mc -> {
						List<Node> fields = new ArrayList<>();
						collect(root(mc).tree, n -> n instanceof com.stellarclient.ui.widgets.TextField, fields);
						return fields.isEmpty() ? "no field" : ((com.stellarclient.ui.widgets.TextField) fields.get(0)).value();
					});
					LOG.add(k.name + " typed anywhere: '" + got + "'");
					if (!got.equals("zo")) issue(k.name + ": typing anywhere gave '" + got + "', not 'zo'", "typing");
				}
				ctx.runOnClient(mc -> {
					List<Node> fields = new ArrayList<>();
					collect(root(mc).tree, n -> n instanceof com.stellarclient.ui.widgets.TextField, fields);
					for (Node f : fields) ((com.stellarclient.ui.widgets.TextField) f).setValue("");
					root(mc).focus(null);
				});
				ctx.waitTicks(2);
			}
			int count = ctx.computeOnClient(mc -> {
				UiRoot r = root(mc);
				if (r == null) return 0;
				List<Node> fields = new ArrayList<>();
				collect(r.tree, n -> n instanceof com.stellarclient.ui.widgets.TextField && n.enabled, fields);
				return fields.size();
			});
			for (int i = 0; i < count; i++) {
				int idx = i;
				float[] at = ctx.computeOnClient(mc -> {
					List<Node> fields = new ArrayList<>();
					collect(root(mc).tree, n -> n instanceof com.stellarclient.ui.widgets.TextField && n.enabled, fields);
					if (idx >= fields.size()) return null;
					float[] b = visibleBox(fields.get(idx));
					return b == null ? null : new float[] {(b[0] + b[2]) / 2f, (b[1] + b[3]) / 2f};
				});
				if (at == null) continue;
				int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
				ctx.getInput().setCursorPos(at[0] * scale, at[1] * scale);
				ctx.waitTicks(2);
				ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
				ctx.waitTick();
				ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
				ctx.waitTicks(2);
				String which = ctx.computeOnClient(mc -> describe(root(mc).focused() == null ? root(mc).tree : root(mc).focused()));
				boolean focused = ctx.computeOnClient(mc -> root(mc).focused() instanceof com.stellarclient.ui.widgets.TextField);
				if (!focused) {
					issue(k.name + ": clicking text box " + idx + " didn't focus it (focus: " + which + ")", "typing");
					continue;
				}
				if (!textInputOn(ctx)) {
					issue(k.name + ": text box " + which + " is focused but the window's text input is off", "typing");
					continue;
				}
				String before = ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.TextField) root(mc).focused()).value());
				ctx.getInput().typeChars("q7");
				ctx.waitTicks(2);
				String after = ctx.computeOnClient(mc -> ((com.stellarclient.ui.widgets.TextField) root(mc).focused()).value());
				LOG.add(k.name + " text box " + which + ": '" + before + "' -> '" + after + "'");
				// Coordinate boxes take digits only; a full hex colour box takes nothing more.
				boolean ok = which.startsWith("AxisField") ? after.contains("7") && !after.contains("q")
					: before.matches("#[0-9A-Fa-f]{6}") ? after.equals(before) : after.contains("q7");
				if (!ok) issue(k.name + ": typing in " + which + " gave '" + after + "'", "typing");
				ctx.runOnClient(mc -> {
					((com.stellarclient.ui.widgets.TextField) root(mc).focused()).setValue(before);
					root(mc).focus(null);
				});
				ctx.waitTicks(1);
			}
		} catch (Throwable t) {
			issue(k.name + ": CRASH in the typing pass " + t, "typing");
			LOG.add(k.name + " typing crashed: " + stack(t));
		}
		closeAll(ctx);
	}

	private static boolean textInputOn(ClientGameTestContext ctx) {
		ctx.waitTicks(1);
		//? if !=1.21.4 {
		//? if >=26.1 {
		return ctx.computeOnClient(mc -> {
			try {
				java.lang.reflect.Field f = com.mojang.blaze3d.platform.TextInputManager.class.getDeclaredField("textInputEnabled");
				f.setAccessible(true);
				return f.getBoolean(mc.textInputManager());
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		//?} else
		/*return true; // no text input switch before 26.1: the window always sends characters*/
		//?} else {
		/*return ctx.computeOnClient(mc -> {
			try {
				java.lang.reflect.Field f = com.mojang.blaze3d.platform.TextInputManager.class.getDeclaredField("textInputEnabled");
				f.setAccessible(true);
				return f.getBoolean(mc.textInputManager());
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		*///?}
	}

	/** Typing a profile name that's taken and pressing Enter asks first; Esc keeps the old profile. */
	private static void profileReplace(ClientGameTestContext ctx) {
		try {
			ctx.setScreen(() -> new ProfilesScreen(null));
			animate(ctx, 400);
			long before = ctx.computeOnClient(mc -> Profiles.list().size());
			ctx.getInput().typeChars("Bedwars");
			ctx.getInput().pressKey(InputConstants.KEY_RETURN);
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> root(mc).hasModal())) issue("profiles: saving over 'Bedwars' didn't ask first", "functional");
			ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
			animate(ctx, 300);
			if (!ctx.computeOnClient(mc -> mc.gui.screen() instanceof ProfilesScreen && Profiles.list().size() == before)) {
				issue("profiles: Esc on the replace dialog should keep the screen and the profiles", "functional");
			}
		} catch (Throwable t) {
			issue("profiles replace: CRASH " + t, "functional");
		}
		closeAll(ctx);
	}

	private static List<Case> filter(List<Case> all, String only) {
		if (only == null || only.isBlank()) return all;
		List<Case> out = new ArrayList<>();
		for (Case c : all) {
			for (String p : only.split(",")) if (c.name.startsWith(p)) out.add(c);
		}
		return out;
	}

	private static String cfg(int[] c) {
		return c[0] + "x" + c[1] + "@" + (c[2] == 0 ? "auto" : c[2]);
	}

	private static void window(ClientGameTestContext ctx, int[] c, boolean resize) {
		if (resize) ctx.getInput().resizeWindow(c[0], c[1]);
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(c[2]);
			mc.resizeGui();
		});
		ctx.waitTicks(3);
	}

	/** Long names in the lists (profiles, configs), so the sweep sees how they cut. */
	private static void longNames(ClientGameTestContext ctx, boolean on) {
		ctx.runOnClient(mc -> {
			if (on) {
				Profiles.saveCurrent(LONG);
				Profiles.saveCurrent("Bedwars");
				com.stellarclient.configs.Configs.list().forEach(c -> com.stellarclient.configs.Configs.delete(c.name()));
				com.stellarclient.configs.Configs.saveCurrent(LONG, java.util.EnumSet.allOf(com.stellarclient.configs.Configs.Part.class));
				Modules.CROSSHAIR.favorite = true;
				Modules.byId("fps").favorite = true;
			} else {
				Profiles.delete(LONG);
				Profiles.delete("Bedwars");
				com.stellarclient.configs.Configs.list().forEach(c -> com.stellarclient.configs.Configs.delete(c.name()));
				Modules.all().forEach(Module::resetToDefaults);
			}
		});
	}

	private static List<Case> worldCases() {
		List<Case> l = new ArrayList<>();
		l.add(new Case("pause", StellarPauseScreen::new));
		// The menu remembers its view and filter while the game runs, so each case sets both.
		for (ModGridPage.View v : ModGridPage.View.values()) {
			String view = v == ModGridPage.View.GRID ? "" : "-list";
			l.add(new Case("menu-all" + view, () -> new StellarMenuScreen(null), s -> menuState(s, v, ModGridPage.ALL, false)));
			l.add(new Case("menu-group" + view, () -> new StellarMenuScreen(null), s -> {
				menuState(s, v, ModGridPage.ALL, false);
				((StellarMenuScreen) s).openGroup("info");
			}));
			l.add(new Case("menu-favs" + view, () -> new StellarMenuScreen(null), s -> menuState(s, v, ModGridPage.ALL, true)));
			l.add(new Case("menu-new" + view, () -> new StellarMenuScreen(null), s -> menuState(s, v, ModGridPage.NEW, false)));
		}
		l.add(new Case("menu-crosshair", () -> new StellarMenuScreen(Modules.CROSSHAIR)));
		l.add(new Case("hud-editor", () -> new HudEditorScreen(null, null)));
		l.add(new Case("wardrobe", () -> new WardrobeScreen(null)));
		l.add(new Case("store", () -> new ShopScreen(null)));
		l.add(new Case("store-featured", () -> new ShopScreen(null).featured()));
		l.add(new Case("social", () -> new com.stellarclient.social.SocialScreen(null)));
		l.add(new Case("profiles", () -> new ProfilesScreen(null)));
		l.add(new Case("profiles-presets", () -> new ProfilesScreen(null), s -> ((ProfilesScreen) s).presets(true)));
		l.add(new Case("configs", () -> new com.stellarclient.configs.ConfigsScreen(null)));
		l.add(new Case("configs-public", () -> new com.stellarclient.configs.ConfigsScreen(null).showPublic(null)));
		l.add(new Case("configs-detail", () -> new com.stellarclient.configs.ConfigsScreen(null)
			.showPublic(com.stellarclient.configs.PublicConfigs.all().get(0).id())));
		l.add(new Case("stats", () -> new com.stellarclient.stats.StatisticsScreen(null)));
		l.add(new Case("stats-alltime", () -> new com.stellarclient.stats.StatisticsScreen(null).allTime(true)));
		l.add(new Case("session", () -> {
			com.stellarclient.stats.StatBlock s = new com.stellarclient.stats.StatBlock();
			s.kills = 14;
			s.deaths = 5;
			s.hits = 212;
			s.attacks = 268;
			s.longestCombo = 9;
			s.highestStreak = 6;
			s.playMs = 47 * 60_000L + 12_000L;
			s.distance = 3812;
			return new com.stellarclient.stats.SessionSummaryScreen(null, s);
		}));
		l.add(new Case("insights", () -> new com.stellarclient.insights.InsightsScreen(null)));
		l.add(new Case("studio", () -> new com.stellarclient.studio.StudioScreen(null)));
		l.add(new Case("workshop", () -> new com.stellarclient.workshop.WorkshopScreen(null)));
		l.add(new Case("sync", () -> new com.stellarclient.sync.SyncScreen(null)));
		l.add(new Case("orbit", () -> {
			com.stellarclient.orbit.OrbitScreen o = new com.stellarclient.orbit.OrbitScreen();
			o.forcedHover = 0;
			return o;
		}));
		l.add(new Case("keybinds", () -> new com.stellarclient.movement.KeybindsScreen(null)));
		l.add(new Case("boost", () -> new com.stellarclient.performance.BoostScreen(null)));
		l.add(new Case("practice", () -> new com.stellarclient.practice.PracticeScreen(null)));
		l.add(new Case("chatsearch", () -> new com.stellarclient.chat.ChatSearchScreen(null)));
		l.add(new Case("waypoint", () -> new com.stellarclient.waypoints.WaypointEditorScreen(null, 120, 64, -340, "minecraft:overworld")));
		l.add(new Case("map", com.stellarclient.map.WorldMapScreen::new));
		l.add(new Case("uidemo", com.stellarclient.ui.demo.UiDemoScreen::new));
		return l;
	}

	private static void menuState(Screen s, ModGridPage.View view, String filter, boolean favourites) {
		ModGridPage grid = ((StellarMenuScreen) s).grid();
		grid.view(view);
		grid.filter(filter);
		grid.favoritesOnly(favourites);
	}

	private static List<Case> titleCases() {
		List<Case> l = new ArrayList<>();
		l.add(new Case("title", StellarTitleScreen::new));
		l.add(new Case("title-menu", () -> new StellarMenuScreen(null)));
		l.add(new Case("title-store", () -> new ShopScreen(null)));
		l.add(new Case("title-wardrobe", () -> new WardrobeScreen(null)));
		l.add(new Case("title-social", () -> new com.stellarclient.social.SocialScreen(null)));
		l.add(new Case("title-profiles", () -> new ProfilesScreen(null)));
		l.add(new Case("title-configs", () -> new com.stellarclient.configs.ConfigsScreen(null)));
		l.add(new Case("title-boost", () -> new com.stellarclient.performance.BoostScreen(null)));
		return l;
	}

	// ------------------------------------------------------------------ the checks

	private static void audit(ClientGameTestContext ctx, Case k, String cfg, boolean shot) {
		try {
			ctx.setScreen(k.open);
			ctx.runOnClient(mc -> k.setup.accept(mc.gui.screen()));
			ctx.getInput().setCursorPos(1, 1);
			animate(ctx, 600);
			check(ctx, k.name, cfg);
			if (shot) ctx.takeScreenshot("qa-" + k.name + "-" + cfg.replace('@', '-'));
			// Then each scroll area scrolled to its end: the last rows must fit too.
			boolean scrolled = ctx.computeOnClient(mc -> {
				UiRoot r = root(mc);
				if (r == null) return false;
				List<ScrollPanel> panels = new ArrayList<>();
				collect(r.tree, n -> n instanceof ScrollPanel sp && sp.maxScroll() > 0, panels);
				panels.forEach(sp -> sp.scrollTo(sp.maxScroll(), true));
				return !panels.isEmpty();
			});
			if (scrolled) {
				animate(ctx, 200);
				check(ctx, k.name + " (scrolled to the end)", cfg);
			}
		} catch (Throwable t) {
			issue(k.name + ": CRASH " + t, cfg);
			LOG.add(k.name + " " + cfg + " crashed: " + stack(t));
		}
		closeAll(ctx);
	}

	/** Tab through the screen: focus must land on controls you can see; then Esc must leave the screen. */
	private static void keyboard(ClientGameTestContext ctx, Case k) {
		String cfg = "keyboard";
		try {
			ctx.setScreen(k.open);
			ctx.runOnClient(mc -> k.setup.accept(mc.gui.screen()));
			ctx.getInput().setCursorPos(1, 1);
			animate(ctx, 400);
			Screen opened = ctx.computeOnClient(mc -> mc.gui.screen());
			Set<String> seen = new LinkedHashSet<>();
			for (int i = 0; i < 30; i++) {
				ctx.getInput().pressKey(InputConstants.KEY_TAB);
				ctx.waitTicks(1);
				animate(ctx, 250);
				String bad = ctx.computeOnClient(mc -> {
					if (mc.gui.screen() != opened) return "Tab left the screen (now " + mc.gui.screen() + ")";
					UiRoot r = root(mc);
					if (r == null) return null;
					Node f = r.focused();
					if (f == null) return null;
					seen.add(describe(f));
					float[] b = visibleBox(f);
					if (b == null) return "focus went to a control scrolled out of view: " + describe(f);
					if (b[0] < -1 || b[1] < -1 || b[2] > mc.getWindow().getGuiScaledWidth() + 1 || b[3] > mc.getWindow().getGuiScaledHeight() + 1) {
						return "focus went to a control off the screen: " + describe(f) + " " + box(b);
					}
					return null;
				});
				if (bad != null) {
					issue(k.name + ": " + bad, cfg);
					if (bad.startsWith("Tab left")) break;
				}
			}
			if (seen.isEmpty() && ctx.computeOnClient(mc -> root(mc) != null)) issue(k.name + ": Tab never focuses anything", cfg);
			LOG.add(k.name + " tab order: " + seen);
			int presses = 0;
			// The title screen is the bottom of the stack: Esc stays there, as on vanilla's.
			while (!k.name.equals("title") && presses < 4 && ctx.computeOnClient(mc -> mc.gui.screen() == opened)) {
				ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
				ctx.waitTicks(2);
				animate(ctx, 100);
				presses++;
			}
			if (!k.name.equals("title") && ctx.computeOnClient(mc -> mc.gui.screen() == opened)) issue(k.name + ": Esc x4 never left the screen", cfg);
			else if (presses > 2) issue(k.name + ": Esc took " + presses + " presses to leave", cfg);
		} catch (Throwable t) {
			issue(k.name + ": CRASH in the keyboard pass " + t, cfg);
			LOG.add(k.name + " keyboard crashed: " + stack(t));
		}
		closeAll(ctx);
	}

	private static void closeAll(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() != null && !(mc.gui.screen() instanceof StellarTitleScreen) && mc.level == null) {
				mc.gui.setScreen(new StellarTitleScreen());
			} else if (mc.level != null) {
				mc.gui.setScreen(null);
			}
		});
		ctx.waitTicks(2);
	}

	/** Records one frame of text, then checks it against the node tree. */
	private static void check(ClientGameTestContext ctx, String name, String cfg) {
		ctx.runOnClient(mc -> {
			synchronized (FRAME) {
				FRAME.clear();
			}
			Text.probe = (text, x0, y0, x1, y1, clip, argb) -> {
				synchronized (FRAME) {
					FRAME.add(new Drawn(text, x0, y0, x1, y1, clip, argb));
				}
			};
		});
		ctx.waitTicks(1);
		List<String> found = ctx.computeOnClient(mc -> {
			Text.probe = null;
			List<Drawn> frame;
			synchronized (FRAME) {
				frame = dedupe(FRAME);
			}
			return analyse(mc, frame);
		});
		for (String f : found) issue(name + ": " + f, cfg);
	}

	private static List<Drawn> dedupe(List<Drawn> all) {
		Map<String, Drawn> m = new LinkedHashMap<>();
		for (Drawn d : all) {
			if ((d.argb >>> 24) < 0x30 || d.text.isBlank()) continue;
			m.putIfAbsent(d.text + "@" + Math.round(d.x0) + "," + Math.round(d.y0), d);
		}
		return new ArrayList<>(m.values());
	}

	private static List<String> analyse(Minecraft mc, List<Drawn> frame) {
		List<String> out = new ArrayList<>();
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		// Visible part of each string.
		List<float[]> vis = new ArrayList<>();
		for (Drawn d : frame) {
			ScreenRectangle c = d.clip;
			float cx0 = c == null ? 0 : c.left(), cy0 = c == null ? 0 : c.top();
			float cx1 = c == null ? sw : c.right(), cy1 = c == null ? sh : c.bottom();
			float[] v = {Math.max(d.x0, cx0), Math.max(d.y0, cy0), Math.min(d.x1, cx1), Math.min(d.y1, cy1)};
			vis.add(v[2] > v[0] && v[3] > v[1] ? v : null);
			if (v[2] <= v[0] || v[3] <= v[1]) continue;
			boolean fullClip = c == null || (cx0 <= 0 && cy0 <= 0 && cx1 >= sw && cy1 >= sh);
			if (d.x0 < -0.5f || d.x1 > sw + 0.5f || d.y0 < -0.5f || d.y1 > sh + 0.5f) {
				out.add("text off the screen '" + d.text + "' " + box(d.x0, d.y0, d.x1, d.y1));
			} else if (!fullClip && (d.x0 < cx0 - 1f || d.x1 > cx1 + 1f)) {
				out.add("text cut sideways by its clip '" + d.text + "' " + box(d.x0, d.y0, d.x1, d.y1) + " clip " + box(cx0, cy0, cx1, cy1));
			}
		}
		// Names cut down to almost nothing ("Cr…"): the layout leaves them no room.
		for (Drawn d : frame) {
			if (d.text.endsWith("…") && d.text.strip().length() <= 5 && d.text.length() > 1) out.add("text cut to almost nothing '" + d.text + "' " + box(d.x0, d.y0, d.x1, d.y1));
		}
		// Text on text.
		for (int i = 0; i < frame.size(); i++) {
			float[] a = vis.get(i);
			if (a == null) continue;
			for (int j = i + 1; j < frame.size(); j++) {
				float[] b = vis.get(j);
				if (b == null || frame.get(i).text.equals(frame.get(j).text)) continue;
				if (overlapX(a, b) > 1f && overlapY(a, b) > 1.5f) {
					out.add("text over text '" + frame.get(i).text + "' / '" + frame.get(j).text + "' at " + box(a));
				}
			}
		}
		UiRoot r = root(mc);
		if (r == null) return out;
		List<Node> nodes = new ArrayList<>();
		collect(r.tree, n -> n.interactive() && !(n instanceof ScrollPanel), nodes);
		boolean overlay = r.hasOverlay();
		List<float[]> boxes = new ArrayList<>();
		for (Node n : nodes) boxes.add(visibleBox(n));
		// Controls off the screen, or partly under another control (the mouse would hit that one instead).
		for (int i = 0; i < nodes.size(); i++) {
			float[] b = boxes.get(i);
			Node n = nodes.get(i);
			if (b == null || n.w <= 0 || n.h <= 0 || !n.enabled) continue;
			if (b[0] < -1 || b[1] < -1 || b[2] > sw + 1 || b[3] > sh + 1) out.add("control off the screen: " + describe(n) + " " + box(b));
			float[][] at = {{0.5f, 0.5f}, {0.15f, 0.2f}, {0.85f, 0.2f}, {0.15f, 0.8f}, {0.85f, 0.8f}};
			for (float[] f : at) {
				float px = b[0] + (b[2] - b[0]) * f[0], py = b[1] + (b[3] - b[1]) * f[1];
				if (px < 0 || py < 0 || px >= sw || py >= sh) continue;
				Node top = r.pick(px, py);
				if (top != null && top != n && !ancestor(n, top) && top.enabled) {
					out.add("control partly under another: " + describe(n) + " " + box(b) + " is covered by " + describe(top) + " " + box(visibleBoxOr(top)));
					break;
				}
			}
		}
		// Text that straddles a control's edge (spills out of it, or a neighbour's text runs into it).
		if (!overlay) {
			for (int i = 0; i < frame.size(); i++) {
				float[] t = vis.get(i);
				if (t == null) continue;
				for (int j = 0; j < nodes.size(); j++) {
					float[] b = boxes.get(j);
					if (b == null) continue;
					if (overlapX(t, b) > 1f && overlapY(t, b) > 1f && (t[0] < b[0] - 1f || t[2] > b[2] + 1f)) {
						out.add("text crosses the edge of " + describe(nodes.get(j)) + " " + box(b) + ": '" + frame.get(i).text + "' " + box(t));
					}
				}
			}
		}
		return out;
	}

	private static float overlapX(float[] a, float[] b) {
		return Math.min(a[2], b[2]) - Math.max(a[0], b[0]);
	}

	private static float overlapY(float[] a, float[] b) {
		return Math.min(a[3], b[3]) - Math.max(a[1], b[1]);
	}

	private static boolean ancestor(Node a, Node b) {
		for (Node p = b.parent(); p != null; p = p.parent()) if (p == a) return true;
		return false;
	}

	/** Screen box (x0, y0, x1, y1) of the part of a node not hidden by its scroll areas, or null. */
	private static float[] visibleBox(Node n) {
		float[] b = {n.x - n.scrollOffsetX(), n.y - n.scrollOffsetY(), 0, 0};
		b[2] = b[0] + n.w;
		b[3] = b[1] + n.h;
		for (Node p = n.parent(); p != null; p = p.parent()) {
			// Scroll areas and collapsible sections (folded, they hide their rows) clip what is inside them.
			if (p instanceof ScrollPanel || p instanceof com.stellarclient.ui.widgets.CollapsibleSection) {
				Node sp = p;
				float px = sp.x - sp.scrollOffsetX(), py = sp.y - sp.scrollOffsetY();
				b[0] = Math.max(b[0], px);
				b[1] = Math.max(b[1], py);
				b[2] = Math.min(b[2], px + sp.w);
				b[3] = Math.min(b[3], py + sp.h);
			}
		}
		return b[2] - b[0] > 0.5f && b[3] - b[1] > 0.5f ? b : null;
	}

	private static float[] visibleBoxOr(Node n) {
		float[] b = visibleBox(n);
		return b != null ? b : new float[] {n.x, n.y, n.x + n.w, n.y + n.h};
	}

	private static UiRoot root(Minecraft mc) {
		if (!(mc.gui.screen() instanceof UiScreen s)) return null;
		try {
			java.lang.reflect.Field f = UiScreen.class.getDeclaredField("root");
			f.setAccessible(true);
			return (UiRoot) f.get(s);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	@SuppressWarnings("unchecked")
	private static <T extends Node> void collect(Node root, java.util.function.Predicate<Node> p, List<T> out) {
		UiRoot r = root(Minecraft.getInstance());
		walk(root, p, (List<Node>) out);
		if (r != null && root == r.tree) {
			try {
				java.lang.reflect.Field f = UiRoot.class.getDeclaredField("overlays");
				f.setAccessible(true);
				for (Overlay o : (List<Overlay>) f.get(r)) if (!o.closing()) walk(o, p, (List<Node>) out);
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		}
	}

	private static void walk(Node n, java.util.function.Predicate<Node> p, List<Node> out) {
		if (!n.visible || n.opacity <= 0.01f) return;
		if (p.test(n)) out.add(n);
		for (Node c : n.children()) walk(c, p, out);
	}

	private static String describe(Node n) {
		String s = n.getClass().getSimpleName();
		if (s.isEmpty()) s = n.getClass().getName().replaceAll(".*\\.", "");
		if (n instanceof com.stellarclient.ui.widgets.Button b) return s + "[" + b.text() + "]";
		String t = n.tooltip();
		return t != null ? s + "(" + t + ")" : s;
	}

	private static String box(float... b) {
		return String.format(java.util.Locale.ROOT, "[%.0f,%.0f..%.0f,%.0f]", b[0], b[1], b[2], b[3]);
	}

	private static void issue(String text, String cfg) {
		ISSUES.computeIfAbsent(text, t -> new LinkedHashSet<>()).add(cfg);
	}

	private static String stack(Throwable t) {
		java.io.StringWriter w = new java.io.StringWriter();
		t.printStackTrace(new java.io.PrintWriter(w));
		return w.toString();
	}

	private static void report(ClientGameTestContext ctx) {
		StringBuilder b = new StringBuilder("Stellar QA sweep: " + ISSUES.size() + " issues\n\n");
		ISSUES.forEach((k, v) -> b.append(k).append("   ").append(v).append('\n'));
		b.append("\n---- log\n");
		LOG.forEach(l -> b.append(l).append('\n'));
		Path p = ctx.computeOnClient(mc -> mc.gameDirectory.toPath().resolve("qa-report.txt"));
		try {
			Files.writeString(p, b.toString());
		} catch (IOException e) {
			throw new AssertionError(e);
		}
		System.out.println("[QA] report at " + p.toAbsolutePath() + " (" + ISSUES.size() + " issues)");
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
}
//?}
