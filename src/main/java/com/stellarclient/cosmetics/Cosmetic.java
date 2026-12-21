package com.stellarclient.cosmetics;

import com.stellarclient.cosmetics.models.Back;
import com.stellarclient.cosmetics.models.BackGear;
import com.stellarclient.cosmetics.models.Floaters;
import com.stellarclient.cosmetics.models.HeadPets;
import com.stellarclient.cosmetics.models.Hats;
import com.stellarclient.cosmetics.models.Headwear;
import com.stellarclient.cosmetics.models.MusicGear;
import com.stellarclient.cosmetics.models.Pets;
import com.stellarclient.cosmetics.models.ShoulderPals;
import com.stellarclient.cosmetics.models.ShoulderPets;
import com.stellarclient.cosmetics.models.Walkers;
import com.stellarclient.cosmetics.voxel.Model;
import java.util.function.Supplier;

/** Every Stellar cosmetic. One per slot can be worn at a time (emotes aren't worn: up to eight go on the emote wheel). */
public enum Cosmetic {
	// ---- Capes: art in assets/stellar/textures/cosmetics/capes (CapeFace.java for photos, CapeScenes.java for painted scenes) ----
	WINTER_AURORA("Winter Aurora", Slot.CAPE, Rarity.CELESTIAL, "Northern lights over snowy pines.", "winter_aurora", true),
	GIFT_WRAP("Gift Wrap", Slot.CAPE, Rarity.RARE, "Red wrapping paper, a gold ribbon and a big bow.", "gift_wrap", true),
	NEBULA("Nebula", Slot.CAPE, Rarity.CELESTIAL, "Glowing clouds of gas where new stars are born.", "nebula", false),
	SATURN("Saturn", Slot.CAPE, Rarity.LEGENDARY, "A ringed planet rising over a sea of stars.", "saturn", false),
	CAPYBARA("Capybara", Slot.CAPE, Rarity.RARE, "A capybara soaking in a hot spring, orange on its head.", "capybara", false),
	KOI("Koi", Slot.CAPE, Rarity.EPIC, "A red and white koi gliding through dark water.", "koi", false),
	ABYSS("Abyss", Slot.CAPE, Rarity.CELESTIAL, "A glowing blue jellyfish in the deep.", "abyss", false),
	RONIN("Ronin", Slot.CAPE, Rarity.LEGENDARY, "A lone wanderer in the fog.", "ronin", false),
	NEVERMORE("Nevermore", Slot.CAPE, Rarity.EPIC, "A raven against the full moon.", "nevermore", false),
	SOLITUDE("Solitude", Slot.CAPE, Rarity.UNCOMMON, "A bare tree mirrored in still water.", "solitude", false),
	GHOST("Ghost", Slot.CAPE, Rarity.CELESTIAL, "A pale jellyfish drifting through the dark.", "ghost", false),
	SUMI("Sumi", Slot.CAPE, Rarity.LEGENDARY, "An ink-wash painting of mountains and a pagoda.", "sumi", false),
	POLAR_SKY("Polar Sky", Slot.CAPE, Rarity.CELESTIAL, "Green northern lights over a frozen lake.", "polar_sky", false),
	RED_TIDE("Red Tide", Slot.CAPE, Rarity.LEGENDARY, "A blood moon rising over a dark sea.", "red_tide", false),
	EMBER_MOON("Ember Moon", Slot.CAPE, Rarity.EPIC, "Pixel-art clouds glowing under an orange moon.", "ember_moon", false),
	HOLIDAY_KITTEN("Holiday Kitten", Slot.CAPE, Rarity.LEGENDARY, "A pixel-art kitten climbing the Christmas tree.", "holiday_kitten", true),
	TORII("Torii", Slot.CAPE, Rarity.RARE, "A pixel-art torii gate standing in misty water.", "torii", false),
	GOLDEN_HOUR("Golden Hour", Slot.CAPE, Rarity.UNCOMMON, "Pixel-art sunlight sparkling on the sea.", "golden_hour", false),
	// Earned capes: never sold. Stellar Social decides who has them (AWARDS in server/src/stardust.js); the last text says how.
	FIRST_100("First 100", Slot.CAPE, Rarity.EXCLUSIVE, "A golden crowned S over a laurel, worn only by the first hundred players of Stellar.", "first_100", false, "Given to the first 100 players to sign in to Stellar"),
	STELLAR_TESTER("Stellar Tester", Slot.CAPE, Rarity.EXCLUSIVE, "A glitching cyan S over glowing circuits, for everyone who tested Stellar before launch.", "stellar_tester", false, "Given to everyone who signs in to Stellar during the testing period"),
	SUPPORTER("Supporter", Slot.CAPE, Rarity.EXCLUSIVE, "A violet S circled by an orbiting star above purple peaks, for players who support Stellar.", "supporter", false, "Given to players who support Stellar by buying Stardust"),
	DISCORD_LINKED("Discord Linked", Slot.CAPE, Rarity.EXCLUSIVE, "A glowing S between a chat bubble and a controller, with a pulsing online light.", "discord_linked", false, "Given for linking your Discord account to Stellar (/link in the Stellar Discord)"),
	// Animated capes: layers and timing in textures/cosmetics/capes/anim (painted by tools/capes/CapeAnimated.java, played by CapeAnimations).
	GALAXY_DRIFT("Drifting Galaxy", Slot.CAPE, Rarity.CELESTIAL, "A spiral galaxy among stars that drift and twinkle.", "galaxy_drift", false),
	MOLTEN("Molten", Slot.CAPE, Rarity.LEGENDARY, "Lava flowing under a crust of cracked black rock.", "molten", false),
	FIRST_SNOW("First Snow", Slot.CAPE, Rarity.EPIC, "Snow falling on a lit cabin in the pines.", "first_snow", false),
	// Painted capes (tools/capes/CapeGallery.java)
	ROSE_WINDOW("Rose Window", Slot.CAPE, Rarity.LEGENDARY, "A stained glass window glowing with coloured light.", "rose_window", false),
	ROYAL_STANDARD("Royal Standard", Slot.CAPE, Rarity.LEGENDARY, "A crimson banner with a crowned golden sword.", "royal_standard", false),
	ECLIPSE("Eclipse", Slot.CAPE, Rarity.EPIC, "The sun's corona blazing around a black moon.", "eclipse", false),
	DRAGONSCALE("Dragonscale", Slot.CAPE, Rarity.EPIC, "Overlapping emerald scales edged with gold.", "dragonscale", false),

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
	// Turns a spoke each time the wearer is hit (see models/WheelCrown).
	WHEEL_CROWN("Dharma Wheel Crown", Slot.HAT, Rarity.CELESTIAL, "A great golden wheel of eight spokes floating over your head. Every hit you take turns it one spoke, with a snap and a flash.", com.stellarclient.cosmetics.models.WheelCrown::model, false),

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

