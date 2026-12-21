package com.stellarclient.emotes;

import com.stellarclient.cosmetics.Cosmetic;
import com.stellarclient.module.Modules;
import com.stellarclient.sound.StellarAudio;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/**
 * The sounds of the emotes: vanilla sounds, layered and pitched, each at a moment of the emote's clip (a
 * clap, a drum beat, a bell). They play where the emoting player stands, on every Stellar client that shows
 * the emote, so the players around hear them too. Sounds in a looping clip's loop repeat with it.
 * Loudness: the Emotes module's "Emote sounds" slider x Stellar volume x Minecraft's Players volume.
 */
final class EmoteSounds {
	/** One sound at a moment of the clip (ticks). whenMoving: only while a ride is moving. */
	private record Cue(float at, Supplier<SoundEvent> sound, float volume, float pitch, boolean whenMoving) {
	}

	private static final Map<Cosmetic, List<Cue>> CUES = new EnumMap<>(Cosmetic.class);

	private EmoteSounds() {
	}

	// ------------------------------------------------------------------ the sound palette

	private static final Supplier<SoundEvent> KICK = () -> SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SNARE = () -> SoundEvents.NOTE_BLOCK_SNARE.value(),
		HAT = () -> SoundEvents.NOTE_BLOCK_HAT.value(), BASS = () -> SoundEvents.NOTE_BLOCK_BASS.value(), BELL = () -> SoundEvents.NOTE_BLOCK_BELL.value(),
		CHIME = () -> SoundEvents.NOTE_BLOCK_CHIME.value(), PLING = () -> SoundEvents.NOTE_BLOCK_PLING.value(),
		COWBELL = () -> SoundEvents.NOTE_BLOCK_COW_BELL.value(), BIT = () -> SoundEvents.NOTE_BLOCK_BIT.value(),
		XYLO = () -> SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE.value(), SWISH = () -> SoundEvents.PLAYER_ATTACK_NODAMAGE,
		SWEEP = () -> SoundEvents.PLAYER_ATTACK_SWEEP, SLAP = () -> SoundEvents.PLAYER_ATTACK_WEAK, LAND = () -> SoundEvents.PLAYER_SMALL_FALL,
		CLOTH = () -> SoundEvents.ARMOR_EQUIP_LEATHER.value(), CLOTH_SOFT = () -> SoundEvents.BUNDLE_INSERT, SPARKLE = () -> SoundEvents.AMETHYST_BLOCK_CHIME,
		RESONATE = () -> SoundEvents.AMETHYST_BLOCK_RESONATE, POWER_UP = () -> SoundEvents.BEACON_ACTIVATE, POWER_DOWN = () -> SoundEvents.BEACON_DEACTIVATE,
		HUM = () -> SoundEvents.BEACON_AMBIENT, SELECT = () -> SoundEvents.BEACON_POWER_SELECT, TWINKLE = () -> SoundEvents.FIREWORK_ROCKET_TWINKLE,
		BLAST = () -> SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, POOF = () -> SoundEvents.FIRE_EXTINGUISH, BOING = () -> SoundEvents.SLIME_JUMP,
		SQUISH = () -> SoundEvents.SLIME_SQUISH_SMALL, GIGGLE = () -> SoundEvents.WITCH_CELEBRATE, WING = () -> SoundEvents.ENDER_DRAGON_FLAP;

	private static final class Builder {
		final List<Cue> cues = new ArrayList<>();

		Builder at(float t, Supplier<SoundEvent> sound, float volume, float pitch) {
			cues.add(new Cue(t, sound, volume, pitch, false));
			return this;
		}

		/** Only heard while the ride is on the move. */
		Builder moving(float t, Supplier<SoundEvent> sound, float volume, float pitch) {
			cues.add(new Cue(t, sound, volume, pitch, true));
			return this;
		}

		/** The same sound every `every` ticks from `from` up to (not including) `to`. */
		Builder each(float from, float to, float every, Supplier<SoundEvent> sound, float volume, float pitch) {
			for (float t = from; t < to - 0.01f; t += every) at(t, sound, volume, pitch);
			return this;
		}
	}

	private static Builder put(Cosmetic emote) {
		Builder b = new Builder();
		CUES.put(emote, b.cues);
		return b;
	}

	/** Note-block pitch for a semitone step from F#: 0 is 1.0, 12 is 2.0, -12 is 0.5. */
	private static float note(int semitones) {
		return (float) Math.pow(2, semitones / 12.0);
	}

