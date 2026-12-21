package com.stellarclient.music;

import com.stellarclient.StellarClient;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * One track of Custom Music: a streamed, non-positional sound on the Music channel whose audio is read from the
 * player's file instead of a resource pack (Fabric's {@code FabricSoundInstance#getAudioStream}). The sound event
 * {@code stellar:custom_music} in sounds.json only points at Fabric's empty placeholder and says "stream".
 * OGG files go through Minecraft's own Vorbis decoder, MP3 and WAV through {@link MusicStreams}.
 */
final class MusicSound extends AbstractTickableSoundInstance {
	static final SoundEvent EVENT = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(StellarClient.MOD_ID, "custom_music"));
	private static final ExecutorService OPENER = Executors.newSingleThreadExecutor(r -> {
		Thread t = new Thread(r, "Stellar music loader");
		t.setDaemon(true);
		return t;
	});

	final Path file;
	private final CustomMusicModule module;
	private volatile boolean opened;
	private volatile boolean failed;

	MusicSound(Path file, CustomMusicModule module) {
		super(EVENT, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
		this.file = file;
		this.module = module;
		this.looping = false;
		this.delay = 0;
		this.relative = true;
		this.attenuation = SoundInstance.Attenuation.NONE;
		this.volume = level();
	}

	private float level() {
		return Math.max(0f, Math.min(1f, module.volume.get().floatValue() / 100f));
	}

	boolean opened() {
		return opened;
	}

	boolean failed() {
		return failed;
	}

	@Override
	public void tick() {
		volume = level();
		if (!CustomMusic.replacing()) stop();
	}

	@Override
	public boolean canStartSilent() {
		return true;
	}

	@Override
	public CompletableFuture<AudioStream> getAudioStream(SoundBufferLibrary loader, Identifier id, boolean repeatInstantly) {
		return CompletableFuture.supplyAsync(() -> {
			try {
				AudioStream stream = MusicStreams.open(file).stream();
				opened = true;
				CustomMusic.started(this);
				return stream;
			} catch (Exception | LinkageError e) {
				failed = true;
				StellarClient.LOGGER.warn("Custom Music: couldn't read {}: {}", file.getFileName(), e.toString());
				return new Silence();
			}
		}, OPENER);
	}

	/** Nothing to play (a file that couldn't be read): the channel ends straight away. */
	static final class Silence implements AudioStream {
		private static final AudioFormat FORMAT = new AudioFormat(44100f, 16, 1, true, false);

		@Override
		public AudioFormat getFormat() {
			return FORMAT;
		}

		@Override
		public ByteBuffer read(int size) {
			return null;
		}

		@Override
		public void close() {
		}
	}
}
