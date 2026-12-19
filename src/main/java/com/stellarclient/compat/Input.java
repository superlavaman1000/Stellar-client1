package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

// 26.3's InputConstants.isKeyDown(key) reads the game window by itself; 1.21.5's takes the window handle.
public final class Input {
	private Input() {
	}

	public static boolean isKeyDown(int key) {
		return InputConstants.isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key);
	}
}
*///?}
