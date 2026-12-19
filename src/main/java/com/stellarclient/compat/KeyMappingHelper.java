package com.stellarclient.compat;

//? if =1.21.5 {
/*import com.mojang.blaze3d.platform.InputConstants;
import com.stellarclient.compat.input.KeyEvent;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

// 1.21.5 stand-in for Fabric API's KeyMappingHelper (26.x name; 1.21.5's Fabric API calls it KeyBindingHelper).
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
		return mapping.matches(event.key(), event.keycode());
	}
}
*///?}
