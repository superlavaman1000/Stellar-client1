package com.stellarclient.hud;

import java.util.Locale;
import java.util.function.Function;
import net.minecraft.client.Minecraft;

/** Strings for the HUD that are only built again when they have to be. */
public final class Remembered {
	private Remembered() {
	}

	/**
	 * The same function, asked at most once every ms milliseconds (and at once in another world, or after the
	 * fonts, language or resource packs changed). For readouts that are slow to work out or change too fast to read.
	 */
	public static Function<Minecraft, String> every(int ms, Function<Minecraft, String> f) {
		return new Function<>() {
			private String text;
			private Object level;
			private int fonts = -1;
			private long at;

			@Override
			public String apply(Minecraft mc) {
				long now = System.nanoTime();
				if (level != mc.level || fonts != HudText.generation() || now - at >= ms * 1_000_000L) {
					text = f.apply(mc);
					level = mc.level;
					fonts = HudText.generation();
					at = now;
				}
				return text;
			}
		};
	}

	/** A number written with a fixed number of decimals (0 to 3); only formatted again when it changed. */
	public static final class Decimal {
		private final int decimals;
		private final String after;
		private double shown = Double.NaN;
		private String text;

		public Decimal(int decimals) {
			this(decimals, "");
		}

		/** after follows the number, e.g. "s". */
		public Decimal(int decimals, String after) {
			this.decimals = decimals;
			this.after = after;
		}

		public String of(double value) {
			if (text == null || value != shown) {
				shown = value;
				text = String.format(Locale.ROOT, "%." + decimals + "f", value) + after;
			}
			return text;
		}
	}
}
