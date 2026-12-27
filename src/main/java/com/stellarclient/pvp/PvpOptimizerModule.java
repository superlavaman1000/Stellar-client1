package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.module.Modules;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** PvP Optimizer: a lower fire overlay, smaller flames and totems, and no explosion particles. (Shield colours are Shield Colors, Lower Shield is its own module.) */
public class PvpOptimizerModule extends Module {
	public final NumberSetting fireLower = add(new NumberSetting("fire_lower", "Fire overlay lowered by", 30, 0, 60, 5, "%"));
	public final NumberSetting arrowFlame = add(new NumberSetting("flame_size", "Flame size on burning arrows", 50, 10, 100, 5, "%"));
	public final BooleanSetting noExplosions = add(new BooleanSetting("no_explosions", "Hide explosion particles", true));
	public final NumberSetting totemPop = add(new NumberSetting("totem_pop", "Totem pop animation size (0 hides it)", 45, 0, 100, 5, "%"));
	public final NumberSetting heldTotem = add(new NumberSetting("held_totem", "Held totem size", 0.65, 0.3, 1, 0.05, "x"));

	public PvpOptimizerModule() {
		super("pvp_optimizer", "PvP Optimizer",
			"Lower fire, small flames on burning arrows, a smaller totem, and no explosion particles.",
			Category.PVP, false);
	}

	/** How big to draw the totem pop animation: 1 is vanilla, 0 hides it. */
	public float totemScale() {
		return enabled ? totemPop.get().floatValue() / 100f : 1;
	}

	/** How big to draw a totem held in first person: 1 is vanilla. */
	public float heldTotemScale(ItemStack stack) {
		return enabled && stack.is(Items.TOTEM_OF_UNDYING) ? heldTotem.get().floatValue() : 1;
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
		// Shield colours moved to Shield Colors (0.12.10): a player who had switched them off here keeps them off.
		com.google.gson.JsonElement colour = saved.get("shield_color");
		if (colour != null && colour.isJsonPrimitive() && "Off".equals(colour.getAsString())) Modules.SHIELD_COLORS.setEnabledQuietly(false);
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
