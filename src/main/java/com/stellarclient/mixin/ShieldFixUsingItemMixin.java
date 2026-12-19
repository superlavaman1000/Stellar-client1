package com.stellarclient.mixin;

// Not on 1.21 to 1.21.2 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >1.21.2 {
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.pvp.ShieldFixesModule;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.conditional.IsUsingItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Shield Fixes: the shield model shows its raised (blocking) look whenever its holder is blocking. */
@Mixin(IsUsingItem.class)
public abstract class ShieldFixUsingItemMixin {
	@ModifyReturnValue(method = "get", at = @At("RETURN"))
	private boolean stellar$shieldUp(boolean using, ItemStack itemStack, ClientLevel level, LivingEntity owner, int seed, ItemDisplayContext displayContext) {
		return ShieldFixesModule.usingItem(itemStack, owner, displayContext, using);
	}
}
//?}
