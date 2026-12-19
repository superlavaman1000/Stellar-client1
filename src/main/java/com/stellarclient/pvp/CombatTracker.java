package com.stellarclient.pvp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Watches your fights from the client side: which hits landed, how far away they were, combos, kills and totem pops.
 *
 * Only reads what the client already sees. Nothing here sends packets or acts for the player.
 */
public final class CombatTracker {
	/** Ticks after an attack to wait for the server to confirm the hit, on top of your ping (up to a second in all). */
	private static final int CONFIRM_TICKS = 4;
	/** A combo ends after this long without landing a hit. */
	private static final long COMBO_TIMEOUT_MS = 2500;
	/** A fight ends after this long without anyone landing a hit. */
	private static final long FIGHT_TIMEOUT_MS = 8000;
	/** A target that dies this soon after your last hit counts as your kill. */
	private static final long KILL_CREDIT_MS = 4000;

	private record Pending(LivingEntity target, int hurtBefore, double reach, int ticks, boolean crit, float healthBefore) {
	}

	private static final List<Pending> pending = new ArrayList<>();
	private static final Map<UUID, Integer> totemPops = new HashMap<>();

	private static int combo;
	private static long lastHitAt;
	private static double lastReach = -1;
	private static long lastReachAt;
	private static LivingEntity lastTarget;
	private static long lastTargetHitAt;
	private static int killStreak;
	/** Your kill streak when you last died (the streak itself resets as you die, before the death screen draws). */
	private static int deathStreak;
	private static long fightStart;
	private static long lastCombatAt;
	private static long lastFightLength;
	private static int lastPlayerHurt;
	private static float lastPlayerHealth;
	private static boolean wasDead;
	private static LivingEntity focus;
	private static long focusAt;

	private CombatTracker() {
	}