	// ---- The music set: a boombox pet, two day-cycle capes, a sheet music halo and piano key wings (models in models/MusicGear, capes painted by tools/capes/CapeDayCycle.java) ----
	BOOMBOX("Boombox", Slot.PET, Rarity.LEGENDARY, "A retro boombox that floats along beside you, speakers thumping, tape turning and notes drifting up.", MusicGear::boomboxPet, false),
	CITY_SKYLINE("City Skyline", Slot.CAPE, Rarity.CELESTIAL, "A whole day over the city: sunrise, bright noon, a golden sunset, then a night of lit windows.", "city_skyline", false),
	OCEAN_HORIZON("Ocean Horizon", Slot.CAPE, Rarity.CELESTIAL, "A whole day at sea: the sun rises, glitters on the water and sets, then the moon and a lighthouse take over.", "ocean_horizon", false),
	SHEET_MUSIC_HALO("Sheet Music Halo", Slot.HAT, Rarity.LEGENDARY, "A gilt-edged ring of sheet music, clef and notes and all, turning slowly over your head.", MusicGear::sheetMusicHalo, false),
	PIANO_WINGS("Piano Wings", Slot.BACK, Rarity.CELESTIAL, "Wings made of piano keys: ivory and ebony fanned out from a black lacquered arm.", MusicGear::pianoWings, false),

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
	CRYSTAL_SHIELD("Crystal Pane", Slot.SHIELD, Rarity.EPIC, "A field of pale crystal diamonds around a cut gem, with glints that twinkle.", false),
	STELLAR_SHIELD("Stellar", Slot.SHIELD, Rarity.EPIC, "Midnight starfield in a cyan to purple border, an orbit ring and a glowing four-point star.", false),
	MOLTEN_SHIELD("Molten", Slot.SHIELD, Rarity.CELESTIAL, "Basalt plates on lava: the cracks glow and the heat flows up from the base.", false),
	GALAXY_SHIELD("Galaxy", Slot.SHIELD, Rarity.CELESTIAL, "Deep space with drifting nebulae, a spiral galaxy in the middle and twinkling stars.", false),
	SHOOTING_STARS_SHIELD("Shooting Stars", Slot.SHIELD, Rarity.LEGENDARY, "A night sky over a lone pine, shooting stars streaking across it and stars that twinkle.", false),
	SNOWFALL_SHIELD("Snowfall", Slot.SHIELD, Rarity.LEGENDARY, "Snow falling past a cozy window, a candle and a mug of cocoa on the sill and lights over the arch.", true),
	YIN_YANG_SHIELD("Yin Yang", Slot.SHIELD, Rarity.EPIC, "Light and dark in balance, ringed in gold on a misty field and turning slowly.", false),
	PHOENIX_SHIELD("Phoenix", Slot.SHIELD, Rarity.CELESTIAL, "A fire bird rising on burning wings, its long tail ablaze and embers drifting up.", false),
	LOTUS_SHIELD("Lotus", Slot.SHIELD, Rarity.EPIC, "A lotus open on still water at dusk, ripples spreading and fireflies drifting.", false),
	CHERRY_DRIFT_SHIELD("Cherry Drift", Slot.SHIELD, Rarity.LEGENDARY, "A blossoming branch under a dusk moon, petals drifting down over hills in bloom.", false),
	RED_CLOUD_SHIELD("Red Cloud", Slot.SHIELD, Rarity.LEGENDARY, "Red curling clouds outlined in white on black cloth, drifting slowly.", false),
	CLOUDS_SHIELD("Clouds", Slot.SHIELD, Rarity.RARE, "Puffy white clouds drifting across a bright blue sky.", false),
	DHARMA_WHEEL_SHIELD("Dharma Wheel", Slot.SHIELD, Rarity.CELESTIAL, "An ornate golden wheel of eight spokes that turns a spoke at a time, with a flash of light.", false),

