package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
//? if >=1.21.5 || =1.21.2 {
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.Weapon;
//?}
import net.minecraft.world.phys.AABB;

/** PvP Optimizer: shield status colours, a lower shield, a lower fire overlay and no explosion particles. */
public class PvpOptimizerModule extends Module {
	public static final int READY = 0xFF5BE37A;
	public static final int DISABLED = 0xFFFF4D4D;

	public final ModeSetting shieldColor = add(new ModeSetting("shield_color", "Shield colour", "Green and red",
		"Green and red", "Red when disabled", "Off"));
	public final NumberSetting shieldLower = add(new NumberSetting("shield_lower", "Shield lowered by", 0.15, 0, 0.5, 0.01, ""));
	public final NumberSetting fireLower = add(new NumberSetting("fire_lower", "Fire overlay lowered by", 30, 0, 60, 5, "%"));
	public final NumberSetting arrowFlame = add(new NumberSetting("flame_size", "Flame size on burning arrows", 50, 10, 100, 5, "%"));
	public final BooleanSetting noExplosions = add(new BooleanSetting("no_explosions", "Hide explosion particles", true));
	public final NumberSetting totemPop = add(new NumberSetting("totem_pop", "Totem pop animation size (0 hides it)", 45, 0, 100, 5, "%"));
	public final NumberSetting heldTotem = add(new NumberSetting("held_totem", "Held totem size", 0.65, 0.3, 1, 0.05, "x"));

	public final BooleanSetting othersShields = add(new BooleanSetting("others_shields", "Colour other players' shields too (guessed cooldown)", false));

	/** The first-person shield being drawn right now, so its renderer can be tinted. */
	private static ItemStack drawingShield = ItemStack.EMPTY;
	/** A shield held by a player (or mannequin) being drawn in third person, and that entity's id. */
	private static ItemStack heldShield = ItemStack.EMPTY;
	private static int heldBy = -1;
	/**
	 * Others whose shield an axe disabled: entity id to the game time it works again. The server only tells
	 * you about your own shield's cooldown, so this comes from the shield-disabled sound played where they stand.
	 */
	private static final Map<Integer, Long> OTHERS_DISABLED = new HashMap<>();

	public PvpOptimizerModule() {
		super("pvp_optimizer", "PvP Optimizer",
			"Shields go green when ready and red when an axe disables them (yours, and other players' if you switch it on), a lower shield and fire, small flames on burning arrows, a smaller totem, and no explosion particles.",
			Category.PVP, false);
	}

	public static void beginHand(ItemStack stack) {
		drawingShield = stack.is(Items.SHIELD) ? stack : ItemStack.EMPTY;
	}

	public static void endHand() {
		drawingShield = ItemStack.EMPTY;
	}

	/** A held item is about to be drawn in third person by the entity with this id (-1 if not a player). */
	public static void beginHeld(int entityId, ItemStack stack) {
		heldShield = entityId >= 0 && stack.is(Items.SHIELD) ? stack : ItemStack.EMPTY;
		heldBy = entityId;
	}

	public static void endHeld() {
		heldShield = ItemStack.EMPTY;
		heldBy = -1;
	}

	/** Colour to multiply the shield being drawn by, or -1 for none. */
	public int shieldTint() {
		if (!enabled || shieldColor.is("Off")) return -1;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return -1;
		boolean disabled;
		if (!drawingShield.isEmpty()) {
			disabled = disabled(mc, drawingShield);
		} else if (!heldShield.isEmpty() && othersShields.get()) {
			disabled = heldBy == mc.player.getId() ? disabled(mc, heldShield) : othersDisabled(mc, heldBy);
		} else {
			return -1;
		}
		if (disabled) return DISABLED;
		return shieldColor.is("Green and red") ? READY : -1;
	}

	/** True while an axe hit has put your shield on cooldown. */
	public static boolean disabled(Minecraft mc, ItemStack shield) {
		return mc.player != null && mc.player.getCooldowns().isOnCooldown(shield);
	}

	/** True while someone else's shield is disabled (as far as we heard). */
	public static boolean othersDisabled(Minecraft mc, int entityId) {
		Long until = OTHERS_DISABLED.get(entityId);
		return until != null && mc.level != null && mc.level.getGameTime() < until;
	}

