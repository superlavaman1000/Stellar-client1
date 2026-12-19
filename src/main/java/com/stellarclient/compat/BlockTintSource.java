package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

// 26.x's net.minecraft.client.color.block.BlockTintSource (one tint layer of a block); on 1.21.5 it is
// BlockColors.getColor for that layer (see BlockColorsCompat).
public interface BlockTintSource {
	int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos);
}
*///?}
