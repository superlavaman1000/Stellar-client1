package com.stellarclient.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
//? if >=1.21.9 || <=1.21.2 || =1.21.4 {
import net.minecraft.client.input.KeyEvent;
//?} else
/*import com.stellarclient.compat.input.KeyEvent;*/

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
		//? if !=1.21.4 {
		//? if >=26.3 {
		return InputConstants.isKeyDown(key);
		//?} elif <1.21.2 {
		/*return InputConstants.isKeyDown(net.minecraft.client.Minecraft.getInstance().getWindow().getWindow(), key);
		*///?} elif =1.21.6 {
		/*return InputConstants.isKeyDown(key); // the 1.21.6 renames add the window handle
		*///?} else if >=1.21.9 || =1.21.2 || =1.21.4 {
		/*Minecraft mc = Minecraft.getInstance();
		return mc != null && mc.getWindow() != null && InputConstants.isKeyDown(mc.getWindow(), key);
		*///?} else {
		/*Minecraft mc = Minecraft.getInstance();
		return mc != null && mc.getWindow() != null && InputConstants.isKeyDown(mc.getWindow().getWindow(), key);
		*///?}
		//?} else {
		/*Minecraft mc = Minecraft.getInstance();
		return mc != null && mc.getWindow() != null && com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow().getWindow(), key);
		*///?}
	}

	/** Whether a key event is the mapping's key (and the mapping is usable in the current context). */
	public static boolean matches(KeyMapping mapping, KeyEvent event) {
		//? if >=26.3 {
		return net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper.isActiveAndMatches(mapping, event);
		//?} elif <1.21.2 {
		/*return mapping.matches(event.key(), event.scancode());
		*///?} elif =1.21.6 {
		/*return mapping.matches(event.key(), event.scancode());
		*///?} else {
		/*return mapping.matches(event);
		*///?}
	}
	//? if =1.21.4 {
	/*private static Object textOwner;
	*///?}

	//? if >=26.1 <26.3 || =1.21.2 || =1.21.5 {
	/*private static Object textOwner;
	*///?}

	/** Turns the window's text input on for {@code owner}, or off if {@code owner} turned it on. */
	public static void textInput(Minecraft mc, Object owner, boolean on) {
		//? if =1.21.4 {
		/*if (on) {
			textOwner = owner;
			mc.textInputManager().startTextInput();
		} else if (textOwner == owner) {
			textOwner = null;
			mc.textInputManager().stopTextInput();
		}
		*///?}
		//? if >=26.3 {
		if (on) mc.textInputManager().startTextInput(owner);
		else mc.textInputManager().stopTextInput(owner);
		//?} elif >=26.1 || =1.21.2 || =1.21.5 {
		/*if (on) {
			textOwner = owner;
			mc.textInputManager().startTextInput();
		} else if (textOwner == owner) {
			textOwner = null;
			mc.textInputManager().stopTextInput();
		}
		*///?} else {
		/*// 1.21: no text input switch, characters always arrive.
		*///?}
	}

	//? if =1.21.2 {
	/*// 1.21.2 has no debug key category; nothing is in this one.
	public static final String DEBUG = "key.categories.stellar_none";

	// KeyMapping.Category.register: 1.21.2 categories are translation keys.
	public static String category(net.minecraft.resources.Identifier id) {
		return "key.category." + id.getNamespace() + "." + id.getPath();
	}

	public static boolean isActiveAndMatches(KeyMapping mapping, KeyEvent event) {
		return mapping.matches(event.key(), event.keycode());
	}

	public static boolean isActiveAndMatches(KeyMapping mapping, InputConstants.Key key) {
		return !mapping.isUnbound() && net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.getBoundKeyOf(mapping).equals(key);
	}

	// InputConstants.isKeyDown(int): 1.21.2 needs the window handle. The space in "InputConstants .isKeyDown" keeps
	// build.gradle's replacement (which sends every isKeyDown/getKey call here) off these lines.
	public static boolean isKeyDown(int key) {
		return InputConstants .isKeyDown(Minecraft.getInstance().getWindow().getWindow(), key);
	}

	public static InputConstants.Key getKey(String name) {
		return InputConstants .getKey(name);
	}

	// InputConstants.getKey(KeyEvent): 1.21.2 takes the key and scan code.
	public static InputConstants.Key getKey(KeyEvent event) {
		return InputConstants .getKey(event.key(), event.keycode());
	}
	*///?}
}
