package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// The 26.3 GPU device info (name, vendor) from 1.21's GlUtil.
public final class Gpu {
	public record Info(String name, String vendorName) {
	}

	private Gpu() {
	}

	public static Info info() {
		return new Info(com.mojang.blaze3d.platform.GlUtil.getRenderer(), com.mojang.blaze3d.platform.GlUtil.getVendor());
	}
}
*///?}
