package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.client.color.block.BlockColors;
import net.minecraft.world.level.block.state.BlockState;

// 26.x's BlockColors.getTintSource on 1.21.5's BlockColors (injected by Loom, added at runtime by
// mixin.compat.BlockColorsCompatMixin). getColor answers -1 for a block without that tint layer.
public interface BlockColorsCompat {
	default BlockTintSource getTintSource(BlockState state, int layer) {
		BlockColors self = (BlockColors) (Object) this;
		return (s, level, pos) -> self.getColor(s, level, pos, layer);
	}
}
*///?}
