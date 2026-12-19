//? if <1.21.5 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.client.Minecraft;

// 1.21.4: the music manager does not say which track is playing (the "Now playing" toast is 1.21.5), so Music Display stays hidden.
public final class Music {
	private Music() {
	}

	public static String currentKey(Minecraft mc) {
		return null;
	}
}
*///?}
