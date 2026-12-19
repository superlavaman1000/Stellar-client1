package com.stellarclient.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;

/**
 * Keyboard and text input calls that changed between Minecraft versions.
 * 26.3: InputConstants.Type.KEYBOARD, isKeyDown(key), owner-tracked text input, Fabric isActiveAndMatches.
 * 26.2 and older: InputConstants.Type.KEYSYM, isKeyDown(window, key), KeyMapping.matches.
 * 26.1 and 26.2: plain start/stopTextInput. 1.21.11 and older: no text input manager (nothing to do).
 */
public final class Keys {
	private Keys() {}

	/** The key type for keyboard keys (what new KeyMappings and saved binds use). */
	//? if >=26.3 {
	public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYBOARD;
	//?} else {
	/*public static final InputConstants.Type KEYBOARD = InputConstants.Type.KEYSYM;
	*///?}

	/** Whether a keyboard key is held right now. */
	public static boolean isDown(int key) {
		//? if >=26.3 {
		return InputConstants.isKeyDown(key);
		//?} else {
		/*Minecraft mc = Minecraft.getInstance();
		return mc != null && mc.getWindow() != null && InputConstants.isKeyDown(mc.getWindow(), key);
		*///?}
	}

	/** Whether a key event is the mapping's key (and the mapping is usable in the current context). */
	public static boolean matches(KeyMapping mapping, KeyEvent event) {
		//? if >=26.3 {
		return net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.isActiveAndMatches(mapping, event);
		//?} else {
		/*return mapping.matches(event);
		*///?}
	}

	//? if <26.3 && >=26.1 {
	/*private static Object textOwner;
	*///?}

	/** Turns the window's text input on for {@code owner}, or off if {@code owner} turned it on. */
	public static void textInput(Minecraft mc, Object owner, boolean on) {
		//? if >=26.3 {
		if (on) mc.textInputManager().startTextInput(owner);
		else mc.textInputManager().stopTextInput(owner);
		//?} elif >=26.1 {
		/*if (on) {
			textOwner = owner;
			mc.textInputManager().startTextInput();
		} else if (textOwner == owner) {
			textOwner = null;
			mc.textInputManager().stopTextInput();
		}
		*///?}
	}
}
