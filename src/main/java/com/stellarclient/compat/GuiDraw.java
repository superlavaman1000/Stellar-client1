//? if <1.21.5 {
/*package com.stellarclient.compat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;

// GUI drawing that 1.21.5 and newer do with render states, for older Minecraft (GuiGraphics' buffers).
public final class GuiDraw {
	private GuiDraw() {
	}

	// A tinted texture quad at float GUI coordinates; UVs are 0..1 of the texture.
	public static void image(GuiGraphicsExtractor g, Identifier texture, float x, float y, float w, float h,
			float u0, float v0, float u1, float v1, int tint) {
		Matrix4f m = g.pose().stack().last().pose();
		g.drawSpecial(buffers -> {
			VertexConsumer v = buffers.getBuffer(RenderType.guiTextured(texture));
			v.addVertex(m, x, y, 0f).setUv(u0, v0).setColor(tint);
			v.addVertex(m, x, y + h, 0f).setUv(u0, v1).setColor(tint);
			v.addVertex(m, x + w, y + h, 0f).setUv(u1, v1).setColor(tint);
			v.addVertex(m, x + w, y, 0f).setUv(u1, v0).setColor(tint);
		});
	}
}
*///?}
