package com.stellarclient.compat.mc121;

// Minecraft 1.21-1.21.1 stand-in keeping the 26.3 name (docs/port/1.21.md). Empty on other versions.
//? if <1.21.2 {
/*import org.lwjgl.glfw.GLFW;

// 26.3's key and mouse event helpers, with 1.21's GLFW key codes and modifier bits.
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

	// Ctrl, or Cmd on macOS.
	default boolean hasControlDownWithQuirk() {
		return (modifiers() & (net.minecraft.client.Minecraft.ON_OSX ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL)) != 0;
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
