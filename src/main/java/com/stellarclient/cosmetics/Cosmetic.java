package com.stellarclient.cosmetics;

import com.stellarclient.cosmetics.models.Back;
import com.stellarclient.cosmetics.models.BackGear;
import com.stellarclient.cosmetics.models.Face;
import com.stellarclient.cosmetics.models.Hats;
import com.stellarclient.cosmetics.models.Headwear;
import com.stellarclient.cosmetics.models.Neck;
import com.stellarclient.cosmetics.models.Pets;
import com.stellarclient.cosmetics.models.ShoulderPets;
import com.stellarclient.cosmetics.models.Tails;
import com.stellarclient.cosmetics.voxel.Model;
import java.util.function.Supplier;

/** Every Stellar cosmetic. One per slot can be worn at a time. */
public enum Cosmetic {
	// ---- Capes: art in assets/stellar/textures/cosmetics/capes (CapeFace.java for photos, CapeScenes.java for painted scenes) ----
	SILENT_NIGHT("Silent Night", Slot.CAPE, Rarity.LEGENDARY, "A snowy village asleep under a starry Christmas sky.", "silent_night", true),
	WINTER_AURORA("Winter Aurora", Slot.CAPE, Rarity.CELESTIAL, "Northern lights over snowy pines.", "winter_aurora", true),
	GIFT_WRAP("Gift Wrap", Slot.CAPE, Rarity.RARE, "Red wrapping paper, a gold ribbon and a big bow.", "gift_wrap", true),
	SYNTHWAVE("Synthwave", Slot.CAPE, Rarity.EPIC, "A striped retro sun setting over a neon grid.", "synthwave", false),
	NEBULA("Nebula", Slot.CAPE, Rarity.CELESTIAL, "Glowing clouds of gas where new stars are born.", "nebula", false),
	SATURN("Saturn", Slot.CAPE, Rarity.LEGENDARY, "A ringed planet rising over a sea of stars.", "saturn", false),
	SAKURA("Sakura", Slot.CAPE, Rarity.EPIC, "Cherry blossom branches under a pale spring moon.", "sakura", false),
	CAPYBARA("Capybara", Slot.CAPE, Rarity.RARE, "A capybara soaking in a hot spring, orange on its head.", "capybara", false),
	LANTERN_LANE("Lantern Lane", Slot.CAPE, Rarity.EPIC, "A glowing paper lantern over a rainy old street.", "lantern_lane", false),
	KOI("Koi", Slot.CAPE, Rarity.EPIC, "A red and white koi gliding through dark water.", "koi", false),
	ABYSS("Abyss", Slot.CAPE, Rarity.CELESTIAL, "A glowing blue jellyfish in the deep.", "abyss", false),
	FUJI("Fuji", Slot.CAPE, Rarity.LEGENDARY, "Mount Fuji at dusk over a quiet street.", "fuji", false),
	NIGHT_SHIFT("Night Shift", Slot.CAPE, Rarity.EPIC, "A neon vending machine on a wet night street.", "night_shift", false),
	LAVENDER_HAZE("Lavender Haze", Slot.CAPE, Rarity.RARE, "Purple mountains in the mist under a crescent moon.", "lavender_haze", false),
	RONIN("Ronin", Slot.CAPE, Rarity.LEGENDARY, "A lone wanderer in the fog.", "ronin", false),
	NEVERMORE("Nevermore", Slot.CAPE, Rarity.EPIC, "A raven against the full moon.", "nevermore", false),
	SOLITUDE("Solitude", Slot.CAPE, Rarity.UNCOMMON, "A bare tree mirrored in still water.", "solitude", false),
	GHOST("Ghost", Slot.CAPE, Rarity.CELESTIAL, "A pale jellyfish drifting through the dark.", "ghost", false),
	SUMI("Sumi", Slot.CAPE, Rarity.LEGENDARY, "An ink-wash painting of mountains and a pagoda.", "sumi", false),
	WINDOW_SEAT("Window Seat", Slot.CAPE, Rarity.RARE, "Sunset above the clouds from a plane window.", "window_seat", false),
	POLAR_SKY("Polar Sky", Slot.CAPE, Rarity.CELESTIAL, "Green northern lights over a frozen lake.", "polar_sky", false),
	RED_TIDE("Red Tide", Slot.CAPE, Rarity.LEGENDARY, "A blood moon rising over a dark sea.", "red_tide", false),
	WEST_COAST("West Coast", Slot.CAPE, Rarity.UNCOMMON, "Palm trees against a burning sunset.", "west_coast", false),
	ALPENGLOW("Alpenglow", Slot.CAPE, Rarity.RARE, "A snowy peak lit gold at dawn.", "alpenglow", false),
	EMBER_MOON("Ember Moon", Slot.CAPE, Rarity.EPIC, "Pixel-art clouds glowing under an orange moon.", "ember_moon", false),
	HOLIDAY_KITTEN("Holiday Kitten", Slot.CAPE, Rarity.LEGENDARY, "A pixel-art kitten climbing the Christmas tree.", "holiday_kitten", true),
	TORII("Torii", Slot.CAPE, Rarity.RARE, "A pixel-art torii gate standing in misty water.", "torii", false),
	GOLDEN_HOUR("Golden Hour", Slot.CAPE, Rarity.UNCOMMON, "Pixel-art sunlight sparkling on the sea.", "golden_hour", false),

