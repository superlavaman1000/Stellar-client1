package dev.stellarclient.mixin;

import dev.stellarclient.input.InputStats;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Same as the mouse mixin, for players who bind attack or use to a keyboard key. Key repeat is ignored. */
@Mixin(KeyboardHandler.class)
public class KeyboardHandlerMixin {
	@Inject(method = "keyPress", at = @At("HEAD"))
	private void stellar$countKey(long window, int key, int scancode, int action, int mods, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (action != GLFW.GLFW_PRESS || window != mc.getWindow().getWindow() || mc.screen != null) {
			return;
		}
		if (mc.options.keyAttack.matches(key, scancode)) {
			InputStats.LEFT.press(InputStats.now());
		}
		if (mc.options.keyUse.matches(key, scancode)) {
			InputStats.RIGHT.press(InputStats.now());
		}
	}
}
