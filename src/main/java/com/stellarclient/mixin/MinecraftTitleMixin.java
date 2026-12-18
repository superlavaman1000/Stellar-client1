package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.gui.loading.StellarLoading;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The window title starts with "Stellar Client <version>", followed by Minecraft's own title. */
@Mixin(Minecraft.class)
public abstract class MinecraftTitleMixin {
	@ModifyReturnValue(method = "createTitle", at = @At("RETURN"))
	private String stellar$title(String vanilla) {
		return StellarLoading.title(vanilla);
	}
}
