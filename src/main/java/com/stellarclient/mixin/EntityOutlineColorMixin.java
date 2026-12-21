package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.map.EntityOutlines;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The outline colour while Stellar's hold-key outlines show: players blue, hostile mobs red, other creatures
 * green. An entity on a coloured team, or glowing for its own reasons, keeps its colour.
 */
@Mixin(Entity.class)
public abstract class EntityOutlineColorMixin {
	@ModifyReturnValue(method = "getTeamColor", at = @At("RETURN"))
	private int stellar$outlineColor(int color) {
		Entity self = (Entity) (Object) this;
		if (color != 0xFFFFFF || self.isCurrentlyGlowing() || !EntityOutlines.outlines(self)) return color;
		return EntityOutlines.color(self);
	}
}
