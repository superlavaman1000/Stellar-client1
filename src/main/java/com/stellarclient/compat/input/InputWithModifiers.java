//? if >=1.21.6 && <1.21.9 {
/*package com.stellarclient.compat.input;

// Minecraft before 1.21.9 has no input event objects: these stand-ins (KeyEvent, CharacterEvent, MouseButtonEvent,
// MouseButtonInfo and this interface) have the same methods as 1.21.9's, with GLFW key codes, so Stellar's screens
// and widgets read events the same way on every version. build.gradle points the imports here for those families.
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public interface InputWithModifiers {
	int input();

	default int shortcutKey() {
		return input();
	}

	int modifiers();

	default boolean isSelection() {
		return input() == GLFW.GLFW_KEY_SPACE || input() == GLFW.GLFW_KEY_ENTER || input() == GLFW.GLFW_KEY_KP_ENTER;
	}

	default boolean isConfirmation() {
		return input() == GLFW.GLFW_KEY_ENTER || input() == GLFW.GLFW_KEY_KP_ENTER;
	}

	default boolean isEscape() {
		return input() == GLFW.GLFW_KEY_ESCAPE;
	}

	default boolean isLeft() {
		return input() == GLFW.GLFW_KEY_LEFT;
	}

	default boolean isRight() {
		return input() == GLFW.GLFW_KEY_RIGHT;
	}

	default boolean isUp() {
		return input() == GLFW.GLFW_KEY_UP;
	}

	default boolean isDown() {
		return input() == GLFW.GLFW_KEY_DOWN;
	}

	default boolean isCycleFocus() {
		return input() == GLFW.GLFW_KEY_TAB;
	}

	default boolean hasAltDown() {
		return (modifiers() & GLFW.GLFW_MOD_ALT) != 0;
	}

	default boolean hasShiftDown() {
		return (modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
	}

	default boolean hasControlDown() {
		return (modifiers() & GLFW.GLFW_MOD_CONTROL) != 0;
	}

	// Ctrl, or Cmd on a Mac: the key text editing shortcuts use
	default boolean hasControlDownWithQuirk() {
		return (modifiers() & (Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL)) != 0;
	}

	default boolean isSelectAll() {
		return shortcutKey() == GLFW.GLFW_KEY_A && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isCopy() {
		return shortcutKey() == GLFW.GLFW_KEY_C && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isPaste() {
		return shortcutKey() == GLFW.GLFW_KEY_V && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isCut() {
		return shortcutKey() == GLFW.GLFW_KEY_X && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	// The modifier keys held right now (vanilla's mouse callbacks don't pass them before 1.21.9)
	static int currentModifiers() {
		long window = Minecraft.getInstance().getWindow().getWindow();
		int mods = 0;
		if (down(window, GLFW.GLFW_KEY_LEFT_SHIFT) || down(window, GLFW.GLFW_KEY_RIGHT_SHIFT)) mods |= GLFW.GLFW_MOD_SHIFT;
		if (down(window, GLFW.GLFW_KEY_LEFT_CONTROL) || down(window, GLFW.GLFW_KEY_RIGHT_CONTROL)) mods |= GLFW.GLFW_MOD_CONTROL;
		if (down(window, GLFW.GLFW_KEY_LEFT_ALT) || down(window, GLFW.GLFW_KEY_RIGHT_ALT)) mods |= GLFW.GLFW_MOD_ALT;
		if (down(window, GLFW.GLFW_KEY_LEFT_SUPER) || down(window, GLFW.GLFW_KEY_RIGHT_SUPER)) mods |= GLFW.GLFW_MOD_SUPER;
		return mods;
	}

	private static boolean down(long window, int key) {
		return GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
	}
}
*///?} else if =1.21.4 {
/*package com.stellarclient.compat.input;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;

// Minecraft before 1.21.9 has no input event records: this is 1.21.9's InputWithModifiers on GLFW codes, so
// Stellar's screens take the same events on every version (docs/port/1.21.4.md).
public interface InputWithModifiers {
	int input();

	default int shortcutKey() {
		return input();
	}

	int modifiers();

	default boolean isSelection() {
		int k = input();
		return k == InputConstants.KEY_RETURN || k == InputConstants.KEY_SPACE || k == InputConstants.KEY_NUMPADENTER;
	}

	default boolean isConfirmation() {
		int k = input();
		return k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER;
	}

	default boolean isEscape() {
		return input() == InputConstants.KEY_ESCAPE;
	}

	default boolean isLeft() {
		return input() == InputConstants.KEY_LEFT;
	}

	default boolean isRight() {
		return input() == InputConstants.KEY_RIGHT;
	}

	default boolean isUp() {
		return input() == InputConstants.KEY_UP;
	}

	default boolean isDown() {
		return input() == InputConstants.KEY_DOWN;
	}

	default boolean isCycleFocus() {
		return input() == InputConstants.KEY_TAB;
	}

	default boolean hasAltDown() {
		return (modifiers() & 4) != 0;
	}

	default boolean hasShiftDown() {
		return (modifiers() & 1) != 0;
	}

	default boolean hasControlDown() {
		return (modifiers() & 2) != 0;
	}

	default boolean hasControlDownWithQuirk() {
		return (modifiers() & (Minecraft.ON_OSX ? 8 : 2)) != 0;
	}

	default boolean isSelectAll() {
		return shortcutKey() == InputConstants.KEY_A && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isCopy() {
		return shortcutKey() == InputConstants.KEY_C && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isPaste() {
		return shortcutKey() == InputConstants.KEY_V && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isCut() {
		return shortcutKey() == InputConstants.KEY_X && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}
}
*///?}