	/**
	 * A sound from the server: when it's the sound a shield makes as an axe disables it, played where someone
	 * holding that shield stands, their shield is down for the axe's 5 seconds (times the shield's own scale).
	 */
	public static void onSound(double x, double y, double z, Holder<SoundEvent> sound) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null || !Modules.PVP_OPTIMIZER.enabled || !Modules.PVP_OPTIMIZER.othersShields.get()) return;
		Identifier played = sound.value().location();
		LivingEntity best = null;
		double bestDistance = 2.25;
		int ticks = 0;
		for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, new AABB(x - 2, y - 2, z - 2, x + 2, y + 3, z + 2))) {
			if (e == mc.player) continue;
			double d = e.distanceToSqr(x, y, z);
			if (d >= bestDistance) continue;
			for (InteractionHand hand : InteractionHand.values()) {
				//? if >=1.21.5 || =1.21.2 {
				BlocksAttacks blocks = e.getItemInHand(hand).get(DataComponents.BLOCKS_ATTACKS);
				if (blocks == null || !blocks.disableSound().map(h -> h.value().location().equals(played)).orElse(false)) continue;
				best = e;
				bestDistance = d;
				ticks = Math.round(Weapon.AXE_DISABLES_BLOCKING_FOR_SECONDS * blocks.disableCooldownScale() * 20);
				//?} else {
				/*// 1.21.4: only shields block, an axe always disables them for 5 seconds.
				if (!(e.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.ShieldItem)
					|| !net.minecraft.sounds.SoundEvents.SHIELD_BREAK.value().location().equals(played)) continue;
				best = e;
				bestDistance = d;
				ticks = 100;
				*///?}
			}
		}
		if (best != null && ticks > 0) OTHERS_DISABLED.put(best.getId(), mc.level.getGameTime() + ticks);
	}

	@Override
	public void tick(Minecraft mc) {
		if (mc.level == null) OTHERS_DISABLED.clear();
		else OTHERS_DISABLED.values().removeIf(until -> until <= mc.level.getGameTime());
	}

	/** How big to draw the totem pop animation: 1 is vanilla, 0 hides it. */
	public float totemScale() {
		return enabled ? totemPop.get().floatValue() / 100f : 1;
	}

	/** How big to draw a totem held in first person: 1 is vanilla. */
	public float heldTotemScale(ItemStack stack) {
		return enabled && stack.is(Items.TOTEM_OF_UNDYING) ? heldTotem.get().floatValue() : 1;
	}

	/** How far to lower your shield in first person. */
	public float shieldOffset() {
		return enabled ? shieldLower.get().floatValue() : 0;
	}

	/**
	 * How far to move the fire overlay down, in its own units. The setting is a share of the screen's height:
	 * the overlay sits 0.5 in front of the hand camera (70° field of view), where the screen is 2 × 0.5 × tan 35°
	 * (0.70) units tall. Vanilla's flames reach about halfway up, so 30% leaves their tips showing.
	 */
	public float fireOffset() {
		// The Stellar PvP pack already lowers the fire texture: moving it down too would hide it.
		return enabled && !stellarPackOn() ? fireLower.get().floatValue() / 100f * SCREEN_UNITS : 0;
	}

	/** How large to draw the flame on a burning arrow: 1 is vanilla. */
	/**
	 * The arrow flame used to be saved as "arrow_flame" with a default of 25%. A saved 25 is that old default, so it
	 * becomes the new 50% default; any other size the player picked carries over.
	 */
	@Override
	public void migrate(com.google.gson.JsonObject saved) {
		com.google.gson.JsonElement old = saved.get("arrow_flame");
		if (old == null || !old.isJsonPrimitive() || saved.has(arrowFlame.id())) return;
		if (Math.abs(old.getAsDouble() - 25) > 0.001) arrowFlame.fromJson(old);
	}

	public float arrowFlameScale() {
		return enabled ? arrowFlame.get().floatValue() / 100f : 1;
	}

	private static long packCheckedAt;
	private static boolean packOn;

	/** Whether the built-in Stellar PvP resource pack is turned on (looked up at most once a second). */
	public static boolean stellarPackOn() {
		long now = System.currentTimeMillis();
		if (now - packCheckedAt > 1000) {
			packCheckedAt = now;
			packOn = net.minecraft.client.Minecraft.getInstance().getResourcePackRepository().getSelectedIds().contains(com.stellarclient.StellarClient.MOD_ID + ":stellar_pvp");
		}
		return packOn;
	}

	private static final float SCREEN_UNITS = (float) Math.tan(Math.toRadians(35));

	public boolean hidesExplosions() {
		return enabled && noExplosions.get();
	}

	public boolean hides(ParticleOptions options) {
		return hidesExplosions() && (options.getType() == ParticleTypes.EXPLOSION || options.getType() == ParticleTypes.EXPLOSION_EMITTER);
	}
}
