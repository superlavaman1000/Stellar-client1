package com.stellarclient.cosmetics;

import com.stellarclient.cosmetics.models.Back;
import com.stellarclient.cosmetics.models.BackGear;
import com.stellarclient.cosmetics.models.Face;
import com.stellarclient.cosmetics.models.Floaters;
import com.stellarclient.cosmetics.models.HeadPets;
import com.stellarclient.cosmetics.models.Hats;
import com.stellarclient.cosmetics.models.Headwear;
import com.stellarclient.cosmetics.models.Neck;
import com.stellarclient.cosmetics.models.Pets;
import com.stellarclient.cosmetics.models.ShoulderPals;
import com.stellarclient.cosmetics.models.ShoulderPets;
import com.stellarclient.cosmetics.models.Tails;
import com.stellarclient.cosmetics.models.Walkers;
import com.stellarclient.cosmetics.voxel.Model;
import java.util.function.Supplier;

/** Every Stellar cosmetic. One per slot can be worn at a time (emotes aren't worn: up to eight go on the emote wheel). */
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
	// Earned capes: never sold. Stellar Social decides who has them (AWARDS in server/src/stardust.js); the last text says how.
	FIRST_100("First 100", Slot.CAPE, Rarity.EXCLUSIVE, "Black velvet and gold leaf, worn only by the first hundred players of Stellar.", "first_100", false, "Given to the first 100 players to sign in to Stellar"),
	STELLAR_TESTER("Stellar Tester", Slot.CAPE, Rarity.EXCLUSIVE, "The Stellar mark on a blueprint of the stars, for everyone who tested Stellar before launch.", "stellar_tester", false, "Given to everyone who signs in to Stellar during the testing period"),
	// Animated capes: layers and timing in textures/cosmetics/capes/anim (painted by tools/capes/CapeAnimated.java, played by CapeAnimations).
	GALAXY_DRIFT("Drifting Galaxy", Slot.CAPE, Rarity.CELESTIAL, "A spiral galaxy among stars that drift and twinkle.", "galaxy_drift", false),
	AURORA_VEIL("Aurora Veil", Slot.CAPE, Rarity.CELESTIAL, "Curtains of northern lights rippling over a fjord.", "aurora_veil", false),
	MOLTEN("Molten", Slot.CAPE, Rarity.LEGENDARY, "Lava flowing under a crust of cracked black rock.", "molten", false),
	THUNDERHEAD("Thunderhead", Slot.CAPE, Rarity.LEGENDARY, "A storm cloud lit from inside by lightning, over driving rain.", "thunderhead", false),
	RAINY_WINDOW("Rainy Window", Slot.CAPE, Rarity.EPIC, "Rain running down a window over the lights of a city at night.", "rainy_window", false),
	NEON_NIGHTS("Neon Nights", Slot.CAPE, Rarity.EPIC, "A neon sign buzzing and flickering on a brick wall.", "neon_nights", false),
	FIRST_SNOW("First Snow", Slot.CAPE, Rarity.EPIC, "Snow falling on a lit cabin in the pines.", "first_snow", false),
	FIREFLIES("Fireflies", Slot.CAPE, Rarity.RARE, "Fireflies glowing over a meadow at dusk.", "fireflies", false),
	// Painted capes (tools/capes/CapeGallery.java)
	ROSE_WINDOW("Rose Window", Slot.CAPE, Rarity.LEGENDARY, "A stained glass window glowing with coloured light.", "rose_window", false),
	ROYAL_STANDARD("Royal Standard", Slot.CAPE, Rarity.LEGENDARY, "A crimson banner with a crowned golden sword.", "royal_standard", false),
	ECLIPSE("Eclipse", Slot.CAPE, Rarity.EPIC, "The sun's corona blazing around a black moon.", "eclipse", false),
	DRAGONSCALE("Dragonscale", Slot.CAPE, Rarity.EPIC, "Overlapping emerald scales edged with gold.", "dragonscale", false),
	DUNE_SEA("Dune Sea", Slot.CAPE, Rarity.RARE, "Sand dunes rolling away under a low desert sun.", "dune_sea", false),
	MAINFRAME("Mainframe", Slot.CAPE, Rarity.RARE, "Glowing traces on a dark circuit board.", "mainframe", false),
	MISTY_PINES("Misty Pines", Slot.CAPE, Rarity.UNCOMMON, "A pine forest fading into the morning mist.", "misty_pines", false),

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
	// Companions that hover beside you and drift after you on their own (see PetFollowers).
	SCOUT_DRONE("Scout Drone", Slot.PET, Rarity.RARE, "A little four-rotor drone that hovers after you, its camera eye looking about.", Floaters::drone, false),
	WISP("Wisp", Slot.PET, Rarity.EPIC, "A will-o'-the-wisp: a glowing heart in a cool flame, with sparks circling it.", Floaters::wisp, false),
	SPELLBOOK("Spellbook", Slot.PET, Rarity.LEGENDARY, "An enchanted book that flaps along beside you, turning its own pages.", Floaters::spellbook, false),
	POCKET_MOON("Pocket Moon", Slot.PET, Rarity.CELESTIAL, "A dozing little moon that circles your head, ringed with stardust.", Floaters::moon, false),
	BABY_JELLYFISH("Baby Jellyfish", Slot.PET, Rarity.EPIC, "A see-through jellyfish with a glowing heart, swimming through the air.", Floaters::jellyfish, false),
	LANTERN_SPIRIT("Lantern Spirit", Slot.PET, Rarity.LEGENDARY, "A glowing paper lantern with a friendly spirit inside and a swinging tassel.", Floaters::lantern, false),
	TINY_UFO("Tiny UFO", Slot.PET, Rarity.EPIC, "A flying saucer with a little green pilot, running lights and a beam.", Floaters::ufo, false),
	// Pets that sit on your shoulder.
	AXOLOTL("Axolotl", Slot.PET, Rarity.EPIC, "A smiling pink axolotl draped over your shoulder, gills waving.", ShoulderPals::axolotl, false),
	RED_PANDA("Red Panda", Slot.PET, Rarity.LEGENDARY, "A red panda on your shoulder, its ringed tail swishing down your back.", ShoulderPals::redPanda, false),
	FRUIT_BAT("Fruit Bat", Slot.PET, Rarity.RARE, "A big-eared bat on your shoulder that stretches its wings now and then.", ShoulderPals::bat, false),
	CROW("Crow", Slot.PET, Rarity.EPIC, "A glossy, clever crow on your shoulder with a gold ring in its beak.", ShoulderPals::crow, false),
	// Pets that walk on the ground behind you.
	MALLARD("Mallard", Slot.PET, Rarity.RARE, "A green-headed duck that waddles after you wherever you go.", Walkers::duck, false),
	MINI_GOLEM("Mini Golem", Slot.PET, Rarity.LEGENDARY, "A mossy stone golem stomping along behind you, a rune glowing in its chest.", Walkers::golem, false),
	PUPPY("Puppy", Slot.PET, Rarity.LEGENDARY, "A golden puppy trotting at your heels, tail wagging the whole way.", Walkers::puppy, false),
	TURTLE("Turtle", Slot.PET, Rarity.UNCOMMON, "A little turtle plodding after you as fast as it can.", Walkers::turtle, false),
	// Pets that ride on your head (worn as a hat).
	POND_FROG("Pond Frog", Slot.HAT, Rarity.RARE, "A plump frog squatting on your head, croaking and blinking.", HeadPets::frog, false),
	NEST_CHICK("Nest Chick", Slot.HAT, Rarity.UNCOMMON, "A fluffy chick in a nest of twigs on your head.", HeadPets::chick, false),
	GARDEN_SNAIL("Garden Snail", Slot.HAT, Rarity.RARE, "A snail with a spiral shell, eye stalks swaying, in no hurry at all.", HeadPets::snail, false),
	SLEEPY_CAT("Sleepy Cat", Slot.HAT, Rarity.LEGENDARY, "A ginger cat asleep on your head, its tail hanging down past your ear.", HeadPets::cat, false),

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
	MELODY("Melody", Slot.AURA, Rarity.UNCOMMON, "Colourful music notes bounce up as you move.", false),

	// ---- Shield skins: your shield drawn with another look (see shield/Looks and shield/ShieldSkins) ----
	DOOR_SHIELD("Wooden Door", Slot.SHIELD, Rarity.UNCOMMON, "Oak planks painted on a plain shield: four sunk panels, iron straps and a brass ring knocker.", false),
	VIKING_SHIELD("Viking Round", Slot.SHIELD, Rarity.RARE, "A red and cream swirl around an iron boss, inside a blue border of brass studs.", false),
	OBSIDIAN_SHIELD("Obsidian Slab", Slot.SHIELD, Rarity.RARE, "Black obsidian with a violet chevron and three crying tears that glow softly.", false),
	RIOT_SHIELD("Riot Shield", Slot.SHIELD, Rarity.EPIC, "Gunmetal with a white visor band, a yellow and black hazard stripe and corner bolts.", false),
	CRYSTAL_SHIELD("Crystal Pane", Slot.SHIELD, Rarity.EPIC, "A field of pale crystal diamonds around a cut gem, with glints that twinkle.", false),
	FROZEN_SHIELD("Frozen", Slot.SHIELD, Rarity.EPIC, "Ice blue fading to white, icicles along the top, a snowflake and a frosted edge.", false),
	STELLAR_SHIELD("Stellar", Slot.SHIELD, Rarity.EPIC, "Midnight starfield in a cyan to purple border, an orbit ring and a glowing four-point star.", false),
	STAINED_GLASS_SHIELD("Stained Glass", Slot.SHIELD, Rarity.LEGENDARY, "Coloured panes in dark lead around a pointed lancet window, inside a gold border.", false),
	DRAGON_SCALE_SHIELD("Dragon Scale", Slot.SHIELD, Rarity.LEGENDARY, "Overlapping green scales split by a bone spine, with an amber eye that glows.", false),
	ROYAL_SHIELD("Royal", Slot.SHIELD, Rarity.LEGENDARY, "Blue damask with gold dots and border, a jewelled crown and a ruby on a gold lozenge.", false),
	MOLTEN_SHIELD("Molten", Slot.SHIELD, Rarity.CELESTIAL, "Basalt plates on lava: the cracks glow and the heat flows up from the base.", false),
	GALAXY_SHIELD("Galaxy", Slot.SHIELD, Rarity.CELESTIAL, "Deep space with drifting nebulae, a spiral galaxy in the middle and twinkling stars.", false),

	// ---- Armor trims: a pattern over the armor you wear, in the colour you pick (see trim/TrimPatterns and trim/ArmorTrims) ----
	TRIM_EDGELINE("Edgeline", Slot.TRIM, Rarity.UNCOMMON, "A clean line along the top and bottom edge of every plate.", false),
	TRIM_CHEVRON("Chevron", Slot.TRIM, Rarity.UNCOMMON, "Stacked V stripes down every plate.", false),
	TRIM_FANG("Fang", Slot.TRIM, Rarity.RARE, "Rows of teeth biting in from the top and bottom of each plate.", false),
	TRIM_IVY("Ivy", Slot.TRIM, Rarity.RARE, "A vine winding up your armor, a leaf every few steps.", false),
	TRIM_CIRCUIT("Circuit", Slot.TRIM, Rarity.EPIC, "Circuit traces with right-angle turns and bright solder points.", false),
	TRIM_RUNIC("Runic", Slot.TRIM, Rarity.EPIC, "A band of runes between two lines across the chest, brow and boots.", false),
	TRIM_CONSTELLATION("Constellation", Slot.TRIM, Rarity.LEGENDARY, "Bright stars joined by faint lines, scattered over every plate.", false),
	TRIM_REGAL("Regal", Slot.TRIM, Rarity.LEGENDARY, "A fine border, a dotted inner line and a diamond on the chest and brow.", false),

	// ---- Emotes: animations played from the emote wheel (see com.stellarclient.emotes.EmoteClips) ----
	EMOTE_WAVE("Wave", Slot.EMOTE, Rarity.UNCOMMON, "A big friendly wave hello.", false),
	EMOTE_CLAP("Clap", Slot.EMOTE, Rarity.UNCOMMON, "A round of applause.", false),
	EMOTE_GG("GG", Slot.EMOTE, Rarity.UNCOMMON, "A thumbs up for a good game.", false),
	EMOTE_POINT("Point", Slot.EMOTE, Rarity.UNCOMMON, "Point the way ahead.", false),
	EMOTE_SALUTE("Salute", Slot.EMOTE, Rarity.RARE, "A crisp salute.", false),
	EMOTE_BOW("Bow", Slot.EMOTE, Rarity.RARE, "A deep, respectful bow.", false),
	EMOTE_SHRUG("Shrug", Slot.EMOTE, Rarity.RARE, "Who knows?", false),
	EMOTE_SIT("Sit", Slot.EMOTE, Rarity.RARE, "Take a seat until you move again.", false),
	EMOTE_FACEPALM("Facepalm", Slot.EMOTE, Rarity.EPIC, "For when words aren't enough.", false),
	EMOTE_VICTORY("Victory", Slot.EMOTE, Rarity.EPIC, "Jump and punch the sky.", false),
	EMOTE_STAR_JUMPS("Star Jumps", Slot.EMOTE, Rarity.EPIC, "Jumping jacks that keep going until you move.", false),
	EMOTE_STAR_SHUFFLE("Star Shuffle", Slot.EMOTE, Rarity.LEGENDARY, "A side-to-side dance that loops until you move.", false),
	EMOTE_ORBIT("Orbit", Slot.EMOTE, Rarity.LEGENDARY, "A spinning dance with your arms flung wide.", false),
	EMOTE_SUPERNOVA("Supernova", Slot.EMOTE, Rarity.CELESTIAL, "Charge up, then burst into the air.", false);

	/** Where a cosmetic is worn; one cosmetic per slot. */
	public enum Slot {
		CAPE("Capes"),
		HAT("Hats"),
		FACE("Face"),
		NECK("Neck"),
		BACK("Back"),
		TAIL("Tails"),
		PET("Pets"),
		AURA("Auras"),
		SHIELD("Shields"),
		TRIM("Trims"),
		/** Not worn: emotes you own go on the emote wheel (com.stellarclient.emotes.EmoteWheel). */
		EMOTE("Emotes");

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
	/**
	 * For earned cosmetics: how you get one, as a short phrase ("Given to the first 100 players..."), shown
	 * after "Earned:". They can't be bought; Stellar Social decides who has them. Null for everything else.
	 */
	public final String earned;

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description, String art, boolean festive) {
		this(displayName, slot, rarity, description, art, festive, null);
	}

	/** An earned cape. */
	Cosmetic(String displayName, Slot slot, Rarity rarity, String description, String art, boolean festive, String earned) {
		this.displayName = displayName;
		this.slot = slot;
		this.rarity = rarity;
		this.description = description;
		this.art = art;
		this.model = null;
		this.festive = festive;
		this.earned = earned;
	}

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description, Supplier<Model> model, boolean festive) {
		this.displayName = displayName;
		this.slot = slot;
		this.rarity = rarity;
		this.description = description;
		this.art = null;
		this.model = model;
		this.festive = festive;
		this.earned = null;
	}

	Cosmetic(String displayName, Slot slot, Rarity rarity, String description, boolean festive) {
		this.displayName = displayName;
		this.slot = slot;
		this.rarity = rarity;
		this.description = description;
		this.art = null;
		this.model = null;
		this.festive = festive;
		this.earned = null;
	}

	/** The cape art as a texture of its own (160 x 256), for previews. */
	public net.minecraft.resources.Identifier artTexture() {
		return net.minecraft.resources.Identifier.fromNamespaceAndPath("stellar", "textures/cosmetics/capes/" + art + ".png");
	}
}
