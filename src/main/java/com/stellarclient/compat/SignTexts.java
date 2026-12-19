package com.stellarclient.compat;

//? if =1.21.5 {
/*import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.SignText;

// 26.3's SignText(List, List, DyeColor, boolean); 1.21.5 takes line arrays.
public final class SignTexts {
	private SignTexts() {
	}

	public static SignText of(List<Component> messages, List<Component> filtered, DyeColor color, boolean glow) {
		return new SignText(messages.toArray(new Component[0]), filtered.toArray(new Component[0]), color, glow);
	}

	public static SignText of(Component[] messages, Component[] filtered, DyeColor color, boolean glow) {
		return new SignText(messages, filtered, color, glow);
	}
}
*///?}
