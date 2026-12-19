package com.stellarclient.compat;

//? if =1.21.2 {
/*// Video options newer versions have and 1.21.2 doesn't. Reading gives the default; setting is ignored.
public final class MissingOptions {
	public static final class Option<T> {
		private final T value;

		Option(T value) {
			this.value = value;
		}

		public T get() {
			return value;
		}

		public void set(T ignored) {
		}
	}

	// Chunk fade-in time (seconds): 1.21.2 chunks appear at once.
	private static final Option<Double> CHUNK_FADE = new Option<>(0.0);

	private MissingOptions() {
	}

	public static Option<Double> chunkSectionFadeInTime() {
		return CHUNK_FADE;
	}
}
*///?}
