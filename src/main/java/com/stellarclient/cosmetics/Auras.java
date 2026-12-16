package com.stellarclient.cosmetics;

import com.stellarclient.module.Modules;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Aura cosmetics: particles around players who wear one. Each aura has its own pattern (falling snow, an
 * orbit of lights, a rising spiral, a ring of flames...). Uses Minecraft's own particles, so they follow your
 * particle settings, and spawns fewer when lots of players are around.
 */
public final class Auras {
	private static final RandomSource RANDOM = RandomSource.create();
	private static final int[] FESTIVE = {0xFFE0283A, 0xFF2ACB55, 0xFFFFD45A, 0xFF4FA8FF};

	private Auras() {
	}

	public static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null || mc.isPaused() || !Modules.COSMETICS.enabled || !Modules.COSMETICS.auras.get()) return;
		double amount = Modules.COSMETICS.auraAmount.get().doubleValue() / 100.0;
		int nearby = 0;
		for (Player p : mc.level.players()) {
			if (p.distanceToSqr(mc.player) > 40 * 40) continue;
			nearby++;
		}
		double crowd = nearby > 8 ? 8.0 / nearby : 1;
		long time = mc.level.getGameTime();
		for (Player p : mc.level.players()) {
			if (p.isInvisible() || p.isSpectator() || p.distanceToSqr(mc.player) > 40 * 40) continue;
			boolean self = p == mc.player;
			if (!self && (!Modules.COSMETICS.showOthers.get() || Modules.FOCUS.hidesOthersCosmetics())) continue;
			if (self && mc.options.getCameraType().isFirstPerson() && !Modules.COSMETICS.firstPersonAuras.get()) continue;
			Cosmetic aura = RemoteCosmetics.equipped(p, Cosmetic.Slot.AURA);
			if (aura == null) continue;
			boolean moving = p.getDeltaMovement().horizontalDistanceSqr() > 0.003;
			spawn(mc, p, aura, time, amount * crowd, moving);
		}
	}

	/** How many to spawn this tick for a rate per tick (can be fractional). */
	private static int count(double perTick) {
		int n = (int) perTick;
		if (RANDOM.nextDouble() < perTick - n) n++;
		return n;
	}

	private static void add(Minecraft mc, ParticleOptions o, double x, double y, double z, double vx, double vy, double vz) {
		mc.level.addParticle(o, x, y, z, vx, vy, vz);
	}

	private static void spawn(Minecraft mc, Player p, Cosmetic aura, long time, double k, boolean moving) {
		Vec3 pos = p.position();
		double x = pos.x, y = pos.y, z = pos.z;
		double h = p.getBbHeight();
		switch (aura) {
			case SNOWFALL -> {
				for (int i = count(0.9 * k); i > 0; i--) {
					double a = RANDOM.nextDouble() * Math.PI * 2, r = 0.4 + RANDOM.nextDouble() * 1.1;
					add(mc, ParticleTypes.SNOWFLAKE, x + Math.cos(a) * r, y + h + 0.4 + RANDOM.nextDouble() * 0.5, z + Math.sin(a) * r, 0, -0.03, 0);
				}
			}
			case FESTIVE_LIGHTS -> {
				for (int i = 0; i < 4; i++) {
					if (RANDOM.nextDouble() > 0.55 * k) continue;
					double a = time * 0.12 + i * Math.PI / 2;
					double yy = y + 1.0 + Math.sin(time * 0.05 + i) * 0.35;
					add(mc, new DustParticleOptions(FESTIVE[i], 0.85f), x + Math.cos(a) * 0.75, yy, z + Math.sin(a) * 0.75, 0, 0, 0);
				}
			}
			case TINSEL -> {
				for (int i = 0; i < 2; i++) {
					if (RANDOM.nextDouble() > 0.8 * k) continue;
					double a = time * 0.35 + i * Math.PI;
					double yy = y + ((time * 0.045 + i * 0.5) % 2.0);
					add(mc, new DustColorTransitionOptions(0xFFFFD45A, 0xFFFFFFFF, 0.7f), x + Math.cos(a) * 0.7, yy, z + Math.sin(a) * 0.7, 0, 0, 0);
				}
				if (RANDOM.nextDouble() < 0.08 * k) add(mc, ParticleTypes.WAX_ON, x + (RANDOM.nextDouble() - 0.5), y + RANDOM.nextDouble() * h, z + (RANDOM.nextDouble() - 0.5), 0, 0, 0);
			}
			case HEARTS -> {
				if (time % 24 == 0 || (moving && RANDOM.nextDouble() < 0.04 * k)) {
					add(mc, ParticleTypes.HEART, x + (RANDOM.nextDouble() - 0.5) * 0.9, y + h + 0.3, z + (RANDOM.nextDouble() - 0.5) * 0.9, 0, 0.02, 0);
				}
			}
			case EMBERS -> {
				for (int i = count(1.2 * k); i > 0; i--) {
					double a = RANDOM.nextDouble() * Math.PI * 2;
					add(mc, ParticleTypes.SMALL_FLAME, x + Math.cos(a) * 0.6, y + 0.05, z + Math.sin(a) * 0.6, 0, 0.012, 0);
				}
			}
			case SOUL_FIRE -> {
				for (int i = 0; i < 2; i++) {
					if (RANDOM.nextDouble() > 0.6 * k) continue;
					double a = time * 0.2 + i * Math.PI;
					double yy = y + 0.2 + ((time * 0.03 + i * 0.9) % 1.8);
					add(mc, ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(a) * 0.65, yy, z + Math.sin(a) * 0.65, 0, 0.005, 0);
				}
			}
			case CHERRY_BLOSSOM -> {
				for (int i = count(0.35 * k); i > 0; i--) {
					double a = RANDOM.nextDouble() * Math.PI * 2, r = 0.3 + RANDOM.nextDouble() * 1.0;
					add(mc, ParticleTypes.CHERRY_LEAVES, x + Math.cos(a) * r, y + h + 0.3 + RANDOM.nextDouble() * 0.4, z + Math.sin(a) * r, 0, 0, 0);
				}
			}
			case ENCHANTED -> {
				for (int i = count(1.5 * k); i > 0; i--) {
					// The glyphs fly from the offset given as velocity in toward the spot.
					add(mc, ParticleTypes.ENCHANT, x, y + 1.0, z, (RANDOM.nextDouble() - 0.5) * 2.4, RANDOM.nextDouble() * 1.4, (RANDOM.nextDouble() - 0.5) * 2.4);
				}
			}
			case STARDUST_TRAIL -> {
				for (int i = 0; i < 3; i++) {
					if (RANDOM.nextDouble() > 0.5 * k) continue;
					double a = time * 0.16 + i * Math.PI * 2 / 3;
					double tilt = Math.sin(a * 0.5 + i) * 0.5;
					add(mc, new DustColorTransitionOptions(0xFFB18CF7, 0xFF22D3EE, 0.6f), x + Math.cos(a) * 0.85, y + 1.1 + tilt, z + Math.sin(a) * 0.85, 0, 0, 0);
				}
				if (moving) {
					for (int i = count(1.2 * k); i > 0; i--) {
						add(mc, new DustColorTransitionOptions(0xFFFFFFFF, 0xFF8B5CF6, 0.7f), x + (RANDOM.nextDouble() - 0.5) * 0.5, y + 0.1 + RANDOM.nextDouble() * 0.3,
							z + (RANDOM.nextDouble() - 0.5) * 0.5, 0, 0, 0);
					}
				}
				if (RANDOM.nextDouble() < 0.05 * k) add(mc, ParticleTypes.END_ROD, x + (RANDOM.nextDouble() - 0.5), y + h * RANDOM.nextDouble(), z + (RANDOM.nextDouble() - 0.5), 0, 0.01, 0);
			}
			case MELODY -> {
				if (time % (moving ? 6 : 18) == 0) {
					// For notes, the x speed picks the colour.
					add(mc, ParticleTypes.NOTE, x + (RANDOM.nextDouble() - 0.5) * 0.8, y + h + 0.25, z + (RANDOM.nextDouble() - 0.5) * 0.8, RANDOM.nextDouble(), 0, 0);
				}
			}
			default -> {
			}
		}
	}
}
