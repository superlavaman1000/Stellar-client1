package com.stellarclient.compat.mc121.map;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

// The 26.3 block tint source for one tint layer: on 1.21 BlockColors.getColor with that layer.
public final class BlockTintSource {
	private final int layer;

	private BlockTintSource(int layer) {
		this.layer = layer;
	}

	public static BlockTintSource of(BlockState state, int layer) {
		return new BlockTintSource(layer);
	}

	public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
		return Minecraft.getInstance().getBlockColors().getColor(state, level, pos, layer);
	}
}
*///?}
