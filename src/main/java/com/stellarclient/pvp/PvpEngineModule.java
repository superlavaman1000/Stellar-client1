package com.stellarclient.pvp;

import com.stellarclient.config.StellarConfig;
import com.stellarclient.data.ServerRules;
import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.performance.TweaksModule;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import com.stellarclient.social.Notifications;
import com.stellarclient.ui.core.UiScreen;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/**
 * Stellar PvP Engine: one place for the things that make fights smoother without touching combat itself.
 * Presets tune it (and PvP Optimizer and Performance Tweaks) for a game mode; every part can be changed by hand.
 * Damage, knockback, reach and hit registration stay entirely up to the server.
 */
public class PvpEngineModule extends Module {
	public static final String CUSTOM = "Custom";

	public final ModeSetting preset = add(new ModeSetting("preset", "Preset", CUSTOM, CUSTOM, "Competitive", "Crystal PvP", "Sword PvP",
		"Mace PvP", "SMP PvP", "Large Battles", "Extreme FPS"));
	public final BooleanSetting crystalOptimizer = add(new BooleanSetting("crystal_optimizer",
		"Crystal Optimizer: crystals vanish the moment you hit them", false));
	public final NumberSetting hitParticles = add(new NumberSetting("hit_particles", "Hit particles (crits, sweeps, damage)", 100, 0, 100, 10, "%"));
	public final NumberSetting potionParticles = add(new NumberSetting("potion_particles", "Potion particles", 100, 0, 100, 10, "%"));
	public final NumberSetting totemParticles = add(new NumberSetting("totem_particles", "Totem pop particles", 100, 0, 100, 10, "%"));
	public final NumberSetting itemDistance = add(new NumberSetting("item_distance", "Draw dropped items within (0 = vanilla)", 0, 0, 64, 4, " blocks"));

	/** The preset last applied, so a change in the menu is noticed; null until the first tick after loading. */
	private String applied;
	/** The tuned values right after a preset was applied: any hand change switches the preset to Custom. */
	private String signature = "";
	/** A preset or config wants the Crystal Optimizer on and the player hasn't been asked yet. */
	private boolean askCrystals;
	/** Set while a preset, config or reset changes the settings, so only the player's own click counts as a yes. */
	private boolean applying;

	public PvpEngineModule() {
		super("pvp_engine", "Stellar PvP Engine",
			"Combat presets plus a Crystal Optimizer, hit, potion and totem particle limits and dropped-item culling. Fights look cleaner and stay smooth; damage, knockback and reach are untouched.",
			Category.PVP, false);
		crystalOptimizer.onChange(() -> {
			if (applying || !crystalOptimizer.get()) return;
			// Switched on by hand, next to its warning (or on already when the game started): no need to ask later.
			StellarConfig.crystalsAnswer = true;
			askCrystals = false;
		});
	}

	// ---------- presets ----------

	/** One preset's values: particle percentages, dropped-item distance, Crystal Optimizer, then PvP Optimizer and Tweaks values. */
	private record Tune(int hit, int potion, int totem, int items, boolean crystal, boolean noExplosions, int totemPop, int fireLower,
		int particleCap, int entityDistance) {
	}

	private static Tune tuneFor(String name) {
		return switch (name) {
			case "Competitive" -> new Tune(50, 30, 30, 24, false, true, 30, 40, 2000, 0);
			case "Crystal PvP" -> new Tune(40, 30, 20, 16, true, true, 30, 40, 1500, 0);
			case "Sword PvP" -> new Tune(100, 50, 50, 32, false, true, 45, 40, 0, 0);
			case "Mace PvP" -> new Tune(70, 40, 40, 24, false, true, 45, 40, 0, 0);
			case "SMP PvP" -> new Tune(100, 70, 70, 0, false, false, 60, 30, 0, 0);
			case "Large Battles" -> new Tune(30, 20, 20, 12, false, true, 30, 40, 1000, 48);
			case "Extreme FPS" -> new Tune(0, 0, 0, 8, false, true, 0, 50, 500, 32);
			default -> null;
		};
	}

	private void apply(String name) {
		Tune t = tuneFor(name);
		if (t == null) return;
		boolean hadCrystals = crystalOptimizer.get();
		applying = true;
		hitParticles.set((double) t.hit());
		potionParticles.set((double) t.potion());
		totemParticles.set((double) t.totem());
		itemDistance.set((double) t.items());
		crystalOptimizer.set(t.crystal());
		PvpOptimizerModule opt = Modules.PVP_OPTIMIZER;
		opt.noExplosions.set(t.noExplosions());
		opt.totemPop.set((double) t.totemPop());
		opt.fireLower.set((double) t.fireLower());
		if (!opt.enabled) opt.setEnabled(true);
		TweaksModule tweaks = Modules.TWEAKS;
		tweaks.maxParticles.set((double) t.particleCap());
		tweaks.entityDistance.set((double) t.entityDistance());
		tweaks.alwaysPlayers.set(true);
		if ((t.particleCap() > 0 || t.entityDistance() > 0) && !tweaks.enabled) tweaks.setEnabled(true);
		if (!enabled) setEnabled(true);
		applying = false;
		confirmCrystals(hadCrystals);
		Notifications.toast("PvP Engine", name + " preset applied.", 0xFFA78BFA);
		StellarConfig.save();
	}

