package com.stellarclient.module;

/** Menu categories. A category only shows in the menu once it has modules. */
public enum Category {
	HUD("HUD"),
	PVP("PvP"),
	PRACTICE("Practice"),
	PERFORMANCE("Optimizations"), // the enum name stays: it is how the code knows it; players see "Optimizations"
	VISUALS("Visuals"),
	MOVEMENT("Movement"),
	INVENTORY("Inventory"),
	CHAT("Chat"),
	WORLD("World"),
	MULTIPLAYER("Multiplayer"),
	COSMETICS("Cosmetics"),
	ACCESSIBILITY("Accessibility"),
	RECORDING("Recording"),
	STATISTICS("Statistics"),
	PROFILES("Profiles"),
	SETTINGS("Settings");

	private final String displayName;

	Category(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
