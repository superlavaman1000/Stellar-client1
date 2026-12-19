package com.stellarclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.stellarclient.module.Modules;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The Camera module's "FOV changes" setting. */
@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@ModifyReturnValue(method = "getFieldOfViewModifier", at = @At("RETURN"))
	//? if <1.21.2 {
	/*private float stellar$fovChanges(float vanilla) {
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		boolean firstPerson = mc.options.getCameraType().isFirstPerson();
		float effectScale = mc.options.fovEffectScale().get().floatValue();
	*///?} else
	private float stellar$fovChanges(float vanilla, boolean firstPerson, float effectScale) {
		return Modules.CAMERA.fovModifier((AbstractClientPlayer) (Object) this, firstPerson, effectScale, vanilla);
	}
}
