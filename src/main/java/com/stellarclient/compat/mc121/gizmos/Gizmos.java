package com.stellarclient.compat.mc121.gizmos;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// The 26.3 debug gizmos (boxes and arrows in the world, collected and drawn later). On 1.21 they are drawn
// straight away into the buffers given to {@link #begin} (camera-relative, like the debug renderer).
public final class Gizmos {
	private static PoseStack poseStack;
	private static MultiBufferSource buffers;
	private static double camX, camY, camZ;

	private Gizmos() {
	}

	public static void begin(PoseStack pose, MultiBufferSource buffer, double x, double y, double z) {
		poseStack = pose;
		buffers = buffer;
		camX = x;
		camY = y;
		camZ = z;
	}

	public static void end() {
		poseStack = null;
		buffers = null;
	}

	private static float c(int argb, int shift) {
		return (argb >>> shift & 0xFF) / 255f;
	}

	public static GizmoProperties cuboid(AABB box, GizmoStyle style) {
		if (buffers == null) return GizmoProperties.NONE;
		AABB b = box.move(-camX, -camY, -camZ);
		if (style.fill() != 0) {
			int f = style.fill();
			VertexConsumer fill = buffers.getBuffer(RenderType.debugFilledBox());
			LevelRenderer.addChainedFilledBoxVertices(poseStack, fill, b.minX, b.minY, b.minZ, b.maxX, b.maxY, b.maxZ, c(f, 16), c(f, 8), c(f, 0), c(f, 24));
		}
		int s = style.stroke();
		LevelRenderer.renderLineBox(poseStack, buffers.getBuffer(RenderType.lines()), b, c(s, 16), c(s, 8), c(s, 0), c(s, 24));
		return GizmoProperties.NONE;
	}

	public static GizmoProperties arrow(Vec3 from, Vec3 to, int argb, float width) {
		if (buffers == null) return GizmoProperties.NONE;
		VertexConsumer lines = buffers.getBuffer(RenderType.lines());
		PoseStack.Pose pose = poseStack.last();
		Vec3 d = to.subtract(from).normalize();
		lines.addVertex(pose, (float) (from.x - camX), (float) (from.y - camY), (float) (from.z - camZ)).setColor(argb).setNormal(pose, (float) d.x, (float) d.y, (float) d.z);
		lines.addVertex(pose, (float) (to.x - camX), (float) (to.y - camY), (float) (to.z - camZ)).setColor(argb).setNormal(pose, (float) d.x, (float) d.y, (float) d.z);
		return GizmoProperties.NONE;
	}
}
*///?}
