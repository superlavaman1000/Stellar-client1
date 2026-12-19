package com.stellarclient.compat.input;

//? if =1.21.5 {
/*import net.minecraft.client.Minecraft;

// 1.21.5 stand-in for 26.3's net.minecraft.client.input.InputWithModifiers (added in 1.21.9). The build swaps the
// import to this one on 1.21.5 (build.gradle, 1.21.5 block). 1.21.5 is on GLFW, so key codes and modifier bits are
// GLFW's (26.3 uses SDL scancodes and SDL modifier masks).
public interface InputWithModifiers {
	int input();

	default int shortcutKey() {
		return input();
	}

	int modifiers();

	default boolean isSelection() {
		return input() == 257 || input() == 32 || input() == 335;
	}

	default boolean isConfirmation() {
		return input() == 257 || input() == 335;
	}

	default boolean isEscape() {
		return input() == 256;
	}

	default boolean isLeft() {
		return input() == 263;
	}

	default boolean isRight() {
		return input() == 262;
	}

	default boolean isUp() {
		return input() == 265;
	}

	default boolean isDown() {
		return input() == 264;
	}

	default boolean isCycleFocus() {
		return input() == 258;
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
		return shortcutKey() == 65 && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isCopy() {
		return shortcutKey() == 67 && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isPaste() {
		return shortcutKey() == 86 && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}

	default boolean isCut() {
		return shortcutKey() == 88 && hasControlDownWithQuirk() && !hasShiftDown() && !hasAltDown();
	}
}
*///?} else if =1.21.4 {
/*import com.mojang.blaze3d.platform.InputConstants;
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
