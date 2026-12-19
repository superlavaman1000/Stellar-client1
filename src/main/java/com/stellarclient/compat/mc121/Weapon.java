package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;

// The 26.3 weapon item component: on 1.21 only axes disable shields (for 5 seconds).
public record Weapon(float disableBlockingForSeconds) {
	public static final float AXE_DISABLES_BLOCKING_FOR_SECONDS = 5.0F;

	public static Weapon of(ItemStack stack) {
		return new Weapon(stack.getItem() instanceof AxeItem ? AXE_DISABLES_BLOCKING_FOR_SECONDS : 0);
	}
}
*///?}
