//? if <1.21.9 && !=1.21.2 {
/*package com.stellarclient.compat;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

// Before 1.21.9 a key category is its translation key (a String), not a KeyMapping.Category.
public final class KeyCategory {
	// Never a real category: F3 debug combos are not KeyMappings before 1.21.9.
	public static final String DEBUG = new String("key.category.minecraft.debug");

	private KeyCategory() {
	}

	// Same translation key as KeyMapping.Category: key.category.<namespace>.<path>.
	public static String register(Identifier id) {
		return "key.category." + id.getNamespace() + "." + id.getPath();
	}

	public static Component label(String category) {
		return Component.translatable(category);
	}
}
*///?}
