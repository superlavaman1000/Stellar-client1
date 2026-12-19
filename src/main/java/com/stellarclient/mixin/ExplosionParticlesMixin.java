package com.stellarclient.mixin;

// Not on 1.21 to 1.21.2 (the classes it changes are newer): see docs/port/1.21.md and docs/port/1.21.2.md.
//? if >1.21.2 <1.21.9 && !=1.21.4 {
/*import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.stellarclient.module.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 1.21.5: an explosion is one emitter particle added by ClientPacketListener.handleExplosion (no block particles yet).
@Mixin(ClientPacketListener.class)
public abstract class ExplosionParticlesMixin {
	@WrapWithCondition(method = "handleExplosion", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/multiplayer/ClientLevel;addParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)V"))
	private boolean stellar$noExplosionClouds(ClientLevel level, ParticleOptions options, double x, double y, double z, double xa, double ya, double za) {
		return !Modules.PVP_OPTIMIZER.hidesExplosions();
	}
}
*///?} else if >1.21.2 {
//? if !=1.21.4 {
import com.stellarclient.module.Modules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.random.WeightedList;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** PvP Optimizer: no smoke and debris clouds after an explosion (the blast particle itself is stopped in ParticleEngineMixin). */
@Mixin(ClientLevel.class)
public abstract class ExplosionParticlesMixin {
	@Inject(method = "trackExplosionEffects", at = @At("HEAD"), cancellable = true)
	private void stellar$noExplosionClouds(Vec3 center, float radius, int blockCount, WeightedList<ExplosionParticleInfo> blockParticles, CallbackInfo ci) {
		if (Modules.PVP_OPTIMIZER.hidesExplosions()) ci.cancel();
	}
}
//?}
//?}
