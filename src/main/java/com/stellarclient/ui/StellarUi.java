package com.stellarclient.ui;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

import com.stellarclient.StellarClient;
import com.stellarclient.ui.demo.UiDemoScreen;
import com.stellarclient.ui.render.UiPipelines;
import com.stellarclient.ui.text.Text;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
//? if !=1.21.2 && !=1.21.6
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;

/** Starts the UI toolkit: shape pipelines, the reload hook for fonts and icons, and (in development only) {@code /stellar uidemo}. */
public final class StellarUi {
	private StellarUi() {
	}

	/** Called once from {@code StellarClient.onInitializeClient}. */
	public static void init() {
		UiPipelines.init();
		ResourceManagerReloadListener reload = manager -> {
			Text.clearCaches();
			Icons.reload(manager);
		};
		//? if !=1.21.2 && !=1.21.6 {
		ResourceLoader.get(PackType.CLIENT_RESOURCES)
			.registerReloadListener(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "ui_toolkit"), reload);
		//?} else {
		/*net.fabricmc.fabric.api.resource.ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(
			new net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener() {
				@Override
				public Identifier getFabricId() {
					return Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "ui_toolkit");
				}

				@Override
				public void onResourceManagerReload(net.minecraft.server.packs.resources.ResourceManager manager) {
					reload.onResourceManagerReload(manager);
				}
			});
		*///?}
		// The widget demo is a developer tool: players never get the command.
		if (!net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()) return;
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("stellar")
			.then(literal("uidemo").executes(ctx -> {
				Minecraft mc = Minecraft.getInstance();
				// Opening a screen from a chat command must wait until the chat screen has closed.
				mc.execute(() -> mc.gui.setScreen(new UiDemoScreen()));
				return 1;
			}))));
	}
}
