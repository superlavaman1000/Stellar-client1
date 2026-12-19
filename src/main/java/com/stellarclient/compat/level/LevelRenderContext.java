package com.stellarclient.compat.level;

//? if =1.21.5 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.compat.SubmitNodeCollector;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

// 1.21.5 stand-in for Fabric's LevelRenderContext, over 1.21.5 Fabric's WorldRenderContext.
public record LevelRenderContext(WorldRenderContext world, PoseStack poseStack, SubmitNodeCollector submitNodeCollector) {
	static LevelRenderContext of(WorldRenderContext context) {
		PoseStack poseStack = context.matrixStack() != null ? context.matrixStack() : new PoseStack();
		return new LevelRenderContext(context, poseStack, SubmitNodeCollector.of(context.consumers()));
	}
}
*///?}