	static {
		put(Cosmetic.EMOTE_WAVE).at(5, CHIME, 0.3f, note(7)).at(12, SWISH, 0.18f, 1.7f).at(22, SWISH, 0.18f, 1.7f).at(32, SWISH, 0.18f, 1.7f);
		Builder clap = put(Cosmetic.EMOTE_CLAP);
		for (int i = 0; i < 6; i++) clap.at(9 + i * 7, SNARE, 0.45f, 1.7f).at(9 + i * 7, HAT, 0.25f, 1.3f);
		put(Cosmetic.EMOTE_GG).at(7, PLING, 0.3f, note(0)).at(15, PLING, 0.3f, note(4)).at(23, PLING, 0.3f, note(7))
			.at(34, () -> SoundEvents.EXPERIENCE_ORB_PICKUP, 0.35f, 1.2f);
		put(Cosmetic.EMOTE_POINT).at(5, CLOTH, 0.3f, 1.1f).at(10, SWEEP, 0.2f, 1.6f).at(10, PLING, 0.3f, note(9));
		put(Cosmetic.EMOTE_SALUTE).at(4, HAT, 0.45f, 0.7f).at(4, KICK, 0.25f, 1.4f).at(9, SNARE, 0.35f, 1.2f).at(35, CLOTH, 0.25f, 1.0f);
		put(Cosmetic.EMOTE_BOW).at(6, CLOTH, 0.3f, 1.0f).at(18, CLOTH_SOFT, 0.3f, 0.9f).at(30, SPARKLE, 0.5f, 1.2f).at(44, CLOTH, 0.3f, 1.1f);
		put(Cosmetic.EMOTE_SHRUG).at(7, CLOTH, 0.25f, 1.1f).at(7, BIT, 0.3f, note(2)).at(28, CLOTH, 0.25f, 1.0f).at(28, BIT, 0.3f, note(-3));
		put(Cosmetic.EMOTE_SIT).at(5, CLOTH, 0.3f, 1.0f).at(12, LAND, 0.5f, 0.9f);
		put(Cosmetic.EMOTE_FACEPALM).at(8, SLAP, 0.45f, 1.3f).at(13, () -> SoundEvents.VILLAGER_NO, 0.35f, 1.0f);
		put(Cosmetic.EMOTE_VICTORY).at(5, CLOTH, 0.3f, 1.0f).at(9, SWEEP, 0.2f, 1.4f).at(13, TWINKLE, 0.3f, 1.2f).at(18, LAND, 0.4f, 1.0f)
			.at(20, () -> SoundEvents.PLAYER_LEVELUP, 0.25f, 1.3f);
		put(Cosmetic.EMOTE_STAR_JUMPS).at(7, LAND, 0.25f, 1.3f).at(14, LAND, 0.25f, 1.2f).at(7, HAT, 0.15f, 1.6f);
		put(Cosmetic.EMOTE_STAR_SHUFFLE).each(4, 32, 8, KICK, 0.35f, 0.9f).each(8, 33, 8, HAT, 0.25f, 1.4f).at(12, SNARE, 0.3f, 1.1f).at(28, SNARE, 0.3f, 1.1f);
		put(Cosmetic.EMOTE_ORBIT).at(5, CLOTH, 0.3f, 1.0f).at(10, SWEEP, 0.18f, 0.8f).at(30, SWEEP, 0.18f, 0.85f);
		put(Cosmetic.EMOTE_SUPERNOVA).at(8, POWER_UP, 0.35f, 1.5f).at(28, SELECT, 0.3f, 1.6f).at(31, BLAST, 0.5f, 1.1f).at(31, SWEEP, 0.25f, 0.7f)
			.at(37, TWINKLE, 0.4f, 1.0f).at(52, LAND, 0.45f, 0.9f);

		put(Cosmetic.EMOTE_SHADOW_SUMMON).at(ShowClips.SUMMON_SIGN, BASS, 0.5f, 0.5f).at(ShowClips.SUMMON_SIGN, () -> SoundEvents.ILLUSIONER_CAST_SPELL, 0.35f, 0.7f)
			.at(ShowClips.SUMMON_RISE, () -> SoundEvents.WARDEN_EMERGE, 0.35f, 1.1f).at(ShowClips.SUMMON_UP, () -> SoundEvents.WARDEN_HEARTBEAT, 0.6f, 0.8f)
			.at(62, () -> SoundEvents.IRON_TRAPDOOR_CLOSE, 0.4f, 0.5f).at(62, KICK, 0.4f, 0.5f)
			.at(78, () -> SoundEvents.IRON_TRAPDOOR_CLOSE, 0.4f, 0.5f).at(78, KICK, 0.4f, 0.5f)
			.at(ShowClips.SUMMON_SINK, () -> SoundEvents.WARDEN_DIG, 0.3f, 1.2f);
		Builder moon = put(Cosmetic.EMOTE_MOONWALK);
		for (float t : new float[] {12, 24, 36, 48, 68, 80, 92, 104}) moon.at(t, HAT, 0.3f, 1.1f);
		moon.at(54, SWEEP, 0.2f, 1.5f).at(56, CHIME, 0.25f, note(12)).at(110, SWEEP, 0.2f, 1.5f).at(112, CHIME, 0.25f, note(12));
		Builder conga = put(Cosmetic.EMOTE_CONGA);
		for (int half = 0; half < 2; half++) {
			float o = half * 26;
			conga.at(o + 3, BASS, 0.4f, note(-5)).at(o + 9, BASS, 0.4f, note(-3)).at(o + 15, BASS, 0.4f, note(-1))
				.at(o + 22, COWBELL, 0.35f, note(0)).at(o + 22, SNARE, 0.25f, 1.0f);
		}
		put(Cosmetic.EMOTE_POWER_SURGE).at(8, CLOTH, 0.3f, 0.9f).at(16, POWER_UP, 0.4f, 0.6f).at(24, () -> SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.3f, 1.3f)
			.at(30, () -> SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.3f, 1.5f).at(34, () -> SoundEvents.RAVAGER_ROAR, 0.22f, 1.4f)
			.at(ShowClips.SURGE_BURST, () -> SoundEvents.LIGHTNING_BOLT_IMPACT, 0.35f, 1.2f).at(ShowClips.SURGE_BURST, BLAST, 0.4f, 0.8f)
			.at(ShowClips.SURGE_LOOP, () -> SoundEvents.FIRE_AMBIENT, 0.4f, 1.0f).at(ShowClips.SURGE_LOOP, HUM, 0.2f, 1.6f)
			.at(ShowClips.SURGE_LOOP + 20, () -> SoundEvents.FIRE_AMBIENT, 0.4f, 1.1f);
		jackpot(put(Cosmetic.EMOTE_JACKPOT_DANCE));
		Builder clones = put(Cosmetic.EMOTE_SHADOW_CLONES).at(6, HAT, 0.4f, 1.4f).at(ShowClips.CLONES_IN + 12, SWEEP, 0.2f, 1.2f);
		for (int k = 0; k < 4; k++) {
			clones.at(ShowClips.CLONES_IN + k * 1.5f, POOF, 0.22f, 1.4f + k * 0.12f).at(ShowClips.CLONES_OUT + k * 1.5f, POOF, 0.22f, 1.7f - k * 0.1f);
		}
		sunGod(put(Cosmetic.EMOTE_SUN_GOD_LAUGH));
		Builder jelly = put(Cosmetic.EMOTE_JELLY_TIME).at(8, SQUISH, 0.35f, 1.2f).at(24, SQUISH, 0.35f, 1.0f);
		for (int i = 0; i < 7; i++) jelly.at(36 + i * 4, SQUISH, 0.25f, i % 2 == 0 ? 1.4f : 1.1f);
		float lap = ShowClips.Dragon.LAP, from = ShowClips.Dragon.START + 30;
		put(Cosmetic.EMOTE_DRAGON_RIDE).at(4, () -> SoundEvents.ENDER_DRAGON_GROWL, 0.16f, 1.5f).at(10, WING, 0.3f, 1.3f).at(12, CLOTH, 0.3f, 1.0f)
			.at(ShowClips.Dragon.START + 4, SPARKLE, 0.35f, 1.4f)
			.each(from, from + lap, 24, WING, 0.25f, 1.3f).at(from + 16, SPARKLE, 0.3f, 1.6f).at(from + 64, SPARKLE, 0.3f, 1.3f)
			.moving(from + 12, SWEEP, 0.15f, 0.7f).moving(from + 36, SWEEP, 0.15f, 0.75f).moving(from + 60, SWEEP, 0.15f, 0.7f).moving(from + 84, SWEEP, 0.15f, 0.75f);
		float ship = 30;
		put(Cosmetic.EMOTE_SPACESHIP_RIDE).at(4, BIT, 0.3f, note(7)).at(8, POWER_UP, 0.3f, 1.8f)
			.each(ship, ship + ShowClips.SHIP_LOOP, 40, HUM, 0.22f, 1.7f).at(ship + 20, BIT, 0.25f, note(12)).at(ship + 21.5f, BIT, 0.25f, note(7))
			.at(ship + 80, BIT, 0.25f, note(9)).at(ship + 81.5f, BIT, 0.25f, note(14))
			.moving(ship + 10, () -> SoundEvents.FIRECHARGE_USE, 0.12f, 1.8f).moving(ship + 50, () -> SoundEvents.FIRECHARGE_USE, 0.12f, 1.9f)
			.moving(ship + 90, () -> SoundEvents.FIRECHARGE_USE, 0.12f, 1.8f);
		Builder scroll = put(Cosmetic.EMOTE_DOOMSCROLLING);
		for (float f = ShowClips.SCROLL_IN; f < ShowClips.SCROLL_IN + ShowClips.SCROLL_LOOP; f += ShowClips.FLICK) {
			if (ShowClips.scrolling(f + 0.5f)) scroll.at(f + 1, HAT, 0.12f, 2.0f);
		}
		scroll.at(ShowClips.SCROLL_LAUGH + 1, GIGGLE, 0.25f, 1.6f).at(ShowClips.SCROLL_SHOCK + 2, () -> SoundEvents.VILLAGER_HURT, 0.25f, 1.6f)
			.at(ShowClips.SCROLL_SHOCK + 2, BIT, 0.3f, note(-6));
		Builder pop = put(Cosmetic.EMOTE_POPCORN).at(5, CLOTH, 0.3f, 1.0f).at(ShowClips.POP_IN, LAND, 0.45f, 0.9f);
		for (int i = 0; i < 2; i++) {
			float c = ShowClips.POP_IN + i * 36;
			pop.at(c + 20, () -> SoundEvents.FOX_EAT, 0.3f, 1.3f).at(c + 26, () -> SoundEvents.FOX_EAT, 0.3f, 1.2f);
		}
		pop.at(ShowClips.POP_TOSS, SWISH, 0.18f, 1.8f).at(ShowClips.POP_CATCH, () -> SoundEvents.FOX_EAT, 0.35f, 1.5f)
			.at(ShowClips.POP_CATCH + 8, () -> SoundEvents.PLAYER_BURP, 0.15f, 1.4f);
		Builder sleigh = put(Cosmetic.EMOTE_SLEIGH_RIDE).at(4, CLOTH, 0.3f, 1.1f).at(10, LAND, 0.4f, 1.0f);
		for (int k = 0; k < 4; k++) {
			float o = 14 + k * 20;
			sleigh.at(o, CHIME, 0.22f, note(9)).at(o + 2, CHIME, 0.22f, note(9)).at(o + 4, CHIME, 0.22f, note(9));
			sleigh.moving(o + 5, SWISH, 0.16f, 0.6f).moving(o + 15, SWISH, 0.16f, 0.65f);
		}
		sleigh.at(24, BELL, 0.2f, note(4)).at(64, BELL, 0.2f, note(2));
		Builder jack = put(Cosmetic.EMOTE_JACK_IN_THE_BOX).at(0, () -> SoundEvents.ITEM_PICKUP, 0.3f, 0.8f);
		int[] tune = {0, 2, 4, 0, 4, 2, 0, -3, 0, 2, 4};
		for (int i = 0; i < tune.length; i++) jack.at(12 + i * 4, XYLO, 0.22f, note(tune[i]));
		jack.at(30, KICK, 0.3f, 1.4f).at(41, KICK, 0.3f, 1.5f).at(49, KICK, 0.3f, 1.4f)
			.at(60, BOING, 0.5f, 1.1f).at(60, PLING, 0.35f, note(12)).at(61, TWINKLE, 0.3f, 1.3f).at(104, () -> SoundEvents.ITEM_PICKUP, 0.3f, 0.6f);
		put(Cosmetic.EMOTE_ASCENSION).at(4, POWER_UP, 0.3f, 1.3f).at(8, RESONATE, 0.4f, 1.2f)
			.at(12, CHIME, 0.2f, note(0)).at(18, CHIME, 0.2f, note(4)).at(24, CHIME, 0.2f, note(7)).at(30, CHIME, 0.2f, note(12))
			.at(46, SPARKLE, 0.3f, 1.3f).at(66, HUM, 0.15f, 1.5f).at(86, SPARKLE, 0.3f, 1.1f);
		put(Cosmetic.EMOTE_AURA_SIT).at(6, CLOTH, 0.3f, 1.0f).at(14, POWER_UP, 0.25f, 0.8f).at(14, HUM, 0.2f, 0.9f).at(29, RESONATE, 0.2f, 0.7f)
			.at(44, HUM, 0.2f, 0.9f);
		put(Cosmetic.EMOTE_PADDLEBALL).each(10, 58, 12, KICK, 0.22f, 2.0f).each(10, 58, 12, HAT, 0.18f, 1.8f);
		put(Cosmetic.EMOTE_WORM).at(5, CLOTH, 0.3f, 1.0f).at(14, LAND, 0.5f, 0.8f).at(21, CLOTH, 0.2f, 1.1f).at(33, LAND, 0.3f, 1.1f);
		Builder grass = put(Cosmetic.EMOTE_TOUCH_GRASS).at(14, CLOTH, 0.3f, 0.9f).at(18, () -> SoundEvents.BIG_DRIPLEAF_TILT_DOWN, 0.25f, 1.3f);
		for (int k = 0; k < 4; k++) grass.at(22 + k * 12 + 3.6f, () -> SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, 0.35f, 1.3f);
		grass.at(94, SPARKLE, 0.25f, 0.8f).at(94, CLOTH, 0.2f, 0.9f);
		put(Cosmetic.EMOTE_ROCK_PAPER_SCISSORS).at(15, KICK, 0.45f, 0.9f).at(25, KICK, 0.45f, 1.0f).at(35, KICK, 0.45f, 1.1f).at(38, SWEEP, 0.2f, 1.6f)
			.at(41, PLING, 0.35f, note(7));
		put(Cosmetic.EMOTE_KINGLY_AURA).at(8, () -> SoundEvents.WARDEN_SONIC_CHARGE, 0.3f, 1.0f).at(24, () -> SoundEvents.WARDEN_SONIC_BOOM, 0.3f, 1.2f)
			.each(24, 49, 8, () -> SoundEvents.WARDEN_HEARTBEAT, 0.5f, 0.8f).at(82, LAND, 0.3f, 0.6f);
		put(Cosmetic.EMOTE_BEAST_SLIDE).at(2, () -> SoundEvents.HONEY_BLOCK_SLIDE, 0.3f, 1.3f).at(22, () -> SoundEvents.HONEY_BLOCK_SLIDE, 0.3f, 1.3f)
			.at(8, KICK, 0.3f, 1.0f).at(28, KICK, 0.3f, 1.0f).at(12, HAT, 0.2f, 1.3f).at(32, HAT, 0.2f, 1.3f);
		Builder line = put(Cosmetic.EMOTE_SHUFFLE_LINE);
		for (int k = 0; k < 4; k++) {
			float o = k * 32;
			line.at(o + 4, KICK, 0.3f, 1.0f).at(o + 8, HAT, 0.22f, 1.3f).at(o + 12, KICK, 0.3f, 1.0f).at(o + 16, HAT, 0.22f, 1.3f)
				.at(o + 24, SNARE, 0.3f, 1.1f).at(o + 28, HAT, 0.22f, 1.5f).at(o + 31, LAND, 0.2f, 1.2f);
		}
		put(Cosmetic.EMOTE_BULLET_DODGE).at(12, POWER_DOWN, 0.35f, 0.6f).at(51, SWEEP, 0.22f, 0.55f).at(60, SWEEP, 0.22f, 0.6f).at(69, SWEEP, 0.22f, 0.55f)
			.at(78, SWEEP, 0.22f, 0.6f).at(80, POWER_UP, 0.25f, 1.6f).at(88, SWISH, 0.25f, 1.2f);
	}

