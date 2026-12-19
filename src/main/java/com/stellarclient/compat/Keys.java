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
}
*///?}
