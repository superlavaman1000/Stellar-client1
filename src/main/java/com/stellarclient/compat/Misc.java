package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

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

	// GuiGraphicsExtractor.blitSprite(pipeline, sprite, texW, texH, u, v, x, y, w, h, color): on 1.21.2 the tinted
	// part-of-a-sprite blit is private, so this draws the same quad.
	public static void blitSprite(GuiGraphicsExtractor g, RenderPipeline pipeline, Identifier id, int texW, int texH, int u, int v,
			int x, int y, int w, int h, int color) {
		if (w == 0 || h == 0) return;
		TextureAtlasSprite s = Minecraft.getInstance().getGuiSprites().getSprite(id);
		float u0 = s.getU((float) u / texW), u1 = s.getU((float) (u + w) / texW);
		float v0 = s.getV((float) v / texH), v1 = s.getV((float) (v + h) / texH);
		Matrix4f m = g.pose().last().pose();
		g.drawSpecial(buffers -> {
			VertexConsumer c = buffers.getBuffer(pipeline.apply(s.atlasLocation()));
			c.addVertex(m, x, y, 0).setUv(u0, v0).setColor(color);
			c.addVertex(m, x, y + h, 0).setUv(u0, v1).setColor(color);
			c.addVertex(m, x + w, y + h, 0).setUv(u1, v1).setColor(color);
			c.addVertex(m, x + w, y, 0).setUv(u1, v0).setColor(color);
		});
	}
}
*///?}
