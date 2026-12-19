//? if <1.21.5 {
/*package com.stellarclient.compat;

import net.minecraft.world.item.AxeItem;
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
