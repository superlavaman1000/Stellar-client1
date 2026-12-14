package com.stellarclient.cosmetics;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Shows the cosmetics you wear in the Wardrobe, and spawns particle cosmetics. */
public class CosmeticsModule extends Module {
	public final BooleanSetting particles = add(new BooleanSetting("particles", "Particle cosmetics", true));
	public final NumberSetting particleAmount = add(new NumberSetting("particle_amount", "Particle amount", 100, 25, 200, 25, "%"));
	public final BooleanSetting showOthers = add(new BooleanSetting("show_others", "Show other players' cosmetics", true));
	public final BooleanSetting firstPerson = add(new BooleanSetting("first_person_particles", "Particles in first person", false));

	private final RandomSource random = RandomSource.create();

	public CosmeticsModule() {
		super("cosmetics", "Cosmetics", "Show your Stellar capes, halos, wings and particles. Open the Wardrobe to choose them.", Category.COSMETICS, true);
	}

	@Override
	public void tick(Minecraft mc) {
		RemoteCosmetics.tick(mc);
		if (!enabled || !particles.get() || mc.player == null || mc.level == null || mc.isPaused()) return;
		double scale = particleAmount.get().doubleValue() / 100.0;
		for (Player p : mc.level.players()) {
			if (p.isInvisible() || p.distanceToSqr(mc.player) > 48 * 48) continue;
			boolean self = p == mc.player;
			if (!self && (!showOthers.get() || com.stellarclient.module.Modules.FOCUS.hidesOthersCosmetics())) continue;
			if (self && !firstPerson.get() && mc.options.getCameraType().isFirstPerson()) continue;
			Cosmetic effect = RemoteCosmetics.equipped(p, Cosmetic.Slot.PARTICLES);
			if (effect != null) spawn(mc, p, effect, scale);
		}
	}

	private void spawn(Minecraft mc, Player p, Cosmetic effect, double scale) {
		if (effect == Cosmetic.COMET_TRAIL) {
			// Position change works for other players too (their velocity isn't synced).
			Vec3 motion = new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo);
			double speed = motion.horizontalDistance();
			if (speed < 0.05) return;
			double n = Math.min(3, speed * 8) * scale;
			int count = (int) n + (random.nextDouble() < n % 1 ? 1 : 0);
			for (int i = 0; i < count; i++) {
				double x = p.getX() - motion.x * 2 + (random.nextDouble() - 0.5) * 0.4;
				double y = p.getY() + 0.2 + random.nextDouble() * 1.2;
				double z = p.getZ() - motion.z * 2 + (random.nextDouble() - 0.5) * 0.4;
				mc.level.addParticle(random.nextInt(3) == 0 ? ParticleTypes.FIREWORK : ParticleTypes.END_ROD, x, y, z,
					-motion.x * 0.1, 0.01, -motion.z * 0.1);
			}
		} else if (effect == Cosmetic.STARFALL) {
			if (random.nextDouble() < 0.6 * scale) {
				double a = random.nextDouble() * Math.PI * 2;
				double r = 0.7 + random.nextDouble() * 1.3;
				mc.level.addParticle(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * r, p.getY() + 2.3 + random.nextDouble() * 1.2,
					p.getZ() + Math.sin(a) * r, 0, -0.06, 0);
			}
		}
	}
}
