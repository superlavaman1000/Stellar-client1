package com.stellarclient.visual;

/** Minecraft's window on 1.21.x (WindowBorderlessMixin): applies the fullscreen mode again after Borderless Fullscreen changes. */
public interface BorderlessWindow {
	void stellar$reapplyFullscreen();
}
