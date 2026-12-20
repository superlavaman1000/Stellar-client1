package com.stellarclient.mixin;

// Borderless fullscreen on Minecraft 1.21.9 to 1.21.11, where the window handle is the field "handle"
// (WindowBorderlessMixin is the same for 1.21 to 1.21.8). Only those families list it in
// stellar.mixins.extra. Empty on other versions.
//? if >=1.21.9 && <26.1 {
/*import com.mojang.blaze3d.platform.Window;
import com.stellarclient.visual.Borderless;
import com.stellarclient.visual.BorderlessWindow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Window.class)
public abstract class WindowBorderlessHandleMixin implements BorderlessWindow {
	@Shadow @Final private long handle;
	@Shadow private boolean fullscreen;
	@Shadow private int x;
	@Shadow private int y;
	@Shadow private int width;
	@Shadow private int height;
	@Shadow private int windowedX;
	@Shadow private int windowedY;
	@Shadow private int windowedWidth;
	@Shadow private int windowedHeight;

	@Shadow
	private void setMode() {
	}

	@Inject(method = "setMode", at = @At("HEAD"), cancellable = true)
	private void stellar$borderless(CallbackInfo ci) {
		int[] g = {x, y, width, height, windowedX, windowedY, windowedWidth, windowedHeight};
		boolean handled = Borderless.setMode((Window) (Object) this, handle, fullscreen, g);
		x = g[Borderless.X];
		y = g[Borderless.Y];
		width = g[Borderless.WIDTH];
		height = g[Borderless.HEIGHT];
		windowedX = g[Borderless.WINDOWED_X];
		windowedY = g[Borderless.WINDOWED_Y];
		windowedWidth = g[Borderless.WINDOWED_WIDTH];
		windowedHeight = g[Borderless.WINDOWED_HEIGHT];
		if (handled) ci.cancel();
	}

	@Override
	public void stellar$reapplyFullscreen() {
		if (fullscreen) setMode();
	}
}
*///?}
