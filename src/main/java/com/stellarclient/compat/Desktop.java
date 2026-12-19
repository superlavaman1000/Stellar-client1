package com.stellarclient.compat;

import java.nio.file.Path;

/** Opening files and folders in the system file manager. 26.3: Blaze3D.openPath. Older: Util.getPlatform().openPath. */
public final class Desktop {
	private Desktop() {}

	public static void openPath(Path path) {
		//? if >=26.3 {
		com.mojang.blaze3d.Blaze3D.openPath(path);
		//?} else if !=1.21.5 {
		/*net.minecraft.util.Util.getPlatform().openPath(path);
		*///?} else {
		/*net.minecraft.Util.getPlatform().openPath(path);
		*///?}
	}
}
