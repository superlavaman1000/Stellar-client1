package com.stellarclient.mixin;

// Not on 1.21 to 1.21.3 (no item model definitions there): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >=1.21.4 {
import com.stellarclient.cosmetics.items.ItemSkins;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Weapon and tool skins: as the game looks up the model of an item someone holds (or that sits in your item
 * slots), a sword, axe, pickaxe or mace of someone wearing a skin for it gets the skin's model (see ItemSkins).
 */
@Mixin(ItemModelResolver.class)
public abstract class ItemModelResolverMixin {
	@ModifyVariable(method = "appendItemLayers", at = @At("STORE"), ordinal = 0)
	//? if >=1.21.9 {
	private Identifier stellar$itemSkin(Identifier model, ItemStackRenderState output, ItemStack stack, ItemDisplayContext context, Level level,
		net.minecraft.world.entity.ItemOwner owner, int seed) {
		return ItemSkins.swap(stack, model, owner == null ? null : owner.asLivingEntity());
	}
	//?} else {
	/*private Identifier stellar$itemSkin(Identifier model, ItemStackRenderState output, ItemStack stack, ItemDisplayContext context, Level level,
		net.minecraft.world.entity.LivingEntity owner, int seed) {
		return ItemSkins.swap(stack, model, owner);
	}
	*///?}
}
//?}
