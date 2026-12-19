package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

// 26.3's ResourceKey.identifier() is 1.21.5's location().
public interface ResourceKeyCompat {
	default ResourceLocation identifier() {
		return ((ResourceKey<?>) (Object) this).location();
	}
}
*///?}
