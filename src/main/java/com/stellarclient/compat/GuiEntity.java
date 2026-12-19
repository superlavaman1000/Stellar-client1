package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.mixin.compat.EntityRenderDispatcherCompatAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.joml.Quaternionf;
import org.joml.Vector3f;

// GuiGraphicsExtractor.entity (draw a player render state in a box) for 1.21.2, the way 1.21.2's inventory
// draws its player: centred in the box, clipped to it, in screen coordinates.
public final class GuiEntity {
	private GuiEntity() {
	}

	public static void draw(GuiGraphicsExtractor g, AvatarRenderState state, float scale, Vector3f translation, Quaternionf rotation,
			Quaternionf camera, int x0, int y0, int x1, int y1) {
		Minecraft mc = Minecraft.getInstance();
		EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
		EntityRenderer<?, ?> renderer = ((EntityRenderDispatcherCompatAccessor) dispatcher).stellar$playerRenderers().get(state.skin.model());
		if (!(renderer instanceof AvatarRenderer player)) return;
		g.enableScissor(x0, y0, x1, y1);
		PoseStack pose = g.pose();
		pose.pushPose();
		pose.last().pose().identity();
		pose.last().normal().identity();
		pose.translate((x0 + x1) / 2f, (y0 + y1) / 2f, 50.0f);
		pose.scale(scale, scale, -scale);
		pose.translate(translation.x, translation.y, translation.z);
		pose.mulPose(rotation);
		g.flush();
		Lighting.setupForEntityInInventory();
		if (camera != null) dispatcher.overrideCameraOrientation(new Quaternionf(camera).conjugate().rotateY((float) Math.PI));
		dispatcher.setRenderShadow(false);
		g.drawSpecial(buffers -> player.render(state, pose, buffers, 15728880));
		g.flush();
		dispatcher.setRenderShadow(true);
		pose.popPose();
		Lighting.setupFor3DItems();
		g.disableScissor();
	}
}
*///?}
