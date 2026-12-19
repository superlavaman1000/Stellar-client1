package com.stellarclient.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The panel's position and size, for Inventory Style. */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
	@Accessor("leftPos")
	int stellar$leftPos();

	@Accessor("topPos")
	int stellar$topPos();

	@Accessor("imageWidth")
	int stellar$imageWidth();

	@Accessor("imageHeight")
	int stellar$imageHeight();
}
