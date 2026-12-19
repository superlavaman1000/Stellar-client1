package com.stellarclient.compat;

//? if =1.21.2 {
/*import net.minecraft.resources.Identifier;

// Minecraft 1.21.6's TextureSetup for 1.21.2's GUI: just the texture a shape is drawn with (null for none).
public record TextureSetup(Identifier texture) {
	public static TextureSetup noTexture() {
		return new TextureSetup(null);
	}

	public static TextureSetup singleTexture(Identifier texture) {
		return new TextureSetup(texture);
	}
}
*///?}