	public static void register() {
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
			if (level.isClientSide() && entity instanceof LivingEntity target && target.isAlive()) {
				boolean crit = player.fallDistance > 0 && !player.onGround() && !player.onClimbable() && !player.isInWater()
					&& !player.isPassenger() && !player.isSprinting() && player.getAttackStrengthScale(0.5f) > 0.9f;
				pending.add(new Pending(target, target.hurtTime, reachTo(player.getEyePosition(), entity), 0, crit, target.getHealth()));
				com.stellarclient.insights.StellarInsights.onAttack(target, crit);
			}
			return InteractionResult.PASS;
		});
		ClientTickEvents.END_CLIENT_TICK.register(CombatTracker::tick);
	}

	/** Distance from the eyes to the nearest point of the target's hitbox, the way reach is measured. */
	private static double reachTo(Vec3 eyes, Entity target) {
		return Math.sqrt(target.getBoundingBox().distanceToSqr(eyes));
	}

	private static void tick(Minecraft mc) {
		long now = System.currentTimeMillis();
		if (mc.player == null || mc.level == null) {
			reset();
			return;
		}

		// Confirm pending hits once the target plays its hurt animation, or loses health: a hit landing while the
		// target is still invulnerable from other damage (fire, another hit) only takes the difference off and
		// plays no animation, but it landed. The server's answer takes your ping to arrive, so wait for that too.
		int window = Math.min(20, CONFIRM_TICKS + latencyTicks(mc));
		for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
			Pending p = it.next();
			if (p.target.hurtTime > p.hurtBefore || (p.hurtBefore == 0 && p.target.hurtTime > 0) || p.target.getHealth() < p.healthBefore) {
				onHitLanded(p, now);
				it.remove();
			} else if (p.ticks >= window || p.target.isRemoved()) {
				it.remove();
			}
		}
		pending.replaceAll(p -> new Pending(p.target, p.hurtBefore, p.reach, p.ticks + 1, p.crit, p.healthBefore));
		com.stellarclient.insights.StellarInsights.tick(mc);

		// Taking a hit ends your combo.
		int hurt = mc.player.hurtTime;
		float health = mc.player.getHealth();
		if (hurt > lastPlayerHurt && hurt > 0) {
			// Only a mob or player hitting you (or their arrow) starts a fight: falling, burning or drowning doesn't.
			LivingEntity attacker = attacker(mc.player);
			if (attacker != null) markCombat(now, false);
			com.stellarclient.module.Modules.CROSSHAIR_INDICATORS.onHurt(mc);
			com.stellarclient.insights.StellarInsights.onHurt(combo, attacker);
			combo = 0;
		}
		// Health can update a tick after the hurt animation, so damage is counted from health drops.
		if (health < lastPlayerHealth && mc.player.isAlive()) com.stellarclient.insights.StellarInsights.onDamageTaken(lastPlayerHealth - health);
		lastPlayerHurt = hurt;
		lastPlayerHealth = health;

		if (combo > 0 && now - lastHitAt > COMBO_TIMEOUT_MS) combo = 0;

		// Kills: your last target died shortly after you hit it.
		if (lastTarget != null) {
			if (lastTarget.isDeadOrDying() && now - lastTargetHitAt <= KILL_CREDIT_MS) {
				killStreak++;
				com.stellarclient.module.Modules.KILL_EFFECTS.onKill(mc, lastTarget);
				com.stellarclient.module.Modules.CROSSHAIR_INDICATORS.onKill();
				com.stellarclient.stats.StellarStats.onKill(killStreak);
				com.stellarclient.insights.StellarInsights.onKill();
				lastTarget = null;
			} else if (lastTarget.isRemoved() || now - lastTargetHitAt > KILL_CREDIT_MS) {
				lastTarget = null;
			}
		}

		// Dying ends the kill streak.
		boolean dead = mc.player.isDeadOrDying();
		if (dead && !wasDead) {
			onDeathOf(mc.player);
			com.stellarclient.stats.StellarStats.onDeath();
			com.stellarclient.insights.StellarInsights.onDeath();
			deathStreak = killStreak;
			killStreak = 0;
			combo = 0;
		}
		wasDead = dead;

		if (fightStart != 0 && now - lastCombatAt > FIGHT_TIMEOUT_MS) {
			lastFightLength = lastCombatAt - fightStart;
			com.stellarclient.stats.StellarStats.onFightEnd(lastFightLength);
			com.stellarclient.insights.StellarInsights.onFightEnd(lastFightLength);
			fightStart = 0;
		}
	}

	/** Your round trip to the server in ticks, as the tab list reports it (0 in singleplayer). */
	private static int latencyTicks(Minecraft mc) {
		if (mc.getConnection() == null) return 0;
		var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
		return info == null ? 0 : Math.max(0, info.getLatency()) / 50;
	}

	/** Who just hurt you, as the server's damage event named them, or null for falling, fire, drowning and the like. */
	private static LivingEntity attacker(net.minecraft.client.player.LocalPlayer player) {
		//? if >=26.3 {
		var source = player.getLastDamageSource(5);
		//?} else
		/*var source = player.hurtTime > 0 && player.hurtDuration - player.hurtTime <= 5 ? player.getLastDamageSource() : null; // no 5-tick lookup on 26.2*/
		if (source == null) return null;
		if (source.getEntity() instanceof LivingEntity cause && cause != player) return cause;
		return source.getDirectEntity() instanceof LivingEntity direct && direct != player ? direct : null;
	}

	private static void onHitLanded(Pending p, long now) {
		markCombat(now, true);
		combo++;
		com.stellarclient.insights.StellarInsights.onHit(p.target, combo, p.crit, p.healthBefore - p.target.getHealth());
		com.stellarclient.stats.StellarStats.onHit(combo);
		com.stellarclient.module.Modules.HIT_EFFECTS.onHit(net.minecraft.client.Minecraft.getInstance(), p.target, p.crit, combo);
		com.stellarclient.module.Modules.CROSSHAIR_INDICATORS.onHit(p.crit);
		lastHitAt = now;
		lastReach = p.reach;
		lastReachAt = now;
		lastTarget = p.target;
		lastTargetHitAt = now;
		focus = p.target;
		focusAt = now;
	}

	private static void markCombat(long now, boolean yourHit) {
		if (fightStart == 0) {
			fightStart = now;
			com.stellarclient.insights.StellarInsights.onFightStart(Minecraft.getInstance(), yourHit);
		}
		lastCombatAt = now;
	}

	/** When each entity's last pop was counted, so the same pop seen twice (event and sound) counts once. */
	private static final Map<UUID, Long> lastPopAt = new HashMap<>();
	private static final long SAME_POP_MS = 600;

	/** Called from the entity-event mixin when any entity pops a totem (the vanilla way). */
	public static void onTotemPop(Entity entity) {
		countPop(entity, "event");
	}

	/**
	 * The totem sound sent by the server at a position. Vanilla never sends it (the pop event plays it on the
	 * client), so this is a server faking pops with its own packets: the nearest living thing popped.
	 */
	public static void onTotemSound(double x, double y, double z) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		LivingEntity best = null;
		double bestSq = 3.5 * 3.5;
		for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(x - 4, y - 4, z - 4, x + 4, y + 4, z + 4))) {
			double d = e.distanceToSqr(x, y, z);
			if (d < bestSq) {
				bestSq = d;
				best = e;
			}
		}
		if (best != null) countPop(best, "sound");
	}

	/** The totem sound sent by the server for one entity. */
	public static void onTotemSound(Entity entity) {
		countPop(entity, "sound");
	}

	private static void countPop(Entity entity, String how) {
		long now = System.currentTimeMillis();
		Long last = lastPopAt.get(entity.getUUID());
		if (last != null && now - last < SAME_POP_MS) return;
		lastPopAt.put(entity.getUUID(), now);
		int total = totemPops.merge(entity.getUUID(), 1, Integer::sum);
		com.stellarclient.StellarClient.LOGGER.info("Totem pop: {} now at {} (seen by {})", entity.getName().getString(), total, how);
		if (entity == Minecraft.getInstance().player) com.stellarclient.stats.StellarStats.onTotemPop();
	}

	/** Someone died: totem pop counts start over as the Totem Pops on Nametags reset setting says. */
	public static void onDeathOf(Entity entity) {
		var pops = com.stellarclient.module.Modules.NAMETAG_POPS;
		if (entity == net.minecraft.client.Minecraft.getInstance().player) {
			if (pops.resetsOnYourDeath()) totemPops.clear();
			else if (pops.resetsOnTheirDeath()) totemPops.remove(entity.getUUID());
		} else if (pops.resetsOnTheirDeath()) {
			totemPops.remove(entity.getUUID());
		}
	}

	/** Forgets every totem pop count (the reset key). */
	public static void clearTotemPops() {
		totemPops.clear();
	}

	private static void reset() {
		pending.clear();
		totemPops.clear();
		lastPopAt.clear();
		combo = 0;
		lastReach = -1;
		lastTarget = null;
		fightStart = 0;
		focus = null;
		lastPlayerHurt = 0;
		lastPlayerHealth = 0; // so joining a world with less health than you left with isn't counted as damage taken
		wasDead = false;
	}

	// ---------- read by HUD modules ----------

	public static int combo() {
		return combo;
	}

	/** Reach of the last landed hit in blocks, or -1 when there hasn't been one recently. */
	public static double lastReach(long maxAgeMs) {
		return System.currentTimeMillis() - lastReachAt <= maxAgeMs ? lastReach : -1;
	}

	public static int killStreak() {
		return killStreak;
	}

	/** The kill streak for the death screen: the one you had when you died. */
	public static int streakAtDeath() {
		return wasDead ? deathStreak : killStreak;
	}

	public static boolean inFight() {
		return fightStart != 0;
	}

	/** Length of the current fight, or of the last one when not fighting. */
	public static long fightMillis() {
		return fightStart != 0 ? System.currentTimeMillis() - fightStart : lastFightLength;
	}

	public static int totemPops(Entity entity) {
		return entity == null ? 0 : totemPops.getOrDefault(entity.getUUID(), 0);
	}

	/** The entity you most recently landed a hit on, while it's still a recent target. */
	public static LivingEntity recentTarget() {
		if (focus == null || focus.isRemoved() || System.currentTimeMillis() - focusAt > 15000) return null;
		return focus;
	}
}
