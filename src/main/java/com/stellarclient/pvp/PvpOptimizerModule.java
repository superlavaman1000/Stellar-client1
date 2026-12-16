package com.stellarclient.pvp;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.setting.BooleanSetting;
import com.stellarclient.setting.ModeSetting;
import com.stellarclient.setting.NumberSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** PvP Optimizer: shield status colours, a lower shield, a lower fire overlay and no explosion particles. */
public class PvpOptimizerModule extends Module {
	public static final int READY = 0xFF5BE37A;
	public static final int DISABLED = 0xFFFF4D4D;

	public final ModeSetting shieldColor = add(new ModeSetting("shield_color", "Shield colour", "Green and red",
		"Green and red", "Red when disabled", "Off"));
	public final NumberSetting shieldLower = add(new NumberSetting("shield_lower", "Shield lowered by", 0.15, 0, 0.5, 0.01, ""));
	public final NumberSetting fireLower = add(new NumberSetting("fire_lower", "Fire overlay lowered by", 30, 0, 60, 5, "%"));
	public final BooleanSetting noExplosions = add(new BooleanSetting("no_explosions", "Hide explosion particles", true));
	public final NumberSetting totemPop = add(new NumberSetting("totem_pop", "Totem pop animation size (0 hides it)", 45, 0, 100, 5, "%"));
	public final NumberSetting heldTotem = add(new NumberSetting("held_totem", "Held totem size", 0.65, 0.3, 1, 0.05, "x"));

	/** The first-person shield being drawn right now, so its renderer can be tinted. */
	private static ItemStack drawingShield = ItemStack.EMPTY;

	public PvpOptimizerModule() {
		super("pvp_optimizer", "PvP Optimizer",
			"Shield goes green when ready and red when an axe disables it, a lower shield and fire, a smaller totem, and no explosion particles.",
			Category.PVP, true);
	}

	public static void beginHand(ItemStack stack) {
		drawingShield = stack.is(Items.SHIELD) ? stack : ItemStack.EMPTY;
	}

	public static void endHand() {
		drawingShield = ItemStack.EMPTY;
	}

	/** Colour to multiply the first-person shield by, or -1 for none. */
	public int shieldTint() {
		if (!enabled || drawingShield.isEmpty() || shieldColor.is("Off")) return -1;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return -1;
		if (disabled(mc, drawingShield)) return DISABLED;
		return shieldColor.is("Green and red") ? READY : -1;
	}

	/** True while an axe hit has put your shield on cooldown. */
	public static boolean disabled(Minecraft mc, ItemStack shield) {
		return mc.player != null && mc.player.getCooldowns().isOnCooldown(shield);
	}

	/** How far to lower your shield in first person. */
	/** How big to draw the totem pop animation: 1 is vanilla, 0 hides it. */
	public float totemScale() {
		return enabled ? totemPop.get().floatValue() / 100f : 1;
	}

	/** How big to draw a totem held in first person: 1 is vanilla. */
	public float heldTotemScale(ItemStack stack) {
		return enabled && stack.is(Items.TOTEM_OF_UNDYING) ? heldTotem.get().floatValue() : 1;
	}

	public float shieldOffset() {
		return enabled ? shieldLower.get().floatValue() : 0;
	}

	/** How far to move the fire overlay down, in its own units (0.3 is about a third of the screen). */
	public float fireOffset() {
		return enabled ? fireLower.get().floatValue() / 100f : 0;
	}

	public boolean hidesExplosions() {
		return enabled && noExplosions.get();
	}

	public boolean hides(ParticleOptions options) {
		return hidesExplosions() && (options.getType() == ParticleTypes.EXPLOSION || options.getType() == ParticleTypes.EXPLOSION_EMITTER);
	}
}
