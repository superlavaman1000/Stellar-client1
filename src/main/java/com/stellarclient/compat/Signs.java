package com.stellarclient.compat;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;

/**
 * Sign text. 26.3: SignTextSlot.FRONT/BACK and line lists. 26.2: a boolean "front" and line arrays.
 */
public final class Signs {
	private Signs() {}

	public static SignText get(SignBlockEntity sign, boolean front) {
		//? if >=26.3 {
		return sign.getText(front ? net.minecraft.world.level.block.entity.SignTextSlot.FRONT : net.minecraft.world.level.block.entity.SignTextSlot.BACK);
		//?} else
		/*return sign.getText(front);*/
	}

	public static void set(SignBlockEntity sign, SignText text, boolean front) {
		//? if >=26.3 {
		sign.setText(text, front ? net.minecraft.world.level.block.entity.SignTextSlot.FRONT : net.minecraft.world.level.block.entity.SignTextSlot.BACK);
		//?} else
		/*sign.setText(text, front);*/
	}

	/** A sign text with the same lines shown and filtered. */
	public static SignText of(List<Component> lines, DyeColor color, boolean glow) {
		//? if !=1.21.4 {
		//? if >=26.3 {
		return new SignText(lines, lines, color, glow);
		//?} else {
		/*Component[] a = lines.toArray(new Component[0]);
		return new SignText(a, a.clone(), color, glow);
		*///?}
		//?} else {
		/*Component[] a = new Component[4];
		for (int i = 0; i < 4; i++) a[i] = i < lines.size() && lines.get(i) != null ? lines.get(i) : Component.empty();
		return new SignText(a, a.clone(), color, glow);
		*///?}
	}

	public static List<Component> lines(SignText text, boolean filtered) {
		//? if >=26.3 {
		return text.getMessages(filtered);
		//?} else
		/*return List.of(text.getMessages(filtered));*/
	}
}
