//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat.level;

import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.world.phys.shapes.CollisionContext;

// Fabric's LevelRenderEvents (1.21.9 and newer) for older Minecraft, on top of WorldRenderEvents.
public final class LevelRenderEvents {
	// After the entities are drawn: draw world-space things into the frame's buffers.
	public static final CollectSubmits COLLECT_SUBMITS = new CollectSubmits();
	// The block outline: return false to draw your own instead of vanilla's.
	public static final BeforeBlockOutline BEFORE_BLOCK_OUTLINE = new BeforeBlockOutline();

	private LevelRenderEvents() {
	}

	public static final class CollectSubmits {
		public void register(Consumer<LevelRenderContext> listener) {
			WorldRenderEvents.AFTER_ENTITIES.register(context -> listener.accept(new LevelRenderContext(context)));
		}
	}

	@FunctionalInterface
	public interface OutlineListener {
		boolean beforeBlockOutline(LevelRenderContext context, BlockOutlineRenderState outline);
	}

	public static final class BeforeBlockOutline {
		public void register(OutlineListener listener) {
			WorldRenderEvents.BLOCK_OUTLINE.register((context, block) -> {
				var level = context.world();
				var shape = block.blockState().getShape(level, block.blockPos(), CollisionContext.of(block.entity()));
				var outline = new BlockOutlineRenderState(block.blockPos(), shape, context.translucentBlockOutline());
				return listener.beforeBlockOutline(new LevelRenderContext(context), outline);
			});
		}
	}
}
*///?}
