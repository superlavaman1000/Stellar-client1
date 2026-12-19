//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.input.KeyEvent;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

// Fabric's KeyMappingHelper (1.21.9 and newer) for older Minecraft, on top of KeyBindingHelper.
public final class KeyMappingHelper {
	private KeyMappingHelper() {
	}

	public static KeyMapping registerKeyMapping(KeyMapping mapping) {
		return KeyBindingHelper.registerKeyBinding(mapping);
	}

	public static InputConstants.Key getBoundKeyOf(KeyMapping mapping) {
		return KeyBindingHelper.getBoundKeyOf(mapping);
	}

	public static boolean isActiveAndMatches(KeyMapping mapping, KeyEvent event) {
		return !mapping.isUnbound() && mapping.matches(event.key(), event.scancode());
	}
}
*///?}
