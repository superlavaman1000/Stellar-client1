package com.stellarclient.compat;
//? if =1.21.4 {
/*import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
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
	public float resolveBlockedDamage(DamageSource source, float amount, double angle) {
		if (source.is(DamageTypeTags.BYPASSES_SHIELD)) return 0f;
		return angle < Math.PI / 2 ? amount : 0f;
	}
}
*///?}

//? if =1.21.2 {
/*import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

// Minecraft 1.21.5's blocks_attacks item component for 1.21.2, where only shields block, with fixed rules:
// up after 5 ticks, block anything in front (90 degrees either side) unless it bypasses shields.
public record BlocksAttacks(int blockDelayTicks, float disableCooldownScale) {
	private static final BlocksAttacks SHIELD = new BlocksAttacks(5, 1f);

	public interface DamageTypes {
		boolean contains(Holder<DamageType> type);
	}

	public static boolean has(ItemStack stack) {
		return stack.getItem() instanceof ShieldItem;
	}

	public static BlocksAttacks of(ItemStack stack) {
		return has(stack) ? SHIELD : null;
	}

	public Optional<Holder<SoundEvent>> blockSound() {
		return Optional.empty();
	}

	public Optional<Holder<SoundEvent>> disableSound() {
		return Optional.empty();
	}

	public Optional<DamageTypes> bypassedBy() {
		return Optional.of(type -> type.is(DamageTypeTags.BYPASSES_SHIELD));
	}

	public float resolveBlockedDamage(DamageSource source, float damage, double angle) {
		return angle <= Math.PI / 2 ? damage : 0;
	}
}
*///?}
