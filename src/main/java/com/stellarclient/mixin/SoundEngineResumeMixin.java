package com.stellarclient.mixin;

import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Custom Music: closing a screen resumes every sound; a track the player paused is paused again at once. */
@Mixin(SoundEngine.class)
public class SoundEngineResumeMixin {
	@Inject(method = "resume", at = @At("TAIL"))
	private void stellar$keepMusicPaused(CallbackInfo ci) {
		com.stellarclient.music.CustomMusic.afterResume();
	}
}
