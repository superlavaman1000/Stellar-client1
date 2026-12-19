package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*// Video options 1.21 doesn't have, as stand-ins that keep their value but change nothing.
public final class Options121 {
	public static final class Value<T> {
		private T value;

		Value(T value) {
			this.value = value;
		}

		public T get() {
			return value;
		}

		public void set(T value) {
			this.value = value;
		}
	}

	// Chunk fade-in time (26.x): 1.21 has no fade, so 0.
	public static final Value<Double> CHUNK_FADE = new Value<>(0.0);

	private Options121() {
	}
}
*///?}
