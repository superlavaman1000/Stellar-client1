package com.stellarclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** A color picked from the Stellar palette, stored as ARGB. */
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

	public ColorSetting(String id, String name, int defaultValue) {
		super(id, name, defaultValue);
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(String.format("#%08X", get()));
	}

	@Override
	public void fromJson(JsonElement json) {
		if (!json.isJsonPrimitive()) return;
		try {
			String s = json.getAsString().replace("#", "");
			long v = Long.parseLong(s, 16);
			set((int) (s.length() <= 6 ? 0xFF000000L | v : v));
		} catch (NumberFormatException ignored) {
			// keep the current color
		}
	}
}
