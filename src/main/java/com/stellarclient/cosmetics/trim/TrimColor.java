package com.stellarclient.cosmetics.trim;

/** The colours a cosmetic armor trim can be worn in. Each is a ramp of eight shades, dark to light. */
public enum TrimColor {
	GOLD("Gold", 0xFFF2C53D),
	SILVER("Silver", 0xFFD5DCE4),
	COPPER("Copper", 0xFFD9794A),
	RUBY("Ruby", 0xFFE0364A),
	EMBER("Ember", 0xFFFF8A2B),
	EMERALD("Emerald", 0xFF2ED47A),
	AQUA("Aqua", 0xFF35D6E8),
	SAPPHIRE("Sapphire", 0xFF3F78F0),
	AMETHYST("Amethyst", 0xFFA56BF5),
	ROSE("Rose", 0xFFF472B6),
	ONYX("Onyx", 0xFF4A4A5C),
	PEARL("Pearl", 0xFFF7F3EA);

	public final String displayName;
	public final int color;
	private final int[] shades = new int[8];

	TrimColor(String displayName, int color) {
		this.displayName = displayName;
		this.color = color;
		int r = (color >> 16) & 255, g = (color >> 8) & 255, b = color & 255;
		for (int i = 0; i < 8; i++) {
			// shadows lean cool and deep, highlights go towards white
			float t = i / 7f;
			float k = 0.34f + 0.66f * Math.min(1, t / 0.72f);
			float w = Math.max(0, (t - 0.72f) / 0.28f) * 0.62f;
			int rr = Math.round(r * k * (0.9f + 0.1f * t)), gg = Math.round(g * k * (0.92f + 0.08f * t)), bb = Math.round(Math.min(255, b * k * (1.12f - 0.12f * t)));
			rr += Math.round((255 - rr) * w);
			gg += Math.round((255 - gg) * w);
			bb += Math.round((255 - bb) * w);
			shades[i] = 0xFF000000 | rr << 16 | gg << 8 | bb;
		}
	}

	/** Shade 0 (darkest) to 7 (lightest). */
	public int shade(int i) {
		return shades[Math.max(0, Math.min(7, i))];
	}

	public static TrimColor byName(String name) {
		if (name != null) for (TrimColor c : values()) if (c.name().equalsIgnoreCase(name)) return c;
		return null;
	}
}
