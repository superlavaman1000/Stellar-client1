package com.stellarclient.mixin;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Before 1.21.9 only one of the controls bound to a key gets it. C is Minecraft's Save Hotbar Activator as well as
 * Stellar's Zoom, and Minecraft's won, so Zoom never started (the same for a kit on G, 1.21.6's Quick Actions).
 * When a Stellar control shares a key, every control on it gets the key, as 1.21.9 and newer do for all of them.
 * Empty there.
 */
@Mixin(KeyMapping.class)
public abstract class KeyMappingSharedKeyMixin {
	//? if <1.21.9 {
	/*@org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
	private static java.util.Map<String, KeyMapping> ALL;
	@org.spongepowered.asm.mixin.Shadow @org.spongepowered.asm.mixin.Final
	private static java.util.Map<com.mojang.blaze3d.platform.InputConstants.Key, KeyMapping> MAP;
	@org.spongepowered.asm.mixin.Shadow
	private com.mojang.blaze3d.platform.InputConstants.Key key;
	@org.spongepowered.asm.mixin.Shadow
	private int clickCount;

	@org.spongepowered.asm.mixin.injection.Inject(method = "set", at = @org.spongepowered.asm.mixin.injection.At("TAIL"))
	private static void stellar$setShared(com.mojang.blaze3d.platform.InputConstants.Key key, boolean held,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		stellar$others(key, mapping -> mapping.setDown(held));
	}

	@org.spongepowered.asm.mixin.injection.Inject(method = "click", at = @org.spongepowered.asm.mixin.injection.At("TAIL"))
	private static void stellar$clickShared(com.mojang.blaze3d.platform.InputConstants.Key key,
		org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
		stellar$others(key, mapping -> ((KeyMappingSharedKeyMixin) (Object) mapping).clickCount++);
	}

	/^* The controls on this key that Minecraft left out, if one of them or the one it chose is Stellar's. ^/
	@org.spongepowered.asm.mixin.Unique
	private static void stellar$others(com.mojang.blaze3d.platform.InputConstants.Key key, java.util.function.Consumer<KeyMapping> action) {
		KeyMapping chosen = MAP.get(key);
		if (chosen == null) return;
		boolean stellar = stellar$ours(chosen);
		for (KeyMapping mapping : ALL.values()) {
			if (mapping == chosen || !((KeyMappingSharedKeyMixin) (Object) mapping).key.equals(key)) continue;
			if (stellar || stellar$ours(mapping)) action.accept(mapping);
		}
	}

	@org.spongepowered.asm.mixin.Unique
	private static boolean stellar$ours(KeyMapping mapping) {
		// module, kit and auto text keys are named "stellar..."
		return mapping.getName().startsWith("key.stellar.") || mapping.getName().startsWith("stellar.");
	}
	*///?}
}