	// ---- Hats ----
	SANTA_HAT("Santa Hat", Slot.HAT, Rarity.EPIC, "A floppy red hat with a fluffy white pompom.", Hats::santaHat, true),
	REINDEER_ANTLERS("Reindeer Antlers", Slot.HAT, Rarity.RARE, "Velvet antlers with a sprig of holly.", Hats::reindeerAntlers, true),
	FROST_CROWN("Frost Crown", Slot.HAT, Rarity.CELESTIAL, "A crown of glowing ice crystals.", Hats::frostCrown, true),
	ROYAL_CROWN("Royal Crown", Slot.HAT, Rarity.LEGENDARY, "Gold, velvet, pearls and precious gems.", Hats::royalCrown, false),
	SERAPH_HALO("Seraph Halo", Slot.HAT, Rarity.EPIC, "A softly glowing halo that floats and turns.", Hats::seraphHalo, false),
	WIZARD_HAT("Wizard Hat", Slot.HAT, Rarity.EPIC, "A tall crooked hat dotted with glowing stars.", Hats::wizardHat, false),
	TOP_HAT("Top Hat", Slot.HAT, Rarity.RARE, "A tall black top hat with a crimson band.", Hats::topHat, false),
	CAT_EARS("Cat Ears", Slot.HAT, Rarity.UNCOMMON, "A headband with cat ears that twitch now and then.", Hats::catEars, false),
	VIKING_HELM("Viking Helm", Slot.HAT, Rarity.LEGENDARY, "An iron helm with bronze trim and curved horns.", Hats::vikingHelm, false),
	STELLAR_HEADSET("Stellar Headset", Slot.HAT, Rarity.RARE, "A gaming headset with a glowing Stellar ring.", Hats::stellarHeadset, false),
	LIZARD("Lizard", Slot.HAT, Rarity.EPIC, "A little lizard lounging on your head, tail curled down the back.", Hats::lizard, false),
	PIRATE_TRICORN("Captain's Tricorn", Slot.HAT, Rarity.LEGENDARY, "Black felt edged in gold braid, a skull on the front and a red plume.", Headwear::pirateTricorn, false),
	COWBOY_HAT("Cowboy Hat", Slot.HAT, Rarity.RARE, "Creased tan suede with a curled brim and a band of silver conchos.", Headwear::cowboyHat, false),
	CHEF_HAT("Chef's Toque", Slot.HAT, Rarity.UNCOMMON, "A tall pleated white toque with a gold star pin.", Headwear::chefHat, false),
	TRAFFIC_CONE("Traffic Cone", Slot.HAT, Rarity.UNCOMMON, "A scuffed road cone worn a little askew, reflective bands and all.", Headwear::trafficCone, false),
	PROPELLER_CAP("Propeller Cap", Slot.HAT, Rarity.RARE, "A panelled beanie with a propeller that spins faster as you run.", Headwear::propellerCap, false),
	MUSHROOM_CAP("Mushroom Cap", Slot.HAT, Rarity.EPIC, "A red toadstool cap with white warts, gills and two sprouting babies.", Headwear::mushroomCap, false),
	ASTRONAUT_HELMET("Astronaut Helmet", Slot.HAT, Rarity.LEGENDARY, "A white space helmet with a tinted visor, lamps and a blinking antenna.", Headwear::astronautHelmet, false),
	FLOWER_CROWN("Flower Crown", Slot.HAT, Rarity.RARE, "Wild blossoms and leaves woven on a twisted vine.", Headwear::flowerCrown, false),

