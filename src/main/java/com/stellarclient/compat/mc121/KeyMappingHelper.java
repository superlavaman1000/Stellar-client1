package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.client.KeyMapping;

// 26.3 Fabric API's KeyMappingHelper is KeyBindingHelper on 1.21; the event matching helpers use 1.21's int codes.
public final class KeyMappingHelper {
	private KeyMappingHelper() {
	}

	public static KeyMapping registerKeyMapping(KeyMapping mapping) {
		return net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(mapping);
	}

	public static com.mojang.blaze3d.platform.InputConstants.Key getBoundKeyOf(KeyMapping mapping) {
		return net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(mapping);
	}

	// True when the key event is the mapping's key (keyboard or mouse button).
	public static boolean isActiveAndMatches(KeyMapping mapping, KeyEvent event) {
		return mapping.matches(event.key(), event.scancode());
	}

	public static boolean isActiveAndMatches(KeyMapping mapping, MouseButtonEvent event) {
		return mapping.matchesMouse(event.button());
	}

	public static boolean matches(KeyMapping mapping, KeyEvent event) {
		return mapping.matches(event.key(), event.scancode());
	}

	public static boolean matchesMouse(KeyMapping mapping, MouseButtonEvent event) {
		return mapping.matchesMouse(event.button());
	}
}
*///?}
