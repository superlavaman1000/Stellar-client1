package com.stellarclient.mixin.compat;

//? if =1.21.5 {
/*import com.stellarclient.compat.GuiGraphicsCompat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// Adds com.stellarclient.compat.GuiGraphicsCompat (26.3 method names) to 1.21.5's GuiGraphics at runtime.
@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsCompatMixin implements GuiGraphicsCompat {
	@Unique
	@Nullable
	private ScreenRectangle stellar$clip;

	// enableScissor and disableScissor both hand the new innermost rectangle (or null) to applyScissor.
	@ModifyArg(method = {"enableScissor", "disableScissor"}, at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/gui/GuiGraphics;applyScissor(Lnet/minecraft/client/gui/navigation/ScreenRectangle;)V"))
	private ScreenRectangle stellar$trackClip(@Nullable ScreenRectangle rect) {
		stellar$clip = rect;
		return rect;
	}

	@Override
	public ScreenRectangle stellar$scissor() {
		return stellar$clip;
	}
}
*///?}
