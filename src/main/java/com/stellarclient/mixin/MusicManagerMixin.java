package com.stellarclient.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundSource;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Custom Music: while the player's own music covers the current place (menu or in game), Minecraft's
 * background music stays quiet. Jukeboxes and note blocks are not touched.
 */
@Mixin(MusicManager.class)
public abstract class MusicManagerMixin {
	@Shadow
	private SoundInstance currentMusic;
	@Shadow
	private float currentGain;
	@Shadow
	@Final
	private Minecraft minecraft;

	@Shadow
	public abstract void stopPlaying();

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void stellar$customMusic(CallbackInfo ci) {
		if (!com.stellarclient.music.CustomMusic.suppressesVanilla()) return;
		if (currentMusic != null) stopPlaying();
		// Minecraft fades the whole Music category for some places; the player's own tracks play at full level.
		if (currentGain != 1.0f) {
			currentGain = 1.0f;
			minecraft.getSoundManager().updateCategoryVolume(SoundSource.MUSIC, 1.0f);
		}
		ci.cancel();
	}

	@Inject(method = "startPlaying", at = @At("HEAD"), cancellable = true)
	private void stellar$noVanillaTrack(Music music, CallbackInfo ci) {
		if (com.stellarclient.music.CustomMusic.suppressesVanilla()) ci.cancel();
	}
}
