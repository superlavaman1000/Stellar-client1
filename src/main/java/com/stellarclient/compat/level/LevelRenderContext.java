//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat.level;

import com.mojang.blaze3d.vertex.PoseStack;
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
