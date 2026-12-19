package com.stellarclient.compat.resource.pack;

//? if =1.21.5 {
/*// 26.3's Fabric resource-loader v1 PackActivationType; maps by name to 1.21.5's ResourcePackActivationType.
public enum PackActivationType {
	NORMAL,
	DEFAULT_ENABLED,
	ALWAYS_ENABLED
}
*///?} else if =1.21.4 {
/*// Fabric's resource loader v1 PackActivationType for older Minecraft.
public enum PackActivationType {
	NORMAL,
	DEFAULT_ENABLED,
	ALWAYS_ENABLED
}
*///?}
