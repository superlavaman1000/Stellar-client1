package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.map.EntityOutlines;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Players and mobs glow while the player list key is held in singleplayer (EntityOutlines). */
@Mixin(Minecraft.class)
public abstract class EntityOutlinesMixin {
	@ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
	private boolean stellar$outlines(boolean glowing, Entity entity) {
		return glowing || EntityOutlines.outlines(entity);
	}
}
