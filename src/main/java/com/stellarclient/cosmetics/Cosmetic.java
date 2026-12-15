package com.stellarclient.cosmetics;

/** Every Stellar cosmetic. One per slot can be worn at a time. */
public enum Cosmetic {
	STELLAR_CAPE("Stellar Cape", Slot.CAPE, Rarity.COMMON, "The Stellar gradient, purple into blue."),
	ASTRAL_CAPE("Astral Cape", Slot.CAPE, Rarity.CELESTIAL, "An animated galaxy with twinkling stars."),
	SUPERNOVA_CAPE("Supernova Cape", Slot.CAPE, Rarity.LEGENDARY, "A burning red and orange star burst."),
	// Picture capes: art in assets/stellar/textures/cosmetics/capes (made with tools/capes/CapeFace.java).
	CAPYBARA("Capybara", Slot.CAPE, Rarity.RARE, "A capybara soaking in a hot spring, orange on its head.", "capybara"),
	LANTERN_LANE("Lantern Lane", Slot.CAPE, Rarity.EPIC, "A glowing paper lantern over a rainy old street.", "lantern_lane"),
	KOI("Koi", Slot.CAPE, Rarity.EPIC, "A red and white koi gliding through dark water.", "koi"),
	ABYSS("Abyss", Slot.CAPE, Rarity.CELESTIAL, "A glowing blue jellyfish in the deep.", "abyss"),
	FUJI("Fuji", Slot.CAPE, Rarity.LEGENDARY, "Mount Fuji at dusk over a quiet street.", "fuji"),
	NIGHT_SHIFT("Night Shift", Slot.CAPE, Rarity.EPIC, "A neon vending machine on a wet night street.", "night_shift"),
	LAVENDER_HAZE("Lavender Haze", Slot.CAPE, Rarity.RARE, "Purple mountains in the mist under a crescent moon.", "lavender_haze"),
	RONIN("Ronin", Slot.CAPE, Rarity.LEGENDARY, "A lone wanderer in the fog.", "ronin"),
	NEVERMORE("Nevermore", Slot.CAPE, Rarity.EPIC, "A raven against the full moon.", "nevermore"),
	SOLITUDE("Solitude", Slot.CAPE, Rarity.UNCOMMON, "A bare tree mirrored in still water.", "solitude"),
	GHOST("Ghost", Slot.CAPE, Rarity.CELESTIAL, "A pale jellyfish drifting through the dark.", "ghost"),
	SUMI("Sumi", Slot.CAPE, Rarity.LEGENDARY, "An ink-wash painting of mountains and a pagoda.", "sumi"),
	WINDOW_SEAT("Window Seat", Slot.CAPE, Rarity.RARE, "Sunset above the clouds from a plane window.", "window_seat"),
	POLAR_SKY("Polar Sky", Slot.CAPE, Rarity.CELESTIAL, "Green northern lights over a frozen lake.", "polar_sky"),
	RED_TIDE("Red Tide", Slot.CAPE, Rarity.LEGENDARY, "A blood moon rising over a dark sea.", "red_tide"),
	WEST_COAST("West Coast", Slot.CAPE, Rarity.UNCOMMON, "Palm trees against a burning sunset.", "west_coast"),
	ALPENGLOW("Alpenglow", Slot.CAPE, Rarity.RARE, "A snowy peak lit gold at dawn.", "alpenglow"),
	EMBER_MOON("Ember Moon", Slot.CAPE, Rarity.EPIC, "Pixel-art clouds glowing under an orange moon.", "ember_moon"),
	HOLIDAY_KITTEN("Holiday Kitten", Slot.CAPE, Rarity.LEGENDARY, "A pixel-art kitten climbing the Christmas tree.", "holiday_kitten"),
	TORII("Torii", Slot.CAPE, Rarity.RARE, "A pixel-art torii gate standing in misty water.", "torii"),
	GOLDEN_HOUR("Golden Hour", Slot.CAPE, Rarity.UNCOMMON, "Pixel-art sunlight sparkling on the sea.", "golden_hour"),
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
	/** For picture capes, the art's file name (without .png); null for capes painted in code. */
	public final String art;

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description) {
		this(displayName, slot, rarity, description, null);
	}

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description, String art) {
		this.displayName = displayName;
		this.slot = slot;
		this.rarity = rarity;
		this.description = description;
		this.art = art;
	}

	/** The cape art as a texture of its own (160 x 256), for previews; null for capes painted in code. */
	public net.minecraft.resources.Identifier artTexture() {
		return art == null ? null : net.minecraft.resources.Identifier.fromNamespaceAndPath("stellar", "textures/cosmetics/capes/" + art + ".png");
	}
}
