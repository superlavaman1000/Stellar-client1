package dev.stellarclient.module;

public enum Category {
	PVP("PvP"),
	HUD("HUD"),
	BUILDER("Builder"),
	SURVIVAL("Survival"),
	PERFORMANCE("Performance");

	public final String label;

	Category(String label) {
		this.label = label;
	}
}
