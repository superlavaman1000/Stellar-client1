package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

// Small things newer versions have as one call.
public final class Misc {
	private Misc() {
	}

	// MouseHandler.getScaledXPos/YPos: the mouse in GUI coordinates.
	public static double scaledX(Minecraft mc, Window window) {
		return mc.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
	}

	public static double scaledY(Minecraft mc, Window window) {
		return mc.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
	}

	// Camera.getFov(): 1.21.2 cameras don't keep it; the FOV option is close enough for placing markers.
	public static float fov(Camera camera) {
		return Minecraft.getInstance().options.fov().get();
	}

	// MusicManager.getCurrentMusicTranslationKey(): 1.21.2 doesn't name the playing track.
	public static String currentMusic() {
		return null;
	}

	// GuiGraphicsExtractor.blurBeforeThisStratum(): blur what is drawn so far, now.
	public static void blur(GuiGraphicsExtractor g) {
		g.flush();
		Minecraft mc = Minecraft.getInstance();
		mc.gameRenderer.processBlurEffect();
		mc.getMainRenderTarget().bindWrite(false);
	}
}
*///?}
