package com.stellarclient.compat;

//? if =1.21.2 {
/*import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;

// Minecraft 1.21.5's weapon item component for 1.21.2: only axes disable shields there (for 5 seconds).
public record Weapon(float disableBlockingForSeconds) {
	public static Weapon of(ItemStack stack) {
		return stack.getItem() instanceof AxeItem ? new Weapon(5) : null;
	}
}
*///?} else if <1.21.5 {
/*import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;

// The Weapon item component (1.21.5) for 1.21.4: only axes disable shields, for 5 seconds.
public final class Weapon {
	public static final float AXE_DISABLES_BLOCKING_FOR_SECONDS = 5f;
	private static final Weapon AXE = new Weapon();

	private Weapon() {
	}

	public static Weapon of(ItemStack stack) {
		return stack != null && stack.getItem() instanceof AxeItem ? AXE : null;
	}

	public float disableBlockingForSeconds() {
		return AXE_DISABLES_BLOCKING_FOR_SECONDS;
	}
}
*///?}
