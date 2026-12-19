//? if <1.21.5 {
/*package com.stellarclient.compat;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.SignText;

// SignText(List, List, DyeColor, boolean) (26.x) for 1.21.4, where it takes arrays of four lines.
public final class Signs {
	private Signs() {
	}

	public static SignText text(List<Component> messages, List<Component> filtered, DyeColor color, boolean glowing) {
		return new net.minecraft.world.level.block.entity.SignText(lines(messages), lines(filtered), color, glowing);
	}

	private static Component[] lines(List<Component> list) {
		Component[] out = new Component[4];
		for (int i = 0; i < 4; i++) out[i] = i < list.size() && list.get(i) != null ? list.get(i) : Component.empty();
		return out;
	}
}
*///?}
