package com.stellarclient.compat;

//? if =1.21.2 {
/*import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

// Minecraft 1.21.9's InputWithModifiers for 1.21.2, where key and mouse callbacks still pass plain GLFW numbers.
// Stellar's screens and widgets take these events; UiScreen turns the old callbacks into them.
public interface InputWithModifiers {
	int input();

	default int shortcutKey() {
		return input();
	}

	int modifiers();

	default boolean isSelection() {
		return input() == GLFW.GLFW_KEY_ENTER || input() == GLFW.GLFW_KEY_SPACE || input() == GLFW.GLFW_KEY_KP_ENTER;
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

	// Ctrl, or Cmd on a Mac (the edit shortcut key).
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
}
*///?}
