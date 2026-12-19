package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.gui.HudEditorScreen;
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.gui.menu.MenuCard;
import com.stellarclient.hud.HudModule;
import com.stellarclient.hud.StellarHud;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.ui.core.Node;
import com.stellarclient.ui.core.UiRoot;
import com.stellarclient.ui.core.UiScreen;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;

/**
 * HUD and menu-search checks for STELLAR_GAMETEST_ONLY=hudqa. STELLAR_QA=a,b picks parts:
 * user (the HUD with the config already in the run folder, no reset), search (the Right Shift menu search with
 * real input), potions (Potion Effects and the vanilla icons), modules (every HUD module on its own, at GUI
 * scales 2 and 4 and in a small window), clicks (CPS counts with the HUD hidden or F3 open). Notes go to
 * qa-hud.txt in the run folder; screenshots are qa-*.
 */
public final class QaHudTests {
	private static final Path REPORT = Path.of("qa-hud.txt");

	private QaHudTests() {
	}

	public static void run(ClientGameTestContext ctx) {
		String parts = System.getenv().getOrDefault("STELLAR_QA", "user,search");
		Set<String> want = Set.of(parts.split(","));
		note("==== hudqa " + parts + " " + java.time.LocalTime.now());
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.waitTicks(60);
			if (want.contains("user")) userHud(ctx, world);
			if (want.contains("search")) {
				search(ctx, "user");
				ctx.runOnClient(StellarClientGameTest::resetAll);
				ctx.waitTicks(5);
				search(ctx, "default");
			}
			if (want.contains("potions")) potions(ctx, world);
			if (want.contains("modules")) modules(ctx, world);
			if (want.contains("clicks")) clicks(ctx);
		}
		ctx.waitTicks(10);
		// A fight ends in the session summary; close it so the run ends on the title screen.
		ctx.runOnClient(mc -> {
			if (mc.gui.screen() instanceof com.stellarclient.stats.SessionSummaryScreen s) s.onClose();
			com.stellarclient.gui.title.MenuTransitions.vanillaForTests = true;
		});
		ctx.setScreen(net.minecraft.client.gui.screens.TitleScreen::new);
		ctx.waitTicks(2);
	}

	// ------------------------------------------------------------------ 1: the user's HUD

	/**
	 * The HUD with a player's own setup: STELLAR_QA_CONFIG is a copy of their stellar.json (loaded as at startup),
	 * and F3 entity hitboxes are set to "always on", as in their debug-profile.json. Then the F3 screen itself.
	 */
	private static void userHud(ClientGameTestContext ctx, TestSingleplayerContext world) {
		String config = System.getenv("STELLAR_QA_CONFIG");
		if (config != null) {
			ctx.runOnClient(mc -> {
				try {
					Files.copy(Path.of(config), net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("stellar.json"),
						java.nio.file.StandardCopyOption.REPLACE_EXISTING);
				} catch (IOException e) {
					throw new AssertionError(e);
				}
				com.stellarclient.config.StellarConfig.load();
			});
		}
		world.getServer().runCommand("item replace entity @a armor.chest with diamond_chestplate");
		world.getServer().runCommand("item replace entity @a armor.head with iron_helmet");
		world.getServer().runCommand("give @a golden_apple 5");
		world.getServer().runCommand("give @a ender_pearl 16");
		ctx.runOnClient(mc -> mc.debugEntries.setStatus(net.minecraft.client.gui.components.debug.DebugScreenEntries.ENTITY_HITBOXES,
			net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.ALWAYS_ON));
		guiScale(ctx, 2);
		ctx.getInput().resizeWindow(1920, 1080);
		ctx.waitTicks(40);
		note(ctx.computeOnClient(QaHudTests::hudState));
		ctx.takeScreenshot("qa-user-hud-hitboxes");
		ctx.runOnClient(mc -> mc.debugEntries.setOverlayVisible(true));
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-user-hud-f3");
		ctx.runOnClient(mc -> {
			mc.debugEntries.setOverlayVisible(false);
			mc.debugEntries.setStatus(net.minecraft.client.gui.components.debug.DebugScreenEntries.ENTITY_HITBOXES,
				net.minecraft.client.gui.components.debug.DebugScreenEntryStatus.NEVER);
		});
		ctx.getInput().resizeWindow(854, 480);
		ctx.waitTicks(5);
	}

	/** Every reason the Stellar HUD could be skipped, and where each enabled element would draw. */
	static String hudState(Minecraft mc) {
		StringBuilder b = new StringBuilder();
		int sw = mc.getWindow().getGuiScaledWidth();
		int sh = mc.getWindow().getGuiScaledHeight();
		b.append("hidden=").append(StellarHud.hidden).append(" hudHidden=").append(mc.gui.hud.isHidden())
			.append(" showDebugScreen=").append(mc.getDebugOverlay().showDebugScreen()).append(" f3=").append(mc.debugEntries.isOverlayVisible())
			.append(" screen=").append(mc.gui.screen())
			.append(" focus=").append(Modules.FOCUS.enabled).append(" gui=").append(sw).append('x').append(sh)
			.append(" scale=").append(mc.getWindow().getGuiScale()).append('\n');
		for (HudModule m : StellarHud.MODULES) {
			if (!m.enabled) continue;
			b.append("  ").append(m.id()).append(" render=").append(m.shouldRender(mc)).append(" focusHides=")
				.append(Modules.FOCUS.hides(m)).append(" at ").append(m.screenLeft(mc, sw)).append(',').append(m.screenTop(mc, sh))
				.append(" size ").append(m.screenWidth(mc)).append('x').append(m.screenHeight(mc)).append('\n');
		}
		return b.toString();
	}

	// ------------------------------------------------------------------ 2: menu search, real input

	private static void search(ClientGameTestContext ctx, String label) {
		String p = "qa-search-" + label + "-";
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		ctx.getInput().setCursorPos(2, 2);
		// Right Shift opens the HUD editor; STELLAR SETTINGS opens the menu (both with real input).
		ctx.getInput().pressKey(InputConstants.KEY_RSHIFT);
		ctx.waitForScreen(HudEditorScreen.class);
		animate(ctx, 500);
		float[] gear = ctx.computeOnClient(mc -> ((HudEditorScreen) mc.gui.screen()).settingsButtonCentre());
		clickAt(ctx, gear[0], gear[1]);
		ctx.waitForScreen(StellarMenuScreen.class);
		animate(ctx, 700);

		// a) Typing anywhere on the grid.
		typeReal(ctx, "zoom");
		animate(ctx, 400);
		String a = searchState(ctx);
		note(label + " typed 'zoom': " + a);
		ctx.takeScreenshot(p + "a-typed");
		expect(a.startsWith("zoom|Zoom"), label + ": typing on the grid should search for Zoom, got " + a);

		// b) Backspace clears it a letter at a time.
		for (int i = 0; i < 4; i++) ctx.getInput().pressKey(InputConstants.KEY_BACKSPACE);
		animate(ctx, 300);
		String b = searchState(ctx);
		note(label + " after 4 backspaces: " + b);
		expect(b.startsWith("|"), label + ": backspace should empty the search, got " + b);

		// c) Click the field, then type.
		click(ctx, "the search field", n -> n == menu(Minecraft.getInstance()).grid().search);
		typeReal(ctx, "crosshair");
		animate(ctx, 400);
		String c = searchState(ctx);
		note(label + " clicked and typed 'crosshair': " + c);
		ctx.takeScreenshot(p + "c-clicked");
		expect(c.startsWith("crosshair|Crosshair"), label + ": clicking the field then typing should search, got " + c);

		// d) The clear (x) button.
		float[] box = box(ctx, n -> n == menu(Minecraft.getInstance()).grid().search);
		clickAt(ctx, box[0] + box[2] - box[3] / 2f, box[1] + box[3] / 2f);
		animate(ctx, 300);
		String d = searchState(ctx);
		note(label + " after the x: " + d);
		expect(d.startsWith("|"), label + ": the clear button should empty the search, got " + d);

		// e) Ctrl+F after clicking elsewhere, then a setting name.
		clickAt(ctx, 4, 4);
		ctx.getInput().holdControl();
		ctx.getInput().pressKey(InputConstants.KEY_F);
		ctx.getInput().releaseControl();
		ctx.waitTicks(2);
		boolean focused = ctx.computeOnClient(mc -> mc.gui.screen() instanceof StellarMenuScreen s && ui(mc).focused() == s.grid().search);
		note(label + " Ctrl+F focused the field: " + focused);
		expect(focused, label + ": Ctrl+F should focus the search");
		typeReal(ctx, "opacity");
		animate(ctx, 400);
		String e = searchState(ctx);
		note(label + " Ctrl+F then 'opacity': " + e);
		ctx.takeScreenshot(p + "e-setting");
		expect(e.startsWith("opacity|"), label + ": Ctrl+F then typing should search, got " + e);

		// f) Clicking a result opens that mod's settings with the matched setting flashing.
		String target = ctx.computeOnClient(mc -> {
			Node first = menu(mc).grid().firstItem();
			return first instanceof MenuCard card && card.module() != null ? card.module().id() : null;
		});
		expect(target != null, label + ": no result card for 'opacity'");
		click(ctx, "the first result", n -> n == menu(Minecraft.getInstance()).grid().firstItem());
		animate(ctx, 500);
		String f = ctx.computeOnClient(mc -> {
			if (!(mc.gui.screen() instanceof StellarMenuScreen s)) return "screen " + mc.gui.screen();
			if (s.settingsPage() == null) return "still on the grid";
			return s.settingsPage().module.id();
		});
		note(label + " clicked the first result (" + target + "): " + f);
		ctx.takeScreenshot(p + "f-result");
		expect(target.equals(f), label + ": clicking the result should open " + target + "'s settings, got " + f);
		escape(ctx);
		escape(ctx);
		escape(ctx);
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
	}

	private static String searchState(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> {
			if (!(mc.gui.screen() instanceof StellarMenuScreen s)) return "?|screen " + mc.gui.screen();
			Node first = s.grid().firstItem();
			String name = first instanceof MenuCard c ? (c.module() != null ? c.module().name() : "group " + c.group().name()) : String.valueOf(first);
			return s.grid().search.value() + "|" + name + "|focus=" + describe(ui(mc).focused());
		});
	}

	// ------------------------------------------------------------------ 3: potions

	private static void potions(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(StellarClientGameTest::resetAll);
		world.getServer().runCommand("effect give @a minecraft:speed 120 1");
		world.getServer().runCommand("effect give @a minecraft:strength 90 0");
		world.getServer().runCommand("effect give @a minecraft:poison 30 0");
		world.getServer().runCommand("effect give @a minecraft:fire_resistance 300 0");
		ctx.waitTicks(10);
		HudModule pe = (HudModule) Modules.byId("potion_effects");
		ctx.runOnClient(mc -> pe.setEnabled(false));
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-potions-off");
		ctx.runOnClient(mc -> pe.setEnabled(true));
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-potions-on");
		note("potions: " + ctx.computeOnClient(QaHudTests::hudState));
		expect(ctx.computeOnClient(mc -> ((com.stellarclient.hud.modules.PotionEffectsModule) pe).hidesVanillaIcons()),
			"Potion Effects on should hide vanilla's icons by default");
		ctx.runOnClient(mc -> ((com.stellarclient.hud.modules.PotionEffectsModule) pe).hideVanilla.set(false));
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-potions-on-keep-vanilla");
		ctx.runOnClient(mc -> ((com.stellarclient.hud.modules.PotionEffectsModule) pe).hideVanilla.reset());
		advancementStyle(ctx, world, (com.stellarclient.hud.modules.PotionEffectsModule) pe);
		ctx.runOnClient(mc -> mc.debugEntries.setOverlayVisible(true));
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-potions-f3");
		ctx.runOnClient(mc -> mc.debugEntries.setOverlayVisible(false));
		ctx.runOnClient(mc -> pe.resetToDefaults());
		// Open screens draw over the HUD: the survival inventory (its effect list beside the minimap) and a chest.
		ctx.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-potions-inventory");
		world.getServer().runCommand("setblock ~ ~ ~2 chest");
		ctx.setScreen(() -> null);
		ctx.waitTicks(3);
		ctx.runOnClient(mc -> mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND,
			new net.minecraft.world.phys.BlockHitResult(mc.player.position().add(0.5, 0.5, 2.5), net.minecraft.core.Direction.UP,
				net.minecraft.core.BlockPos.containing(mc.player.position().add(0, 0, 2)), false)));
		ctx.waitTicks(10);
		ctx.takeScreenshot("qa-potions-chest");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		world.getServer().runCommand("effect clear @a");
		ctx.waitTicks(5);
	}

	/**
	 * The Advancement style (the default): a short effect running out, an endless one, one with hidden particles,
	 * at GUI scales 2 to 4, anchored to the bottom right, with more effects than fit, in the HUD editor and as List.
	 */
	private static void advancementStyle(ClientGameTestContext ctx, TestSingleplayerContext world, com.stellarclient.hud.modules.PotionEffectsModule pe) {
		expect(ctx.computeOnClient(mc -> pe.style.is("Advancement")), "Potion Effects should default to the Advancement style");
		ctx.runOnClient(mc -> pe.style.fromJson(new com.google.gson.JsonPrimitive("List")));
		expect(ctx.computeOnClient(mc -> pe.style.is("List")), "a saved List style should load as List");
		ctx.runOnClient(mc -> pe.style.fromJson(new com.google.gson.JsonPrimitive("Cards")));
		expect(ctx.computeOnClient(mc -> pe.style.is("Advancement")), "a saved Cards style should load as Advancement");
		world.getServer().runCommand("effect give @a minecraft:regeneration 9 1");
		world.getServer().runCommand("effect give @a minecraft:night_vision infinite 0");
		world.getServer().runCommand("effect give @a minecraft:haste 60 2 true");
		ctx.waitTicks(10);
		ctx.takeScreenshot("qa-potions-adv-s2");
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-potions-adv-s2-blink");
		note("potions adv: count=" + ctx.computeOnClient(mc -> mc.player.getActiveEffects().size()) + " box="
			+ ctx.computeOnClient(mc -> pe.screenLeft(mc, mc.getWindow().getGuiScaledWidth()) + "," + pe.screenTop(mc, mc.getWindow().getGuiScaledHeight())
				+ " " + pe.screenWidth(mc) + "x" + pe.screenHeight(mc)));
		for (int scale : new int[] {3, 4}) {
			ctx.getInput().resizeWindow(scale == 3 ? 1280 : 1920, scale == 3 ? 720 : 1080);
			guiScale(ctx, scale);
			ctx.waitTicks(3);
			ctx.takeScreenshot("qa-potions-adv-s" + scale);
		}
		// Anchored to the bottom-right corner: the stack grows upward and stays on screen.
		ctx.runOnClient(mc -> {
			pe.anchorRight = true;
			pe.anchorBottom = true;
			pe.x = 4;
			pe.y = 4;
		});
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-potions-adv-s4-bottom-right");
		ctx.setScreen(() -> new HudEditorScreen(null, null));
		animate(ctx, 600);
		ctx.takeScreenshot("qa-potions-adv-s4-editor");
		ctx.setScreen(() -> null);
		ctx.waitTicks(2);
		ctx.getInput().resizeWindow(854, 480);
		guiScale(ctx, 2);
		ctx.runOnClient(mc -> pe.resetPosition());
		// More effects than fit: the last toast sums up the rest.
		for (String e : new String[] {"jump_boost", "water_breathing", "invisibility", "slowness", "weakness", "luck", "slow_falling"}) {
			world.getServer().runCommand("effect give @a minecraft:" + e + " 45 0");
		}
		ctx.waitTicks(5);
		ctx.takeScreenshot("qa-potions-adv-overflow");
		note("potions overflow: effects=" + ctx.computeOnClient(mc -> mc.player.getActiveEffects().size()) + " h=" + ctx.computeOnClient(mc -> pe.screenHeight(mc))
			+ " guiH=" + ctx.computeOnClient(mc -> mc.getWindow().getGuiScaledHeight()));
		expect(ctx.computeOnClient(mc -> pe.screenHeight(mc) <= mc.getWindow().getGuiScaledHeight()), "the toast stack should fit on screen");
		ctx.runOnClient(mc -> pe.style.set("List"));
		ctx.waitTicks(3);
		ctx.takeScreenshot("qa-potions-list");
		ctx.runOnClient(mc -> pe.style.reset());
		world.getServer().runCommand("effect clear @a");
		world.getServer().runCommand("effect give @a minecraft:speed 120 1");
		world.getServer().runCommand("effect give @a minecraft:strength 90 0");
		world.getServer().runCommand("effect give @a minecraft:poison 30 0");
		world.getServer().runCommand("effect give @a minecraft:fire_resistance 300 0");
		ctx.waitTicks(5);
	}

	// ------------------------------------------------------------------ 4: every HUD module

	/**
	 * Each HUD module alone at its default place, at GUI scales 2 and 4 and in a small window (a "BOX" line per
	 * shot, for cropping contact sheets), every style of each module, a sweep through every setting (a crash fails
	 * the test), and the HUD editor with everything on.
	 */
	private static void modules(ClientGameTestContext ctx, TestSingleplayerContext world) {
		ctx.runOnClient(StellarClientGameTest::resetAll);
		world.getServer().runCommand("time set noon");
		world.getServer().runCommand("item replace entity @a armor.chest with diamond_chestplate");
		world.getServer().runCommand("item replace entity @a armor.head with iron_helmet[damage=150]");
		world.getServer().runCommand("item replace entity @a armor.feet with elytra[damage=400]");
		world.getServer().runCommand("item replace entity @a weapon.mainhand with diamond_sword[damage=1500]");
		world.getServer().runCommand("item replace entity @a weapon.offhand with totem_of_undying");
		world.getServer().runCommand("give @a totem_of_undying 2");
		world.getServer().runCommand("give @a ender_pearl 16");
		world.getServer().runCommand("give @a golden_apple 5");
		world.getServer().runCommand("give @a arrow 64");
		world.getServer().runCommand("xp add @a 30 levels");
		world.getServer().runCommand("effect give @a minecraft:speed 120 1");
		world.getServer().runCommand("effect give @a minecraft:poison 30 0");
		ctx.waitTicks(10);
		// A few real hits on a zombie, so combo, reach, fight timer and the like have something to show.
		world.getServer().runCommand("summon zombie ~ ~ ~2.5 {NoAI:1b,Health:200f,Attributes:[{id:\"max_health\",base:200}]}");
		ctx.waitTicks(5);
		ctx.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
			mc.player.position().add(0, 1.2, 2.5)));
		for (int i = 0; i < 4; i++) {
			ctx.getInput().pressKey(o -> o.keyAttack);
			ctx.waitTicks(12);
		}
		ctx.runOnClient(mc -> mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
			mc.player.position().add(4, 1.0, -3)));
		ctx.waitTicks(5);

		String only = System.getenv("STELLAR_QA_MODULES");
		List<String> ids = new ArrayList<>();
		for (HudModule m : StellarHud.MODULES) if (only == null || List.of(only.split(",")).contains(m.id())) ids.add(m.id());
		// Scale 2 in a 720p window, scale 4 at 1080p (a smaller window caps the GUI scale).
		for (int scale : new int[] {2, 4}) {
			ctx.getInput().resizeWindow(scale == 2 ? 1280 : 1920, scale == 2 ? 720 : 1080);
			guiScale(ctx, scale);
			for (String id : ids) shoot(ctx, id, "s" + scale);
		}
		guiScale(ctx, 2);
		ctx.getInput().resizeWindow(640, 360);
		ctx.waitTicks(5);
		for (String id : ids) shoot(ctx, id, "small");
		ctx.getInput().resizeWindow(854, 480);
		ctx.waitTicks(5);

		// Every style, and a sweep through every setting.
		for (String id : ids) {
			HudModule m = (HudModule) Modules.byId(id);
			ctx.runOnClient(mc -> {
				for (HudModule o : StellarHud.MODULES) o.setEnabledQuietly(false);
				m.resetToDefaults();
				m.setEnabledQuietly(true);
			});
			for (com.stellarclient.setting.Setting<?> s : m.settings()) {
				if (s instanceof com.stellarclient.setting.ModeSetting mode) {
					for (String option : mode.options()) {
						ctx.runOnClient(mc -> mode.set(option));
						ctx.waitTicks(2);
						if (!option.equals(mode.options().getFirst())) shoot(ctx, id, "mode-" + mode.id() + "-" + option.replaceAll("[^A-Za-z0-9]", ""), false);
					}
					ctx.runOnClient(mc -> mode.reset());
				} else if (s instanceof com.stellarclient.setting.BooleanSetting bool) {
					ctx.runOnClient(mc -> bool.toggle());
					ctx.waitTicks(2);
					ctx.runOnClient(mc -> bool.reset());
				} else if (s instanceof com.stellarclient.setting.NumberSetting num) {
					ctx.runOnClient(mc -> num.set(num.min()));
					ctx.waitTicks(2);
					ctx.runOnClient(mc -> num.set(num.max()));
					ctx.waitTicks(2);
					ctx.runOnClient(mc -> num.reset());
				}
			}
			ctx.waitTicks(1);
		}
		note("settings sweep done for " + ids.size() + " modules");

		// The HUD editor with everything on (turned on one by one, as from the menu, so each finds a free spot).
		ctx.runOnClient(mc -> {
			Modules.all().forEach(Module::resetToDefaults);
			for (HudModule o : StellarHud.MODULES) o.setEnabledQuietly(false);
			for (String id : ids) Modules.byId(id).setEnabled(true);
		});
		for (int scale : new int[] {2, 4}) {
			ctx.getInput().resizeWindow(scale == 2 ? 1280 : 1920, scale == 2 ? 720 : 1080);
			guiScale(ctx, scale);
			ctx.waitTicks(3);
			ctx.takeScreenshot("qa-all-hud-s" + scale);
			ctx.setScreen(() -> new HudEditorScreen(null, null));
			animate(ctx, 600);
			ctx.takeScreenshot("qa-all-editor-s" + scale);
			ctx.setScreen(() -> null);
			ctx.waitTicks(2);
		}
		guiScale(ctx, 2);
		ctx.runOnClient(mc -> Modules.all().forEach(Module::resetToDefaults));
		ctx.waitTicks(5);
	}

	private static void shoot(ClientGameTestContext ctx, String id, String tag) {
		shoot(ctx, id, tag, true);
	}

	/** Shows one module alone (reset to its defaults unless {@code reset} is false), notes its box, takes a screenshot. */
	private static void shoot(ClientGameTestContext ctx, String id, String tag, boolean reset) {
		ctx.runOnClient(mc -> {
			HudModule m = (HudModule) Modules.byId(id);
			for (HudModule o : StellarHud.MODULES) if (o != m) o.setEnabledQuietly(false);
			// Turned on as from the menu, so it steps out of the way when its spot is taken.
			if (reset) {
				m.resetToDefaults();
				m.setEnabledQuietly(false);
				m.setEnabled(true);
			}
			m.setEnabledQuietly(true);
		});
		ctx.waitTicks(3);
		String name = "qa-mod-" + tag + "-" + id;
		String box = ctx.computeOnClient(mc -> {
			HudModule m = (HudModule) Modules.byId(id);
			int sw = mc.getWindow().getGuiScaledWidth();
			int sh = mc.getWindow().getGuiScaledHeight();
			return m.screenLeft(mc, sw) + " " + m.screenTop(mc, sh) + " " + m.screenWidth(mc) + " " + m.screenHeight(mc) + " "
				+ mc.getWindow().getGuiScale() + " " + m.shouldRender(mc);
		});
		note("BOX " + name + " " + box);
		ctx.takeScreenshot(name);
	}

	// ------------------------------------------------------------------ 5: clicks with the HUD hidden

	/** Attack clicks count for CPS and fight stats with the HUD hidden (F1) and with F3 open, not only while it draws. */
	private static void clicks(ClientGameTestContext ctx) {
		for (String state : new String[] {"shown", "f1", "f3"}) {
			ctx.runOnClient(mc -> {
				if (state.equals("f1")) mc.gui.hud.toggle();
				if (state.equals("f3")) mc.debugEntries.setOverlayVisible(true);
			});
			ctx.waitTicks(2);
			long before = ctx.computeOnClient(mc -> StellarHud.LEFT_CLICKS.total());
			for (int i = 0; i < 3; i++) {
				// Held over a few frames like a real click (pressKey presses and releases before a frame is drawn).
				ctx.getInput().holdKey(o -> o.keyAttack);
				ctx.waitTicks(2);
				ctx.getInput().releaseKey(o -> o.keyAttack);
				ctx.waitTicks(2);
			}
			long counted = ctx.computeOnClient(mc -> StellarHud.LEFT_CLICKS.total()) - before;
			int cps = ctx.computeOnClient(mc -> StellarHud.LEFT_CLICKS.cps());
			note("clicks " + state + ": counted=" + counted + " cps=" + cps);
			ctx.runOnClient(mc -> {
				if (state.equals("f1")) mc.gui.hud.toggle();
				if (state.equals("f3")) mc.debugEntries.setOverlayVisible(false);
			});
			expect(counted == 3, "3 attack clicks with the HUD " + state + " should count 3, counted " + counted);
		}
	}

	// ------------------------------------------------------------------ helpers

	static void note(String line) {
		System.out.println("[qa] " + line);
		try {
			Files.writeString(REPORT, line + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		} catch (IOException e) {
			// the console copy is enough
		}
	}

	/**
	 * Types like a real keyboard: on 26.x the window only sends characters while its (SDL) text input is on, but
	 * TestInput.typeChars hands them to the game directly. So check text input is on first, then type.
	 */
	static void typeReal(ClientGameTestContext ctx, String text) {
		ctx.waitTicks(1);
		//? if !=1.21.4 {
		//? if >=26.1 {
		boolean on = ctx.computeOnClient(mc -> {
			try {
				java.lang.reflect.Field f = com.mojang.blaze3d.platform.TextInputManager.class.getDeclaredField("textInputEnabled");
				f.setAccessible(true);
				return f.getBoolean(mc.textInputManager());
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		//?} else
		/*boolean on = true; // no text input switch before 26.1: the window always sends characters*/
		//?} else {
		/*boolean on = ctx.computeOnClient(mc -> {
			try {
				java.lang.reflect.Field f = com.mojang.blaze3d.platform.TextInputManager.class.getDeclaredField("textInputEnabled");
				f.setAccessible(true);
				return f.getBoolean(mc.textInputManager());
			} catch (ReflectiveOperationException e) {
				throw new AssertionError(e);
			}
		});
		*///?}
		note("text input on before typing '" + text + "': " + on);
		expect(on, "the window's text input is off, so typing '" + text + "' would do nothing in a real game");
		ctx.getInput().typeChars(text);
	}

	private static void expect(boolean ok, String what) {
		if (!ok) {
			note("FAIL " + what);
			throw new AssertionError(what);
		}
	}

	static UiRoot ui(Minecraft mc) {
		if (!(mc.gui.screen() instanceof UiScreen s)) return null;
		try {
			java.lang.reflect.Field f = UiScreen.class.getDeclaredField("root");
			f.setAccessible(true);
			return (UiRoot) f.get(s);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	static StellarMenuScreen menu(Minecraft mc) {
		return (StellarMenuScreen) mc.gui.screen();
	}

	static String describe(Node n) {
		return n == null ? "none" : n.getClass().getSimpleName();
	}

	private static Node find(Minecraft mc, Predicate<Node> p) {
		UiRoot r = ui(mc);
		return r == null ? null : find(r.tree, p);
	}

	private static Node find(Node n, Predicate<Node> p) {
		if (!n.visible) return null;
		if (p.test(n)) return n;
		for (Node c : n.children()) {
			Node f = find(c, p);
			if (f != null) return f;
		}
		return null;
	}

	static float[] box(ClientGameTestContext ctx, Predicate<Node> p) {
		float[] b = ctx.computeOnClient(mc -> {
			Node n = find(mc, p);
			return n == null ? null : new float[] {n.x - n.scrollOffsetX(), n.y - n.scrollOffsetY(), n.w, n.h};
		});
		if (b == null) throw new AssertionError("Nothing on screen matches");
		return b;
	}

	/** Clicks the middle of a node with the real mouse, after checking the mouse would hit it there. */
	static void click(ClientGameTestContext ctx, String what, Predicate<Node> p) {
		float[] b = box(ctx, p);
		float cx = b[0] + b[2] / 2f;
		float cy = b[1] + b[3] / 2f;
		String hit = ctx.computeOnClient(mc -> {
			Node top = ui(mc).pick(cx, cy);
			return p.test(top) ? null : describe(top);
		});
		if (hit != null) throw new AssertionError(what + ": the mouse would hit " + hit);
		clickAt(ctx, cx, cy);
	}

	static void clickAt(ClientGameTestContext ctx, float guiX, float guiY) {
		int scale = ctx.computeOnClient(mc -> mc.getWindow().getGuiScale());
		ctx.getInput().setCursorPos(guiX * scale, guiY * scale);
		ctx.waitTicks(2);
		ctx.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTick();
		ctx.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		ctx.waitTicks(2);
	}

	static void escape(ClientGameTestContext ctx) {
		ctx.getInput().pressKey(InputConstants.KEY_ESCAPE);
		ctx.waitTicks(2);
	}

	static void guiScale(ClientGameTestContext ctx, int scale) {
		ctx.runOnClient(mc -> {
			mc.options.guiScale().set(scale);
			mc.resizeGui();
		});
		ctx.waitTicks(2);
	}

	/** Lets wall-clock time pass in 50 ms frames, so toolkit animations run. */
	static void animate(ClientGameTestContext ctx, long ms) {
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
