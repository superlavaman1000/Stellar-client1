package com.stellarclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/**
 * A colour, stored as ARGB. With Chroma on, {@link #get()} returns a slowly cycling rainbow (keeping the
 * stored alpha), so everything that draws with the setting animates without knowing about it; {@link #raw()}
 * is the colour the player picked.
 */
public class ColorSetting extends Setting<Integer> {
	/** Palette shown as swatches in the menu. */
	public static final int[] PALETTE = {
		0xFFFFFFFF, // Pure White
		0xFFA78BFA, // Lavender
		0xFF8B5CF6, // Cosmic Purple
		0xFF38BDF8, // Electric Blue
		0xFF22D3EE, // Stellar Cyan
		0xFF4ADE80, // Aurora Green
		0xFFFACC15, // Solar Gold
		0xFFFB923C, // Supernova Orange
		0xFFF87171, // Red
		0xFFF472B6, // Andromeda Pink
		0xFFA1A1AA, // Gray
	};

	/** Rainbow speed in turns per second (the same as the menu's colour swatch shows). */
	public static final float CHROMA_SPEED = 0.4f;

	private boolean chroma;

	public ColorSetting(String id, String name, int defaultValue) {
		super(id, name, defaultValue);
	}

	@Override
	public Integer get() {
		if (!chroma) return value;
		int rgb = com.stellarclient.ui.widgets.ColorPicker.chroma(CHROMA_SPEED, 0);
		return (value & 0xFF000000) | (rgb & 0xFFFFFF);
	}

	/** The colour as picked, ignoring Chroma. */
	public int raw() {
		return value;
	}

	public boolean chroma() {
		return chroma;
	}

	public void setChroma(boolean on) {
		boolean was = chroma;
		chroma = on;
		if (was != on) changed();
	}

	@Override
	public void reset() {
		chroma = false;
		super.reset();
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(String.format("#%08X", value) + (chroma ? " chroma" : ""));
	}

	@Override
	public void fromJson(JsonElement json) {
		if (!json.isJsonPrimitive()) return;
		try {
			String s = json.getAsString().trim();
			chroma = s.endsWith("chroma");
			if (chroma) s = s.substring(0, s.length() - "chroma".length()).trim();
			s = s.replace("#", "");
			long v = Long.parseLong(s, 16);
			set((int) (s.length() <= 6 ? 0xFF000000L | v : v));
		} catch (NumberFormatException ignored) {
			// keep the current color
		}
	}
}
