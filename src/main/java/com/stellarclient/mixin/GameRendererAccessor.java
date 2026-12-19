package com.stellarclient.mixin;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;

/** Private GameRenderer methods 1.21.4 to 1.21.11 need (compat/Cameras). Empty elsewhere (1.21 and 1.21.2 zoom on getFov directly). */
@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
	//? if >1.21.2 <26.1 {
	/*@org.spongepowered.asm.mixin.gen.Invoker("getFov")
	float stellar$fov(net.minecraft.client.Camera camera, float partialTick, boolean useFovSetting);
	*///?}
}