	/** A drum groove on the dance's beat, a rising power-up as the aura bursts, and a bright fanfare at the big pose. */
	private static void jackpot(Builder b) {
		float in = ShowClips.JACKPOT_BURST, loop = ShowClips.JACKPOT_LOOP, beat = ShowClips.JACKPOT_BEAT;
		b.at(2, CLOTH, 0.3f, 0.9f).at(3, POWER_UP, 0.35f, 1.4f).at(in, RESONATE, 0.5f, 1.3f).at(in, BLAST, 0.3f, 1.4f);
		float end = loop + ShowClips.JACKPOT_LENGTH;
		for (float t = loop; t < end - 0.01f; t += beat) {
			int n = Math.round((t - loop) / beat);
			b.at(t, KICK, 0.4f, 0.9f).at(t + beat / 2, HAT, 0.22f, 1.5f);
			if (n % 2 == 1) b.at(t, SNARE, 0.3f, 1.1f);
		}
		// a little "lucky" riff over the pumps, and the fanfare at the big pose
		b.at(loop + 20, PLING, 0.22f, note(0)).at(loop + 24, PLING, 0.22f, note(4)).at(loop + 28, PLING, 0.22f, note(7)).at(loop + 32, PLING, 0.22f, note(4));
		float pose = loop + ShowClips.JACKPOT_POSE;
		b.at(pose - 8, SWEEP, 0.2f, 1.3f).at(pose, BLAST, 0.35f, 1.5f).at(pose, SPARKLE, 0.5f, 1.4f).at(pose, BELL, 0.3f, note(12))
			.at(pose + 2, BELL, 0.3f, note(16)).at(pose + 4, BELL, 0.3f, note(19)).at(pose + 3, () -> SoundEvents.EXPERIENCE_ORB_PICKUP, 0.35f, 1.1f);
	}

