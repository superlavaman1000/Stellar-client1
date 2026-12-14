package dev.stellarclient.dev;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.stellarclient.StellarClient;
import dev.stellarclient.core.Rect;
import dev.stellarclient.core.WidgetLayout;
import dev.stellarclient.mixin.MouseHandlerInvoker;
import dev.stellarclient.ui.HudEditorScreen;
import dev.stellarclient.ui.StellarScreen;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.tutorial.TutorialSteps;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;

/**
 * DEVELOPMENT ONLY. Scripted end-to-end check of the first playable slice, run with
 * {@code gradlew runClient -PstellarAutotest=capture|verify|shots}. Refuses to run outside the Fabric dev
 * environment. It creates or opens a local flat test world, feeds clicks through MouseHandler.onPress
 * (the same entry point GLFW calls), drives the real overlay and editor screens, takes screenshots and
 * checks that edited layouts survive a restart. Results go to {@code run/stellar-autotest/}.
 */
public final class DevHarness {
	private static final String WORLD = "stellar-autotest";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final String mode;
	private final Path out;
	private boolean worldRequested;
	private int worldTicks = -1;
	private int quitAt = -1;
	private final StringBuilder report = new StringBuilder();
	private final java.util.List<Long> leftPresses = new java.util.ArrayList<>();
	private final java.util.List<Long> rightPresses = new java.util.ArrayList<>();

	private DevHarness(String mode, Path out) {
		this.mode = mode;
		this.out = out;
	}

	public static void installIfRequested() {
		String mode = System.getProperty("stellar.dev.autotest");
		if (mode == null) {
			return;
		}
		if (!FabricLoader.getInstance().isDevelopmentEnvironment()) {
			StellarClient.LOG.warn("Ignoring stellar.dev.autotest outside the development environment.");
			return;
		}
		Path out = FabricLoader.getInstance().getGameDir().resolve("stellar-autotest");
		DevHarness h = new DevHarness(mode, out);
		ClientTickEvents.END_CLIENT_TICK.register(h::tick);
		StellarClient.LOG.info("[autotest] mode={}", mode);
	}

	private void tick(Minecraft mc) {
		mc.options.pauseOnLostFocus = false;
		if (!worldRequested) {
			if (mc.screen instanceof TitleScreen || mc.screen != null && mc.screen.getClass().getSimpleName().contains("Onboarding")) {
				openWorld(mc);
			}
			return;
		}
		if (quitAt >= 0) {
			if (++quitAt > 60) {
				mc.stop();
			}
			return;
		}
		if (mc.player == null || mc.level == null) {
			return;
		}
		worldTicks++;
		try {
			switch (mode) {
				case "capture" -> capture(mc, worldTicks);
				case "verify" -> verify(mc, worldTicks);
				case "shots" -> shots(mc, worldTicks);
				default -> {
					log("unknown mode " + mode);
					quit(mc);
				}
			}
		} catch (Exception e) {
			log("FAIL exception at tick " + worldTicks + ": " + e);
			StellarClient.LOG.error("[autotest] failed", e);
			quit(mc);
		}
	}

