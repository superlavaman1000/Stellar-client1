//? if <1.21.9 && !=1.21.2 {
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
