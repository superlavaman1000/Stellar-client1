package com.stellarclient.cosmetics;

/** Every Stellar cosmetic. One per slot can be worn at a time. */
public enum Cosmetic {
	STELLAR_CAPE("Stellar Cape", Slot.CAPE, Rarity.COMMON, "The Stellar gradient, purple into blue."),
	ASTRAL_CAPE("Astral Cape", Slot.CAPE, Rarity.CELESTIAL, "An animated galaxy with twinkling stars."),
	SUPERNOVA_CAPE("Supernova Cape", Slot.CAPE, Rarity.LEGENDARY, "A burning red and orange star burst."),
	ECLIPSE_HALO("Eclipse Halo", Slot.HEAD, Rarity.EPIC, "A black halo with glowing edges."),
	SOLAR_CROWN("Solar Crown", Slot.HEAD, Rarity.LEGENDARY, "An animated golden crown."),
	FOUNDERS_CROWN("Founder's Crown", Slot.HEAD, Rarity.EXCLUSIVE, "For the people who built Stellar."),
	LUNAR_ECLIPSE("Lunar Eclipse", Slot.HEAD, Rarity.RARE, "A dark crescent moon floating above you."),
	NEBULA_WINGS("Nebula Wings", Slot.BACK, Rarity.CELESTIAL, "Purple and blue galaxy wings that flap as you move."),
	EVENT_HORIZON("Event Horizon", Slot.BACK, Rarity.CELESTIAL, "A rotating black hole behind you."),
	ORBIT("Orbit", Slot.AROUND, Rarity.LEGENDARY, "Small planets circling you."),
	COMET_TRAIL("Comet Trail", Slot.PARTICLES, Rarity.RARE, "Shooting-star sparks as you move."),
	STARFALL("Starfall", Slot.PARTICLES, Rarity.EPIC, "Stars gently falling around you.");

	/** Where a cosmetic is worn; one cosmetic per slot. */
	public enum Slot {
		CAPE("Capes"),
		HEAD("Head"),
		BACK("Back"),
		AROUND("Around you"),
		PARTICLES("Particles");

		public final String displayName;

		Slot(String displayName) {
			this.displayName = displayName;
		}
	}

	public final String displayName;
	public final Slot slot;
	public final Rarity rarity;
	public final String description;

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description) {
		this.displayName = displayName;
		this.slot = slot;
		this.rarity = rarity;
		this.description = description;
	}
}
