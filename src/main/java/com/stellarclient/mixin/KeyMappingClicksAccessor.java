package com.stellarclient.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * A key's press count, read without consuming it, so a tap shorter than a tick still lets go of a drill's hold
 * (practice.DrillHoldClient); and its key set directly, for when another mod's hook on setKey fails (Keybind).
 */
@Mixin(KeyMapping.class)
public interface KeyMappingClicksAccessor {
	@Accessor("clickCount")
	int stellar$clicks();

	@Accessor("key")
	void stellar$setKeyDirect(com.mojang.blaze3d.platform.InputConstants.Key key);
}
