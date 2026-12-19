package com.stellarclient.compat;

//? if >=26.4 {
/*import java.util.function.Function;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/^*
 * Fabric's HudElementRegistry as it was on 26.3, for 26.4: there a HUD element draws with the graphics only
 * (the frame time comes through update()). Stellar's HUD layers keep their (graphics, delta) form; the build
 * points their import here (see the replacements in build.gradle).
 ^/
public final class HudElementRegistry {
	private HudElementRegistry() {
	}

	/^* A HUD layer the 26.3 way. ^/
	@FunctionalInterface
	public interface Layer {
		void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta);
	}

	public static void addFirst(Identifier id, Layer layer) {
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addFirst(id, wrap(layer, null));
	}

	public static void addLast(Identifier id, Layer layer) {
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.addLast(id, wrap(layer, null));
	}

	public static void attachElementBefore(Identifier before, Identifier id, Layer layer) {
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementBefore(before, id, wrap(layer, null));
	}

	public static void attachElementAfter(Identifier after, Identifier id, Layer layer) {
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.attachElementAfter(after, id, wrap(layer, null));
	}

	public static void removeElement(Identifier id) {
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.removeElement(id);
	}

	/^* The replacement gets vanilla's element as a layer; vanilla's element still gets its updates. ^/
	public static void replaceElement(Identifier id, Function<Layer, Layer> replacer) {
		net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.replaceElement(id,
			vanilla -> wrap(replacer.apply((g, delta) -> vanilla.extractRenderState(g)), vanilla));
	}

	private static HudElement wrap(Layer layer, HudElement updates) {
		return new HudElement() {
			private DeltaTracker delta;

			@Override
			public void update(DeltaTracker delta) {
				this.delta = delta;
				if (updates != null) updates.update(delta);
			}

			@Override
			public void extractRenderState(GuiGraphicsExtractor g) {
				layer.extractRenderState(g, delta != null ? delta : Minecraft.getInstance().getDeltaTracker());
			}
		};
	}
}
*///?}

//? if =1.21.2 {
/*import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

// Fabric's HudElementRegistry (Fabric API for 1.21.6 and newer) for 1.21.2, where Fabric only has
// HudRenderCallback. Gui's own render methods call in here (mixin/compat/HudCompatMixin): layers attached
// before or after a vanilla element, replacements of it, and layers added first or last.
public final class HudElementRegistry {
	@FunctionalInterface
	public interface Layer {
		void extractRenderState(GuiGraphicsExtractor g, DeltaTracker delta);
	}

	private static final List<Layer> FIRST = new ArrayList<>();
	private static final List<Layer> LAST = new ArrayList<>();
	private static final Map<Identifier, List<Layer>> BEFORE = new HashMap<>();
	private static final Map<Identifier, List<Layer>> AFTER = new HashMap<>();
	private static final Map<Identifier, Function<Layer, Layer>> REPLACED = new HashMap<>();
	// Set while a replacement draws the vanilla element, so Gui's method runs instead of coming back here.
	public static boolean vanillaCall;

	private HudElementRegistry() {
	}

	public static void addFirst(Identifier id, Layer layer) {
		FIRST.add(layer);
	}

	public static void addLast(Identifier id, Layer layer) {
		LAST.add(layer);
	}

	public static void attachElementBefore(Identifier before, Identifier id, Layer layer) {
		BEFORE.computeIfAbsent(before, k -> new ArrayList<>()).add(layer);
	}

	public static void attachElementAfter(Identifier after, Identifier id, Layer layer) {
		AFTER.computeIfAbsent(after, k -> new ArrayList<>()).add(layer);
	}

	public static void replaceElement(Identifier id, Function<Layer, Layer> replacer) {
		REPLACED.merge(id, replacer, (older, newer) -> vanilla -> newer.apply(older.apply(vanilla)));
	}

	public static void first(GuiGraphicsExtractor g, DeltaTracker delta) {
		for (Layer l : FIRST) l.extractRenderState(g, delta);
	}

	public static void last(GuiGraphicsExtractor g, DeltaTracker delta) {
		for (Layer l : LAST) l.extractRenderState(g, delta);
	}

	// One vanilla element: the layers before it, the element (or its replacement), the layers after it.
	// Returns false when nothing is registered for it, so vanilla draws it as usual.
	public static boolean element(Identifier id, GuiGraphicsExtractor g, DeltaTracker delta, Layer vanilla) {
		List<Layer> before = BEFORE.get(id);
		List<Layer> after = AFTER.get(id);
		Function<Layer, Layer> replacer = REPLACED.get(id);
		if (before == null && after == null && replacer == null) return false;
		if (before != null) for (Layer l : before) l.extractRenderState(g, delta);
		Layer callVanilla = (gg, dd) -> {
			vanillaCall = true;
			try {
				vanilla.extractRenderState(gg, dd);
			} finally {
				vanillaCall = false;
			}
		};
		if (replacer != null) replacer.apply(callVanilla).extractRenderState(g, delta);
		else callVanilla.extractRenderState(g, delta);
		if (after != null) for (Layer l : after) l.extractRenderState(g, delta);
		return true;
	}
}
*///?}
