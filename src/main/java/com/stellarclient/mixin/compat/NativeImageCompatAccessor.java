package com.stellarclient.mixin.compat;

import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
//? if =1.21.2 {
/*import org.spongepowered.asm.mixin.gen.Accessor;
*///?}

/** Empty on every family but 1.21.2: there compat.Pixels needs the image's memory address. */
@Mixin(NativeImage.class)
public interface NativeImageCompatAccessor {
	//? if =1.21.2 {
	/*@Accessor("pixels")
	long stellar$pixels();
	*///?}
}