	// ---- Weapon and tool skins: your swords, axes, pickaxes and mace drawn as another model (see items/ItemSkins; made by tools/itemskins) ----
	STARFORGED_SWORD("Starforged", Slot.SWORD, Rarity.CELESTIAL, "A crystal blade full of drifting stars, edged in cyan light, on a crescent silver guard.", false),
	EMBERFANG_SWORD("Emberfang", Slot.SWORD, Rarity.LEGENDARY, "Serrated obsidian veined with lava that flows to the tip, on a guard of golden flame.", false),
	FROSTBITE_SWORD("Frostbite", Slot.SWORD, Rarity.EPIC, "A blade of clear ice bristling with frost crystals, a cold light running up its length.", false),
	BLOSSOM_SWORD("Blossom Edge", Slot.SWORD, Rarity.RARE, "A single-edged steel blade with a wavy temper line and blossom petals by its round gold guard.", false),
	RUNECLEAVER_AXE("Runecleaver", Slot.AXE, Rarity.LEGENDARY, "A bearded war axe of dark steel whose runes pulse with blue light, on a bronze-banded haft.", false),
	FRONTIER_AXE("Frontier Hatchet", Slot.AXE, Rarity.RARE, "A broad honed steel head on a hickory handle, leather-wrapped under the head.", false),
	GEODE_PICKAXE("Geode Breaker", Slot.PICKAXE, Rarity.EPIC, "A stone pick grown over with glowing amethyst crystals that glint as you swing.", false),
	PROSPECTOR_PICKAXE("Prospector", Slot.PICKAXE, Rarity.RARE, "A polished brass pick with copper points on a banded ash handle.", false),
	THUNDERHEAD_MACE("Thunderhead", Slot.MACE, Rarity.LEGENDARY, "A flanged head of storm-grey stone with lightning crackling across it, capped in gold.", false),

