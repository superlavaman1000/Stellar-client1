package com.stellarclient.compat.level;

//? if =1.21.5 {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.world.phys.shapes.CollisionContext;

// 1.21.5 stand-in for Fabric's LevelRenderEvents (26.x), on 1.21.5 Fabric's WorldRenderEvents:
// COLLECT_SUBMITS runs after the entities are drawn, BEFORE_BLOCK_OUTLINE in place of the block outline.
public final class LevelRenderEvents {
	public static final Registrar<CollectSubmits> COLLECT_SUBMITS = listener ->
		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			if (context.consumers() != null) listener.collect(LevelRenderContext.of(context));
		});

	public static final Registrar<BeforeBlockOutline> BEFORE_BLOCK_OUTLINE = listener ->
		WorldRenderEvents.BLOCK_OUTLINE.register((context, outline) -> {
			if (context.consumers() == null) return true;
			var shape = outline.blockState().getShape(context.world(), outline.blockPos(), CollisionContext.of(outline.entity()));
			return listener.beforeBlockOutline(LevelRenderContext.of(context),
				new BlockOutlineRenderState(outline.blockPos(), shape, context.translucentBlockOutline()));
		});

	private LevelRenderEvents() {
	}

	@FunctionalInterface
	public interface Registrar<T> {
		void register(T listener);
	}

	@FunctionalInterface
	public interface CollectSubmits {
		void collect(LevelRenderContext context);
	}

	@FunctionalInterface
	public interface BeforeBlockOutline {
		// true: let vanilla draw its outline too
		boolean beforeBlockOutline(LevelRenderContext context, BlockOutlineRenderState outline);
	}
}
*///?}
