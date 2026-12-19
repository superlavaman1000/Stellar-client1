package com.stellarclient.compat.levelhooks;

//? if >=1.21.9 && <1.21.11 {
/*import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;

/^*
 * 1.21.9 and 1.21.10: Fabric API has no world render events there, so this stands in for the two Stellar uses
 * (Fabric's LevelRenderEvents.COLLECT_SUBMITS and BEFORE_BLOCK_OUTLINE). mixin/LevelRenderHooksMixin runs them.
 ^/
public final class LevelHooks {
	private static final List<BiConsumer<PoseStack, SubmitNodeCollector>> SUBMITS = new ArrayList<>();
	private static final List<Outline> OUTLINES = new ArrayList<>();

	private LevelHooks() {
	}

	/^* What an outline listener gets (named like Fabric's 1.21.11 WorldRenderContext). ^/
	public record Context(PoseStack matrices, MultiBufferSource consumers) {
	}

	@FunctionalInterface
	public interface Outline {
		/^* false: leave out vanilla's outline. ^/
		boolean draw(Context context, BlockOutlineRenderState outline);
	}

	/^* After entities and block entities are submitted, before the submits are drawn (like COLLECT_SUBMITS). ^/
	public static void onSubmit(BiConsumer<PoseStack, SubmitNodeCollector> listener) {
		SUBMITS.add(listener);
	}

	/^* In place of the block outline (like BEFORE_BLOCK_OUTLINE). ^/
	public static void onOutline(Outline listener) {
		OUTLINES.add(listener);
	}

	public static void submits(PoseStack poseStack, SubmitNodeCollector collector) {
		for (var listener : SUBMITS) listener.accept(poseStack, collector);
	}

	/^* false: leave out vanilla's outline. ^/
	public static boolean outline(PoseStack poseStack, MultiBufferSource buffers, BlockOutlineRenderState outline) {
		Context context = new Context(poseStack, buffers);
		boolean vanilla = true;
		for (var listener : OUTLINES) vanilla &= listener.draw(context, outline);
		return vanilla;
	}
}
*///?}
