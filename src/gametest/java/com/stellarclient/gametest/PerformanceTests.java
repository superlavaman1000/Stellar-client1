package com.stellarclient.gametest;

//? if >=1.21.11 {
import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.cosmetics.Crowd;
import com.stellarclient.cosmetics.Wardrobe;
import com.stellarclient.hud.HudModule;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.performance.BoostScreen;
import com.stellarclient.performance.FrameCosts;
import com.stellarclient.performance.PerformancePreset;
import com.stellarclient.performance.StellarBoost;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

/**
 * STELLAR_GAMETEST_ONLY=performance: every Boost preset and Undo putting each video option back, the Vulkan/OpenGL
 * card, the list of what Stellar costs per frame (every HUD element on), and cosmetics at each level of detail.
 * Pictures: performance-*.png.
 */
final class PerformanceTests {
	private PerformanceTests() {
	}

	static void run(ClientGameTestContext ctx) {
		presets(ctx);
		//? if >=26.2
		graphicsApi(ctx);
		try (TestSingleplayerContext world = ctx.worldBuilder().create()) {
			ctx.waitTicks(20);
			costs(ctx);
			detail(ctx, world);
		}
	}

	private static String options(Minecraft mc) {
		Options o = mc.options;
		return o.graphicsPreset().get() + " " + o.renderDistance().get() + " " + o.simulationDistance().get() + " " + o.improvedTransparency().get() + " "
			+ o.textureFiltering().get() + " " + o.maxAnisotropyBit().get() + " " + o.cutoutLeaves().get() + " " + o.weatherRadius().get() + " "
			+ o.cloudRange().get() + " " + o.prioritizeChunkUpdates().get() + " " + o.biomeBlendRadius().get() + " " + o.mipmapLevels().get()
			/*? if >=26.4 {*//*+ " fog " + o.improvedFog().get()*//*?}*/;
	}

	/** Undo has to put back every option, also the ones only Minecraft's own graphics presets touch. */
	private static void presets(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			Options o = mc.options;
			o.improvedTransparency().set(true);
			o.textureFiltering().set(net.minecraft.client.TextureFilteringMethod.RGSS);
			o.weatherRadius().set(7);
			o.cloudRange().set(40);
		});
		String before = ctx.computeOnClient(PerformanceTests::options);
		for (PerformancePreset preset : PerformancePreset.values()) {
			ctx.runOnClient(mc -> StellarBoost.applyPreset(mc, preset));
			ctx.waitTicks(2);
			System.out.println("[PERF] " + preset.displayName + ": " + ctx.computeOnClient(PerformanceTests::options));
			check(ctx.computeOnClient(PerformancePreset::current) == preset, preset.displayName + " shows as active");
			if (preset.ordinal() <= PerformancePreset.COMPETITIVE.ordinal()) {
				check(!ctx.computeOnClient(mc -> mc.options.improvedTransparency().get()), preset.displayName + " turns improved transparency off");
			}
			ctx.runOnClient(StellarBoost::undo);
			ctx.waitTicks(2);
			String after = ctx.computeOnClient(PerformanceTests::options);
			check(after.equals(before), "Undo after " + preset.displayName + " puts everything back: " + before + " / " + after);
		}
	}

	//? if >=26.2 {
	private static void graphicsApi(ClientGameTestContext ctx) {
		var chosen = ctx.computeOnClient(mc -> mc.options.preferredGraphicsBackend().get());
		System.out.println("[PERF] running on " + ctx.computeOnClient(mc -> com.stellarclient.performance.GraphicsApi.current()));
		ctx.setScreen(() -> new BoostScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("performance-boost");
		ctx.runOnClient(mc -> com.stellarclient.performance.GraphicsApi.choose(mc, com.stellarclient.performance.GraphicsApi.other()));
		check(ctx.computeOnClient(mc -> com.stellarclient.performance.GraphicsApi.other().equals(com.stellarclient.performance.GraphicsApi.afterRestart(mc))), "the other API starts next time");
		ctx.setScreen(() -> new BoostScreen(null));
		ctx.waitTicks(20);
		ctx.takeScreenshot("performance-boost-restart");
		ctx.runOnClient(mc -> {
			mc.options.preferredGraphicsBackend().set(chosen);
			mc.options.save();
		});
		ctx.setScreen(() -> null);
	}
	//?}

	/** Every HUD element on, so a slow one shows up in the list. */
	private static void costs(ClientGameTestContext ctx) {
		ctx.runOnClient(mc -> {
			mc.options.renderDistance().set(4);
			for (Module m : Modules.all()) if (m instanceof HudModule) m.setEnabledQuietly(true);
			Modules.TWEAKS.setEnabledQuietly(true);
			Modules.TWEAKS.showCosts.set(true);
		});
		ctx.waitTicks(300);
		ctx.takeScreenshot("performance-costs");
		StringBuilder out = new StringBuilder();
		ctx.runOnClient(mc -> {
			out.append(String.format(Locale.ROOT, "total %.3f ms:", FrameCosts.total()));
			for (FrameCosts.Line l : FrameCosts.lines()) out.append(String.format(Locale.ROOT, " %s %.3f,", l.name(), l.ms()));
		});
		System.out.println("[PERF] costs " + out);
		ctx.runOnClient(mc -> Modules.all().forEach(Module::resetToDefaults));
	}

	/** You from outside with cosmetics on, at each level of detail. */
	private static void detail(ClientGameTestContext ctx, TestSingleplayerContext world) {
		world.getServer().runCommand("time set noon");
		ctx.runOnClient(mc -> {
			if (!mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
		Cosmetic[][] sets = {{Cosmetic.KOI, Cosmetic.PARROT}, {Cosmetic.SLEEPY_CAPYBARA, Cosmetic.KOI}};
		for (int i = 0; i < sets.length; i++) {
			Cosmetic[] set = sets[i];
			ctx.runOnClient(mc -> {
				Wardrobe.clear();
				for (Cosmetic c : set) Wardrobe.toggle(c);
				Modules.FREELOOK.viewForTest(true, 25, 12);
			});
			for (int d = Crowd.NEAR; d <= Crowd.DISTANT; d++) {
				int level = d;
				ctx.runOnClient(mc -> Crowd.forTests = level);
				ctx.waitTicks(6);
				ctx.takeScreenshot("performance-detail-" + i + "-" + d);
			}
		}
		ctx.runOnClient(mc -> {
			Crowd.forTests = -1;
			Wardrobe.clear();
			if (mc.gui.hud.isHidden()) mc.gui.hud.toggle();
		});
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError(what);
		System.out.println("[PERF] ok: " + what);
	}
}
//?}
