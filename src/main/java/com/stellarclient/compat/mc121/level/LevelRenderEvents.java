package com.stellarclient.compat.mc121.level;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.world.phys.shapes.CollisionContext;

// The 26.3 Fabric LevelRenderEvents on 1.21's WorldRenderEvents: COLLECT_SUBMITS runs after the entities
// (drawing straight into the frame's buffers), BEFORE_BLOCK_OUTLINE on the block outline event.
public final class LevelRenderEvents {
	public interface CollectSubmits {
		void collectSubmits(LevelRenderContext context);
	}

	public interface BeforeBlockOutline {
		// True to let vanilla draw its outline.
		boolean beforeBlockOutline(LevelRenderContext context, BlockOutlineRenderState outline);
	}

	public static final Registrar<CollectSubmits> COLLECT_SUBMITS = l -> WorldRenderEvents.AFTER_ENTITIES.register(c -> {
		if (c.consumers() != null) l.collectSubmits(new LevelRenderContext(c));
	});

	public static final Registrar<BeforeBlockOutline> BEFORE_BLOCK_OUTLINE = l -> WorldRenderEvents.BLOCK_OUTLINE.register((c, block) -> {
		if (c.consumers() == null || c.world() == null) return true;
		var shape = block.blockState().getShape(c.world(), block.blockPos(), CollisionContext.of(block.entity()));
		return l.beforeBlockOutline(new LevelRenderContext(c), new BlockOutlineRenderState(block.blockPos(), shape, false));
	});

	public interface Registrar<T> {
		void register(T listener);
	}

	private LevelRenderEvents() {
	}
}
*///?}
