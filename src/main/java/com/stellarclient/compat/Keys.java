//? if <1.21.9 {
/*package com.stellarclient.compat;

import net.minecraft.client.Minecraft;

// InputConstants.isKeyDown(key) (26.1, SDL) for older Minecraft, where it takes the GLFW window too.
public final class Keys {
	private Keys() {
	}

	public static boolean isKeyDown(int key) {
		return com.mojang.blaze3d.platform.InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key);
	}
}
*///?}
