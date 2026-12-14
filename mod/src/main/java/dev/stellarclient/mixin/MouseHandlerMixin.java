package dev.stellarclient.mixin;

import dev.stellarclient.input.InputStats;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Counts attack/use presses made with a mouse button, once per press transition, during gameplay only. */
@Mixin(MouseHandler.class)
public class MouseHandlerMixin {
	@Inject(method = "onPress", at = @At("HEAD"))
	private void stellar$countClick(long window, int button, int action, int mods, CallbackInfo ci) {
		Minecraft mc = Minecraft.getInstance();
		if (action != GLFW.GLFW_PRESS || window != mc.getWindow().getWindow() || mc.screen != null) {
			return;
		}
		if (mc.options.keyAttack.matchesMouse(button)) {
			InputStats.LEFT.press(InputStats.now());
		}
		if (mc.options.keyUse.matchesMouse(button)) {
			InputStats.RIGHT.press(InputStats.now());
		}
	}
}