	// ---- Face ----
	SUNGLASSES("Aviators", Slot.FACE, Rarity.RARE, "Gold-rimmed aviators with smoked glass lenses.", Face::sunglasses, false),
	MONOCLE("Monocle", Slot.FACE, Rarity.UNCOMMON, "A gold monocle on a fine chain that swings as you walk.", Face::monocle, false),
	ONI_MASK("Oni Mask", Slot.FACE, Rarity.LEGENDARY, "Red lacquer, ivory horns and tusks, and eyes that glow.", Face::oniMask, false),
	PLAGUE_MASK("Plague Mask", Slot.FACE, Rarity.EPIC, "Stitched leather with a long beak and red glass goggles.", Face::plagueMask, false),
	EYE_PATCH("Eye Patch", Slot.FACE, Rarity.UNCOMMON, "A stitched black leather patch on a knotted cord.", Face::eyePatch, false),
	GAS_MASK("Gas Mask", Slot.FACE, Rarity.EPIC, "Black rubber, green lenses and twin filter canisters.", Face::gasMask, false),
	STELLAR_VISOR("Stellar Visor", Slot.FACE, Rarity.CELESTIAL, "A glowing visor in the Stellar colours with a sweeping scan line.", Face::stellarVisor, false),

	// ---- Neck: scarf ends fly out behind like the cloth capes ----
	WINTER_SCARF("Candy Stripe Scarf", Slot.NECK, Rarity.EPIC, "A chunky striped scarf with snowflake ends and fat pompoms.", Neck::winterScarf, true),
	WANDERER_SCARF("Wanderer's Scarf", Slot.NECK, Rarity.RARE, "A long red knitted scarf whose ends stream out behind you.", Neck::wandererScarf, false),
	BANDANA("Bandana", Slot.NECK, Rarity.UNCOMMON, "A red paisley bandana knotted at the nape.", Neck::bandana, false),
	STELLAR_SCARF("Stellar Scarf", Slot.NECK, Rarity.LEGENDARY, "Purple and cyan stripes with glowing stars down a long trailing end.", Neck::stellarScarf, false),

