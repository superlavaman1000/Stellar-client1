package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import com.stellarclient.sound.StellarAudio;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A sound and extra particles each time one of your hits lands. Only you see and hear them. */
public class HitEffectsModule extends Module {
	public static final String[] SOUNDS = {"Off", "Click", "Pling", "Bell", "Bass", "Orb", "Amethyst", "Hat"};

	public final ModeSetting sound = add(new ModeSetting("sound", "Hit sound", "Click", SOUNDS));
	public final ModeSetting critSound = add(new ModeSetting("crit_sound", "Critical hit sound", "Pling", SOUNDS));
	public final BooleanSetting comboPitch = add(new BooleanSetting("combo_pitch", "Pitch rises with your combo", true));
	public final NumberSetting volume = add(new NumberSetting("volume", "Volume", 60, 10, 100, 5, "%"));
	public final ModeSetting particles = add(new ModeSetting("particles", "Hit particles", "Off", "Off", "Crit", "Magic", "Sparks", "Hearts", "Flames"));
	public final NumberSetting amount = add(new NumberSetting("amount", "Particle amount", 8, 2, 30, 1, ""));
	public final BooleanSetting critParticles = add(new BooleanSetting("crit_particles", "Crit particles on every hit", false));

	public HitEffectsModule() {
		super("hit_effects", "Hit Effects", "Custom hit and critical hit sounds, and extra particles where your hits land. Client-side only.",
			Category.PVP, false);
	}

	/** Called by the combat tracker when a hit lands. */
	public void onHit(Minecraft mc, LivingEntity target, boolean crit, int combo) {
		if (!enabled || mc.level == null) return;
		String kind = crit && !critSound.is("Off") ? critSound.get() : sound.get();
		SoundEvent event = sound(kind);
		if (event != null) {
			float pitch = comboPitch.get() ? Math.min(2.0f, 0.9f + Math.max(0, combo - 1) * 0.08f) : 1.0f;
			StellarAudio.play(StellarAudio.Kind.COMBAT, event, pitch, volume.get().floatValue() / 100f);
		}
		Vec3 at = target.position().add(0, target.getBbHeight() * 0.6, 0);
		RandomSource r = mc.level.getRandom();
		ParticleOptions p = switch (particles.get()) {
			case "Crit" -> ParticleTypes.CRIT;
			case "Magic" -> ParticleTypes.ENCHANTED_HIT;
			case "Sparks" -> ParticleTypes.ELECTRIC_SPARK;
			case "Hearts" -> ParticleTypes.HEART;
			case "Flames" -> ParticleTypes.SMALL_FLAME;
			default -> null;
		};
		int n = amount.get().intValue();
		if (p != null) burst(mc, at, p, p == ParticleTypes.HEART ? Math.max(1, n / 4) : n, r);
		if (critParticles.get() && !crit) burst(mc, at, ParticleTypes.CRIT, n, r);
	}

	private static void burst(Minecraft mc, Vec3 at, ParticleOptions p, int n, RandomSource r) {
		for (int i = 0; i < n; i++) {
			mc.level.addParticle(p, at.x + (r.nextDouble() - 0.5) * 0.5, at.y + (r.nextDouble() - 0.5) * 0.6, at.z + (r.nextDouble() - 0.5) * 0.5,
				(r.nextDouble() - 0.5) * 0.4, r.nextDouble() * 0.25, (r.nextDouble() - 0.5) * 0.4);
		}
	}

	/** Plays one of {@link #SOUNDS} as a hit would sound (the Sounds page's preview buttons). */
	public void preview(String kind) {
		SoundEvent event = sound(kind);
		if (event != null) StellarAudio.play(StellarAudio.Kind.COMBAT, event, 1.0f, volume.get().floatValue() / 100f);
	}

	private static SoundEvent sound(String kind) {
		return switch (kind) {
			case "Click" -> SoundEvents.UI_BUTTON_CLICK.value();
			case "Pling" -> SoundEvents.NOTE_BLOCK_PLING.value();
			case "Bell" -> SoundEvents.NOTE_BLOCK_BELL.value();
			case "Bass" -> SoundEvents.NOTE_BLOCK_BASS.value();
			case "Orb" -> SoundEvents.EXPERIENCE_ORB_PICKUP;
			case "Amethyst" -> SoundEvents.AMETHYST_BLOCK_CHIME;
			case "Hat" -> SoundEvents.NOTE_BLOCK_HAT.value();
			default -> null;
		};
	}
}
