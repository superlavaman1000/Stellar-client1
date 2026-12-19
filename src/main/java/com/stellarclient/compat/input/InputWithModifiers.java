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
*///?}
