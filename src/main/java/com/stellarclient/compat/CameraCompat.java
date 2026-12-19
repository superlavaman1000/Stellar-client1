package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

// 26.3's Camera getters (record-style names) on 1.21.5's Camera.
public interface CameraCompat {
	private Camera self() {
		return (Camera) (Object) this;
	}

	default Vec3 position() {
		return self().getPosition();
	}

	default Entity entity() {
		return self().getEntity();
	}

	default Vector3f forwardVector() {
		return self().getLookVector();
	}

	default Vector3f upVector() {
		return self().getUpVector();
	}

	default Vector3f leftVector() {
		return self().getLeftVector();
	}

	// the vertical field of view the world is drawn with this frame, in degrees (FOV setting, speed and effects)
	default float getFov() {
		Minecraft mc = Minecraft.getInstance();
		return ((com.stellarclient.mixin.compat.GameRendererFovInvoker) mc.gameRenderer)
			.stellar$getFov(self(), self().getPartialTickTime(), true);
	}
}
*///?}
