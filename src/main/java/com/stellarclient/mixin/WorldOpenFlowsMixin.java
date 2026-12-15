package com.stellarclient.mixin;

import java.nio.file.Files;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Combat Hub uses custom world generation for its arenas, which Minecraft labels "experimental" and
 * asks about on every load. Stellar ships that world, so it opens it without the prompt.
 */
@Mixin(WorldOpenFlows.class)
public abstract class WorldOpenFlowsMixin {
	@Inject(method = "askForBackup", at = @At("HEAD"), cancellable = true)
	private void stellar$trustCombatHub(LevelStorageSource.LevelStorageAccess levelAccess, boolean oldCustomized, Runnable proceedCallback,
		Runnable cancelCallback, CallbackInfo ci) {
		if (oldCustomized) return;
		if (Files.isRegularFile(levelAccess.getLevelPath(LevelResource.ROOT).resolve("combat_hub.txt"))) {
			ci.cancel();
			proceedCallback.run();
		}
	}
}
