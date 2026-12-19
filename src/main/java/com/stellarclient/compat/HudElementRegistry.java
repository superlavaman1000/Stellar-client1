package com.stellarclient.compat;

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
