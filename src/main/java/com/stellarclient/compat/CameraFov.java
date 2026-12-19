//? if <1.21.5 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.client.Camera;

// 1.21.4: Camera has no getFov(); GameRendererMixin keeps the field of view of the last frame (GameRenderer.getFov is private).
public final class CameraFov {
	public static volatile float last = 70f;

	private CameraFov() {
	}

	public static float of(Camera camera) {
		return last;
	}
}
*///?}
