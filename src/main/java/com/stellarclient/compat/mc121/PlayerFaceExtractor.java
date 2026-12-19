package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.resources.PlayerSkin;

// The 26.3 PlayerFaceExtractor (a player's face with its hat layer) on 1.21's PlayerFaceRenderer.
public final class PlayerFaceExtractor {
	private PlayerFaceExtractor() {
	}

	public static void extractRenderState(GuiGraphicsExtractor g, PlayerSkin skin, int x, int y, int size) {
		PlayerFaceRenderer.draw(g.raw(), skin, x, y, size);
	}

	public static void extractRenderState(GuiGraphicsExtractor g, PlayerSkin skin, int x, int y, int size, int color) {
		if ((color & 0xFC000000) == 0) return;
		RenderSystem.enableBlend();
		RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
		PlayerFaceRenderer.draw(g.raw(), skin, x, y, size);
		RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
	}
}
*///?}
