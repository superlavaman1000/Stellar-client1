package com.stellarclient.mixin.compat;

//? if =1.21.5 {
/*import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 26.3's Camera.calculateFov and calculateHudFov (mixin.CameraMixin) are one method on 1.21.5: GameRenderer.getFov,
// with the FOV setting applied for the world and not for the hand.
@Mixin(GameRenderer.class)
public abstract class GameRendererZoomMixin {
	@ModifyReturnValue(method = "getFov", at = @At("RETURN"))
	private float stellar$zoom(float fov, Camera camera, float partialTicks, boolean useFovSetting) {
		double zoom;
		if (useFovSetting) {
			// Custom FOV, then zoom divides the field of view.
			float custom = Modules.CAMERA.customFov();
			if (custom > 0) {
				int base = net.minecraft.client.Minecraft.getInstance().options.fov().get();
				if (base > 0) fov = fov * custom / base;
			}
			zoom = Modules.ZOOM.frameZoom();
			return zoom <= 1.0001 ? fov : (float) (fov / zoom);
		}
		// The hand's field of view follows the zoom too, like Zoomify.
		zoom = Modules.ZOOM.current();
		if (zoom <= 1.0001 || !Modules.ZOOM.zoomHand.get()) return fov;
		return (float) (fov / zoom);
	}
}
*///?}
