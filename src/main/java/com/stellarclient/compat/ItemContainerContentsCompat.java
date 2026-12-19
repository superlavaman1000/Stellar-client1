package com.stellarclient.compat;

//? if =1.21.5 {
/*import java.util.stream.Stream;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public interface ItemContainerContentsCompat {
	default Stream<ItemStack> nonEmptyItemCopyStream() {
		return ((ItemContainerContents) (Object) this).nonEmptyStream().map(ItemStack::copy);
	}
}
*///?}
