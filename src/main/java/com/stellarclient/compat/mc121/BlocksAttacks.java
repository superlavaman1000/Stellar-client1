package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

// The 26.3 blocks_attacks item component. 1.21 has no such component: only shields block, with fixed rules
// (raised for 5 ticks, blocks from the front unless the damage bypasses shields, an axe disables it for 5 s).
public final class BlocksAttacks {
	private static final BlocksAttacks SHIELD = new BlocksAttacks();

	private BlocksAttacks() {
	}

	// The component of this stack: the shield rules for a shield, else null.
	public static BlocksAttacks of(ItemStack stack) {
		return stack != null && stack.getItem() instanceof ShieldItem ? SHIELD : null;
	}

	public int blockDelayTicks() {
		return 5;
	}

	public float disableCooldownScale() {
		return 1.0F;
	}

	public Optional<Holder<SoundEvent>> blockSound() {
		return Optional.of(Holder.direct(SoundEvents.SHIELD_BLOCK));
	}

	public Optional<Holder<SoundEvent>> disableSound() {
		return Optional.of(Holder.direct(SoundEvents.SHIELD_BREAK));
	}

	public Optional<HolderSet<DamageType>> bypassedBy() {
		return Optional.empty();
	}

	// Damage blocked: all of it from the front (within 90 degrees of where the player looks), unless it bypasses shields.
	public float resolveBlockedDamage(DamageSource source, float damage, double angle) {
		if (source.is(DamageTypeTags.BYPASSES_SHIELD) || angle > Math.PI / 2) return 0;
		return damage;
	}
}
*///?}