	/** The burst into the white form, the drum beat (ba-dum ... ba-dum), giggles on the laughs and springy hops. */
	private static void sunGod(Builder b) {
		float burst = ShowClips.SUN_BURST, loop = ShowClips.SUN_LOOP, length = ShowClips.SUN_LOOP_LENGTH;
		b.at(4, CLOTH, 0.3f, 0.9f).at(6, POWER_UP, 0.3f, 1.7f).at(burst, BLAST, 0.45f, 1.3f).at(burst, BOING, 0.4f, 0.9f).at(burst + 1, TWINKLE, 0.3f, 1.4f)
			.at(ShowClips.SUN_LAND, LAND, 0.4f, 0.9f);
		for (float beat : ShowClips.SUN_BEATS) {
			b.at(loop + beat, KICK, 0.55f, 0.55f).at(loop + beat, BASS, 0.3f, 0.6f);
		}
		for (float h : ShowClips.SUN_HOPS) b.at(loop + h, BOING, 0.22f, 1.5f);
		b.at(loop + 1, GIGGLE, 0.3f, 1.3f).at(loop + length / 2 + 1, GIGGLE, 0.3f, 1.45f);
	}

	// ------------------------------------------------------------------ playing

	/** Loudness 0..1 of the emote sounds: the module's slider x Stellar volume. */
	static float volume() {
		return (float) (Modules.EMOTES.soundVolume.get() / 100.0) * StellarAudio.master();
	}

