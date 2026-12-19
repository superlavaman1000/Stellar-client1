package com.stellarclient.compat;

// Not on 1.21 (its getFov returns a double; nothing there uses this).
//? if >=1.21.2 <26.1 {
/*import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;

/^* The camera's field of view: 26.1 and newer have Camera.getFov(); before, GameRenderer worked it out privately. ^/
public final class Cameras {
	private Cameras() {}

	/^* The field of view the world is drawn with right now (the FOV setting with sprint, effects and zoom applied). ^/
	public static float fov(Camera camera) {
		Minecraft mc = Minecraft.getInstance();
		float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
		return ((com.stellarclient.mixin.GameRendererAccessor) mc.gameRenderer).stellar$fov(camera, partial, true);
	}
}
*///?}