	/** Every value a preset sets, in one string. */
	private String signature() {
		PvpOptimizerModule opt = Modules.PVP_OPTIMIZER;
		TweaksModule tweaks = Modules.TWEAKS;
		return hitParticles.get() + "|" + potionParticles.get() + "|" + totemParticles.get() + "|" + itemDistance.get() + "|" + crystalOptimizer.get()
			+ "|" + opt.noExplosions.get() + "|" + opt.totemPop.get() + "|" + opt.fireLower.get() + "|" + tweaks.maxParticles.get() + "|"
			+ tweaks.entityDistance.get();
	}

	/**
	 * Runs {@code load}, which sets modules from a profile, config or backup. If that would switch the Crystal
	 * Optimizer on, it stays off until the player has said yes once.
	 */
	public void whileLoading(Runnable load) {
		boolean had = crystalOptimizer.get();
		applying = true;
		try {
			load.run();
		} finally {
			applying = false;
		}
		confirmCrystals(had);
	}

	/** The Crystal Optimizer was asked for but the player hasn't answered yet (profiles keep the wish, so the question comes back). */
	public boolean crystalsPending() {
		return askCrystals;
	}

	private void confirmCrystals(boolean had) {
		askCrystals = false;
		if (had || !crystalOptimizer.get() || Boolean.TRUE.equals(StellarConfig.crystalsAnswer)) return;
		crystalOptimizer.set(false);
		if (StellarConfig.crystalsAnswer == null) askCrystals = true;
		else Notifications.toast("Crystal Optimizer", "Left off, as you chose. Turn it on in PvP Engine if you want it.", 0xFFFACC15);
	}

	/** Asks once nothing else is in the way: in a world, or over one of Stellar's own screens. */
	private void askCrystals(Minecraft mc) {
		Screen screen = mc.gui.screen();
		if (screen == null ? mc.level == null : !(screen instanceof UiScreen ui) || ui.modalOpen()) return;
		askCrystals = false;
		mc.gui.setScreen(new CrystalPrompt(screen, this::answerCrystals));
	}

	/** The player's answer, remembered for every later preset and config. */
	public void answerCrystals(boolean yes) {
		StellarConfig.crystalsAnswer = yes;
		if (yes) {
			crystalOptimizer.set(true);
			signature = signature(); // part of the preset, not a hand change
		}
		StellarConfig.save();
	}

	@Override
	public void tick(Minecraft mc) {
		if (askCrystals) askCrystals(mc);
		String now = preset.get();
		if (applied == null) {
			applied = now; // just loaded: the saved values already match
			signature = signature();
			return;
		}
		if (!now.equals(applied)) {
			applied = now;
			apply(now);
			signature = signature();
			return;
		}
		if (!now.equals(CUSTOM)) {
			String sig = signature();
			if (!sig.equals(signature)) {
				// Changed by hand: it's no longer the preset.
				preset.set(CUSTOM);
				applied = CUSTOM;
				signature = sig;
			}
		}
	}

	@Override
	public void resetToDefaults() {
		super.resetToDefaults();
		applied = null;
	}

	/**
	 * Settings were loaded from a file or profile: take the loaded preset as already applied, so the next tick
	 * doesn't mistake it for a menu change and switch modules on.
	 */
	public void resync() {
		applied = null;
	}

	// ---------- hooks ----------

	/** True when this particle should be skipped to keep the screen clear. */
	public boolean drops(ParticleOptions options) {
		if (!enabled) return false;
		ParticleType<?> type = options.getType();
		int keep;
		if (type == ParticleTypes.CRIT || type == ParticleTypes.ENCHANTED_HIT || type == ParticleTypes.SWEEP_ATTACK || type == ParticleTypes.DAMAGE_INDICATOR) {
			keep = hitParticles.get().intValue();
		} else if (type == ParticleTypes.ENTITY_EFFECT || type == ParticleTypes.EFFECT || type == ParticleTypes.INSTANT_EFFECT || type == ParticleTypes.WITCH) {
			keep = potionParticles.get().intValue();
		} else if (type == ParticleTypes.TOTEM_OF_UNDYING) {
			keep = totemParticles.get().intValue();
		} else {
			return false;
		}
		return keep < 100 && ThreadLocalRandom.current().nextInt(100) >= keep;
	}

	/** True when a dropped item is too far away to be worth drawing. */
	public boolean hidesItem(Entity entity, double camX, double camY, double camZ) {
		if (!enabled || !(entity instanceof ItemEntity)) return false;
		double d = itemDistance.get();
		return d > 0 && entity.distanceToSqr(camX, camY, camZ) > d * d;
	}

	/** Whether the Crystal Optimizer may run here (servers can switch it off with "crystal_optimizer"). */
	public boolean predictsCrystals() {
		return enabled && crystalOptimizer.get() && ServerRules.allows("crystal_optimizer") && ServerRules.allows(id());
	}

	/**
	 * Crystal Optimizer: right after you hit an End Crystal, remove it on your screen instead of waiting a round
	 * trip for the server to say it broke, so your next crystal can go down straight away. Only when the hit
	 * can break it (not under Weakness with a weak item, not an invulnerable crystal). The server still decides:
	 * the explosion and any damage come from it as usual.
	 */
	public void afterAttack(Player player, Entity target) {
		if (!predictsCrystals() || !(target instanceof EndCrystal) || target.isRemoved() || target.isInvulnerable()) return;
		if (player.isSpectator() || player.getAttributeValue(Attributes.ATTACK_DAMAGE) <= 0) return;
		if (target.level() instanceof ClientLevel level) level.removeEntity(target.getId(), Entity.RemovalReason.KILLED);
	}
}
