package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// 26.3 Fabric API's KeyMappingHelper is KeyBindingHelper on 1.21.
public final class KeyMappingHelper {
	private KeyMappingHelper() {
	}

	public static net.minecraft.client.KeyMapping registerKeyMapping(net.minecraft.client.KeyMapping mapping) {
		return net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(mapping);
	}

	public static com.mojang.blaze3d.platform.InputConstants.Key getBoundKeyOf(net.minecraft.client.KeyMapping mapping) {
		return net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(mapping);
	}
}
*///?}
