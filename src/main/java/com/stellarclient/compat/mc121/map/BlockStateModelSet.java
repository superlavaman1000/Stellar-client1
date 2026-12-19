package com.stellarclient.compat.mc121.map;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

// The 26.3 set of block models: on 1.21 the block model shaper. A new one is handed out after each resource
// reload (the missing model is baked again then), so callers can tell textures may have changed.
public final class BlockStateModelSet {
	private static BlockStateModelSet current;
	private final BakedModel missing;

	private BlockStateModelSet(BakedModel missing) {
		this.missing = missing;
	}

	public static BlockStateModelSet current() {
		BakedModel missing = Minecraft.getInstance().getModelManager().getMissingModel();
		if (current == null || current.missing != missing) current = new BlockStateModelSet(missing);
		return current;
	}

	public Model get(BlockState state) {
		return new Model(Minecraft.getInstance().getModelManager().getBlockModelShaper().getBlockModel(state), state);
	}

	public record Model(BakedModel model, BlockState state) {
		public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
			parts.add(new BlockStateModelPart(model, state));
		}
	}
}
*///?}
