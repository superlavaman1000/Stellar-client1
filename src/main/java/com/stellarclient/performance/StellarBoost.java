package com.stellarclient.performance;

import com.stellarclient.StellarClient;
import com.stellarclient.gui.Ui;
import com.stellarclient.hud.Theme;
import com.stellarclient.module.Modules;
import com.stellarclient.social.Notifications;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/**
 * One-click optimization: measure the current settings, apply the preset this PC should use,
 * let the world rebuild, measure again, and show before and after (with Undo).
 */
public final class StellarBoost {
	public enum Phase { IDLE, BEFORE, SETTLING, AFTER, BENCHMARK }

	private static Phase phase = Phase.IDLE;
	private static int settleTicks;
	public static Benchmark.Result before;
	public static Benchmark.Result after;
	public static PerformancePreset applied;
	public static OptionsSnapshot undo;
	private static Hardware hardware;

	private StellarBoost() {
	}

	public static void register() {
		HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "boost"), StellarBoost::render);
	}

	public static Phase phase() {
		return phase;
	}

	public static Hardware hardware() {
		if (hardware == null) hardware = Hardware.detect();
		return hardware;
	}

	/** The full Boost: before, apply, after. Needs a world to measure. */
	public static void run(Minecraft mc) {
		if (mc.level == null || phase != Phase.IDLE) return;
		undo = OptionsSnapshot.take(mc);
		before = null;
		after = null;
		applied = null;
		phase = Phase.BEFORE;
		mc.gui.setScreen(null);
		Benchmark.start(mc, "Before", seconds(), rotate(), () -> {
			before = Benchmark.last();
			applied = recommend(before);
			applied.apply(mc);
			phase = Phase.SETTLING;
			settleTicks = 60; // let chunks rebuild before measuring again
		});
	}

	/** Measures the current settings only. */
	public static void benchmark(Minecraft mc) {
		if (mc.level == null || phase != Phase.IDLE) return;
		phase = Phase.BENCHMARK;
		mc.gui.setScreen(null);
		Benchmark.start(mc, "Current settings", seconds(), rotate(), () -> {
			phase = Phase.IDLE;
			mc.gui.setScreen(new BoostScreen(null));
		});
	}

	public static void applyPreset(Minecraft mc, PerformancePreset preset) {
		undo = OptionsSnapshot.take(mc);
		preset.apply(mc);
		applied = preset;
	}

	/** Written once the player answers the title screen's offer (Apply or No thanks), so it isn't asked again. */
	private static final Path TUNED_MARKER = FabricLoader.getInstance().getConfigDir().resolve("stellar").resolve("auto-tuned");
	/** The preset the title screen offers ("Optimize for your PC"), or null when there's nothing to offer. */
	public static PerformancePreset offered;
	/** The preset applied from that offer this session, so the title screen can say so (with Undo); null otherwise. */
	public static PerformancePreset autoTuned;
	private static boolean offerChecked;

	/**
	 * Once per session, until the player answers: if the video settings are still Minecraft's defaults (VSync
	 * on, 120 FPS cap), offer the preset this PC should use on the title screen. Never changes a setting by
	 * itself: only {@link #acceptOffer} does, and Undo puts the old ones back.
	 */
	public static void checkOffer(Minecraft mc) {
		if (offerChecked) return;
		offerChecked = true;
		if (FabricLoader.getInstance().isDevelopmentEnvironment() || Files.exists(TUNED_MARKER)) return;
		if (!mc.options.enableVsync().get() || mc.options.framerateLimit().get() != 120) return;
		offered = recommend(null);
	}

	/** Apply on the offer: the recommended preset, with Undo. */
	public static void acceptOffer(Minecraft mc) {
		PerformancePreset preset = offered;
		if (preset == null) return;
		offered = null;
		applyPreset(mc, preset);
		autoTuned = preset;
		rememberAnswer("applied the " + preset.displayName + " preset");
		StellarClient.LOGGER.info("Stellar Boost: applied the {} preset for this PC", preset.displayName);
	}

	/** No thanks on the offer: nothing changes, and it isn't offered again. */
	public static void declineOffer() {
		if (offered == null) return;
		offered = null;
		rememberAnswer("declined");
	}

	private static void rememberAnswer(String answer) {
		try {
			Files.createDirectories(TUNED_MARKER.getParent());
			Files.writeString(TUNED_MARKER, "Stellar Boost offered to optimize the video settings once (" + answer
				+ "). Delete this file to be asked again.\n");
		} catch (IOException e) {
			StellarClient.LOGGER.warn("Couldn't remember the Stellar Boost answer", e);
		}
	}

	public static void undo(Minecraft mc) {
		if (undo == null) return;
		undo.restore(mc);
		undo = null;
		applied = null;
	}

	/** Hardware gives the starting point; slow measured frames move it down a step. */
	public static PerformancePreset recommend(Benchmark.Result measured) {
		PerformancePreset preset = hardware().recommend();
		if (measured != null && measured.avgFps() > 0 && (measured.avgFps() < 60 || measured.lowFps() < 30)) preset = preset.lower();
		return preset;
	}

	public static void tick(Minecraft mc) {
		if (phase == Phase.IDLE) return;
		// Opening a menu or leaving the world spoils the measurement.
		if (mc.level == null || (mc.gui.screen() != null && phase != Phase.SETTLING)) {
			Benchmark.cancel(mc);
			if (phase == Phase.AFTER || phase == Phase.SETTLING) {
				phase = Phase.IDLE;
				return;
			}
			phase = Phase.IDLE;
			Notifications.toast("Stellar Boost", "Stopped: a menu was opened", Theme.WARN);
			return;
		}
		if (phase == Phase.SETTLING && --settleTicks <= 0) {
			phase = Phase.AFTER;
			Benchmark.start(mc, "After", seconds(), rotate(), () -> {
				after = Benchmark.last();
				phase = Phase.IDLE;
				mc.gui.setScreen(new BoostScreen(null));
			});
		}
	}

	private static int seconds() {
		return Modules.BOOST.seconds.get().intValue();
	}

	private static boolean rotate() {
		return Modules.BOOST.rotate.get();
	}

	private static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
		Benchmark.onFrame();
		if (phase == Phase.IDLE) return;
		Minecraft mc = Minecraft.getInstance();
		String what = switch (phase) {
			case BEFORE -> "Measuring your current settings";
			case SETTLING -> "Applying " + (applied != null ? applied.displayName : "") + "…";
			case AFTER -> "Measuring " + (applied != null ? applied.displayName : "the new settings");
			default -> "Benchmarking";
		};
		int w = Math.max(200, mc.font.width(what) + 24);
		int x = (g.guiWidth() - w) / 2;
		int y = 30;
		Theme.rounded(g, x, y, w, 32, 3, 0xEB0E0E18);
		g.fillGradient(x + 3, y, x + w - 3, y + 1, Theme.withAlpha(Theme.PRIMARY, 0x99), Theme.withAlpha(Theme.SECONDARY, 0x99));
		g.text(mc.font, "⚡ Stellar Boost", x + 10, y + 6, Theme.LAVENDER, false);
		String step = phase == Phase.BEFORE ? "1/2" : phase == Phase.AFTER ? "2/2" : "";
		if (!step.isEmpty()) g.text(mc.font, step, x + w - 10 - mc.font.width(step), y + 6, Theme.TEXT_FAINT, false);
		g.text(mc.font, Ui.ellipsize(mc.font, what, w - 20), x + 10, y + 17, Theme.TEXT_DIM, false);
		float p = phase == Phase.SETTLING ? 1 : Benchmark.progress();
		g.fill(x + 3, y + 30, x + 3 + (int) ((w - 6) * p), y + 31, Theme.CYAN);
	}
}