	private void openWorld(Minecraft mc) {
		worldRequested = true;
		mc.options.onboardAccessibility = false;
		mc.options.skipMultiplayerWarning = true;
		mc.options.guiScale().set(2); // the layout reference scale, see docs/DECISIONS.md
		mc.getTutorial().setStep(TutorialSteps.NONE);
		mc.options.save();
		mc.resizeDisplay();
		if (mc.getLevelSource().levelExists(WORLD)) {
			log("opening existing world " + WORLD);
			mc.createWorldOpenFlows().openWorld(WORLD, () -> mc.setScreen(new TitleScreen()));
		} else {
			log("creating flat world " + WORLD);
			LevelSettings settings = new LevelSettings("Stellar Autotest", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true,
				new GameRules(), WorldDataConfiguration.DEFAULT);
			mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(20261213L, false, false),
				ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(),
				new TitleScreen());
		}
	}

	// Scripts -------------------------------------------------------------------------------------

	private void setupScene(Minecraft mc, int t) {
		if (t == 20) {
			for (String c : new String[] {
				"gamerule doDaylightCycle false", "time set 6000", "weather clear", "gamerule doWeatherCycle false",
				"gamerule sendCommandFeedback false",
				"item replace entity @s armor.head with minecraft:diamond_helmet",
				"item replace entity @s armor.chest with minecraft:netherite_chestplate",
				"item replace entity @s armor.legs with minecraft:iron_leggings[minecraft:damage=150]",
				"item replace entity @s armor.feet with minecraft:diamond_boots[minecraft:damage=400]",
				"item replace entity @s weapon.mainhand with minecraft:netherite_sword",
				"item replace entity @s weapon.offhand with minecraft:totem_of_undying",
				"effect give @s minecraft:speed 300 1", "effect give @s minecraft:fire_resistance infinite 0",
				"effect give @s minecraft:strength 9 0", "tp @s 0 -60 0 -30 15"}) {
				mc.player.connection.sendCommand(c);
			}
		}
		if (t == 40) {
			mc.getToasts().clear();
			mc.gui.getChat().clearMessages(false);
		}
	}

	/** Ten left presses and three right presses inside one second, the forward key held. */
	private void clickBurst(Minecraft mc, int t, int start) {
		long win = mc.getWindow().getWindow();
		MouseHandlerInvoker mouse = (MouseHandlerInvoker) mc.mouseHandler;
		int rel = t - start;
		if (rel == 0) {
			mc.options.keyUp.setDown(true);
		}
		if (rel >= 0 && rel < 20) {
			if (rel % 2 == 0) {
				mouse.stellar$onPress(win, GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_PRESS, 0);
				leftPresses.add(dev.stellarclient.input.InputStats.now());
			} else {
				mouse.stellar$onPress(win, GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_RELEASE, 0);
			}
			if (rel == 2 || rel == 8 || rel == 14) {
				mouse.stellar$onPress(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_PRESS, 0);
				rightPresses.add(dev.stellarclient.input.InputStats.now());
			}
			if (rel == 3 || rel == 9 || rel == 15) {
				mouse.stellar$onPress(win, GLFW.GLFW_MOUSE_BUTTON_RIGHT, GLFW.GLFW_RELEASE, 0);
			}
		}
	}

	private void capture(Minecraft mc, int t) throws IOException {
		setupScene(mc, t);
		clickBurst(mc, t, 60);
		if (t == 79) {
			mc.getToasts().clear();
			shot(mc, "hud");
			long now = dev.stellarclient.input.InputStats.now();
			int l = dev.stellarclient.input.InputStats.LEFT.cps(now);
			int r = dev.stellarclient.input.InputStats.RIGHT.cps(now);
			// Ticks are not exactly 50 ms apart after a world load, so derive the expectation from real press times.
			long wantL = leftPresses.stream().filter(p -> now - p < 1000).count();
			long wantR = rightPresses.stream().filter(p -> now - p < 1000).count();
			log("cps after burst: left=" + l + " right=" + r + "; presses injected " + leftPresses.size() + "/" + rightPresses.size()
				+ ", inside the last second " + wantL + "/" + wantR);
			check(l == wantL && r == wantR && l > 0 && r > 0, "CPS counted through MouseHandler.onPress matches real press times");
		}
		if (t == 82) {
			mc.options.keyUp.setDown(false);
		}
		if (t == 90) {
			mc.setScreen(new StellarScreen(null));
		}
		if (t == 100) {
			shot(mc, "overlay");
		}
		if (t == 105 && mc.screen instanceof StellarScreen s) {
			s.setQuery("arm");
			s.inspectForTest("armor");
		}
		if (t == 112) {
			shot(mc, "overlay-search-inspector");
		}
		if (t == 115 && mc.screen instanceof StellarScreen s) {
			s.setQuery("");
			s.openEditor();
		}
		if (t == 125) {
			shot(mc, "editor");
		}
		if (t == 128 && mc.screen instanceof HudEditorScreen e) {
			// Move keystrokes with a real drag through the editor's mouse handlers.
			Rect k = e.rectOf("keystrokes");
			double sx = k.x() + 10;
			double sy = k.y() + 10;
			e.mouseClicked(sx, sy, 0);
			e.mouseDragged(sx + 30, sy + 20, 0, 30, 20);
			e.mouseDragged(sx + 61, sy + 43, 0, 31, 23);
			e.mouseReleased(sx + 61, sy + 43, 0);
			// Select armor, then drag its resize corner.
			Rect a = e.rectOf("armor");
			e.mouseClicked(a.x() + 5, a.y() + 5, 0);
			e.mouseReleased(a.x() + 5, a.y() + 5, 0);
			double hx = a.right();
			double hy = a.bottom() - 1;
			e.mouseClicked(hx, hy, 0);
			e.mouseDragged(hx + 22, hy, 0, 22, 0);
			e.mouseReleased(hx + 22, hy, 0);
		}
		if (t == 134) {
			shot(mc, "editor-edited");
		}
		if (t == 136 && mc.screen instanceof HudEditorScreen e) {
			Map<String, WidgetLayout> expected = new LinkedHashMap<>();
			expected.put("keystrokes", e.workingLayout("keystrokes").copy());
			expected.put("armor", e.workingLayout("armor").copy());
			check(!expected.get("keystrokes").equals(StellarClient.modules().byId("keystrokes").get().defaultLayout()),
				"keystrokes moved away from default");
			check(expected.get("armor").scale > 1.0f, "armor scaled up by corner drag (" + expected.get("armor").scale + ")");
			Files.createDirectories(out);
			Files.writeString(out.resolve("expected-layouts.json"), GSON.toJson(expected), StandardCharsets.UTF_8);
			e.save(); // returns to the overlay
		}
		if (t == 140) {
			mc.setScreen(null);
		}
		if (t == 150) {
			shot(mc, "hud-after-save");
			finish(mc, "capture");
		}
	}

	private void verify(Minecraft mc, int t) throws IOException {
		if (t == 5) {
			Path f = out.resolve("expected-layouts.json");
			check(Files.exists(f), "expected-layouts.json from the capture run exists");
			var type = new com.google.gson.reflect.TypeToken<Map<String, WidgetLayout>>() { }.getType();
			Map<String, WidgetLayout> expected = GSON.fromJson(Files.readString(f), type);
			for (var e : expected.entrySet()) {
				WidgetLayout actual = StellarClient.modules().byId(e.getKey()).orElseThrow().config().layout;
				check(e.getValue().equals(actual), e.getKey() + " layout after restart: expected " + e.getValue() + ", got " + actual);
			}
		}
		setupScene(mc, t);
		if (t == 60) {
			shot(mc, "hud-after-restart");
			finish(mc, "verify");
		}
	}

	private void shots(Minecraft mc, int t) {
		setupScene(mc, t);
		clickBurst(mc, t, 60);
		if (t == 79) {
			mc.getToasts().clear();
			shot(mc, "hud");
		}
		if (t == 82) {
			mc.options.keyUp.setDown(false);
		}
		if (t == 90) {
			mc.setScreen(new StellarScreen(null));
		}
		if (t == 100) {
			shot(mc, "overlay");
		}
		if (t == 105 && mc.screen instanceof StellarScreen s) {
			s.inspectForTest("effects");
		}
		if (t == 112) {
			shot(mc, "overlay-inspector");
		}
		if (t == 115 && mc.screen instanceof StellarScreen s) {
			s.openEditor();
		}
		if (t == 125) {
			shot(mc, "editor");
		}
		if (t == 128 && mc.screen instanceof HudEditorScreen e) {
			e.cancel();
		}
		if (t == 130) {
			mc.setScreen(null);
			finish(mc, "shots");
		}
	}

	// Helpers -------------------------------------------------------------------------------------

	private void shot(Minecraft mc, String name) {
		String file = "stellar-" + mode + "-" + name + "-" + mc.getWindow().getWidth() + "x" + mc.getWindow().getHeight() + ".png";
		Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), msg -> { });
		log("screenshot " + file);
	}

	private void check(boolean ok, String what) {
		log((ok ? "PASS " : "FAIL ") + what);
	}

	private void log(String s) {
		report.append(s).append('\n');
		StellarClient.LOG.info("[autotest] {}", s);
	}

	private void finish(Minecraft mc, String name) {
		try {
			Files.createDirectories(out);
			Files.writeString(out.resolve(name + "-report.txt"), report.toString(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			StellarClient.LOG.error("[autotest] could not write report", e);
		}
		quit(mc);
	}

	private void quit(Minecraft mc) {
		if (mc.level != null) {
			mc.level.disconnect();
		}
		mc.disconnect(new GenericMessageScreen(Component.literal("Stellar autotest finished")));
		quitAt = 0;
	}
}
