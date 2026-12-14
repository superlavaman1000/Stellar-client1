package com.stellarclient.cosmetics;

/** Cosmetic rarities and their colors from the concept. Exclusive cycles through a gradient. */
public enum Rarity {
	COMMON("Common", 0xFFA1A1AA),
	UNCOMMON("Uncommon", 0xFF4ADE80),
	RARE("Rare", 0xFF38BDF8),
	EPIC("Epic", 0xFFA78BFA),
	LEGENDARY("Legendary", 0xFFFACC15),
	CELESTIAL("Celestial", 0xFF22D3EE),
	EXCLUSIVE("Exclusive", 0xFFF472B6);

	public final String displayName;
	private final int color;

	Rarity(String displayName, int color) {
		this.displayName = displayName;
		this.color = color;
	}

	public int color() {
		if (this != EXCLUSIVE) return color;
		// Animated gradient: pink -> purple -> cyan -> pink.
		float t = (System.currentTimeMillis() % 3000) / 3000f;
		int[] stops = {0xFFF472B6, 0xFF8B5CF6, 0xFF22D3EE, 0xFFF472B6};
		float p = t * 3;
		int i = Math.min(2, (int) p);
		return com.stellarclient.hud.Theme.mix(stops[i], stops[i + 1], p - i);
	}
}
