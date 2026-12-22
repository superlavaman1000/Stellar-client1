package com.stellarclient.gametest;

//? if >=1.21.2 {
import com.stellarclient.gui.StellarMenuScreen;
import com.stellarclient.gui.menu.ModGridPage;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.ModuleGroups;
import com.stellarclient.module.Modules;
import com.stellarclient.performance.OptimizationMods;
import com.stellarclient.settings.CustomizeModule;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * STELLAR_GAMETEST_ONLY=optimizations: the menu's Optimizations tab, and Stellar next to the launcher's optimization
 * mods. Checks that the tab shows every FPS module (Boost, the FPS limits, Performance Tweaks, the FPS, frame time,
 * memory and CPU readouts) on its own, that the section keeps its saved id, and that the Stellar Mods tab leads back.
 * With mod jars in the run's mods folder (as the launcher installs them), every mixin is applied up front
 * (Mixin's audit), so a mod that clashes with one of Stellar's hooks fails here; then a world is rendered with
 * them. Pictures: optimizations-*.png.
 */
final class OptimizationsTests {
	private OptimizationsTests() {
	}

	/** What the Optimizations tab must show by itself (Borderless Fullscreen only exists before 26.1). */
	private static final List<String> EXPECTED = List.of("boost", "background_fps", "performance_tweaks", "frame_time", "memory", "cpu", "fps");

	static void run(ClientGameTestContext ctx) {
		// Every mixin target loaded now: Stellar's and the optimization mods' mixins all apply, or this run fails.
		ctx.runOnClient(mc -> org.spongepowered.asm.mixin.MixinEnvironment.getCurrentEnvironment().audit());
		System.out.println("[Stellar] Optimization mods loaded: " + OptimizationMods.loaded() + " (" + OptimizationMods.summary() + ")");
		check(Category.PERFORMANCE.displayName().equals("Optimizations"), "the category reads Optimizations");

		ctx.setScreen(() -> new StellarMenuScreen(null));
		ctx.runOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).grid().filter(ModGridPage.ALL));
		ctx.getInput().setCursorPos(1, 1);
		animate(ctx, 700);
		ctx.takeScreenshot("optimizations-menu-all");

		ctx.runOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).showOptimizations());
		animate(ctx, 700);
		// The grid rebuilds on its next frame. Dynamic FPS draws a test window that isn't focused at about one
		// frame a second, so give it up to 20 seconds.
		String missing = missing(ctx);
		for (int i = 0; i < 400 && !missing.isEmpty(); i++) {
			animate(ctx, 50);
			missing = missing(ctx);
		}
		check(missing.isEmpty(), "the Optimizations tab shows every FPS module on its own card (missing: " + missing + ")");
		check(ctx.computeOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).grid().showingSection(ModuleGroups.OPTIMIZATIONS)), "the Optimizations tab shows its section");
		check(ctx.computeOnClient(mc -> Modules.CUSTOMIZE.menuLast.get().equals("performance")), "the section is saved under its old id, so old configs still open on it");
		ctx.takeScreenshot("optimizations-tab");

		// The list view of the same tab.
		ctx.runOnClient(mc -> Modules.CUSTOMIZE.menuView.set(CustomizeModule.VIEW_LIST));
		ctx.setScreen(() -> OptimizationsTests.onOptimizations());
		animate(ctx, 700);
		ctx.takeScreenshot("optimizations-tab-list");
		ctx.runOnClient(mc -> Modules.CUSTOMIZE.menuView.set(CustomizeModule.VIEW_GRID));

		// Settings of one of its mods keep the tab lit; the Stellar Mods tab goes back to all mods.
		ctx.setScreen(() -> OptimizationsTests.onOptimizations());
		ctx.runOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).openSettings(Modules.byId("performance_tweaks"), null));
		animate(ctx, 600);
		ctx.takeScreenshot("optimizations-tweaks-settings");
		ctx.runOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).showModMenu());
		animate(ctx, 300);
		check(ctx.computeOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).settingsPage() == null), "the Stellar Mods tab closes the settings page");
		check(ctx.computeOnClient(mc -> ((StellarMenuScreen) mc.gui.screen()).grid().filterId().equals("all")), "the Stellar Mods tab leaves the Optimizations section");
		ctx.setScreen(() -> null);

		// A world, drawn with whatever optimization mods are loaded, and the tab over it.
		boolean worldShots = true;
		//? if <26.3 {
		/*// Before 26.3, Fabric API's screenshot draws the world a second time outside the game's own frame, which
		// Sodium refuses ("Global terrain uniforms have not been updated"). The game's own frames are fine, so the
		// world still runs and draws; only the pictures of it are left out.
		worldShots = !net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("sodium");
		*///?}
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.waitTicks(100);
			if (worldShots) ctx.takeScreenshot("optimizations-world");
			ctx.setScreen(() -> OptimizationsTests.onOptimizations());
			animate(ctx, 700);
			if (worldShots) ctx.takeScreenshot("optimizations-tab-in-world");
			ctx.setScreen(() -> null);
			ctx.waitTicks(40);
		}
		System.out.println("[Stellar] Optimizations: all checks passed");
	}

	/** Ids of the FPS modules the open menu shows no card for ("" when all are there). */
	private static String missing(ClientGameTestContext ctx) {
		return ctx.computeOnClient(mc -> {
			StellarMenuScreen s = (StellarMenuScreen) mc.gui.screen();
			List<String> out = new ArrayList<>();
			for (String id : EXPECTED) {
				Module m = Modules.byId(id);
				if (m == null || s.grid().itemFor(m) == null) out.add(id);
			}
			Module borderless = Modules.byId("borderless_fullscreen");
			if (borderless != null && s.grid().itemFor(borderless) == null) out.add("borderless_fullscreen");
			return String.join(", ", out);
		});
	}

	/** A Stellar menu opened on its Optimizations tab. */
	private static StellarMenuScreen onOptimizations() {
		StellarMenuScreen s = new StellarMenuScreen(null);
		s.showOptimizations();
		return s;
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

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("Optimizations: " + what);
		System.out.println("[Stellar] ok: " + what);
	}
}
//?}
