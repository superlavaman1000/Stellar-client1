package com.stellarclient.mixin;

import com.stellarclient.map.MapScanner;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The map: tells the scanner where a block changed, so it only reads chunks again that need it. */
@Mixin(ClientLevel.class)
public abstract class MapBlockChangesMixin {
	@Inject(method = "setBlocksDirty", at = @At("HEAD"))
	private void stellar$mapChanged(BlockPos pos, BlockState before, BlockState after, CallbackInfo ci) {
		MapScanner.blockChanged((ClientLevel) (Object) this, pos);
	}
}
