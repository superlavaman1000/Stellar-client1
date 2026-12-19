package com.stellarclient.compat;

//? if =1.21.2 {
/*import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

// Key mapping helpers newer Fabric/Minecraft have and 1.21.2 doesn't.
public final class Keys {
	// 1.21.2 has no debug key category; nothing is in this one.
	public static final String DEBUG = "key.categories.stellar_none";

	private Keys() {
	}

	// KeyMapping.Category.register: 1.21.2 categories are translation keys.
	public static String category(Identifier id) {
		return "key.category." + id.getNamespace() + "." + id.getPath();
	}

	public static boolean isActiveAndMatches(KeyMapping mapping, KeyEvent event) {
		return mapping.matches(event.key(), event.keycode());
	}

	public static boolean isActiveAndMatches(KeyMapping mapping, InputConstants.Key key) {
		return !mapping.isUnbound() && net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(mapping).equals(key);
	}

	// InputConstants.isKeyDown(int): 1.21.2 needs the window handle. The space in "InputConstants .isKeyDown" keeps
	// build.gradle's replacement (which sends every isKeyDown/getKey call here) off these lines.
	public static boolean isKeyDown(int key) {
		return InputConstants .isKeyDown(net.minecraft.client.Minecraft.getInstance().getWindow().getWindow(), key);
	}

	public static InputConstants.Key getKey(String name) {
		return InputConstants .getKey(name);
	}

	// InputConstants.getKey(KeyEvent): 1.21.2 takes the key and scan code.
	public static InputConstants.Key getKey(KeyEvent event) {
		return InputConstants .getKey(event.key(), event.keycode());
	}
}
*///?}
