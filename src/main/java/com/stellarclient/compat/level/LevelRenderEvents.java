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
*///?} else if =1.21.4 {
/*import java.util.function.Consumer;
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