	// ---- Back ----
	FROST_WINGS("Frost Wings", Slot.BACK, Rarity.CELESTIAL, "Wings of clear ice that beat slowly.", Back::frostWings, true),
	GIFT_PACK("Gift Pack", Slot.BACK, Rarity.RARE, "A wrapped present worn as a backpack, bow on top.", Back::giftPack, true),
	CANDY_CANES("Candy Canes", Slot.BACK, Rarity.UNCOMMON, "Two striped candy canes crossed on your back.", Back::candyCanes, true),
	ANGEL_WINGS("Angel Wings", Slot.BACK, Rarity.LEGENDARY, "Soft white feathered wings.", Back::angelWings, false),
	PHOENIX_WINGS("Phoenix Wings", Slot.BACK, Rarity.CELESTIAL, "Feathers of fire with glowing tips.", Back::phoenixWings, false),
	DEMON_WINGS("Demon Wings", Slot.BACK, Rarity.EPIC, "Leathery crimson wings with a wicked claw.", Back::demonWings, false),
	DRAGON_WINGS("Dragon Wings", Slot.BACK, Rarity.LEGENDARY, "Emerald dragon wings with bone spikes.", Back::dragonWings, false),
	BUTTERFLY_WINGS("Butterfly Wings", Slot.BACK, Rarity.RARE, "Monarch wings that flutter as you go.", Back::butterflyWings, false),
	JETPACK("Jetpack", Slot.BACK, Rarity.EPIC, "Twin steel tanks with flickering flames.", Back::jetpack, false),
	KATANA("Katana", Slot.BACK, Rarity.RARE, "A sheathed blade slung across your back.", Back::katana, false),
	EXPLORER_PACK("Explorer's Pack", Slot.BACK, Rarity.RARE, "A leather pack with a bedroll, a rolled map, rope and a swinging tin cup.", BackGear::explorerPack, false),
	QUIVER("Hunter's Quiver", Slot.BACK, Rarity.RARE, "A tooled leather quiver full of bright-fletched arrows.", BackGear::quiver, false),
	GREATSWORD("Runed Greatsword", Slot.BACK, Rarity.LEGENDARY, "A broad blade with glowing runes and a jewelled pommel.", BackGear::greatsword, false),
	GUITAR("Acoustic Guitar", Slot.BACK, Rarity.EPIC, "A sunburst guitar slung on a woven strap.", BackGear::guitar, false),
	FAIRY_LANTERN("Fairy Lantern", Slot.BACK, Rarity.CELESTIAL, "A vine-wound staff with a swinging lantern and a fairy light inside.", BackGear::fairyLantern, false),

	// ---- Tails: they sway, wag as you walk and stream out when you run ----
	FOX_TAIL("Fox Tail", Slot.TAIL, Rarity.EPIC, "A big russet brush with a white tip.", Tails::foxTail, false),
	CAT_TAIL("Cat Tail", Slot.TAIL, Rarity.RARE, "A striped tabby tail that curls and flicks.", Tails::catTail, false),
	DRAGON_TAIL("Dragon Tail", Slot.TAIL, Rarity.LEGENDARY, "Emerald scales, bone spines and a spade tip.", Tails::dragonTail, false),
	DEVIL_TAIL("Devil Tail", Slot.TAIL, Rarity.RARE, "A whipping crimson tail with a glowing barb.", Tails::devilTail, false),

	// ---- Pets ----
	SNOWMAN("Snowman", Slot.PET, Rarity.EPIC, "A little snowman with a scarf and top hat.", Pets::snowman, true),
	GINGERBREAD("Gingerbread", Slot.PET, Rarity.RARE, "A freshly baked gingerbread friend.", Pets::gingerbread, true),
	HOLIDAY_PENGUIN("Holiday Penguin", Slot.PET, Rarity.LEGENDARY, "A rosy-cheeked penguin in a Santa hat.", Pets::penguin, true),
	MINI_DRAGON("Mini Dragon", Slot.PET, Rarity.CELESTIAL, "A tiny dragon with glowing eyes and flapping wings.", Pets::miniDragon, false),
	GHOSTY("Ghosty", Slot.PET, Rarity.EPIC, "A friendly ghost that sways as it floats.", Pets::ghost, false),
	FOX_KIT("Fox Kit", Slot.PET, Rarity.LEGENDARY, "A fox cub with a big fluffy tail.", Pets::fox, false),
	SLIME("Slime", Slot.PET, Rarity.UNCOMMON, "A bouncy cube of jelly.", Pets::slime, false),
	STAR_SPRITE("Star Sprite", Slot.PET, Rarity.EPIC, "A glowing little star that keeps you company.", Pets::starSprite, false),
	BUMBLEBEE("Bumblebee", Slot.PET, Rarity.RARE, "A fuzzy bee with buzzing wings.", Pets::bee, false),
	OWL("Owl", Slot.PET, Rarity.RARE, "A wise owl with big amber eyes.", Pets::owl, false),
	PARROT("Rainbow Parrot", Slot.PET, Rarity.LEGENDARY, "A bright parrot on your shoulder that bobs, tilts its head and flutters.", ShoulderPets::parrot, false),
	SLEEPY_CAPYBARA("Sleepy Capybara", Slot.PET, Rarity.EPIC, "A drowsy capybara dozing on your shoulder, an orange on its head.", ShoulderPets::capybara, false),

