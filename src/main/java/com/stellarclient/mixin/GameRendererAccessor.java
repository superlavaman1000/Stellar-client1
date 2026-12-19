package com.stellarclient.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;

/** Private GameRenderer methods older versions need (compat/Cameras). Empty on 1.21 and on 26.1 and newer. */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
	//? if >=1.21.2 <26.1 {
	/*@org.spongepowered.asm.mixin.gen.Invoker("getFov")
	float stellar$fov(net.minecraft.client.Camera camera, float partialTick, boolean useFovSetting);
	*///?}
}
