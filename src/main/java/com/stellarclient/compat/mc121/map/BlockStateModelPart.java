package com.stellarclient.compat.mc121.map;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

// The 26.3 block model part: on 1.21 the whole baked model of the block state.
public final class BlockStateModelPart {
	private final BakedModel model;
	private final BlockState state;

	BlockStateModelPart(BakedModel model, BlockState state) {
		this.model = model;
		this.state = state;
	}

	public List<BakedQuad> getQuads(Direction side) {
		return model.getQuads(state, side, RandomSource.create(42L));
	}
}
*///?}
