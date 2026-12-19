package com.stellarclient.mixin.compat;

//? if =1.21.5 {
/*import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererFovInvoker {
	@Invoker("getFov")
	float stellar$getFov(Camera camera, float partialTick, boolean useFovSetting);
}
*///?}
