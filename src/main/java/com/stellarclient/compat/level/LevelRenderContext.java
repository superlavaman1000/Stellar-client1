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
*///?} else if =1.21.4 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

// Fabric's LevelRenderContext (1.21.9 and newer) for older Minecraft, on top of WorldRenderContext.
public final class LevelRenderContext {
	private final WorldRenderContext context;
	private final PoseStack poseStack;
	private SubmitNodeCollector collector;

	LevelRenderContext(WorldRenderContext context) {
		this.context = context;
		this.poseStack = context.matrixStack() != null ? context.matrixStack() : new PoseStack();
	}

	public WorldRenderContext fabric() {
		return context;
	}

	public PoseStack poseStack() {
		return poseStack;
	}

	public SubmitNodeCollector submitNodeCollector() {
		if (collector == null) collector = SubmitNodeCollector.of(context.consumers());
		return collector;
	}
}
*///?}
