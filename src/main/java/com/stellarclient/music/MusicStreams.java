package com.stellarclient.music;

import com.stellarclient.music.mp3.Mp3Decoder;
import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.sound.sampled.AudioFormat;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.JOrbisAudioStream;

/** Opens a music file as the stream of 16-bit samples the game's sound engine plays. */
public final class MusicStreams {
	/** A file ready to play. seconds is its length, or -1 when that isn't known. */
	public record Opened(AudioStream stream, float seconds) {
	}

	private MusicStreams() {
	}

	public static Opened open(Path file) throws IOException {
		String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
		if (name.endsWith(".wav")) {
			Wav wav = new Wav(file);
			return new Opened(wav, wav.seconds);
		}
		if (name.endsWith(".mp3")) {
			Mp3 mp3 = new Mp3(file);
			return new Opened(mp3, mp3.seconds);
		}
		InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16);
		try {
			JOrbisAudioStream ogg = new JOrbisAudioStream(in);
			return new Opened(ogg, oggSeconds(file, ogg.getFormat().getSampleRate()));
		} catch (IOException | RuntimeException e) {
			in.close();
			throw e instanceof IOException io ? io : new IOException(e);
		}
	}

	/** A stream with nothing in it, for a file that would not open: the track ends at once. */
	public static AudioStream silence() {
		return new AudioStream() {
			@Override
			public AudioFormat getFormat() {
				return new AudioFormat(44100, 16, 2, true, false);
			}

			@Override
			public ByteBuffer read(int expectedSize) {
				return null;
			}

			@Override
			public void close() {
			}
		};
	}

	/** Length of an Ogg file: the sample position written on its last page. */
	private static float oggSeconds(Path file, float rate) {
		try (RandomAccessFile f = new RandomAccessFile(file.toFile(), "r")) {
			long len = f.length();
			int n = (int) Math.min(len, 1 << 16);
			byte[] tail = new byte[n];
			f.seek(len - n);
			f.readFully(tail);
			for (int i = n - 14; i >= 0; i--) {
				if (tail[i] == 'O' && tail[i + 1] == 'g' && tail[i + 2] == 'g' && tail[i + 3] == 'S') {
					long granule = ByteBuffer.wrap(tail, i + 6, 8).order(ByteOrder.LITTLE_ENDIAN).getLong();
					return granule > 0 && rate > 0 ? granule / rate : -1;
				}
			}
		} catch (IOException | RuntimeException e) {
			// length unknown
		}
		return -1;
	}

	private static ByteBuffer buffer(int bytes) {
		return ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder());
	}

	/** RIFF/WAVE: whole-number PCM of 8, 16, 24 or 32 bits and 32-bit float; more than two channels keep the first two. */
	static final class Wav implements AudioStream {
		private final InputStream in;
		private final AudioFormat format;
		private final int channels;
		private final int outChannels;
		private final int bytesPerSample;
		private final boolean isFloat;
		private long remaining;
		final float seconds;

		Wav(Path file) throws IOException {
			InputStream s = new BufferedInputStream(Files.newInputStream(file), 1 << 16);
			try {
				if (int32(s) != 0x46464952) throw new IOException("Not a WAV file");
				int32(s);
				if (int32(s) != 0x45564157) throw new IOException("Not a WAV file");
				int tag = 0, ch = 0, rate = 0, bits = 0;
				long data = -1;
				while (data < 0) {
					int id = int32(s);
					long size = int32(s) & 0xFFFFFFFFL;
					if (id == 0x20746D66) { // "fmt "
						if (size < 16) throw new IOException("Bad WAV header");
						tag = int16(s);
						ch = int16(s);
						rate = int32(s);
						int32(s);
						int16(s);
						bits = int16(s);
						long left = size - 16;
						if (tag == 0xFFFE && left >= 24) {
							int16(s);
							int16(s);
							int32(s);
							tag = int16(s);
							left -= 10;
						}
						skip(s, left + (size & 1));
					} else if (id == 0x61746164) { // "data"
						data = size;
					} else {
						skip(s, size + (size & 1));
					}
				}
				if ((tag != 1 && tag != 3) || ch < 1 || rate < 1000 || (bits != 8 && bits != 16 && bits != 24 && bits != 32) || (tag == 3 && bits != 32)) {
					throw new IOException("Unsupported WAV encoding (format " + tag + ", " + bits + " bit)");
				}
				this.in = s;
				this.channels = ch;
				this.outChannels = Math.min(ch, 2);
				this.bytesPerSample = bits / 8;
				this.isFloat = tag == 3;
				this.remaining = data;
				this.format = new AudioFormat(rate, 16, outChannels, true, false);
				this.seconds = data / (float) (bytesPerSample * ch) / rate;
			} catch (IOException | RuntimeException e) {
				s.close();
				throw e;
			}
		}

		private static int int16(InputStream s) throws IOException {
			int a = s.read(), b = s.read();
			if (b < 0) throw new EOFException();
			return a | b << 8;
		}

		private static int int32(InputStream s) throws IOException {
			int lo = int16(s);
			return lo | int16(s) << 16;
		}

		private static void skip(InputStream s, long n) throws IOException {
			while (n > 0) {
				long k = s.skip(n);
				if (k <= 0) {
					if (s.read() < 0) throw new EOFException();
					k = 1;
				}
				n -= k;
			}
		}

		@Override
		public AudioFormat getFormat() {
			return format;
		}

		@Override
		public ByteBuffer read(int expectedSize) throws IOException {
			int frameIn = bytesPerSample * channels;
			long frames = Math.min(Math.max(1, expectedSize / (2 * outChannels)), remaining / frameIn);
			if (frames <= 0) return null;
			byte[] raw = in.readNBytes((int) (frames * frameIn));
			remaining -= raw.length;
			int got = raw.length / frameIn;
			if (got == 0) {
				remaining = 0;
				return null;
			}
			ByteBuffer out = buffer(got * 2 * outChannels);
			for (int f = 0; f < got; f++) {
				for (int c = 0; c < outChannels; c++) {
					int o = f * frameIn + c * bytesPerSample;
					int v;
					if (isFloat) {
						float x = Float.intBitsToFloat((raw[o] & 0xFF) | (raw[o + 1] & 0xFF) << 8 | (raw[o + 2] & 0xFF) << 16 | raw[o + 3] << 24);
						v = Math.round(Math.max(-1f, Math.min(1f, x)) * 32767f);
					} else if (bytesPerSample == 1) {
						v = ((raw[o] & 0xFF) - 128) << 8;
					} else {
						v = (raw[o + bytesPerSample - 2] & 0xFF) | raw[o + bytesPerSample - 1] << 8;
					}
					out.putShort((short) v);
				}
			}
			out.flip();
			return out;
		}

		@Override
		public void close() throws IOException {
			in.close();
		}
	}

	/** MP3 (MPEG Layer III) through {@link Mp3Decoder}. The file is read into memory; decoding happens as it plays. */
	static final class Mp3 implements AudioStream {
		private static final long MAX_BYTES = 512L << 20;
		private final byte[] data;
		private final int end;
		private int pos;
		private final Mp3Decoder decoder = new Mp3Decoder();
		private final Mp3Decoder.FrameInfo info = new Mp3Decoder.FrameInfo();
		private final short[] pcm = new short[Mp3Decoder.MAX_SAMPLES_PER_FRAME];
		private int pending;
		private final int channels;
		private final int rate;
		private final AudioFormat format;
		final float seconds;

		Mp3(Path file) throws IOException {
			if (Files.size(file) > MAX_BYTES) throw new IOException("MP3 file is too large");
			byte[] raw = Files.readAllBytes(file);
			this.end = raw.length;
			this.data = java.util.Arrays.copyOf(raw, raw.length + 16);
			// An ID3v2 tag in front (often with cover art) is skipped whole.
			if (end > 10 && data[0] == 'I' && data[1] == 'D' && data[2] == '3') {
				int size = (data[6] & 0x7F) << 21 | (data[7] & 0x7F) << 14 | (data[8] & 0x7F) << 7 | (data[9] & 0x7F);
				pos = Math.min(end, 10 + size + ((data[5] & 0x10) != 0 ? 10 : 0));
			}
			int start = pos;
			while (pending == 0) {
				int n = decoder.decodeFrame(data, pos, end - pos, pcm, info);
				if (info.frameBytes == 0) throw new IOException("No MP3 Layer III audio found");
				if (n == 0) start = pos + info.frameBytes;
				pos += info.frameBytes;
				pending = n * info.channels;
			}
			this.channels = info.channels;
			this.rate = info.hz;
			this.format = new AudioFormat(rate, 16, channels, true, false);
			this.seconds = length(start);
		}

		/** Adds up the samples of every frame by hopping from header to header (no decoding). */
		private float length(int from) {
			long samples = 0;
			int p = from;
			while (p + 4 <= end) {
				if (Mp3Decoder.hdrValid(data, p) && Mp3Decoder.hdrSampleRateHz(data, p) == rate) {
					int bytes = Mp3Decoder.hdrFrameBytes(data, p, 0) + Mp3Decoder.hdrPadding(data, p);
					if (bytes <= 4) return -1;
					samples += Mp3Decoder.hdrFrameSamples(data, p);
					p += bytes;
				} else {
					p++;
				}
			}
			return samples > 0 ? samples / (float) rate : -1;
		}

		@Override
		public AudioFormat getFormat() {
			return format;
		}

		@Override
		public ByteBuffer read(int expectedSize) {
			ByteBuffer out = buffer(expectedSize + Mp3Decoder.MAX_SAMPLES_PER_FRAME * 2);
			while (true) {
				for (int i = 0; i < pending; i++) out.putShort(pcm[i]);
				pending = 0;
				if (out.position() >= expectedSize || pos >= end) break;
				int n = decoder.decodeFrame(data, pos, end - pos, pcm, info);
				if (info.frameBytes == 0) {
					pos = end;
					break;
				}
				pos += info.frameBytes;
				// A stray frame in another format (a second stream glued on) is left out.
				if (n > 0 && info.channels == channels && info.hz == rate) pending = n * channels;
			}
			if (out.position() == 0) return null;
			out.flip();
			return out;
		}

		@Override
		public void close() {
		}
	}
}
