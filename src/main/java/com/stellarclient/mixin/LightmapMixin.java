package com.stellarclient.mixin;

//? if >=26.1 {
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LightmapRenderStateExtractor.class)
public abstract class LightmapMixin {
	/** Fullbright: light the world as night vision does. */
	@Inject(method = "extract", at = @At("RETURN"))
	private void stellar$fullbright(LightmapRenderState state, float partialTicks, CallbackInfo ci) {
		if (Modules.FULLBRIGHT.enabled) {
			float strength = Modules.FULLBRIGHT.strength.get().floatValue() / 100f;
			state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, strength);
		}
	}
}
//?} else {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.RenderPass;
import com.stellarclient.module.Modules;
import net.minecraft.client.renderer.LightTexture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 1.21.5: the lightmap is drawn straight away by LightTexture.updateLightTexture; Fullbright raises the night
// vision uniform the same way 26.3 raises the render state's night vision intensity.
@Mixin(LightTexture.class)
public abstract class LightmapMixin {
	@WrapOperation(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderPass;setUniform(Ljava/lang/String;[F)V"))
	private void stellar$fullbright(RenderPass pass, String name, float[] values, Operation<Void> original) {
		if (Modules.FULLBRIGHT.enabled && "NightVisionFactor".equals(name) && values.length == 1) {
			float strength = Modules.FULLBRIGHT.strength.get().floatValue() / 100f;
			values = new float[] {Math.max(values[0], strength)};
		}
		original.call(pass, name, values);
	}
}
*///?}