	// ---- Elytra skins: your elytra wings painted another way (see items/ElytraSkins) ----
	STARGAZER_ELYTRA("Stargazer", Slot.ELYTRA, Rarity.CELESTIAL, "Wings of night sky: a drifting nebula, twinkling stars and a shooting star now and then.", false),
	EMBER_PLUME_ELYTRA("Ember Plume", Slot.ELYTRA, Rarity.LEGENDARY, "Feathers of fire that glow from the tips in and flicker as you fly.", false),
	AURORA_ELYTRA("Aurora Veil", Slot.ELYTRA, Rarity.EPIC, "Ribbons of green and violet light rippling across dark wings.", false),
	RAVEN_ELYTRA("Raven", Slot.ELYTRA, Rarity.RARE, "Glossy black feathers with a blue-green sheen.", false),

	// ---- Skies: replace the overworld sky, for you only (see sky/Skies and sky/SkyRender) ----
	BOREALIS_SKY("Borealis", Slot.SKY, Rarity.CELESTIAL, "Curtains of green and violet light ripple and drift across a clear polar night. By day, a crisp arctic blue.", false),
	NEBULA_TIDE_SKY("Nebula Tide", Slot.SKY, Rarity.CELESTIAL, "Clouds of rose, violet and teal gas drift slowly overhead, a glowing veil sliding the other way across them.", false),
	STARFALL_SKY("Starfall", Slot.SKY, Rarity.LEGENDARY, "A deep, clear night of twinkling stars, with shooting stars streaking past.", false),
	STORMFRONT_SKY("Stormfront", Slot.SKY, Rarity.LEGENDARY, "Heavy storm clouds roll by, lit from inside by flickering lightning, with bolts cracking down to the horizon.", false),
	GALACTIC_CORE_SKY("Galactic Core", Slot.SKY, Rarity.LEGENDARY, "The golden heart of the galaxy rises in the south, its starry arms and dark dust lanes arching right over you. Still.", false),
	AMBER_HORIZON_SKY("Amber Horizon", Slot.SKY, Rarity.EPIC, "A golden hour that never ends: warm light and slow clouds drifting past.", false),
	PETAL_DUSK_SKY("Petal Dusk", Slot.SKY, Rarity.EPIC, "A rosy dusk with blossom petals drifting by on the wind.", false),
	RINGED_GIANT_SKY("Ringed Giant", Slot.SKY, Rarity.EPIC, "A vast ringed planet hangs over the horizon with a small moon beside it; by day it fades to a pale ghost. Still.", false),
	PASTEL_CALM_SKY("Pastel Calm", Slot.SKY, Rarity.RARE, "A soft pastel sky of peach, lilac and powder blue with round, lazy clouds; a hushed lavender night. Still.", false),

