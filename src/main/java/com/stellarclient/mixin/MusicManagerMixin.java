package com.stellarclient.mixin;

import net.minecraft.client.sounds.MusicManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom Music: while the player's own music plays here (menus or in game), Minecraft doesn't start a track of
 * its own. Everything else about vanilla music (jukeboxes, note blocks, the music when Custom Music is off) is
 * left alone. startPlaying takes a Music or a MusicInfo depending on the version, so the handler takes no arguments.
 */
@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
	@Inject(method = "startPlaying", at = @At("HEAD"), cancellable = true)
	private void stellar$customMusic(CallbackInfo ci) {
		if (com.stellarclient.music.CustomMusic.replacing()) ci.cancel();
	}
}
