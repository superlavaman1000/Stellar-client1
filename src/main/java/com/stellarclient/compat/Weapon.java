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
*///?}
