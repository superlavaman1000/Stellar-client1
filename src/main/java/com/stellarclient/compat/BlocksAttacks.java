//? if <1.21.5 {
/*package com.stellarclient.compat;

import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

// The BlocksAttacks item component (1.21.5) for 1.21.4, where only shields block: raised after 5 ticks, blocks
// anything in front that doesn't bypass shields, an axe disables it for 5 seconds, vanilla's shield sounds.
public final class BlocksAttacks {
	private static final BlocksAttacks SHIELD = new BlocksAttacks();

	private BlocksAttacks() {
	}

	public static BlocksAttacks of(ItemStack stack) {
		return stack != null && stack.getItem() instanceof ShieldItem ? SHIELD : null;
	}

	public int blockDelayTicks() {
		return 5;
	}

	public float disableCooldownScale() {
		return 1f;
	}

	public Optional<Holder<SoundEvent>> blockSound() {
		return Optional.empty();
	}

	public Optional<Holder<SoundEvent>> disableSound() {
		return Optional.empty();
	}

	public Optional<Set<Holder<DamageType>>> bypassedBy() {
		return Optional.empty();
	}

	// LivingEntity.isDamageSourceBlocked on 1.21.4: the source is in front (less than 90 degrees from the view).
	public float resolveBlockedDamage(DamageSource source, float amount, double angle) {
		if (source.is(DamageTypeTags.BYPASSES_SHIELD)) return 0f;
		return angle < Math.PI / 2 ? amount : 0f;
	}
}
*///?}
