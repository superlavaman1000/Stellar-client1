package com.stellarclient.compat.hud;

//? if =1.21.5 {
/*import com.stellarclient.StellarClient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.HudLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer;
import net.fabricmc.fabric.api.client.rendering.v1.LayeredDrawerWrapper;
import net.minecraft.resources.ResourceLocation;

// 1.21.5 stand-in for Fabric's HudElementRegistry (1.21.6+), on 1.21.5 Fabric's HudLayerRegistrationCallback. The
// calls are kept in order and played into the HUD's layers when 1.21.5 builds them (once, when the Gui is made).
public final class HudElementRegistry {
	private static final List<Consumer<LayeredDrawerWrapper>> OPS = new ArrayList<>();
	private static boolean applied;

	static {
		HudLayerRegistrationCallback.EVENT.register(drawer -> {
			applied = true;
			for (Consumer<LayeredDrawerWrapper> op : OPS) op.accept(drawer);
		});
	}

	private HudElementRegistry() {
	}

	private static void add(Consumer<LayeredDrawerWrapper> op) {
		if (applied) StellarClient.LOGGER.warn("A HUD element was registered after the HUD was built; it won't show on 1.21.5");
		OPS.add(op);
	}

	public static void addLast(ResourceLocation id, HudElement element) {
		add(d -> d.addLayer(IdentifiedLayer.of(id, element)));
	}

	public static void attachElementBefore(ResourceLocation before, ResourceLocation id, HudElement element) {
		add(d -> d.attachLayerBefore(before, id, element));
	}

	public static void attachElementAfter(ResourceLocation after, ResourceLocation id, HudElement element) {
		add(d -> d.attachLayerAfter(after, id, element));
	}

	public static void replaceElement(ResourceLocation id, Function<HudElement, HudElement> replacer) {
		add(d -> d.replaceLayer(id, vanilla -> IdentifiedLayer.of(id, replacer.apply(vanilla::render))));
	}
}
*///?}
