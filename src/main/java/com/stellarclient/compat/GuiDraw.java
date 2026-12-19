//? if <1.21.5 && !=1.21.2 {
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

	// GuiGraphicsExtractor.entity (1.21.5+): a player render state drawn in a box, as InventoryScreen.renderEntityInInventory does.
	@SuppressWarnings({"unchecked", "rawtypes"})
	public static void entity(GuiGraphicsExtractor g, net.minecraft.client.renderer.entity.state.PlayerRenderState state, float size,
			org.joml.Vector3f translation, org.joml.Quaternionf rotation, org.joml.Quaternionf tilt, int x0, int y0, int x1, int y1) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		net.minecraft.client.renderer.entity.EntityRenderer renderer = PlayerRenderers.of(state.skin.model());
		if (renderer == null) return;
		g.enableScissor(x0, y0, x1, y1);
		com.mojang.blaze3d.vertex.PoseStack pose = g.pose().stack();
		pose.pushPose();
		pose.translate((x0 + x1) / 2f, (y0 + y1) / 2f, 50f);
		pose.scale(size, size, -size);
		pose.translate(translation.x, translation.y, translation.z);
		pose.mulPose(rotation);
		g.nextStratum();
		com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
		net.minecraft.client.renderer.entity.EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
		if (tilt != null) dispatcher.overrideCameraOrientation(tilt.conjugate(new org.joml.Quaternionf()).rotateY((float) Math.PI));
		dispatcher.setRenderShadow(false);
		g.drawSpecial(buffers -> renderer.render(state, pose, buffers, 15728880));
		g.nextStratum();
		dispatcher.setRenderShadow(true);
		pose.popPose();
		com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
		g.disableScissor();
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