	/**
	 * Plays the sounds of an emote between two moments of it (ticks since it began: after `from`, up to `to`)
	 * where its player stands. motion is how much a ride is moving (0 to 1).
	 */
	static void play(Cosmetic emote, Clip clip, float from, float to, LivingEntity e, int seed, float motion) {
		List<Cue> cues = CUES.get(emote);
		Minecraft mc = Minecraft.getInstance();
		if (cues == null || to <= from || mc.level == null || e.isSilent()) return;
		float gain = volume();
		if (gain <= 0.001f) return;
		float loop = clip.loops() ? clip.length() - clip.loopStart() : 0;
		for (int i = 0; i < cues.size(); i++) {
			Cue c = cues.get(i);
			if (c.whenMoving && motion < 0.3f) continue;
			if (!heard(c.at, from, to, clip.loopStart(), loop)) continue;
			// a touch of variety, the same on every client watching
			float jitter = 1 + (EmoteStage.rand(i + (int) to * 31, seed + e.getId()) - 0.5f) * 0.04f;
			mc.level.playLocalSound(e.getX(), e.getY() + 0.9, e.getZ(), c.sound.get(), SoundSource.PLAYERS, Math.min(1, c.volume * gain), c.pitch * jitter, false);
		}
	}

	/** Whether a sound at clip time `at` (repeating every `loop` ticks from loopFrom on, if loop > 0) falls after from, up to to. */
	static boolean heard(float at, float from, float to, float loopFrom, float loop) {
		if (at > from && at <= to) return true;
		if (loop <= 0 || at < loopFrom) return false;
		float n = Math.max(1, (float) Math.floor((from - at) / loop) + 1);
		return at + n * loop <= to;
	}

	/** Game tests: how many sounds an emote has. */
	static int countForTest(Cosmetic emote) {
		List<Cue> cues = CUES.get(emote);
		return cues == null ? 0 : cues.size();
	}
}
