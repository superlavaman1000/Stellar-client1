package com.stellarclient.compat.mc121.hud;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.stellarclient.compat.mc121.GuiGraphicsExtractor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

// 26.3 Fabric API's HUD element registry, on 1.21's Gui: HudMixin calls layer(...) around each vanilla layer Stellar
// hooks and last(...) at the end of the HUD.
public final class HudElementRegistry {
	private static final List<HudElement> FIRST = new ArrayList<>();
	private static final List<HudElement> LAST = new ArrayList<>();
	private static final Map<ResourceLocation, List<HudElement>> BEFORE = new HashMap<>();
	private static final Map<ResourceLocation, List<HudElement>> AFTER = new HashMap<>();
	private static final Map<ResourceLocation, List<Function<HudElement, HudElement>>> REPLACE = new HashMap<>();
	// The vanilla layer being drawn by its stand-in right now (so its HEAD hook lets it through).
	private static ResourceLocation passing;

	private HudElementRegistry() {
	}

	public static void addFirst(ResourceLocation id, HudElement element) {
		FIRST.add(element);
	}

	public static void addLast(ResourceLocation id, HudElement element) {
		LAST.add(element);
	}

	public static void attachElementBefore(ResourceLocation vanilla, ResourceLocation id, HudElement element) {
		BEFORE.computeIfAbsent(vanilla, k -> new ArrayList<>()).add(element);
	}

	public static void attachElementAfter(ResourceLocation vanilla, ResourceLocation id, HudElement element) {
		AFTER.computeIfAbsent(vanilla, k -> new ArrayList<>()).add(element);
	}

	public static void replaceElement(ResourceLocation vanilla, Function<HudElement, HudElement> replacer) {
		REPLACE.computeIfAbsent(vanilla, k -> new ArrayList<>()).add(replacer);
	}

	public static void first(GuiGraphics raw, DeltaTracker delta) {
		if (FIRST.isEmpty()) return;
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
		for (HudElement e : FIRST) e.extractRenderState(g, delta);
	}

	public static void last(GuiGraphics raw, DeltaTracker delta) {
		if (LAST.isEmpty()) return;
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
		for (HudElement e : LAST) e.extractRenderState(g, delta);
	}

	// Runs a hooked vanilla layer with Stellar's elements around it. Returns true when the caller must skip the
	// vanilla code (it has been drawn here, or replaced); false while the stand-in itself is drawing it.
	public static boolean layer(ResourceLocation id, GuiGraphics raw, DeltaTracker delta, Runnable vanilla) {
		if (id.equals(passing)) return false;
		List<HudElement> before = BEFORE.get(id), after = AFTER.get(id);
		List<Function<HudElement, HudElement>> replace = REPLACE.get(id);
		if (before == null && after == null && replace == null) return false;
		GuiGraphicsExtractor g = GuiGraphicsExtractor.of(raw);
		if (before != null) for (HudElement e : before) e.extractRenderState(g, delta);
		HudElement element = (gg, d) -> {
			ResourceLocation was = passing;
			passing = id;
			try {
				vanilla.run();
			} finally {
				passing = was;
			}
		};
		if (replace != null) for (Function<HudElement, HudElement> r : replace) element = r.apply(element);
		element.extractRenderState(g, delta);
		if (after != null) for (HudElement e : after) e.extractRenderState(g, delta);
		return true;
	}
}
*///?}
