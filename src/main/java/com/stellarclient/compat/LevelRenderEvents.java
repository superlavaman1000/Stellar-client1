package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.world.phys.shapes.CollisionContext;

// Fabric's LevelRenderEvents of newer versions, on 1.21.2's WorldRenderEvents. COLLECT_SUBMITS: world drawing
// after the entities, with a camera-relative pose (no camera rotation, as for entities) and the frame's buffers.
// BEFORE_BLOCK_OUTLINE: the targeted block's outline; returning false skips vanilla's.
public final class LevelRenderEvents {
	public interface CollectSubmits {
		void collect(LevelRenderContext context);
	}

	public interface BeforeBlockOutline {
		boolean draw(LevelRenderContext context, BlockOutlineRenderState outline);
	}

	public static final Event COLLECT_SUBMITS = new Event();
	public static final OutlineEvent BEFORE_BLOCK_OUTLINE = new OutlineEvent();

	private LevelRenderEvents() {
	}

	private static LevelRenderContext context(WorldRenderContext ctx) {
		PoseStack pose = ctx.matrixStack() != null ? ctx.matrixStack() : new PoseStack();
		SubmitNodeCollector collector = new SubmitNodeCollector(ctx.consumers());
		return new LevelRenderContext() {
			@Override
			public PoseStack poseStack() {
				return pose;
			}

			@Override
			public SubmitNodeCollector submitNodeCollector() {
				return collector;
			}
		};
	}

	public static final class Event {
		public void register(CollectSubmits handler) {
			WorldRenderEvents.AFTER_ENTITIES.register(ctx -> handler.collect(context(ctx)));
		}
	}

	public static final class OutlineEvent {
		public void register(BeforeBlockOutline handler) {
			WorldRenderEvents.BLOCK_OUTLINE.register((ctx, outline) -> {
				var shape = outline.blockState().getShape(ctx.world(), outline.blockPos(), CollisionContext.of(outline.entity()));
				return handler.draw(context(ctx), new BlockOutlineRenderState(outline.blockPos(), shape, false));
			});
		}
	}
}
*///?}
