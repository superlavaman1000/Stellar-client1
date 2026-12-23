package com.stellarclient.mixin;

//? if >=1.21.2 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Background FPS Limit: a lower cap while the window isn't focused. */
@Mixin(FramerateLimitTracker.class)
public abstract class FramerateLimitTrackerMixin {
	@ModifyReturnValue(method = "getFramerateLimit", at = @At("RETURN"))
	private int stellar$background(int limit) {
		//? if !=1.21.6
		return Modules.BACKGROUND_FPS.limit(limit, Minecraft.getInstance().getWindow().isFocused());
		//? else
		//return Modules.BACKGROUND_FPS.limit(limit, Minecraft.getInstance().isWindowActive());
	}
}
//?}
