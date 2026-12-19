package com.stellarclient.mixin.compat;

//? if =1.21.5 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 26.3 gives every screen its Minecraft and font when it is made; 1.21.5 only in init(). Stellar's screens use them
// in their constructors (the pause menu builds its rows there), so on 1.21.5 they are set here as well.
@Mixin(Screen.class)
public abstract class ScreenMinecraftMixin {
	@Shadow
	protected Minecraft minecraft;

	@Shadow
	protected Font font;

	@Inject(method = "<init>", at = @At("TAIL"))
	private void stellar$minecraftEarly(CallbackInfo ci) {
		if (minecraft == null) minecraft = Minecraft.getInstance();
		if (font == null && minecraft != null) font = minecraft.font;
	}
}
*///?}
