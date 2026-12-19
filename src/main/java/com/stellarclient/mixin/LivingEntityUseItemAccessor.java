package com.stellarclient.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Shield Fixes: puts another player's raised shield back as the item they're using (client side only). */
@Mixin(LivingEntity.class)
public interface LivingEntityUseItemAccessor {
	@Accessor("useItem")
	void stellar$setUseItem(ItemStack stack);

	@Accessor("useItemRemaining")
	void stellar$setUseItemRemaining(int ticks);
}
