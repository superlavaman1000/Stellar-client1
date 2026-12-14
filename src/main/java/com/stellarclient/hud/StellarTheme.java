package com.stellarclient.hud;

/** The selectable Stellar themes from the concept: primary, secondary, a readable accent and a guide color. */
public enum StellarTheme {
	NEBULA("Nebula", 0xFF8B5CF6, 0xFF22D3EE, 0xFFA78BFA, 0xFF22D3EE),
	SUPERNOVA("Supernova", 0xFFEF4444, 0xFFFB923C, 0xFFFCA5A5, 0xFFFB923C),
	ECLIPSE("Eclipse", 0xFF52525B, 0xFFFFFFFF, 0xFFE4E4E7, 0xFFFFFFFF),
	AURORA("Aurora", 0xFF10B981, 0xFF38BDF8, 0xFF6EE7B7, 0xFF38BDF8),
	SOLAR("Solar", 0xFFD97706, 0xFFFACC15, 0xFFFDE68A, 0xFFFACC15),
	ANDROMEDA("Andromeda", 0xFFDB2777, 0xFF8B5CF6, 0xFFF9A8D4, 0xFFC084FC),
	GLACIER("Glacier", 0xFF0EA5E9, 0xFFE0F2FE, 0xFFBAE6FD, 0xFFE0F2FE),
	VOID("Void", 0xFF4C1D95, 0xFF1E1B4B, 0xFF8B5CF6, 0xFF7C3AED);

	public final String displayName;
	public final int primary;
	public final int secondary;
	public final int accent;
	public final int guide;

	StellarTheme(String displayName, int primary, int secondary, int accent, int guide) {
		this.displayName = displayName;
		this.primary = primary;
		this.secondary = secondary;
		this.accent = accent;
		this.guide = guide;
	}

	public static String[] names() {
		StellarTheme[] values = values();
		String[] names = new String[values.length];
		for (int i = 0; i < values.length; i++) names[i] = values[i].displayName;
		return names;
	}

	public static StellarTheme byName(String name) {
		for (StellarTheme t : values()) {
			if (t.displayName.equals(name)) return t;
		}
		return NEBULA;
	}
}
