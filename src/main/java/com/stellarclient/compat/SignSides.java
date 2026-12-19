package com.stellarclient.compat;

// Before 26.3 a sign side is a boolean (true = front) and SignText takes arrays of lines.
// build.gradle turns SignTextSlot into SignSides and new SignText(list, list, ...) into SignSides.lines(...) there.
//? if <26.3 {
/*import java.util.List;
import net.minecraft.network.chat.Component;

public final class SignSides {
	public static final boolean FRONT = true;
	public static final boolean BACK = false;

	private SignSides() {
	}

	public static Component[] lines(List<Component> lines) {
		return lines.toArray(new Component[0]);
	}
}
*///?}
