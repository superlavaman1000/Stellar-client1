package com.stellarclient.music;

import com.stellarclient.sound.StellarAudio;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Util;

/**
 * One of the player's tracks, playing. It goes through the game's sound engine as Music, so the Music volume
 * slider (and Master) apply; its own level is the Custom Music volume x Stellar volume x the crossfade.
 */
public final class MusicInstance extends AbstractSoundInstance {
	public final Track track;
	/** 0..1, moved by {@link CustomMusic} while fading in or out. */
	float fade = 1f;
	/** Length in seconds once the file is open; -1 when unknown. */
	volatile float seconds = -1;
	/** The file would not open or decode. */
	volatile boolean failed;
	volatile boolean opened;

	MusicInstance(Track track) {
		super(CustomMusic.EVENT, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
		this.track = track;
		this.relative = true;
		this.attenuation = Attenuation.NONE;
		this.looping = false;
	}

	@Override
	public float getVolume() {
		return fade * StellarAudio.gain(StellarAudio.Kind.MUSIC);
	}

	@Override
	public float getPitch() {
		return 1f;
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary library, Identifier id, boolean repeatInstantly) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				MusicStreams.Opened o = MusicStreams.open(track.file());
				seconds = o.seconds();
				opened = true;
				return o.stream();
			} catch (Exception | OutOfMemoryError e) {
				com.stellarclient.StellarClient.LOGGER.warn("Custom Music could not play {}: {}", track.file().getFileName(), e.toString());
				failed = true;
				opened = true;
				return MusicStreams.silence();
			}
		}, Util.nonCriticalIoPool());
	}
}
