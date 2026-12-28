package com.stellarclient.mixin;

// Before 1.21.9 Minecraft gives each key to one action only. A Stellar key (Ability Keys, module keys, kits) on a
// key something else uses would either never fire or take the key away from the other action. Here both get the
// press, as on 1.21.9 and newer. Two Minecraft actions on one key still behave as they always did.
// Only those families list it in stellar.mixins.extra. Empty on other versions.
//? if <1.21.9 {
/*import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyMapping.class)
public abstract class KeyMappingSharedKeysMixin {
	@Shadow
	@Final
	private static Map<String, KeyMapping> ALL;
	@Shadow
	@Final
	private static Map<InputConstants.Key, KeyMapping> MAP;
	@Shadow
	protected InputConstants.Key key;
	@Shadow
	private int clickCount;

	@Inject(method = "click", at = @At("TAIL"))
	private static void stellar$clickShared(InputConstants.Key pressed, CallbackInfo ci) {
		KeyMapping owner = MAP.get(pressed);
		if (owner == null) return;
		for (KeyMapping m : ALL.values()) {
			if (stellar$shares(m, owner, pressed)) ((KeyMappingSharedKeysMixin) (Object) m).clickCount++;
		}
	}

	@Inject(method = "set", at = @At("TAIL"))
	private static void stellar$setShared(InputConstants.Key pressed, boolean down, CallbackInfo ci) {
		KeyMapping owner = MAP.get(pressed);
		if (owner == null) return;
		for (KeyMapping m : ALL.values()) {
			if (stellar$shares(m, owner, pressed)) m.setDown(down);
		}
	}

	@Unique
	private static boolean stellar$shares(KeyMapping m, KeyMapping owner, InputConstants.Key pressed) {
		return m != owner && pressed.equals(((KeyMappingSharedKeysMixin) (Object) m).key) && (stellar$ours(m) || stellar$ours(owner));
	}

	@Unique
	private static boolean stellar$ours(KeyMapping m) {
		return m.getName().startsWith("stellar.") || m.getName().startsWith("key.stellar.");
	}
}
*///?}
