package dev.stellarclient;

import com.mojang.blaze3d.platform.InputConstants;
import dev.stellarclient.core.ConfigStore;
import dev.stellarclient.dev.DevHarness;
import dev.stellarclient.hud.HudRenderer;
import dev.stellarclient.input.InputStats;
import dev.stellarclient.module.HudModule;
import dev.stellarclient.module.ModuleManager;
import dev.stellarclient.modules.ArmorModule;
import dev.stellarclient.modules.EffectsModule;
import dev.stellarclient.modules.FpsModule;
import dev.stellarclient.modules.KeystrokesModule;
import dev.stellarclient.modules.PingModule;
import dev.stellarclient.ui.StellarScreen;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StellarClient implements ClientModInitializer {
	public static final String MOD_ID = "stellarclient";
	public static final Logger LOG = LoggerFactory.getLogger("Stellar Client");

	private static ModuleManager modules;
	private static KeyMapping overlayKey;
	private static EffectsModule effects;

	@Override
	public void onInitializeClient() {
		ConfigStore store = new ConfigStore(
			FabricLoader.getInstance().getConfigDir().resolve(MOD_ID).resolve("client.json"), LOG::warn);
		effects = new EffectsModule();
		List<HudModule> all = List.of(new FpsModule(), new PingModule(), new KeystrokesModule(), new ArmorModule(), effects);
		modules = new ModuleManager(store, all);
		modules.load();
		modules.save(); // writes defaults for new modules so the file always reflects what's active

		overlayKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
			"key.stellarclient.open_overlay", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "key.categories.stellarclient"));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (overlayKey.consumeClick()) {
				if (mc.screen == null) {
					mc.setScreen(new StellarScreen(null));
				}
			}
		});
		HudRenderCallback.EVENT.register(HudRenderer::render);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> {
			InputStats.reset();
			modules.all().forEach(HudModule::onDisconnect);
		});
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> store.close());

		DevHarness.installIfRequested();
		LOG.info("Stellar Client {} ready: {} modules, config {}", FabricLoader.getInstance().getModContainer(MOD_ID)
			.map(c -> c.getMetadata().getVersion().getFriendlyString()).orElse("?"), all.size(), store.file());
	}

	public static ModuleManager modules() {
		return modules;
	}

	public static KeyMapping overlayKey() {
		return overlayKey;
	}

	/** Name of the launcher instance this game directory belongs to. Set by the launcher; "Default" otherwise. */
	public static String instanceName() {
		String n = System.getProperty("stellar.instance.name");
		return n == null || n.isBlank() ? "Default" : n;
	}

	public static boolean replacesVanillaEffects() {
		return effects != null && effects.config().enabled && !effects.config().layout.hidden;
	}
}
