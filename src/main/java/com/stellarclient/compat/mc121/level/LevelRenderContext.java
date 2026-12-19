package com.stellarclient.compat.mc121.level;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import com.stellarclient.compat.mc121.SubmitNodeCollector;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

// The 26.3 Fabric LevelRenderContext over 1.21's WorldRenderContext.
public final class LevelRenderContext {
	private final WorldRenderContext context;
	private final PoseStack poseStack;

	LevelRenderContext(WorldRenderContext context) {
		this.context = context;
		this.poseStack = context.matrixStack() != null ? context.matrixStack() : new PoseStack();
	}

	public PoseStack poseStack() {
		return poseStack;
	}

	public SubmitNodeCollector submitNodeCollector() {
		return SubmitNodeCollector.of(context.consumers());
	}

	public WorldRenderContext raw() {
		return context;
	}
}
*///?}
