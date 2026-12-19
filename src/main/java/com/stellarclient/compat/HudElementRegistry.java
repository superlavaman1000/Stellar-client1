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
