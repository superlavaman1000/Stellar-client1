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
*///?} else if =1.21.4 {
/*import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.HudLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer;
import net.fabricmc.fabric.api.client.rendering.v1.LayeredDrawerWrapper;
import net.minecraft.resources.Identifier;

// Fabric's HudElementRegistry (1.21.6 and newer) for older Minecraft, on top of HudLayerRegistrationCallback.
// Older Fabric asks for the HUD layers once, when the HUD is made, so the calls are kept and replayed then.
public final class HudElementRegistry {
	private static final List<Consumer<LayeredDrawerWrapper>> OPS = new ArrayList<>();
	private static boolean hooked;
	private static boolean built;

	private HudElementRegistry() {
	}

	public static void addLast(Identifier id, HudElement element) {
		add(w -> w.addLayer(IdentifiedLayer.of(id, element::extractRenderState)));
	}

	public static void attachElementBefore(Identifier beforeThis, Identifier id, HudElement element) {
		add(w -> w.attachLayerBefore(beforeThis, IdentifiedLayer.of(id, element::extractRenderState)));
	}

	public static void attachElementAfter(Identifier afterThis, Identifier id, HudElement element) {
		add(w -> w.attachLayerAfter(afterThis, IdentifiedLayer.of(id, element::extractRenderState)));
	}

	public static void removeElement(Identifier id) {
		add(w -> w.removeLayer(id));
	}

	public static void replaceElement(Identifier id, Function<HudElement, HudElement> replacer) {
		add(w -> w.replaceLayer(id, old -> {
			HudElement replaced = replacer.apply(old::render);
			return IdentifiedLayer.of(old.id(), replaced::extractRenderState);
		}));
	}

	private static void add(Consumer<LayeredDrawerWrapper> op) {
		if (built) com.stellarclient.StellarClient.LOGGER.warn("HUD element added after the HUD was built; it will not show");
		OPS.add(op);
		if (!hooked) {
			hooked = true;
			HudLayerRegistrationCallback.EVENT.register(w -> {
				built = true;
				for (Consumer<LayeredDrawerWrapper> each : OPS) each.accept(w);
			});
		}
	}
}
*///?}
