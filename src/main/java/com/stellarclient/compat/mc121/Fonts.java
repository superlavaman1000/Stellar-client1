package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.resources.ResourceLocation;

// 26.3 names a font with FontDescription.Resource(id); 1.21's Style.withFont takes the id itself.
public final class Fonts {
	private Fonts() {
	}

	public static ResourceLocation resource(ResourceLocation id) {
		return id;
	}
}
*///?}