	// ---- Armor trims: a pattern over the armor you wear, in the colour you pick (see trim/TrimPatterns and trim/ArmorTrims) ----
	TRIM_EDGELINE("Edgeline", Slot.TRIM, Rarity.UNCOMMON, "A clean line along the top and bottom edge of every plate.", false),
	TRIM_CHEVRON("Chevron", Slot.TRIM, Rarity.UNCOMMON, "Stacked V stripes down every plate.", false),
	TRIM_FANG("Fang", Slot.TRIM, Rarity.RARE, "Rows of teeth biting in from the top and bottom of each plate.", false),
	TRIM_IVY("Ivy", Slot.TRIM, Rarity.RARE, "A vine winding up your armor, a leaf every few steps.", false),
	TRIM_CIRCUIT("Circuit", Slot.TRIM, Rarity.EPIC, "Circuit traces with right-angle turns and bright solder points.", false),
	TRIM_RUNIC("Runic", Slot.TRIM, Rarity.EPIC, "A band of runes between two lines across the chest, brow and boots.", false),
	TRIM_CONSTELLATION("Constellation", Slot.TRIM, Rarity.LEGENDARY, "Bright stars joined by faint lines over every plate, a starlit hem and a drawn constellation on the leggings and boots.", false),
	TRIM_REGAL("Regal", Slot.TRIM, Rarity.LEGENDARY, "A fine border, a dotted inner line and a diamond on the chest and brow.", false),
	// Winter Festival trims: the colour you pick tints one part, the rest keeps its festive colour (see trim/Festive)
	TRIM_CANDY_CANE("Candy Cane", Slot.TRIM, Rarity.RARE, "Red and white stripes at the cuffs, brow and boots, a striped sash and a candy stick down each leg.", true),
	TRIM_SNOWFLAKE("Snowflake", Slot.TRIM, Rarity.RARE, "Little snowflakes falling over every plate, and snow on your toes.", true),
	TRIM_HOLLY("Holly", Slot.TRIM, Rarity.EPIC, "A garland of holly with red berries, and a sprig on the chest.", true),
	TRIM_ICING("Icing", Slot.TRIM, Rarity.UNCOMMON, "Gingerbread icing: drips on the helmet, wavy lines at the cuffs and boots, and three gumdrop buttons.", true),
	TRIM_RIBBON("Ribbon", Slot.TRIM, Rarity.EPIC, "Wrapped like a gift: ribbons crossing over your armor and a bow on the chest.", true),
	TRIM_FAIRY_LIGHTS("Fairy Lights", Slot.TRIM, Rarity.LEGENDARY, "Strings of red, gold, green and blue lights looped round your armor, twinkling.", true),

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
	EMOTE_SUPERNOVA("Supernova", Slot.EMOTE, Rarity.CELESTIAL, "Charge up, then burst into the air.", false),
	// Emotes with props and effects of their own (see com.stellarclient.emotes.ShowClips and ShowProps)
	EMOTE_SHADOW_SUMMON("Shadow Summon", Slot.EMOTE, Rarity.CELESTIAL, "A hand sign, and a huge shadow beast crowned with a spoked wheel rises behind you, looms, and sinks away.", false),
	EMOTE_MOONWALK("Moonwalk", Slot.EMOTE, Rarity.EPIC, "Glide smoothly backwards, spin, and glide back again until you move.", false),
	EMOTE_CONGA("Conga", Slot.EMOTE, Rarity.RARE, "Hands on an invisible shoulder: step, step, step, kick, until you move.", false),
	EMOTE_POWER_SURGE("Power Surge", Slot.EMOTE, Rarity.CELESTIAL, "Crouch and roar as golden power floods in: glowing spiky hair and a crackling gold aura.", false),
	EMOTE_JACKPOT_DANCE("Jackpot Dance", Slot.EMOTE, Rarity.LEGENDARY, "A bouncy, swaggering victory dance on a quick beat, wrapped in a blazing, swirling green aura of luck.", false),
	EMOTE_SHADOW_CLONES("Shadow Clones", Slot.EMOTE, Rarity.LEGENDARY, "A hand sign and a puff of smoke: four copies of you appear, strike a pose, and vanish.", false),
	EMOTE_SUN_GOD_LAUGH("Sun God Laugh", Slot.EMOTE, Rarity.CELESTIAL, "Burst into a glowing white form with cloud-like hair and laugh your head off to the beat of a drum.", false),
	EMOTE_JELLY_TIME("Jelly Time", Slot.EMOTE, Rarity.EPIC, "A wobbly, arms-in-the-air dance that loops until you move.", false),
	EMOTE_DRAGON_RIDE("Dragon Ride", Slot.EMOTE, Rarity.CELESTIAL, "A long green dragon rises beneath you and carries you round in loops, or along with you as you walk.", false),
	EMOTE_SPACESHIP_RIDE("Spaceship Ride", Slot.EMOTE, Rarity.LEGENDARY, "Hop in a little toy spaceship and hover, bobbing; walk and it flies you along, banking into turns.", false),
	EMOTE_DOOMSCROLLING("Doomscrolling", Slot.EMOTE, Rarity.RARE, "Hunch over your phone and scroll, with the odd laugh and gasp.", false),
	EMOTE_POPCORN("Popcorn", Slot.EMOTE, Rarity.EPIC, "Sit down with a bucket of popcorn and enjoy the show.", false),
	EMOTE_SLEIGH_RIDE("Sleigh Ride", Slot.EMOTE, Rarity.LEGENDARY, "Glide along in a festive sleigh piled with gifts, bells jingling; walk and it steers with you.", true),
	EMOTE_JACK_IN_THE_BOX("Jack-in-the-Box", Slot.EMOTE, Rarity.EPIC, "Hide in a wrapped present that wobbles, then spring out of it.", true),
	EMOTE_ASCENSION("Heavenly Ascension", Slot.EMOTE, Rarity.CELESTIAL, "Rise calmly into the air, wrapped in a radiant halo of light.", false),
	EMOTE_AURA_SIT("Aura Sit", Slot.EMOTE, Rarity.LEGENDARY, "Float cross-legged in a slowly swirling aura.", false),
	EMOTE_PADDLEBALL("Paddleball", Slot.EMOTE, Rarity.RARE, "Keep a ball on a string bouncing off your paddle.", false),
	EMOTE_WORM("The Worm", Slot.EMOTE, Rarity.EPIC, "Drop to the floor and ripple along it like a wave.", false),
	EMOTE_TOUCH_GRASS("Touching Grass", Slot.EMOTE, Rarity.RARE, "Kneel, pat a little tuft of grass, and breathe out.", false),
	EMOTE_ROCK_PAPER_SCISSORS("Rock Paper Scissors", Slot.EMOTE, Rarity.RARE, "Shake on three, then throw rock, paper or scissors. Everyone sees the same throw.", false),
	EMOTE_KINGLY_AURA("Kingly Aura", Slot.EMOTE, Rarity.CELESTIAL, "Stand tall and let out a crackling wave of pressure that cracks the ground.", false),
	EMOTE_BEAST_SLIDE("Beast Slide", Slot.EMOTE, Rarity.EPIC, "A smooth sliding step from side to side, arms swinging.", false),
	EMOTE_SHUFFLE_LINE("Shuffle Line", Slot.EMOTE, Rarity.EPIC, "Step right, step left, kick and turn, over and over.", false),
	EMOTE_BULLET_DODGE("Bullet Dodge", Slot.EMOTE, Rarity.LEGENDARY, "Bend back in slow motion as shots streak past overhead.", false);

	/** Where a cosmetic is worn; one cosmetic per slot. */
	public enum Slot {
		CAPE("Capes"),
		HAT("Hats"),
		BACK("Back"),
		PET("Pets"),
		AURA("Auras"),
		SHIELD("Shields"),
		/** Weapon and tool skins (see items/ItemSkins): one per kind of item. */
		SWORD("Swords"),
		AXE("Axes"),
		PICKAXE("Pickaxes"),
		MACE("Maces"),
		ELYTRA("Elytra"),
		TRIM("Trims"),
		/** Seen only by you: replaces the overworld sky (sky/SkyRender). */
		SKY("Skies"),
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
