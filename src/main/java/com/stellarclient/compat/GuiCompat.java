package com.stellarclient.compat;

//? if =1.21.5 {
/*import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import org.jetbrains.annotations.Nullable;

// In 26.3 Minecraft.gui is the screen manager (screen(), setScreen(), toasts) and the HUD moved to gui.hud; on 1.21.5
// Minecraft.gui is the HUD and the screen lives on Minecraft. These are 26.3's calls on 1.21.5's Gui (injected by Loom,
// added at runtime by mixin.compat.GuiCompatMixin); the build turns gui.hud.x() into gui.x().
public interface GuiCompat {
	default @Nullable Screen screen() {
		return Minecraft.getInstance().screen;
	}

	default void setScreen(@Nullable Screen screen) {
		Minecraft.getInstance().setScreen(screen);
	}

	default ToastManager toastManager() {
		return Minecraft.getInstance().getToastManager();
	}

	default @Nullable Overlay overlay() {
		return Minecraft.getInstance().getOverlay();
	}

	default boolean isPausing() {
		return Minecraft.getInstance().isPaused();
	}

	// 26.3's HUD isHidden()/toggle() are 1.21.5's options.hideGui (F1)
	default boolean isHidden() {
		return Minecraft.getInstance().options.hideGui;
	}

	default void toggle() {
		var options = Minecraft.getInstance().options;
		options.hideGui = !options.hideGui;
	}
}
*///?}
