//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat.state;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.VoxelShape;

// 1.21.9's BlockOutlineRenderState for older Minecraft: the outlined block and its shape.
public record BlockOutlineRenderState(BlockPos pos, VoxelShape shape, boolean isTranslucent) {
}
*///?}
