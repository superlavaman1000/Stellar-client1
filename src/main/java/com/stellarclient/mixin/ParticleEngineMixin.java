package com.stellarclient.mixin;

//? if >=1.21.9 || <=1.21.2 {
import com.stellarclient.module.Modules;
import java.util.Map;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
//? if !=1.21.4 && !=1.21.6 {
//? if >=1.21.2
import net.minecraft.client.particle.ParticleGroup;
//?}
import net.minecraft.client.particle.ParticleRenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Performance Tweaks: the particle cap. PvP Optimizer: no explosion particles. PvP Engine: fewer hit, potion and totem particles. */
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
	@Shadow
	@Final
	//? if !=1.21.4 && !=1.21.6 {
	//? if <1.21.2 {
	/*private Map<ParticleRenderType, Queue<Particle>> particles;
	*///?} else
	private Map<ParticleRenderType, ParticleGroup<?>> particles;
	//?} else {
	/*private Map<ParticleRenderType, Queue<Particle>> particles;
	*///?}
	@Shadow
	@Final
	private Queue<Particle> particlesToAdd;

	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void stellar$noExplosions(net.minecraft.core.particles.ParticleOptions options, double x, double y, double z, double xa, double ya, double za,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Particle> cir) {
		if (Modules.PVP_OPTIMIZER.hides(options) || Modules.PVP_ENGINE.drops(options)) cir.setReturnValue(null);
	}

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void stellar$limit(Particle particle, CallbackInfo ci) {
		int limit = Modules.TWEAKS.particleLimit();
		if (limit <= 0) return;
		int count = particlesToAdd.size();
		//? if !=1.21.4 && !=1.21.6 {
		//? if <1.21.2 {
		/*for (Queue<Particle> group : particles.values()) count += group.size();
		*///?} else
		for (ParticleGroup<?> group : particles.values()) count += group.size();
		//?} else {
		/*for (Queue<Particle> group : particles.values()) count += group.size();
		*///?}
		if (count >= limit) ci.cancel();
	}
}
//?} else {
/*import com.stellarclient.module.Modules;
import java.util.Map;
import java.util.Queue;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleRenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 1.21.5: particles are kept in plain queues per render type (no ParticleGroup).
@Mixin(ParticleEngine.class)
public abstract class ParticleEngineMixin {
	@Shadow
	@Final
	private Map<ParticleRenderType, Queue<Particle>> particles;
	@Shadow
	@Final
	private Queue<Particle> particlesToAdd;

	@Inject(method = "createParticle", at = @At("HEAD"), cancellable = true)
	private void stellar$noExplosions(net.minecraft.core.particles.ParticleOptions options, double x, double y, double z, double xa, double ya, double za,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Particle> cir) {
		if (Modules.PVP_OPTIMIZER.hides(options) || Modules.PVP_ENGINE.drops(options)) cir.setReturnValue(null);
	}

	@Inject(method = "add", at = @At("HEAD"), cancellable = true)
	private void stellar$limit(Particle particle, CallbackInfo ci) {
		int limit = Modules.TWEAKS.particleLimit();
		if (limit <= 0) return;
		int count = particlesToAdd.size();
		for (Queue<Particle> group : particles.values()) count += group.size();
		if (count >= limit) ci.cancel();
	}
}
*///?}
