//? if >=1.21.6 && <1.21.9 {
/*package com.stellarclient.compat;

// Before 1.21.9 a key category is just its translation key (a String). build.gradle turns
// KeyMapping.Category.register/label/DEBUG and getCategory().id() into these for those families.
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class KeyCategory {
	// There are no F3 debug key mappings before 1.21.9, so nothing is ever in this category.
	public static final String DEBUG = "key.category.minecraft.debug";

	private KeyCategory() {
	}

	public static String register(Identifier id) {
		return id.toLanguageKey("key.category");
	}

	public static Component label(String category) {
		return Component.translatable(category);
	}

	// "key.categories.movement" is Minecraft's; Stellar's and other mods' are "key.category.<mod>.<name>".
	public static String namespace(String category) {
		if (category.startsWith("key.categories.")) return "minecraft";
		String[] parts = category.split("\\.");
		return parts.length > 2 ? parts[2] : "minecraft";
	}
}
*///?} else if =1.21.4 {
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