	// ---- Auras: particles around you (see Auras) ----
	SNOWFALL("Snowfall", Slot.AURA, Rarity.RARE, "Snow drifts down around you wherever you go.", true),
	FESTIVE_LIGHTS("Festive Lights", Slot.AURA, Rarity.EPIC, "Red, green and gold lights twinkling around you.", true),
	TINSEL("Tinsel", Slot.AURA, Rarity.LEGENDARY, "Golden sparkles spiral up around you.", true),
	HEARTS("Hearts", Slot.AURA, Rarity.RARE, "Little hearts float up now and then.", false),
	EMBERS("Embers", Slot.AURA, Rarity.EPIC, "A ring of small flames at your feet.", false),
	SOUL_FIRE("Soul Fire", Slot.AURA, Rarity.LEGENDARY, "Blue soul flames swirl around you.", false),
	CHERRY_BLOSSOM("Cherry Blossom", Slot.AURA, Rarity.EPIC, "Pink petals drift down around you.", false),
	ENCHANTED("Enchanted", Slot.AURA, Rarity.RARE, "Enchanting runes swirl up around you.", false),
	STARDUST_TRAIL("Stardust", Slot.AURA, Rarity.CELESTIAL, "Glittering stardust orbits you and trails behind.", false),
	MELODY("Melody", Slot.AURA, Rarity.UNCOMMON, "Colourful music notes bounce up as you move.", false);

	/** Where a cosmetic is worn; one cosmetic per slot. */
	public enum Slot {
		CAPE("Capes"),
		HAT("Hats"),
		FACE("Face"),
		NECK("Neck"),
		BACK("Back"),
		TAIL("Tails"),
		PET("Pets"),
		AURA("Auras");

		public final String displayName;

		Slot(String displayName) {
			this.displayName = displayName;
		}
	}

	public final String displayName;
	public final Slot slot;
	public final Rarity rarity;
	public final String description;
	/** The cape art's file name (without .png), for capes. */
	public final String art;
	/** Builds the 3D model, for hats, back items and pets. */
	public final Supplier<Model> model;
	/** Part of the Winter Festival (Christmas) collection. */
	public final boolean festive;

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description, String art, boolean festive) {
		this.displayName = displayName;
		this.slot = slot;
		this.rarity = rarity;
		this.description = description;
		this.art = art;
		this.model = null;
		this.festive = festive;
	}

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description, Supplier<Model> model, boolean festive) {
		this.displayName = displayName;
		this.slot = slot;
		this.rarity = rarity;
		this.description = description;
		this.art = null;
		this.model = model;
		this.festive = festive;
	}

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description, boolean festive) {
		this.displayName = displayName;
		this.slot = slot;
		this.rarity = rarity;
		this.description = description;
		this.art = null;
		this.model = null;
		this.festive = festive;
	}

	/** The cape art as a texture of its own (160 x 256), for previews. */
	public net.minecraft.resources.Identifier artTexture() {
		return net.minecraft.resources.Identifier.fromNamespaceAndPath("stellar", "textures/cosmetics/capes/" + art + ".png");
	}
}
