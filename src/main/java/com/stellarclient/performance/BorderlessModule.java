package com.stellarclient.performance;

import com.stellarclient.module.Category;
import com.stellarclient.module.Module;
import com.stellarclient.visual.BorderlessWindow;
import net.minecraft.client.Minecraft;

/**
 * Fullscreen as a borderless window (com.stellarclient.visual.Borderless): clicking another window doesn't
 * minimize the game, alt-tab is instant and screen sharing always lists it. Only on Minecraft 1.21.x: 26.1 and
 * newer have it built in (Video Settings, Exclusive Fullscreen off), so Modules lists it only before 26.1.
 */
public class BorderlessModule extends Module {
	public BorderlessModule() {
		super("borderless_fullscreen", "Borderless Fullscreen",
			"Fullscreen without leaving the desktop: clicking another window or alt-tabbing doesn't minimize the game, and Discord screen sharing and OBS can always see it.",
			Category.PERFORMANCE, true);
	}

	@Override
	protected void onEnable() {
		reapply();
	}

	@Override
	protected void onDisable() {
		reapply();
	}

	/** Already in fullscreen: switch to the other kind straight away. */
	private static void reapply() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) return;
		mc.execute(() -> {
			// through Object: Window is final, and only the 1.21.x mixin makes it a BorderlessWindow
			if ((Object) mc.getWindow() instanceof BorderlessWindow window) window.stellar$reapplyFullscreen();
		});
	}
}
