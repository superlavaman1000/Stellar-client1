package com.stellarclient.mixin;

import net.minecraft.client.gui.screens.ManageServerScreen;
import net.minecraft.client.multiplayer.ServerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The server Add/Edit Server is editing, for its Server Version button. */
@Mixin(ManageServerScreen.class)
public interface ManageServerScreenAccessor {
	@Accessor("serverData")
	ServerData stellar$serverData();
}
