package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

// Fabric's LevelRenderEvents.COLLECT_SUBMITS on 1.21.2: world drawing after the entities, with a camera-relative
// pose (no camera rotation, as for entities) and the frame's buffers.
public final class LevelRenderEvents {
	public interface Context {
		PoseStack poseStack();

		SubmitNodeCollector submitNodeCollector();
	}

	public interface CollectSubmits {
		void collect(Context context);
	}

	public static final Event COLLECT_SUBMITS = new Event();

	private LevelRenderEvents() {
	}

	public static final class Event {
		public void register(CollectSubmits handler) {
			WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
				PoseStack pose = ctx.matrixStack() != null ? ctx.matrixStack() : new PoseStack();
				SubmitNodeCollector collector = new SubmitNodeCollector(ctx.consumers());
				handler.collect(new Context() {
					@Override
					public PoseStack poseStack() {
						return pose;
					}

					@Override
					public SubmitNodeCollector submitNodeCollector() {
						return collector;
					}
				});
			});
		}
	}
}
*///?}
