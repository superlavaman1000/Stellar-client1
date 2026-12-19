package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** A burst of particles and a sound where your kills fall. Only you see and hear it. */
public class KillEffectsModule extends Module {
	public final ModeSetting effect = add(new ModeSetting("effect", "Effect", "Supernova", "Supernova", "Lightning", "Souls", "Hearts", "Totem", "Flames"));
	public final BooleanSetting sound = add(new BooleanSetting("sound", "Kill sound", true));
	public final BooleanSetting players = add(new BooleanSetting("players_only", "Players only", false));

	public KillEffectsModule() {
		super("kill_effects", "Kill Effects", "A burst of particles and a sound when you finish someone off. Client-side only.", Category.PVP, false);
	}

	/** Called by the combat tracker when a target you hit dies. */
	public void onKill(Minecraft mc, LivingEntity target) {
		if (!enabled || mc.level == null) return;
		if (players.get() && !(target instanceof net.minecraft.world.entity.player.Player)) return;
		play(mc.level, target.position().add(0, target.getBbHeight() / 2, 0), effect.get());
	}

	/** Plays an effect at a position. Public so the menu can preview it. */
	public void play(ClientLevel level, Vec3 at, String kind) {
		RandomSource r = level.getRandom();
		switch (kind) {
			case "Lightning" -> {
				for (int i = 0; i < 40; i++) {
					double h = i * 0.35;
					level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x + (r.nextDouble() - 0.5) * 0.4, at.y + h - 1, at.z + (r.nextDouble() - 0.5) * 0.4, 0, 0, 0);
				}
				burst(level, at, ParticleTypes.END_ROD, 20, 0.15, r);
				sound(level, at, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.4f, 1.6f);
			}
			case "Souls" -> {
				burst(level, at, ParticleTypes.SOUL, 25, 0.06, r);
				burst(level, at, ParticleTypes.SOUL_FIRE_FLAME, 25, 0.12, r);
				sound(level, at, SoundEvents.SOUL_ESCAPE.value(), 1.5f, 0.8f);
			}
			case "Hearts" -> {
				burst(level, at, ParticleTypes.HEART, 14, 0.25, r);
				sound(level, at, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.8f, 0.6f);
			}
			case "Totem" -> {
				burst(level, at, ParticleTypes.TOTEM_OF_UNDYING, 60, 0.5, r);
				sound(level, at, SoundEvents.TOTEM_USE, 0.35f, 1.4f);
			}
			case "Flames" -> {
				burst(level, at, ParticleTypes.FLAME, 50, 0.18, r);
				sound(level, at, SoundEvents.FIRECHARGE_USE, 0.8f, 1.0f);
			}
			default -> { // Supernova: an expanding shell of star sparks
				for (int i = 0; i < 80; i++) {
					double theta = r.nextDouble() * Math.PI * 2, phi = Math.acos(2 * r.nextDouble() - 1);
					double sx = Math.sin(phi) * Math.cos(theta), sy = Math.cos(phi), sz = Math.sin(phi) * Math.sin(theta);
					level.addParticle(ParticleTypes.END_ROD, at.x, at.y, at.z, sx * 0.3, sy * 0.3, sz * 0.3);
				}
				burst(level, at, ParticleTypes.FIREWORK, 30, 0.1, r);
				sound(level, at, SoundEvents.FIREWORK_ROCKET_TWINKLE, 1f, 1.2f);
			}
		}
	}

	/** Plays only the sound of an effect, not in the world (the Sounds page's preview button). */
	public void previewSound(String kind) {
		SoundEvent event;
		float volume;
		float pitch;
		switch (kind) {
			case "Lightning" -> { event = SoundEvents.LIGHTNING_BOLT_THUNDER; volume = 0.4f; pitch = 1.6f; }
			case "Souls" -> { event = SoundEvents.SOUL_ESCAPE.value(); volume = 1f; pitch = 0.8f; }
			case "Hearts" -> { event = SoundEvents.EXPERIENCE_ORB_PICKUP; volume = 0.8f; pitch = 0.6f; }
			case "Totem" -> { event = SoundEvents.TOTEM_USE; volume = 0.35f; pitch = 1.4f; }
			case "Flames" -> { event = SoundEvents.FIRECHARGE_USE; volume = 0.8f; pitch = 1.0f; }
			default -> { event = SoundEvents.FIREWORK_ROCKET_TWINKLE; volume = 1f; pitch = 1.2f; }
		}
		com.stellarclient.sound.StellarAudio.play(com.stellarclient.sound.StellarAudio.Kind.COMBAT, event, pitch, volume);
	}

	private static void burst(ClientLevel level, Vec3 at, ParticleOptions p, int n, double speed, RandomSource r) {
		for (int i = 0; i < n; i++) {
			level.addParticle(p, at.x + (r.nextDouble() - 0.5) * 0.6, at.y + (r.nextDouble() - 0.5) * 0.8, at.z + (r.nextDouble() - 0.5) * 0.6,
				(r.nextDouble() - 0.5) * speed * 2, r.nextDouble() * speed * 2, (r.nextDouble() - 0.5) * speed * 2);
		}
	}

	private void sound(ClientLevel level, Vec3 at, SoundEvent event, float volume, float pitch) {
		float gain = com.stellarclient.sound.StellarAudio.gain(com.stellarclient.sound.StellarAudio.Kind.COMBAT);
		if (sound.get() && gain > 0.001f) level.playLocalSound(at.x, at.y, at.z, event, SoundSource.PLAYERS, volume * gain, pitch, false);
	}
}
