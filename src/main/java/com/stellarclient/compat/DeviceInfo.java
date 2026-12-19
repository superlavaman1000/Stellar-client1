package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.platform.GlUtil;

// RenderSystem.getDevice().getDeviceInfo() of newer versions: the GPU's name and vendor from OpenGL.
public record DeviceInfo(String name, String vendorName) {
	public static DeviceInfo get() {
		return new DeviceInfo(GlUtil.getRenderer(), GlUtil.getVendor());
	}
}
*///?}
